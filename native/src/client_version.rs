use tsclientlib::{ConnectOptions, Version};

pub(super) fn configure(options: ConnectOptions) -> ConnectOptions {
    // Keep platform, version and signature together in one tsclientlib record.
    if cfg!(target_os = "ios") {
        options.version(Version::iOS_3_X_X)
    } else if cfg!(target_os = "android") {
        options.version(Version::Android_3_X_X)
    } else {
        options
    }
}
