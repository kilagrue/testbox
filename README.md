# testbox

## BlackBox 2.1.3 虚拟磁盘测试版

| 架构 | 安装包名 | 下载 |
|---|---|---|
| ARM64 | `top.rebuild.blackboxa64` | [64 位 APK](https://raw.githubusercontent.com/kilagrue/testbox/main/BlackBox64-abi.apk) |
| ARMv7 | `top.rebuild.blackboxa32` | [32 位 APK](https://raw.githubusercontent.com/kilagrue/testbox/main/BlackBox32-abi.apk) |

[工程源码](BlackBox/) · [源码 ZIP](https://raw.githubusercontent.com/kilagrue/testbox/main/BlackBox-2.1.3-abi-source.zip) · [构建与存储说明](BlackBox/RESTORE.md) · [SHA-256](SHA256SUMS.txt)

两个架构使用独立包名，旧版数据不会自动迁移。请先备份。尚未完成真机验证。

### 路径检测

安装 [分身路径检测 APK](https://raw.githubusercontent.com/kilagrue/testbox/main/StorageCheck.apk)，在 BlackBox 中添加并打开它的分身，点击「检测目录与读写」。分享报告前请检查路径中的个人信息。
