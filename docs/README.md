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

- Persistent Ed25519 host key.
- Password and OpenSSH public key authentication.
- Optional read-only mode blocking uploads, directory creation, renames, and deletions.
- Foreground service notification with a Stop action, plus a Quick Settings tile.
- Holds wake and low-latency Wi-Fi locks strictly while running, with no autostart.
- Auto-stops after 5 minutes without active connections.

## UI Preview

<div align="center">
  <img src="images/preview_en.webp" alt="SFTP Link Up UI" width="32%">
</div>

## Requirements

- Android 14+
- All files access permission.
- Local network access permission on Android 17 and later.
- Optional battery optimization exemption to prevent background interruptions.

## Security Note

Use only on trusted local networks. Prefer SSH public key authentication with password login disabled or a strong random password, and keep read-only mode enabled when only pulling files.

## Building from Source

Building requires JDK 21, Android SDK 37.2, and Gradle Wrapper.

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew :app:assembleRelease
```

Release builds enable R8 code and resource shrinking with `-dontobfuscate`, reading optional signing credentials from a gitignored `store.properties`.

## Connecting from Linux

```bash
sftp -P 2222 linkup@<phone-ip>
nautilus sftp://linkup@<phone-ip>:2222
```

## License and Attributions

- **Source Code**: Licensed under [Apache License 2.0](../LICENSE). See [NOTICE](../NOTICE).
- **Dependencies**: [Apache MINA SSHD](https://github.com/apache/mina-sshd) under Apache License 2.0, [EdDSA-Java](https://github.com/str4d/ed25519-java) under CC0 1.0, [SLF4J](https://github.com/qos-ch/slf4j) under MIT License, and [Miuix](https://github.com/compose-miuix-ui/miuix), Kotlin, `kotlinx.coroutines`, and AndroidX / Jetpack Compose under Apache License 2.0.
- **Application Icon**: `link_2102743`, designed by Magnific, excluded from the Apache 2.0 license. See [ASSETS_LICENSE.md](../ASSETS_LICENSE.md) for details.
