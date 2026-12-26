//! Reads the app's own recordings (change 029): WAV files of mono 32-bit float samples at 48 kHz, which is what the
//! core's voice encoder takes.

use std::fs::File;
use std::io::{self, BufReader, Read, Seek, SeekFrom};
use std::path::Path;

const RATE: u32 = 48_000;
/// Fifteen minutes, and a second more for what the microphone gives after the end.
const MOST_SAMPLES: u64 = (15 * 60 + 1) * RATE as u64;
const SAMPLE_BYTES: u64 = 4;
const BLOCK_SAMPLES: usize = 4096;
const IEEE_FLOAT: u16 = 3;

/// Why a recording could not be read. It holds no path.
#[derive(Debug, PartialEq, Eq)]
pub(crate) enum WavError {
    NotWav,
    Unsupported,
    TooLong,
    Io(io::ErrorKind),
}

impl From<io::Error> for WavError {
    fn from(error: io::Error) -> Self {
        match error.kind() {
            // The file ends within its header.
            io::ErrorKind::UnexpectedEof => Self::NotWav,
            kind => Self::Io(kind),
        }
    }
}

/// The samples of the recording at `path`, to the end of the file: one cut short has an old size in its header.
pub(crate) fn read(path: &Path) -> Result<Vec<f32>, WavError> {
    let file = File::open(path)?;
    let length = file.metadata()?.len();
    let mut reader = BufReader::new(file);
    let mut riff = [0; 12];
    reader.read_exact(&mut riff)?;
    if &riff[..4] != b"RIFF" || &riff[8..] != b"WAVE" {
        return Err(WavError::NotWav);
    }
    let mut known = false;
    loop {
        let mut head = [0; 8];
        reader.read_exact(&mut head)?;
        let size = u32::from_le_bytes([head[4], head[5], head[6], head[7]]);
        match &head[..4] {
            b"fmt " => {
                if size < 16 {
                    return Err(WavError::NotWav);
                }
                let mut format = [0; 16];
                reader.read_exact(&mut format)?;
                if !is_ours(&format) {
                    return Err(WavError::Unsupported);
                }
                known = true;
                skip(&mut reader, u64::from(size) - 16)?;
            }
            b"data" if known => break,
            b"data" => return Err(WavError::NotWav),
            _ => skip(&mut reader, u64::from(size))?,
        }
    }
    let samples = length.saturating_sub(reader.stream_position()?) / SAMPLE_BYTES;
    if samples > MOST_SAMPLES {
        return Err(WavError::TooLong);
    }
    // Straight into the samples, a block at a time: a long recording twice in memory is 350 MB.
    let mut read = Vec::with_capacity(usize::try_from(samples).unwrap_or_default());
    let mut rest = reader.take(samples * SAMPLE_BYTES);
    let mut block = [0; 4 * BLOCK_SAMPLES];
    loop {
        let mut filled = 0;
        while filled < block.len() {
            match rest.read(&mut block[filled..])? {
                0 => break,
                count => filled += count,
            }
        }
        let (samples, _half) = block[..filled].as_chunks();
        read.extend(samples.iter().copied().map(f32::from_le_bytes));
        if filled < block.len() {
            return Ok(read);
        }
    }
}

fn is_ours(format: &[u8; 16]) -> bool {
    let short = |at: usize| u16::from_le_bytes([format[at], format[at + 1]]);
    let rate = u32::from_le_bytes([format[4], format[5], format[6], format[7]]);
    short(0) == IEEE_FLOAT && short(2) == 1 && rate == RATE && short(14) == 32
}

/// Chunks begin at even places.
fn skip(reader: &mut BufReader<File>, size: u64) -> io::Result<()> {
    let padded = i64::try_from(size + size % 2).unwrap_or(i64::MAX);
    reader.seek(SeekFrom::Current(padded)).map(drop)
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;

    fn chunk(name: &[u8; 4], size: u32, data: &[u8]) -> Vec<u8> {
        let mut bytes = name.to_vec();
        bytes.extend(size.to_le_bytes());
        bytes.extend(data);
        bytes
    }

    fn format(kind: u16, channels: u16, rate: u32, bits: u16) -> Vec<u8> {
        let frame = channels * bits / 8;
        let mut data = Vec::new();
        data.extend(kind.to_le_bytes());
        data.extend(channels.to_le_bytes());
        data.extend(rate.to_le_bytes());
        data.extend((rate * u32::from(frame)).to_le_bytes());
        data.extend(frame.to_le_bytes());
        data.extend(bits.to_le_bytes());
        chunk(b"fmt ", 16, &data)
    }

    fn wav(chunks: &[Vec<u8>]) -> Vec<u8> {
        let mut bytes = b"RIFF\0\0\0\0WAVE".to_vec();
        chunks.iter().for_each(|chunk| bytes.extend(chunk));
        bytes
    }

    fn sound(samples: &[f32]) -> Vec<u8> {
        samples.iter().flat_map(|s| s.to_le_bytes()).collect()
    }

    /// A file of its own in the system's temporary folder, deleted when it drops.
    pub(crate) struct Recording(pub(crate) std::path::PathBuf);

    impl Recording {
        pub(crate) fn new(name: &str, bytes: &[u8]) -> Self {
            let file = format!("zapfast-{}-{name}.wav", std::process::id());
            let path = std::env::temp_dir().join(file);
            std::fs::write(&path, bytes).unwrap();
            Self(path)
        }

        pub(crate) fn of(name: &str, samples: &[f32]) -> Self {
            let data = sound(samples);
            let size = u32::try_from(data.len()).unwrap();
            Self::new(
                name,
                &wav(&[format(3, 1, RATE, 32), chunk(b"data", size, &data)]),
            )
        }
    }

    impl Drop for Recording {
        fn drop(&mut self) {
            let _ = std::fs::remove_file(&self.0);
        }
    }

    fn read_bytes(name: &str, bytes: &[u8]) -> Result<Vec<f32>, WavError> {
        read(&Recording::new(name, bytes).0)
    }

    #[test]
    fn reads_a_recording() {
        let samples = [0.0, 0.5, -1.0];
        assert_eq!(read(&Recording::of("plain", &samples).0).unwrap(), samples);
        // More than two blocks, and not a whole number of them.
        let long: Vec<f32> = (0..BLOCK_SAMPLES * 2 + 7).map(|n| n as f32).collect();
        assert_eq!(read(&Recording::of("blocks", &long).0).unwrap(), long);
        let with_others = wav(&[
            chunk(b"LIST", 3, &[1, 2, 3, 0]),
            format(3, 1, RATE, 32),
            chunk(b"fact", 4, &[0; 4]),
            chunk(b"data", 12, &sound(&samples)),
        ]);
        assert_eq!(read_bytes("others", &with_others).unwrap(), samples);
    }

    /// ZapFast was stopped while it recorded: the size was never written, and the last sample is half there.
    #[test]
    fn reads_a_recording_with_a_stale_size() {
        let mut data = sound(&[0.25, 0.5]);
        data.extend([1, 2, 3]);
        let bytes = wav(&[format(3, 1, RATE, 32), chunk(b"data", 0, &data)]);
        assert_eq!(read_bytes("stale", &bytes).unwrap(), [0.25, 0.5]);
    }

    #[test]
    fn refuses_other_formats() {
        for (name, kind, channels, rate, bits) in [
            ("whole", 1, 1, RATE, 32),
            ("stereo", 3, 2, RATE, 32),
            ("slow", 3, 1, 44_100, 32),
            ("double", 3, 1, RATE, 64),
        ] {
            let bytes = wav(&[format(kind, channels, rate, bits), chunk(b"data", 0, &[])]);
            assert_eq!(read_bytes(name, &bytes), Err(WavError::Unsupported));
        }
        assert_eq!(
            read_bytes("text", b"not a recording"),
            Err(WavError::NotWav)
        );
        assert_eq!(read_bytes("empty", b""), Err(WavError::NotWav));
        let early = wav(&[chunk(b"data", 4, &sound(&[0.5]))]);
        assert_eq!(read_bytes("early", &early), Err(WavError::NotWav));
        let missing = Path::new("/none/of/this.wav");
        assert_eq!(read(missing), Err(WavError::Io(io::ErrorKind::NotFound)));
    }

    /// Its length alone says so: nothing of it is read.
    #[test]
    fn refuses_a_recording_too_long() {
        let head = wav(&[format(3, 1, RATE, 32), chunk(b"data", 0, &[])]);
        let recording = Recording::new("long", &head);
        let file = File::options().write(true).open(&recording.0).unwrap();
        let most = head.len() as u64 + MOST_SAMPLES * SAMPLE_BYTES;
        file.set_len(most + SAMPLE_BYTES).unwrap();
        assert_eq!(read(&recording.0), Err(WavError::TooLong));
    }
}
