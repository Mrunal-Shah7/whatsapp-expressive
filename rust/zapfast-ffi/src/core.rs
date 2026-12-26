//! `ZapCore`: starts the core, carries commands in and events out, and stops it (TRD §5.1, §5.5).

use std::collections::{HashMap, HashSet};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{Receiver, Sender, channel};
use std::sync::{Arc, Mutex, MutexGuard, OnceLock};
use std::thread::JoinHandle;
use std::time::{Duration, Instant};

use zapfast::backend::{Backend, Command, Event, UploadResult, Waker};
use zapfast::model::{AccountId, ReplyTarget, UploadGate};
use zapfast::paths::AppDirs;

use crate::api::{CoreConfig, EventSink, FfiCommand, FfiError, SecretStore};
use crate::store::BridgeStore;
use crate::{logging, map, voice_file};

/// One core per process: `keyring-core`'s default store and the logger are process-wide.
static RUNNING: AtomicBool = AtomicBool::new(false);
static LOGGING: OnceLock<()> = OnceLock::new();

/// The running core, as the app holds it.
#[derive(uniffi::Object)]
pub struct ZapCore {
    backend: Arc<Mutex<Option<Backend>>>,
    /// Wakes the dispatcher; kept so `shutdown` can wake it after setting `stopping`.
    wake: Mutex<Option<Sender<()>>>,
    stopping: Arc<AtomicBool>,
    dispatcher: Mutex<Option<JoinHandle<()>>>,
    /// The result of a shutdown that did not finish in time: every later call returns it too.
    unfinished: Mutex<bool>,
    uploads: Arc<Mutex<Uploads>>,
}

/// The gates of the uploads on their way (change 028): a cancel shuts one at once, where as a command it would wait in
/// the core's queue behind the send it is to stop.
#[derive(Default)]
pub(crate) struct Uploads {
    gates: HashMap<String, UploadGate>,
    /// Cancelled before the core told their gate. One cancelled just after its end stays here: a small text, and its
    /// id is given to nothing else.
    cancelled: HashSet<String>,
}

impl Uploads {
    pub(crate) fn hear(&mut self, event: &Event) {
        if let Event::UploadProgress {
            caller: Some(caller),
            gate,
            ..
        } = event
        {
            if self.cancelled.contains(caller) {
                gate.cancel();
            }
            if !self.gates.contains_key(caller) {
                self.gates.insert(caller.clone(), gate.clone());
            }
        }
        if let Event::UploadOutcome { caller, result, .. } = event
            && !matches!(result, UploadResult::Stored { .. })
        {
            self.gates.remove(caller);
            self.cancelled.remove(caller);
        }
    }

    pub(crate) fn cancel(&mut self, caller: String) {
        match self.gates.get(&caller) {
            // Too late once the core has made its message: it goes out, and says so.
            Some(gate) => {
                gate.cancel();
            }
            None => {
                self.cancelled.insert(caller);
            }
        }
    }
}

/// The dispatcher's loop: each wake drains everything waiting and delivers it in order, with no lock held. It
/// reads `stopping` before it polls, so the pass that sees it polls after everything queued before `stopping` was
/// set, and that pass is the last.
pub(crate) fn dispatch<T>(
    wake: &Receiver<()>,
    stopping: &AtomicBool,
    mut poll: impl FnMut() -> Vec<T>,
    mut deliver: impl FnMut(T),
) {
    while wake.recv().is_ok() {
        let last = stopping.load(Ordering::SeqCst);
        for item in poll() {
            deliver(item);
        }
        if last {
            break;
        }
    }
}

/// Reads the recording at `path` into the command that sends it. The error does not say where the file is.
pub(crate) fn voice_command(
    caller: String,
    chat: String,
    path: &str,
    quote_id: Option<String>,
) -> Result<Command, FfiError> {
    let samples = voice_file::read(Path::new(path)).map_err(|_| FfiError::Invalid {
        reason: "The recording could not be read".to_owned(),
    })?;
    Ok(Command::SendVoice {
        chat,
        samples,
        quoting: quote_id.map(|id| ReplyTarget { id, chat: None }),
        caller: Some(caller),
    })
}

fn lock<T>(mutex: &Mutex<T>) -> MutexGuard<'_, T> {
    mutex
        .lock()
        .unwrap_or_else(|poisoned| poisoned.into_inner())
}

#[uniffi::export]
impl ZapCore {
    /// Starts the core with its folders and the app's key store. Fails if a core already runs in this process.
    #[uniffi::constructor]
    pub fn start(
        config: CoreConfig,
        sink: Box<dyn EventSink>,
        secrets: Box<dyn SecretStore>,
    ) -> Result<Arc<Self>, FfiError> {
        LOGGING.get_or_init(|| logging::init(config.log_level));
        if RUNNING.swap(true, Ordering::SeqCst) {
            return Err(FfiError::Invalid {
                reason: "The core is already running in this process".to_owned(),
            });
        }
        match Self::spawn(config, sink, secrets) {
            Ok(core) => Ok(core),
            Err(error) => {
                RUNNING.store(false, Ordering::SeqCst);
                Err(error)
            }
        }
    }

    /// Sends a command to the core.
    pub fn send(&self, command: FfiCommand) {
        let command = map::command(command);
        debug_assert!(map::exposed(&command));
        if let Some(backend) = lock(&self.backend).as_ref() {
            backend.send(command);
        }
    }

    /// Sends the recording at `path`, one of the app's own (change 029), as a voice note. Its end comes as that of a
    /// `SendUpload` with the same `caller`. An error is told at once, and nothing is sent: `Invalid` for a file that is
    /// no recording, `Internal` when the core has stopped.
    pub fn send_voice_file(
        &self,
        caller: String,
        chat: String,
        path: String,
        quote_id: Option<String>,
    ) -> Result<(), FfiError> {
        let command = voice_command(caller, chat, &path, quote_id)?;
        debug_assert!(map::exposed(&command));
        // Reading took a while: the core may have stopped meanwhile, and nobody would tell how it ended.
        match lock(&self.backend).as_ref() {
            Some(backend) => {
                backend.send(command);
                Ok(())
            }
            None => Err(FfiError::Internal {
                reason: "The core has stopped".to_owned(),
            }),
        }
    }

    /// Cancels a `SendUpload` that has not ended yet. Its end still comes: `UploadCancelled`, or `UploadSent` when the
    /// cancel was too late.
    pub fn cancel_upload(&self, caller: String) {
        lock(&self.uploads).cancel(caller);
    }

    /// Stops the core, waiting up to `deadline_ms`. Every event the core sent before it stopped reaches the sink,
    /// in order, before this returns. False when it was still busy at the deadline; the core then ends with the
    /// process, and no new core can start in it.
    pub fn shutdown(&self, deadline_ms: u32) -> bool {
        if *lock(&self.unfinished) {
            return false;
        }
        let finished = match lock(&self.backend).as_mut() {
            Some(running) => {
                running.request_shutdown();
                let deadline = Instant::now() + Duration::from_millis(u64::from(deadline_ms));
                running.wait_for_shutdown(deadline)
            }
            None => true,
        };
        // The backend stays until the dispatcher has drained it: its pass that sees `stopping` polls after the
        // worker finished, so nothing queued is lost.
        self.stopping.store(true, Ordering::SeqCst);
        if let Some(wake) = lock(&self.wake).take() {
            let _ = wake.send(());
        }
        if let Some(dispatcher) = lock(&self.dispatcher).take() {
            let _ = dispatcher.join();
        }
        if finished {
            lock(&self.backend).take();
            RUNNING.store(false, Ordering::SeqCst);
            log::info!("core stopped");
        } else {
            *lock(&self.unfinished) = true;
            log::warn!("the core was still busy at the shutdown deadline");
        }
        finished
    }
}

impl ZapCore {
    fn spawn(
        config: CoreConfig,
        sink: Box<dyn EventSink>,
        secrets: Box<dyn SecretStore>,
    ) -> Result<Arc<Self>, FfiError> {
        let files = PathBuf::from(&config.files_dir);
        let cache = PathBuf::from(&config.cache_dir);
        let dirs = AppDirs {
            config: files.join("config"),
            state: files.join("state"),
            cache,
            runtime: files.join("run"),
        }
        .account(&AccountId::first());
        for dir in [&dirs.state, &dirs.cache] {
            std::fs::create_dir_all(dir).map_err(|error| FfiError::Io {
                reason: format!("Could not create the core's folders: {error}"),
            })?;
        }
        let store: Arc<keyring_core::CredentialStore> =
            Arc::new(BridgeStore::new(Arc::from(secrets)));
        keyring_core::set_default_store(store);

        let (wake_tx, wake_rx) = channel::<()>();
        let waker_tx = wake_tx.clone();
        let waker = Waker::new(move || {
            let _ = waker_tx.send(());
        });
        let mut backend = Backend::spawn(dirs, waker);
        if let Some(startup) = backend.take_startup() {
            let _ = startup.send(());
        }
        log::info!("core started");

        let backend = Arc::new(Mutex::new(Some(backend)));
        let stopping = Arc::new(AtomicBool::new(false));
        let uploads = Arc::new(Mutex::new(Uploads::default()));
        let spawned = {
            let uploads = Arc::clone(&uploads);
            let backend = Arc::clone(&backend);
            let stopping = Arc::clone(&stopping);
            let sink: Arc<dyn EventSink> = Arc::from(sink);
            std::thread::Builder::new()
                .name("zapfast-ffi-events".to_owned())
                .spawn(move || {
                    dispatch(
                        &wake_rx,
                        &stopping,
                        || {
                            lock(&backend)
                                .as_ref()
                                .map(Backend::poll)
                                .unwrap_or_default()
                        },
                        |event| {
                            lock(&uploads).hear(&event);
                            for event in map::events(event) {
                                sink.on_event(event);
                            }
                        },
                    );
                })
        };
        let dispatcher = match spawned {
            Ok(dispatcher) => dispatcher,
            Err(error) => {
                // The core is already running: stop it before reporting, so nothing outlives the failure.
                if let Some(mut running) = lock(&backend).take() {
                    running.shutdown();
                }
                return Err(FfiError::Internal {
                    reason: format!("Could not start the event thread: {error}"),
                });
            }
        };
        Ok(Arc::new(Self {
            backend,
            wake: Mutex::new(Some(wake_tx)),
            stopping,
            dispatcher: Mutex::new(Some(dispatcher)),
            unfinished: Mutex::new(false),
            uploads,
        }))
    }
}
