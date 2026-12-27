# SFTP Link Up

Minimal local-LAN SFTP server for Android (`linkup.tiny.dancer`).

- **UI**: Jetpack Compose + [Miuix](https://github.com/compose-miuix-ui/miuix) (follows system light/dark, English & Simplified Chinese)
- **Engine**: Apache MINA SSHD `2.21.0` (`sshd-core` + `sshd-sftp` + `eddsa`)
- **SDK**: `minSdk 34`, `targetSdk 37`

## Features

- Persistent Ed25519 host key (`noBackupFilesDir/sftp_host_key`)
- Password and OpenSSH public key authentication (password login can be disabled for key-only access)
- Exact second-precision `mtime` preservation (avoids GNOME GVFS FTP timezone bugs)
- Optional read-only mode (blocks upload, mkdir, rename, delete)
- `specialUse` foreground service notification with Stop action and Quick Settings tile
- Runtime `PARTIAL_WAKE_LOCK` + `WifiLock(WIFI_MODE_FULL_LOW_LATENCY)` while running (released immediately on stop; no autostart)
- Auto-stops after 5 minutes with no active connections, with a live tabular countdown inside the Clients card
- Tap-to-copy LAN endpoints, key-only toggle that folds the password field when disabled, and lightweight transition animations
- Info dialog showing engine version and copyable host key fingerprint
- Local IPv4 endpoint list prioritizing wireless debugging hotspots (`192.168.50.*`) and Wi-Fi interfaces

## Requirements

On Android 17 (`targetSdk 37`), grant:
- **All files access** (`MANAGE_EXTERNAL_STORAGE`)
- **Local network access** (`ACCESS_LOCAL_NETWORK`)
- Optional: **Ignore battery optimization** (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) to avoid background disconnects

## Build

```bash
# Run unit tests (real end-to-end SFTP tests on localhost) and build debug APK
./gradlew :app:testDebugUnitTest :app:assembleDebug

# Build signed release APK (requires gitignored store.properties and keystore)
./gradlew :app:assembleRelease
```

## Release Signing

Create a gitignored `store.properties` in the project root:

```properties
storeFile=release.jks
storePassword=<password>
keyAlias=<alias>
keyPassword=<password>
```

APK signing enables v2 and v3 schemes (`v1` disabled). Release builds enable R8 code and resource shrinking with `-dontobfuscate` (~4.4 MB). Keep `store.properties` and `*.jks` out of version control.

## Connecting from Linux

```bash
sftp -P 2222 linkup@<phone-ip>
# or mount directly in GNOME Files (Nautilus):
nautilus sftp://linkup@<phone-ip>:2222
```

## Screenshots

_Coming soon._

## License

- Source code: [Apache License 2.0](../LICENSE) (see also [NOTICE](../NOTICE)).
- App icon (`link_2102743`, Designed by Magnific): **excluded** from the Apache-2.0 License; see [ASSETS_LICENSE.md](../ASSETS_LICENSE.md) for attribution and restrictions.
