# SFTP Link Up — Agent Guide

Personal Android SFTP server app (`linkup.tiny.dancer`), built with Kotlin, Jetpack Compose, Miuix (`0.9.5-rc06` from Maven Central), and Apache MINA SSHD (`2.21.0`).

## Environment & Build

- `minSdk = 34`, `targetSdk = 37`, `compileSdk = 37.2`, JDK 21 (`./gradlew` only; no standalone `kotlinc`).
- Dependencies live in `gradle/libs.versions.toml` (all fetched from `google()` / `mavenCentral()`).
- Release signing reads `store.properties` (gitignored, alongside `*.jks` / `*.keystore` / `*.apk`). V3 signing is explicitly enabled (`enableV1Signing = false`, `enableV2Signing = true`, `enableV3Signing = true`). Release builds enable R8 code + resource shrinking without obfuscation (`-dontobfuscate`).
- Run unit tests & builds via:
  - `./gradlew :app:testDebugUnitTest :app:assembleDebug`
  - `./gradlew :app:assembleRelease`

## Architecture

- `sftp/SftpServerEngine.kt`: Embedded Apache MINA SSHD server (`SecurityUtils.EDDSA` persistent host key in `noBackupFilesDir/sftp_host_key`, constant-time password + OpenSSH public key auth, active session listener).
- `sftp/AndroidSftpFileSystemAccessor.kt`: Read-only enforcement via `checkWritable`, preserves exact second-precision `mtime`, ignores POSIX-only attrs (`chmod`/`chown`/`acl`) unsupported on Android FUSE/sdcardfs.
- `sftp/SshAuthorizedKeys.kt`: Parses OpenSSH public key lines and reports invalid line numbers.
- `service/SftpForegroundService.kt`: `specialUse` foreground service managing engine lifecycle, notifications, prerequisite checks (`MANAGE_EXTERNAL_STORAGE` + `ACCESS_LOCAL_NETWORK`), runtime `PARTIAL_WAKE_LOCK` + `WifiLock(WIFI_MODE_FULL_LOW_LATENCY)` acquired only while running, and 5-minute idle auto-stop (`idleStopAt` shared with UI countdown).
- `service/SftpTileService.kt`: Quick Settings tile synced with `SftpStateHub`.
- `ui/SftpMainScreen.kt`: Single-screen Miuix UI (`ColorSchemeMode.System`, follows system light/dark, top bar with Info dialog + Refresh only). `OverlayDialog` instances **must stay inside `Scaffold { ... }`** so `MiuixPopupHost` renders them.
- `ui/SftpDialogs.kt`: Reusable `TextInputDialog` using state-based `TextField(state = ...)`.
- `data/ServerPrefs.kt` & `data/NetworkInfoHelper.kt`: SharedPreferences config and IPv4 sorting (prioritizes `192.168.50.*` and `wlan*`/`ap*`).

## Guardrails

- **Android 17 (`targetSdk = 37`)**: Keep `ACCESS_LOCAL_NETWORK` declared and requested at runtime; without it the kernel drops LAN traffic silently even while port `2222` is listening.
- **No autostart**: Never add `BOOT_COMPLETED`, `WorkManager`, or alarms; wake/Wi-Fi locks must stay scoped strictly between `startEngine()` and `stopEngine()`/`failStart()`/`onDestroy()`.
- **No OpenSSH / OpenSSL**: This app uses pure-JVM Apache MINA SSHD (`curve25519-sha256` / `ssh-ed25519` / `chacha20-poly1305`). Do not commit keystores, `store.properties`, or APKs.
- **Strings**: Bilingual (`values/strings.xml` + `values-zh-rCN/strings.xml`). Keep `info_engine` (`Based on Apache MINA SSHD 2.21.0`) and `info_icon_attribution` (`Designed by Magnific`) marked `translatable="false"`. Keep Magnific URL clickable inside the Info dialog (no raw URL text displayed). Avoid `·` middots in UI copy.
- **Licensing & CI**: Source code is Apache-2.0 (`LICENSE`, `NOTICE`); app icon assets (`link_2102743`) are excluded under Magnific Free License (`ASSETS_LICENSE.md`). CI workflows live in `.github/workflows/` (`verify.yml` and `release.yml`, JDK 21).
- **Tests**: `SftpServerEngineTest` spins up the real SFTP server on `127.0.0.1:0` and covers password auth + exact `mtime`, key-only auth, and read-only enforcement. Keep it green after any `sftp/` change.
