# Unica

借助 [Shizuku](https://shizuku.rikka.app/zh-hans/) 管理 Android 设备上的预装应用。Unica 在本地显示包名、用途和风险等级，支持批量卸载，以及恢复系统仍保留安装包的应用。

**Android 9+ · Kotlin · Jetpack Compose · 离线规则**

[开始使用](#开始使用) · [从源码构建](#从源码构建) · [开发与验证](CONTRIBUTING.md) · [版本沿革](LITE-CHANGES.md)

## 开始使用

1. 安装 Unica，在设备上启动 Shizuku，向 Unica 授权。部分系统还需要单独允许读取应用列表。
2. 在「应用」页下拉刷新。按名称或包名搜索，打开详情查看用途与风险。确认当前 Android 用户正确。
3. 逐项核对选中的应用，再确认卸载。建议先用可恢复的非关键应用测试。
4. 在「恢复」页选择需要恢复的系统应用。恢复应用不能保证找回已经删除的用户数据。

> **请先备份。** 相同包名在不同机型和系统版本上可能承担不同职责。风险标签仅供参考。不要用桌面、输入法、系统界面或电话服务测试卸载功能。

### 为什么有些应用不能选？

- **保护对象**　Unica 会检查自身、关键系统包和桌面、输入法等角色。关键保护不会随高风险选项关闭。
- **信息不足**　未分类的系统包和标为 Unsafe 的应用默认不可选。若角色查询失败、授权失效或安全数据未就绪，卸载会受限。请检查授权并刷新。
- **工作资料或其他用户**　当前版本只能为运行 Unica 的 Android 用户核验角色。切换用户后即使列表和图标可见，卸载也可能受限。

### 数据与隐私

应用列表、中文说明和 ROM 风险规则在设备上处理。Android 清单显式移除联网权限，发布工作流再检查 APK 权限。更新内置数据需要重新构建 APK。打开外部链接时，浏览器可能访问网络。

## 从源码构建

使用 JDK 21 和 Android SDK Platform 37。用 Android Studio 打开包含 `settings.gradle.kts` 的根目录，选择 JDK 21 同步 Gradle，运行 `androidApp`。命令行构建需配置 `ANDROID_HOME` 或本机 `local.properties`。首次构建需要联网下载 Gradle 和依赖。

```bash
./gradlew :androidApp:assembleDebug
```

Windows 使用 `gradlew.bat :androidApp:assembleDebug`。调试 APK 位于 `androidApp/build/outputs/apk/debug/`。Gradle 直接编译仓库内的源码，本地构建无需 GitHub 账号、Python 或上游仓库。

需要压缩版 APK 时，在 [Actions](https://github.com/Matchout/Unica/actions) 手动运行 **Build Unica**，下载 `Unica-APK`。未设置固定签名时仅供测试，不同签名无法直接覆盖安装。签名配置与检查方法见[开发指南](CONTRIBUTING.md#签名与产物)。

## 工程结构

| 目录 | 主要职责 |
| --- | --- |
| [androidApp](androidApp) | 启动入口、权限、应用标识、签名与 R8 |
| [composeApp](composeApp/src) | 界面、列表状态、离线规则和 Android 平台实现 |
| [packages](packages) · [hiddenApiStubs](hiddenApiStubs) | 包管理操作和编译所需的系统接口声明 |
| [third_party/uad-data](third_party/uad-data) | 生成精简包说明所用的原始数据 |
| [scripts](scripts) | 本地数据校验、CI 环境准备、APK 签名与检查 |

Unica 沿用上游 Kotlin Multiplatform 工程结构。维护目标为 Android，保留的桌面、Web 和 ADB helper 模块未做 Unica 适配验证。

## 来源与许可

Unica 是独立维护的衍生项目，曾用名 UniCanta Lite。感谢 [Canta](https://github.com/samolego/Canta) 提供应用基础，[UniCanta](https://github.com/303562915/unicanta) 提供中文资源和设备规则，[UAD-ng](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation) 提供包信息，以及 [Shizuku](https://github.com/RikkaApps/Shizuku-API) 提供系统服务访问能力。

源码与数据保留各自的许可和署名。参阅 [Canta 许可](LICENSE)、[UniCanta 许可](LICENSE-UniCanta)、[UAD-ng 许可](LICENSE-UAD-GPL-3.0) 和[来源提交记录](LITE-CHANGES.md)。
