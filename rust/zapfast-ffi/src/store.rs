//! The core's key store on Android: `keyring-core`'s store API over the app's `SecretStore` (TRD §12.2). The
//! core makes the archive key; this only keeps it, through the app.

use std::any::Any;
use std::collections::HashMap;
use std::sync::Arc;

use keyring_core::api::{CredentialApi, CredentialStoreApi};
use keyring_core::{Entry, Error, Result};

use crate::api::SecretStore;

/// The store the bridge installs as `keyring-core`'s default before the core starts.
pub(crate) struct BridgeStore {
    secrets: Arc<dyn SecretStore>,
}

impl BridgeStore {
    pub(crate) fn new(secrets: Arc<dyn SecretStore>) -> Self {
        Self { secrets }
    }
}

impl std::fmt::Debug for BridgeStore {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("BridgeStore")
    }
}

impl CredentialStoreApi for BridgeStore {
    fn vendor(&self) -> String {
        "zapfast-android".to_owned()
    }

    fn id(&self) -> String {
        "secret-store".to_owned()
    }

    fn build(
        &self,
        service: &str,
        user: &str,
        _modifiers: Option<&HashMap<&str, &str>>,
    ) -> Result<Entry> {
        let credential = BridgeCredential {
            service: service.to_owned(),
            user: user.to_owned(),
            secrets: Arc::clone(&self.secrets),
        };
        Ok(Entry::new_with_credential(Arc::new(credential)))
    }

    fn as_any(&self) -> &dyn Any {
        self
    }
}

/// One `(service, user)` secret in the app's store.
pub(crate) struct BridgeCredential {
    service: String,
    user: String,
    secrets: Arc<dyn SecretStore>,
}

impl std::fmt::Debug for BridgeCredential {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        // No service or user: the user names a folder digest only, but nothing about a credential is logged.
        f.write_str("BridgeCredential")
    }
}

impl CredentialApi for BridgeCredential {
    fn set_secret(&self, secret: &[u8]) -> Result<()> {
        self.secrets
            .set(self.service.clone(), self.user.clone(), secret.to_vec())
            .map_err(|error| Error::PlatformFailure(Box::new(error)))
    }

    fn get_secret(&self) -> Result<Vec<u8>> {
        self.secrets
            .get(self.service.clone(), self.user.clone())
            .ok_or(Error::NoEntry)
    }

    fn delete_credential(&self) -> Result<()> {
        self.secrets
            .delete(self.service.clone(), self.user.clone())
            .map_err(|error| Error::PlatformFailure(Box::new(error)))
    }

    fn get_credential(&self) -> Result<Option<Arc<keyring_core::Credential>>> {
        Ok(None)
    }

    fn get_specifiers(&self) -> Option<(String, String)> {
        Some((self.service.clone(), self.user.clone()))
    }

    fn as_any(&self) -> &dyn Any {
        self
    }
}
