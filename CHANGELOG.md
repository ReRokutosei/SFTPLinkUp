# Changelog

All notable changes to this project will be documented in this file. See [standard-version](https://github.com/conventional-changelog/standard-version) for commit guidelines.

### [1.0.1](https://github.com/ReRokutosei/SFTPLinkUp/compare/v1.0.0...v1.0.1) (2026-12-30)

## 1.0.0 (2026-12-29)


### Features

* add subtle UI transitions and update docs for R8 and polish ([60564d6](https://github.com/ReRokutosei/SFTPLinkUp/commit/60564d691c0cb044da7e659bc40f1f7a2d4b4a4a))
* auto-stop after 5m idle with live tabular countdown ([d99d9ab](https://github.com/ReRokutosei/SFTPLinkUp/commit/d99d9ab48857d79625d2aaa8e9de1c5ed0ff98f1))
* hold WakeLock/WifiLock while running and add battery optimization prompt ([bd661c1](https://github.com/ReRokutosei/SFTPLinkUp/commit/bd661c1862d0a5f8a9b34fe601b5fbb05fdb4858))
* initial SFTP Link Up Android app (Miuix + Apache MINA SSHD 2.21.0) ([a29072c](https://github.com/ReRokutosei/SFTPLinkUp/commit/a29072cb55147e2864c32a6d3dd6e2d9025c8da4))
* streamline UI copy/layout, rename status_idle, and enable R8 shrinking without obfuscation ([177fba3](https://github.com/ReRokutosei/SFTPLinkUp/commit/177fba33aa00826ddbc9a6ddd085f0c0c46b8997))
* **ui:** add clickable Magnific icon attribution to info dialog ([f541903](https://github.com/ReRokutosei/SFTPLinkUp/commit/f541903a272c5b4ca0dc3d6440f2d01aeaf4d01f))


### Bug Fixes

* **permissions:** gate ACCESS_LOCAL_NETWORK to API 37+ and guard settings fallback ([bbbc34c](https://github.com/ReRokutosei/SFTPLinkUp/commit/bbbc34cc4e6c93488c1099fa72791c405a2e74a0))
* **service:** gate ACCESS_LOCAL_NETWORK check to API 37+ in foreground service ([7fbb63c](https://github.com/ReRokutosei/SFTPLinkUp/commit/7fbb63cb9e196ada1efb37010ce368e5884fd914))
* **sftp,service:** enforce read-only on copyFile and harden service lifecycle ([6b02b07](https://github.com/ReRokutosei/SFTPLinkUp/commit/6b02b0767197fb7e82ceb4b22253355cc9e94502))
