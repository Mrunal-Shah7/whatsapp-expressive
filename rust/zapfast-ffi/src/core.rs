//! `ZapCore`: starts the core, carries commands in and events out, and stops it (TRD §5.1, §5.5).

use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{Sender, channel};
use std::sync::{Arc, Mutex, MutexGuard, OnceLock};
use std::thread::JoinHandle;
use std::time::{Duration, Instant};

use zapfast::backend::{Backend, Waker};
use zapfast::model::AccountId;
use zapfast::paths::AppDirs;

use crate::api::{CoreConfig, EventSink, FfiCommand, FfiError, SecretStore};
use crate::store::BridgeStore;
use crate::{logging, map};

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

    /// Stops the core, waiting up to `deadline_ms`. False when it was still busy at the deadline; the core then
    /// ends with the process, and no new core can start in it.
    pub fn shutdown(&self, deadline_ms: u32) -> bool {
        if *lock(&self.unfinished) {
            return false;
        }
        let finished = {
            let mut backend = lock(&self.backend);
            match backend.as_mut() {
                Some(running) => {
                    running.request_shutdown();
                    let deadline = Instant::now() + Duration::from_millis(u64::from(deadline_ms));
                    let finished = running.wait_for_shutdown(deadline);
                    if finished {
                        backend.take();
                    }
                    finished
                }
                None => true,
            }
        };
        self.stopping.store(true, Ordering::SeqCst);
        if let Some(wake) = lock(&self.wake).take() {
            let _ = wake.send(());
        }
        if let Some(dispatcher) = lock(&self.dispatcher).take() {
            let _ = dispatcher.join();
        }
        if finished {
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
        let spawned = {
            let backend = Arc::clone(&backend);
            let stopping = Arc::clone(&stopping);
            let sink: Arc<dyn EventSink> = Arc::from(sink);
            std::thread::Builder::new()
                .name("zapfast-ffi-events".to_owned())
                .spawn(move || {
                    // Each wake drains everything waiting; the sink is called with no lock held.
                    while wake_rx.recv().is_ok() {
                        let events = lock(&backend)
                            .as_ref()
                            .map(Backend::poll)
                            .unwrap_or_default();
                        for event in events.into_iter().filter_map(map::event) {
                            sink.on_event(event);
                        }
                        if stopping.load(Ordering::SeqCst) {
                            break;
                        }
                    }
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
        }))
    }
}
