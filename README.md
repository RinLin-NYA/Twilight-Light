# Twilight Light

Cross-platform native client for **Nightcord**, built with Kotlin Multiplatform & Compose Multiplatform (Android, Desktop JVM, iOS).

## Highlights

- **Multi-server & Multi-account**: Connect to official Nightcord or self-hosted instances with pluggable `Origin` configuration and per-`(server, account)` isolated SQLite databases.
- **Native Security**: Platform-native credential storage (Android Keystore AES-GCM, iOS Keychain, Desktop OS Keyring).
- **Discord-inspired Adaptive UI**: 4-tier dark surface hierarchy with **Twilight Dark**, **Discord Dark**, **Light**, and **Monet Dynamic** themes.
- **Internationalization**: Compose Resources with English (`values/`) baseline and Simplified Chinese (`values-zh-rCN/`).

## Build & Test

```sh
# Shared JVM unit tests (including SQLite isolation tests)
./gradlew :shared:jvmTest

# Android host unit tests & Debug APK
./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug

# Run Desktop app
./gradlew :desktopApp:run

# Compile iOS targets (macOS)
./gradlew :shared:compileKotlinIosArm64 :shared:compileKotlinIosSimulatorArm64
```

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
