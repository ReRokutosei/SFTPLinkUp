<div align="center">

# SFTP Link Up

精简的 Android 局域网 SFTP 服务端，基于 Kotlin、Jetpack Compose、[Miuix](https://github.com/compose-miuix-ui/miuix) 和 Apache MINA SSHD 构建。

<p>
  <img alt="Release" src="https://img.shields.io/github/v/release/ReRokutosei/SFTPLinkUp?style=for-the-badge" />
  <img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-238636?style=for-the-badge&logo=apache&logoColor=white" />
  <img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
</p>

<p><strong><a href="README.md">English</a> | 简体中文</strong></p>

</div>

## 功能

- 持久化保存 Ed25519 主机密钥。
- 支持密码和 OpenSSH 公钥认证。
- 支持只读模式，阻止远程上传、新建目录、重命名和删除。
- 提供带停止按钮的前台服务通知和系统快捷设置磁贴。
- 仅在运行期间持有休眠锁和低延迟 Wi-Fi 锁，无自启动行为。
- 连续 5 分钟无活跃连接时自动停止。

## 界面预览

<div align="center">
  <img src="images/preview_zh.webp" alt="SFTP Link Up 界面" width="32%">
</div>

## 系统要求

- Android 14+
- 需要授予所有文件访问权限。
- 在 Android 17 及以上系统上，需额外授予局域网访问权限。
- 可选授予忽略电池优化权限以降低后台中断。

## 安全提示

仅建议在可信局域网内使用。优先启用 SSH 公钥认证并关闭密码登录，或使用随机强密码；仅需读取文件时请开启只读模式。

## 从源码构建

构建需要 JDK 21、Android SDK 37.2、Gradle Wrapper。

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew :app:assembleRelease
```

Release 构建启用 R8 代码和资源压缩并保留 `-dontobfuscate`，本地签名读取未跟踪的 `store.properties`。

## 从 Linux 连接

```bash
sftp -P 2222 linkup@<phone-ip>
nautilus sftp://linkup@<phone-ip>:2222
```

## 许可证和版权声明

- **源代码**：采用 [Apache License 2.0](../LICENSE) 开源，另见 [NOTICE](../NOTICE)。
- **依赖**：[Apache MINA SSHD](https://github.com/apache/mina-sshd) 采用 Apache License 2.0，[EdDSA-Java](https://github.com/str4d/ed25519-java) 采用 CC0 1.0，[SLF4J](https://github.com/qos-ch/slf4j) 采用 MIT License，[Miuix](https://github.com/compose-miuix-ui/miuix)、Kotlin、`kotlinx.coroutines` 和 AndroidX / Jetpack Compose 均采用 Apache License 2.0。
- **应用图标**：`link_2102743`，由 Magnific 设计，不包含在 Apache 2.0 许可范围内，详见 [ASSETS_LICENSE.md](../ASSETS_LICENSE.md)。
