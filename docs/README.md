<div align="center">

# SFTP Link Up

Minimal local-LAN SFTP server for Android built with Kotlin, Jetpack Compose, [Miuix](https://github.com/compose-miuix-ui/miuix), and Apache MINA SSHD.

<p>
  <img alt="Release" src="https://img.shields.io/github/v/release/ReRokutosei/SFTPLinkUp?style=for-the-badge" />
  <img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-238636?style=for-the-badge&logo=apache&logoColor=white" />
  <img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
</p>

<p><strong>English | <a href="README_CN.md">简体中文</a></strong></p>

</div>

## Features

- Persistent Ed25519 host key (`noBackupFilesDir/sftp_host_key`)
- Password and OpenSSH public key authentication (key-only mode hides the password field)
- Exact second-precision `mtime` preservation (avoids GNOME GVFS FTP timezone bugs)
- Optional read-only mode (blocks upload, mkdir, rename, and delete)
- `specialUse` foreground service notification with Stop action and Quick Settings tile
- Runtime `PARTIAL_WAKE_LOCK` + `WifiLock(WIFI_MODE_FULL_LOW_LATENCY)` held only while running (no autostart)
- Auto-stops after 5 minutes with no active connections, with a live countdown in the Clients card
- Tap-to-copy LAN endpoints prioritizing wireless debugging hotspots (`192.168.50.*`) and Wi-Fi interfaces
- Info dialog with engine version, copyable host key fingerprint, and icon attribution

## Screenshots

<div align="center">
  <img src="images/preview_en.webp" alt="SFTP Link Up UI" width="32%">
</div>

## Requirements

On Android 17 (`targetSdk = 37`), grant:

- **All files access** (`MANAGE_EXTERNAL_STORAGE`)
- **Local network access** (`ACCESS_LOCAL_NETWORK`)
- Optional: **Ignore battery optimization** (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)

## Security Note

Intended for trusted local networks only. Prefer SSH public key authentication (with password login disabled) or a strong random password, and keep read-only mode enabled when you only need to pull files.

## Build

Requires Android SDK 37.2 and JDK 21.

```bash
# Run unit tests (real end-to-end SFTP tests on localhost) and build debug APK
./gradlew :app:testDebugUnitTest :app:assembleDebug

# Build signed release APK (requires gitignored store.properties and release.jks)
./gradlew :app:assembleRelease
```

## Connecting from Linux

```bash
sftp -P 2222 linkup@<phone-ip>
# or mount directly in GNOME Files (Nautilus):
nautilus sftp://linkup@<phone-ip>:2222
```

## License

- Source code: [Apache License 2.0](../LICENSE) (see also [NOTICE](../NOTICE)).
- App icon (`link_2102743`, Designed by Magnific): **excluded** from the Apache-2.0 License; see [ASSETS_LICENSE.md](../ASSETS_LICENSE.md).
