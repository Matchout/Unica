# Android 架构与安全不变量

适用于 V9.2.4 独立工程，依据 [迁移提交 327a1c4](https://github.com/Matchout/Unica/commit/327a1c407d54864f5fde9515b9f1b7891733f738) 的最终源码及旧交接包 04_MAINTENANCE、05_DECISIONS、06_HISTORY_AND_REVIEWS。以下为源码设计，不是所有异常路径的真机验证结论。基本工程目录见 [README](../README.md#工程结构)，构建、数据命令见 [CONTRIBUTING](../CONTRIBUTING.md)。

## 运行边界与数据流

1. Android 入口与 Compose UI：`androidApp` 承载应用 ID/入口/清单/签名，`composeApp` 的 commonMain 承载 UI、列表状态、规则与数据；androidMain 实现当前 Android 用户的 Shizuku 通道、本地 ROM 属性、包列表及图标读取。
2. `packages` 负责包管理操作，`hiddenApiStubs` 提供编译接口声明。Shizuku 授权和包可见性是两件事；HyperOS 可能另需读取应用列表权限。可浏览的列表不意味能够安全卸载。
3. 原始 UAD 输入位于 `third_party/uad-data`。审核原始描述/风险后，以 `scripts/check-project.py --write` 生成精简 `lite_bloat.json`（description/removal）；ROM 限制规则独立保存为 `safety_rules.json`。正常基线为 5409 包、5345 本地化描述、27 条规则，生成后用无 --write 模式验证。
4. 本地数据、ROM、动态保护与新鲜包状态进入 ViewModel；授权、风险与角色就绪后才允许卸载确认；确认后重新预检，顺序执行、最后刷新对账。图标为独立的显示数据，不作为安全就绪条件。
5. 清单移除 INTERNET 和 ACCESS_NETWORK_STATE，保留必要的查询权限、GET_INSTALLED_APPS 适配和 Shizuku Provider。外部链接可在浏览器打开；APK 不联网不等于构建不联网。CI 需要依赖下载，不再 checkout 上游生成业务源码。

## 规则与身份保守判定

- `BloatRepository` 以 Inputs 保存静态风险与规则，可靠设备属性通过 reliableProfile 单独缓存，Snapshot 与语言/可复用性关联。解析失败不能当作成功的空规则缓存。stock 属性可靠时可复用，但用于保守匹配的 ROM 表示仍可能是 unknown。
- `LiteDeviceProfile` 以可中断 IO 调用 getprop，等待进程 3 秒、读取结果 1 秒，finally 清理；总耗时仍包含调度等开销。缺失属性以 Build 兜底，SDK 冲突拒绝卸载；品牌/设备/厂商冲突视为 unknown，不当作排除规则的证据。属性不可靠时保留重试机会；reliable 与 complete 不能混为一谈。
- `LiteRulePolicy.possiblyApplies` 对不完整身份保守匹配，可能适用的限制规则优先考虑 CRITICAL；不得用局部 SAFE 或本地规则降低原有 UAD Unsafe 等级。
- 静态 alwaysProtected 集合保护自身、Shizuku 及关键系统包；本地 CRITICAL 和动态角色不可被高级危险选项解除。未知分类的系统包默认禁选；允许危险卸载时仍经过额外确认。风险数据不等于安全保证。

## 当前用户、角色与操作流程

`AndroidCantaHandler.dynamicProtectedPackages` 检查 Shizuku 授权并确保 Shizuku 用户与当前进程用户匹配，通过 `PackageOperations.privilegedRoleCandidates` 适配 Android int/long flags 的特权 PackageManager 查询，并合并普通 API 可见的角色：

- Home 和 IME 特权候选必须非空；拨号/SMS 可以无候选。null/异常不能被视作“没有保护对象”。不能声称识别了所有 OEM 私有角色。
- Android 目标为当前运行用户（`Process.myUserHandle().hashCode()` 对应用户 ID），不是独立跨用户管理。工作资料、双开或 headless 环境缺少可核实角色时拒绝卸载属于保守设计，不通过移除 userId 校验修复。

`AppListViewModel.applyToSelected` 使用不可变的确认批次，设置操作锁、停止装饰性加载，重读风险与角色及整个包状态（预检不更新图标索引），核对授权、预期用户、选择集合、包状态与风险显示。如果任一包已受保护或风险/系统分类变化，拦截整个批次并要求刷新、重新确认。通过后逐包复查授权、用户与关键角色，串行执行包操作；PROTECTED、CONNECTION_CHANGED、SAFETY_CHECK_FAILED、INTERRUPTED 等原因应可见，已执行的包不能承诺原子回滚。finally 中重新加载真实包状态进行对账，不因节约 Binder 调用删除最后一次扫描。

恢复不依赖卸载风险/关键角色就绪，但仍须有效的权限、用户与包状态；恢复系统仍保留的 APK 不等于恢复已删除的数据。底层卸载/结果查询与特权列表可能存在可见性差异（历史审查线索）；需验证具体设备，不把查不到包直接当操作成功。

## 加载、性能与 UI

- 刷新用 loadGeneration 区分 job 归属；pendingForcedRefresh 补偿操作/用户切换期间的强制刷新。风险和角色异常分别处理，图标读取不受非必要失败阻塞；列表及 badge 批量/原子快照发布，按包索引与图标缓存，优先可见项，限制图标并发。
- V9.2.4 MainScreen 的 `dataRefreshing = isLoading || isLoadingBadges` 和 `refreshVisible` + 单调时钟控制 UI 展示（约 500ms 最短显示）；手势主动显示、重复请求受限。业务加载、风险就绪、执行不等待视觉状态。禁止用 refreshVisible 判断是否安全，或给 ViewModel/Binder 增加固定延迟。
- 原有 UI 采用 LiteShapes（tag 8dp、icon 12dp、card 20dp、dialog 28dp）与 LiteSpacing（page 16dp、gap 8dp、card 12dp、touch 48dp）。保留浅深色明确对比、底栏小指示器（16×3dp、150ms、24dp 图标、12sp 标签）、一致页面背景，不复活叠层胶囊/整栏阴影。
- 应用/恢复/设置根 Tab 平级切换即时，根页系统返回退出；日志/预设二级页面使用全屏稳定 viewport、约 240ms 的匹配滑动、正常及预测性返回，不额外缩放/整体淡出，不重建重复设置项。
- 相邻可见选中行连续高亮、外缘圆角；隐藏项不能跨间隔连接；行和勾选操作独立，按压反馈局部、底栏仅图标反馈，保留键盘/D-pad 焦点。最高风险实心红标签与文字对齐，限制原因在详情里解释。选择复查弹窗避免插入顶部面板导致 FAB/列表位移。所有视觉与性能目标仍需详见验收表。

## 源码定位及影响范围

路径相对仓库根目录；common = `composeApp/src/commonMain/kotlin/io/github/samolego/canta/`，android = `composeApp/src/androidMain/kotlin/io/github/samolego/canta/`，res = `composeApp/src/commonMain/composeResources/`。直接修改源码，不找历史 YML 中间字符串。

| 变更范围 | 入口/符号 | 重跑验收 |
| --- | --- | --- |
| 身份、版本、发布 | `androidApp/build.gradle.kts`、`gradle.properties`、common `Constants.kt`、`androidApp/src/main/res/` | B01–B07、覆盖安装 |
| 列表/安全预检 | common `ui/viewmodel/AppListViewModel.kt`（loadApps、loadGeneration、pendingForcedRefresh、applyToSelected） | S01–S13、P01–P04 |
| 确认与中断 | common `ui/viewmodel/MainViewModel.kt`、`ui/dialog/OperationIncompleteDialog.kt` | S01–S12 |
| ROM/数据 | android `util/LiteDeviceProfile.kt`；common `data/bloat/BloatRepository.kt`、`util/LiteRulePolicy.kt`、`util/SafetyRules.kt`；res `files/`、`third_party/uad-data/` | B01–B03、S05–S08、S11/S13、P03 |
| 角色/包管理 | android `core/AndroidCantaHandler.kt`、`core/shizuku/ShizukuServices.kt`；`packages/src/androidMain/kotlin/io/github/samolego/canta/packages/PackageOperations.kt`、common `core/CantaHandler.kt` | S01–S13、P04/P05 |
| 权限适配 | `androidApp/src/main/AndroidManifest.xml`、`androidApp/src/main/java/io/github/samolego/canta/MainActivity.kt`、android `core/AndroidCantaPlatform.kt` | B03、S01/S02/S12 |
| 指示器 | common `ui/screen/MainScreen.kt`（dataRefreshing、refreshVisible、500L） | U01/U02/U09、P01 |
| 导航 | common `ui/CantaApp.kt`、`ui/component/LiteBottomBar.kt`、`ui/menu/MoreOptionsMenu.kt` | U03/U04/U07/U08 |
| 列表视觉 | common `ui/component/AppList.kt`、`ui/component/AppTile.kt`、`ui/dialog/AppInfoDialog.kt` | U02/U05–U09、S05/S06、P02 |
| Token/反馈 | common `ui/theme/LiteDesign.kt`、`ui/component/LitePressFeedback.kt`、`ui/component/SettingsItem.kt`、`ui/screen/SettingsScreen.kt` | U03–U09、P02 |
| 本地化 | res `values/`、`values-zh/`、`values-zh-rCN/`、`values-zh-rTW/`、`values-zh-rHK/` 内已有 `lite_ui.xml` 与 `strings.xml`（zh/HK 当前仅有 lite_ui.xml） | B01/B02、U08、S01/S06/S09 |
| CI/签名 | `.github/workflows/main.yml`、`scripts/prepare-sdk.sh`、`scripts/check-project.py`、`scripts/package-apk.sh` | B01–B08 |

安全架构与 UI 约束不可随意变更，完整检查见 [TESTING.md](TESTING.md)。历史审查已处理的方向与未实施候选见 [CHANGELOG](../CHANGELOG.md)、[ROADMAP](../ROADMAP.md)。
