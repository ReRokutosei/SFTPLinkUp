<div align="center">

# SFTP Link Up

精简的 Android 局域网 SFTP 服务端，基于 Kotlin、Jetpack Compose、[Miuix](https://github.com/compose-miuix-ui/miuix) 与 Apache MINA SSHD 构建。

<p>
  <img alt="Release" src="https://img.shields.io/github/v/release/ReRokutosei/SFTPLinkUp?style=for-the-badge" />
  <img alt="License" src="https://img.shields.io/badge/License-Apache%202.0-238636?style=for-the-badge&logo=apache&logoColor=white" />
  <img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
</p>

<p><strong><a href="README.md">English</a> | 简体中文</strong></p>

</div>

## 主要功能

- 持久化 Ed25519 主机密钥（`noBackupFilesDir/sftp_host_key`）
- 支持密码与 OpenSSH 公钥认证（关闭密码登录时自动隐藏密码栏，仅限公钥）
- 精确保持秒级 `mtime` 修改时间（避免 GNOME GVFS FTP 时区偏移问题）
- 可选只读模式（阻止上传、新建目录、重命名与删除）
- `specialUse` 前台服务通知（含停止按钮）与快捷设置磁贴
- 仅在运行期间持有 `PARTIAL_WAKE_LOCK` + `WifiLock(WIFI_MODE_FULL_LOW_LATENCY)`（无自启动）
- 无活跃连接 5 分钟后自动停止，并在连接卡片内实时倒计时
- 轻触复制局域网地址，优先排列无线调试热点（`192.168.50.*`）与 Wi-Fi 网卡
- 信息弹窗展示引擎版本、可复制的主机指纹与图标署名

## 界面预览

<div align="center">
  <img src="images/preview_zh.webp" alt="SFTP Link Up 界面" width="32%">
</div>

## 系统与权限要求

在 Android 17（`targetSdk = 37`）上需要授予：

- **所有文件访问权限**（`MANAGE_EXTERNAL_STORAGE`）
- **局域网访问权限**（`ACCESS_LOCAL_NETWORK`）
- 可选：**忽略电池优化**（`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`）

## 安全提示

仅推荐在可信局域网内使用。建议优先开启 SSH 公钥认证（关闭密码登录）或使用随机强密码；仅需读取文件时请保持只读模式开启。

## 构建

需要 Android SDK 37.2 与 JDK 21。

```bash
# 运行真实端到端 localhost 单元测试并构建 Debug APK
./gradlew :app:testDebugUnitTest :app:assembleDebug

# 构建签名 Release APK（需配置被忽略的 store.properties 与 release.jks）
./gradlew :app:assembleRelease
```

## 从 Linux 连接

```bash
sftp -P 2222 linkup@<phone-ip>
# 或直接在 GNOME 文件管理器（Nautilus）中挂载：
nautilus sftp://linkup@<phone-ip>:2222
```

## 许可证

- 源代码：**Apache License 2.0**（见 [LICENSE](../LICENSE) 与 [NOTICE](../NOTICE)）。
- 应用图标（`link_2102743`，**Designed by Magnific**）：**不包含**在 Apache-2.0 许可证范围内，详见 [ASSETS_LICENSE.md](../ASSETS_LICENSE.md)。
