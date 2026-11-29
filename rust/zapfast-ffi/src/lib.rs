//! Bridge between the ZapFast core and the Android app (TRD §5).
//!
//! Scaffold only (TR-002): the crate builds for both Android targets and has one test. The `ZapCore` object,
//! the UniFFI scaffolding and the core dependency arrive in build-order items 2 and 3.

/// Version of this bridge crate, shown later on the About screen (PRD F-SET-11).
pub fn bridge_version() -> &'static str {
    env!("CARGO_PKG_VERSION")
}

#[cfg(test)]
mod tests {
    use super::bridge_version;

    #[test]
    fn bridge_version_is_the_crate_version() {
        assert_eq!(bridge_version(), "0.1.0");
    }
}
