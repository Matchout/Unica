# 维护 Unica Android

## 从单文件工作流迁移

基线为 [Matchout/Unica 85c2df4](https://github.com/Matchout/Unica/blob/85c2df4bf1db8afe9e761fd336d657a01ce4758c/.github/workflows/main.yml)。迁移时按固定提交获取构建输入并校验 Git blob，运行一次 V9.2.4 源码转换。应用源码、资源、Gradle Wrapper 和许可证直接入库。旧生成器只保存在 Git 历史中，日常修改直接提交对应文件。合并上游更新时逐项审阅差异，避免重新生成覆盖本地改动。

保留应用 ID `io.github.unicantalite.app`、源码命名空间 `io.github.samolego.canta`、versionCode 249、versionName 4.1.0-lite.9.2.4。版本号由 [gradle.properties](gradle.properties) 控制。发布新版时递增 version_code，保持签名连续。工具版本见 [版本目录](gradle/libs.versions.toml) 和 [Wrapper](gradle/wrapper/gradle-wrapper.properties)。

## 改动入口

- 下拉刷新见 [MainScreen.kt](composeApp/src/commonMain/kotlin/io/github/samolego/canta/ui/screen/MainScreen.kt)。500 ms 最短显示时间仅控制指示器，禁止以动画状态判断安全数据是否就绪。
- 列表加载、选中、操作预检与结果核对见 [AppListViewModel.kt](composeApp/src/commonMain/kotlin/io/github/samolego/canta/ui/viewmodel/AppListViewModel.kt)。保留用户与授权复核，保护信息缺失时禁止放行。
- 角色保护与图标加载见 [AndroidCantaHandler.kt](composeApp/src/androidMain/kotlin/io/github/samolego/canta/core/AndroidCantaHandler.kt)。跨用户支持需要先实现目标用户角色查询。
- 离线解析见 [BloatRepository.kt](composeApp/src/commonMain/kotlin/io/github/samolego/canta/data/bloat/BloatRepository.kt)。更新 [原始数据](third_party/uad-data) 时记录来源、提交和许可，运行以下命令并审查风险等级差异。ROM 规则独立维护在 [safety_rules.json](composeApp/src/commonMain/composeResources/files/safety_rules.json)。

```bash
python3 scripts/check-project.py --write
git diff --stat
```

## 提交前检查

在根目录使用 Python 3.9+ 标准库和 Bash。校验命令检查数据一致性、应用身份和清单。Gradle 命令分别验证调试与 R8 发布变体。

```bash
set -e
python3 scripts/check-project.py
bash -n scripts/prepare-sdk.sh
bash -n scripts/package-apk.sh
./gradlew :androidApp:assembleDebug :androidApp:assembleRelease --no-configuration-cache
```

迁移基线应输出 5409 packages、5345 localized、27 rules。构建应输出 BUILD SUCCESSFUL。上游测试包含在线下载和非 Android 目标的假设，尚未针对离线版本全面适配，不能凭静态检查判定测试通过。

| 实机操作 | 通过标准 |
| --- | --- |
| 授权后连续下拉，切换应用、恢复和设置 | 指示器完整收起，无闪回，根标签互为同级 |
| 搜索不存在的包名，在空列表中刷新 | 仍能触发刷新，清空搜索后列表恢复 |
| 相邻勾选并取消中间项，打开日志再返回 | 选中背景边界正确，按压圆角与行一致，返回无重影 |
| 撤销授权或切到无法核验的用户 | 卸载受阻并提示原因，不沿用其他用户的选择 |
| 在备用设备测试已确认可恢复的非关键包 | 预检通过才执行，结果与系统包状态相符，恢复后重新可见 |

## 签名与产物

[工作流](.github/workflows/main.yml) 仅手动触发。使用可信提交运行签名任务。配置仓库 Actions secrets 时，从维护者保管的同一签名库获取以下四项。不要提交密钥、密码或本机配置。

| Secret | 内容 |
| --- | --- |
| UNICA_KEYSTORE_BASE64 | 签名库二进制的 Base64 编码 |
| UNICA_STORE_PASSWORD | 签名库密码 |
| UNICA_KEY_ALIAS | 私钥别名 |
| UNICA_KEY_PASSWORD | 私钥密码 |

正式分发时勾选 `require_fixed_signature`。缺少部分凭据会失败，全部缺失且未勾选时使用临时测试签名。本地 Release 默认也使用调试签名，另可用未纳入 Git 的 key.properties，字段见 [androidApp/build.gradle.kts](androidApp/build.gradle.kts)。

下载并解压 Unica-APK，在解压目录运行 `sha256sum -c SHA256SUMS.txt`，应显示 Unica.apk OK。核对 signing-certificate.txt 中的证书摘要与可信版本一致。保存同次构建的 Unica-source 与 Unica-R8-mapping。工作流将成功产物保留 30 天，失败时尝试保留 Gradle 日志 7 天。
