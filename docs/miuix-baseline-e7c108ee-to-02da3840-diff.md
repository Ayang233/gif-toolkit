# Miuix 基线 e7c108ee → 02da3840（v0.9.5-rc04）差异与迁移结论

- **上游**：`02da3840` = `v0.9.5-rc04`（2026-12-03，`library: Remove repeated words from symbol names`），
  相对上一轮基线 `e7c108ee`（= `v0.9.5-rc01` + 10 个提交）**55 个提交**。
- **本机落地方式**：`github.com:443` 在本机多次 `CONNECT tunnel failed`（`api.github.com` / `codeload` 可用），
  先用 release tarball 落地并逐文件校验，随后 `git fetch --tags` 成功、切到官方 tag：
  `HEAD = 02da3840`，`HEAD^{tree} = 3c172f66ae429da99490020279ffaad96874d67d`
  （与 GitHub API 给出的该提交 tree 完全一致，1531 个文件逐字节相同）。
  `scripts/setup-miuix.sh` 因此新增"tree 兜底校验"，受限网络下也能确认基线。
- **一句话**：这一轮不改观感默认值，改的是**工具链**（Kotlin 2.5.0 / CMP 1.13.0 / Gradle 9.9.3）、
  **图标体系**（两族图标合并成一套可变符号图标）和**录制层 API**（`backgroundColor` 单趟录制）。

## 1. 工具链

| 项 | 旧 | 新 | 出处 |
| --- | --- | --- | --- |
| Kotlin | 2.4.21 | **2.5.0** | `b830b65d` |
| Compose Multiplatform | 1.13.0-rc01 | **1.13.0**（正式版） | `9bcfdf54` |
| Gradle wrapper | 9.9.2 | **9.9.3** | `2e6265d0` |
| AGP | 9.5.3 | 9.5.3（不变） | — |
| compileSdk | 37 / minor 2 | 37 / minor 2（不变） | `build-logic/.../BuildConfig.kt` |
| hiddenapibypass | 6.1 | 6.1（本工程自用，上游示例是 6.2） | `libs.versions.toml` |
| material-color-utilities | 6.0.0 | 6.1.0 | `a7789d81` |
| nucleus | 2.x | 3.0.1（仅 example desktop） | `4af961e7` / `61fbdd2e` |

宿主同步改了三处：`build.gradle.kts` 的 `kotlin.multiplatform` / `kotlin.plugin.compose` /
`org.jetbrains.compose` 插件版本，以及 `commonMain` 里 `compose.runtime|foundation|ui` 三个坐标，
再加 `gradle-wrapper.properties`。漏任何一处都会在编译器插件阶段或依赖解析期炸。

## 2. 模块变化（影响依赖声明）

| 模块 | 变化 | 影响 |
| --- | --- | --- |
| `miuix-glass-icons` | **删除** | `MiuixIcons.Glass.*` / `Glass.Light.*` 全部消失 |
| `miuix-icons` | **删除**（extended 线框集） | `MiuixIcons.extended.*` / `MiuixIcons.Back` 消失 |
| `miuix-icons-symbol` | **新增** | `MiuixIcons.Symbol.*`，`150f..700f` 连续字重 |
| `miuix-window` | 新增（示例用） | 本工程不依赖 |
| `miuix-core` 的 `MiuixIcons` | 只剩 `object Symbol` | 取图方式改成 painter / `toImageVector()` |

三个 UI 模块对 `miuix-icons-symbol` 都是 `implementation`（`miuix-ui/build.gradle.kts:67`、
`miuix-preference/build.gradle.kts:54`、`miuix-glass/build.gradle.kts:56`），**不会透传**，
宿主必须自己声明依赖。

## 3. 图标体系迁移（本轮工作量最大的一处）

- 新 API：`MiuixIcons.Symbol.X`（`VariableSymbol`）→
  `Symbol(symbol, weight, tint)` / `Icon(painter = rememberSymbolPainter(symbol, weight))` /
  `symbol.toImageVector(weight)`。
- 字重预设（`symbol/VariableSymbol.kt:15-23`）：`Min 150 / Light 250 / Normal 305 /
  Regular 330（默认）/ Medium 430 / Demibold 500 / Max 700`。
- 本工程的映射规则：**主入口 Regular、次级入口 Light**，替代原来的 `Glass` / `Glass.Light` 两族。
- 尺寸：符号图标是 24dp 画布（`Icon.kt` 的私有 `DefaultIconSizeModifier`，官方
  `ArrowPreference(startAction = …)` 就是默认 24dp）。旧的 `IconSizes.Row = 28.dp` 是给
  Glass 族 28dp 画布用的，换成符号图标后必须回到 24dp；
  顶栏玻璃胶囊里的图标仍是 28dp（官方 `GlassPage.kt:370`）。
- 改名对照（本项目实际用到的）：

| 旧 | 新 |
| --- | --- |
| `Glass.All` | `Symbol.All` |
| `Glass.FolderOutline` | `Symbol.Folder` |
| `Glass.SettingsOutline` | `Symbol.Settings` |
| `Glass.ChevronBackward` | `Symbol.ChevronBackward` |
| `MiuixIcons.Back`（extended） | `Symbol.Back` |
| `Glass.File` | `Symbol.File` |
| `Glass.Download` / `Share` / `Delete` | `Symbol.Download` / `Share` / `Delete` |
| `Glass.Theme` / `Info` / `Clear` | `Symbol.Theme` / `Info` / `Clear` |
| `Glass.ImageOutline` | `Symbol.Image` |
| `Glass.Album` | `Symbol.Album1`（符号集里没有裸 `Album`） |
| `Glass.Close` | `Symbol.Close1`（官方示例同样这么换） |

`GlassNavigationItem` 仍然吃 `ImageVector`，所以导航项传 `symbol.toImageVector()`
（官方 `AppContent.kt:215-219` 同款）。

## 4. 录制层 / 模糊

- **`rememberLayerBackdrop(backgroundColor = …)`（`9423408e` / `357914e5`）**：
  不透明底垫进**同一次录制**，不再需要 `{ drawRect(color); drawContent() }`；
  另有 `onDrawUnderlay` 可"内容只录一次、同时合成到屏幕与采样层"。
  官方 `utils/PageUtils.kt:319-323` 的 `rememberBlurBackdrop()` 已改成这一行。
  本项目 `ui/GlassScope.kt` 的 `rememberPageBackdrop` 跟着改：传 `pageBaseColor()`；
  关于页传 `Color.Unspecified`（背景是整屏渐变）。
- 采样边界一组修正：`f9b76e22` 渐进模糊裁到可见区域、`0a4929ff` 采样边界与陈旧 padding、
  `b79f4457` 着色器与裁剪后的贴图对齐、`fefdae5d` 离屏模糊上限提到 4096、
  `36224bc4` 离屏瓦片裁剪与回收。
- `ec9c4773`：小米联发科设备恢复前台后重建默认捕获图层（`rememberLayerBackdrop` 会返回**新实例**）。
  所以由 backdrop 派生的对象必须以它作 key —— 本项目 `GlassScope` 就是 `remember(enabled, backdrop)`，
  `rememberCombinedBackdrop(first, second)` 同样带 key，已满足。
- 视觉性能：`ff58eff4` Vogel 螺旋偏移预计算、`218b24ef` 宽玻璃 tint 采样外提、
  `13324a08` 跳过冗余遮罩并缓存玻璃阴影 —— 均无需调用方改动。

## 5. 组件与交互（对本项目的影响）

| 上游变化 | 本项目动作 |
| --- | --- |
| `4d051792` example 删掉底栏手写 `layout { offset(-bottom) }` 与 `defaultWindowInsetsPadding = false` | `App.kt` 的 `PageNavigationBar` 同步删除，改吃库的 insets（横向 cutout 也由库处理） |
| `2a19fa6d` example 底部栏 insets 对齐默认值 | 同上 |
| `82736322` 恢复 `GlassIconButton` 按压指示 | 零改动（白拿） |
| `5c5e7d04` 下拉锚点加淡入模糊与层级外扩；`f763b5aa` 弹层限制在安全区内 | 零改动（下拉/弹层自动跟随） |
| `ae505dfe` 偏好行与下拉箭头改用 Light 符号字重 | 与我们的"次级入口 Light"规则一致 |
| `66f39e7e` 统一主题化 indication 默认值 | 零改动 |
| `a0d90ac8` 修 OriginOS 系统应用的强制深色渲染 | 零改动 |
| `575b1d10` 顶栏渐进模糊过渡平滑 | 零改动（我们吃默认） |
| `622131d0` / `d46c2607` Web/桌面窗口相关 | 与本工程无关 |

**默认值核对**：`GlassTopAppBar` / `GlassNavigationBar` / `GlassBottomSheet` / `GlassNavigationRail`
的 Height / Radius / Overhang / Overlay / Margin / Padding / Size / Distance / Alpha / Blur / Width
常量与上一轮基线**逐个比对，零变化**。所以这一轮无需重新调比例。

## 6. 本项目的迁移结果

| 文件 | 改动 |
| --- | --- |
| `build.gradle.kts` | Kotlin 2.5.0 / CMP 1.13.0；`miuix-icons`+`miuix-glass-icons` → `miuix-icons-symbol`；版本 1.18 (20) |
| `gradle-wrapper.properties` | 9.9.2 → 9.9.3 |
| `ui/ToolCatalog.kt` | `Tool.icon` 类型 `ImageVector` → `VariableSymbol`，十处图标换 Symbol |
| `ui/Widgets.kt` | `LeadingIcon` 收 `VariableSymbol` + 字重；`IconSizes` Row/Media 28 → 24；`SwitchRow.icon` 同步；`pageColor`/`cardColor` 注释改成"库没有凹档"的真实理由 |
| `ui/GlassScope.kt` | 返回键两档改 `rememberSymbolPainter`；`rememberPageBackdrop` 改用 `backgroundColor` |
| `App.kt` | 导航项 `toImageVector()`；底栏删手写 inset；多窗口下 `cornerClipRadius = 0.dp` |
| `ui/Adaptive.kt` | 新增 `isInMultiWindowMode()`（官方 `AdaptiveUtils.android.kt` 同实现，库无对应 API） |
| `screens/*` | 四处图标换 Symbol（设置/关于/文件/清除），次级入口统一 `SymbolWeights.Light` |
| `screens/LibraryScreen.kt` | 面板内容消费 `innerPadding`（官方 `GlassBottomSheetDemo.kt` 写法） |

## 7. 验证

- `./gradlew :assembleDebug` 通过（Gradle 9.9.3 / Kotlin 2.5.0 / CMP 1.13.0）。
- 模拟器（`-gpu host`）冒烟：首页 / 设置 / 主题（含玻璃下拉）/ 关于（渐变 + textureBlur 标题）/
  工具页（预览舞台 + 主操作条）/ 作品空态；横屏（折叠态 Rail 顶部胶囊）；深色 + Monet + AMOLED；
  关闭玻璃后的普通顶栏。均无 FATAL、无 libhwui 栈溢出、无黑带与花屏。
- 图标视觉：行首 24dp 与文字基线对齐，顶栏 28dp 在玻璃胶囊内居中；与 1.17 截图逐页对比，
  图标形状与间距一致（符号集就是原 Glass 族的同一批图形）。

## 8. 迁移指南红线核对（YuKongA/Mishka `docs/miuix-glass-migration.md`）

| 指南条目 | 本项目现状 | 判定 |
| --- | --- | --- |
| §2.1 录制层先铺不透明底色 | `rememberPageBackdrop` → `rememberLayerBackdrop(backgroundColor = pageBaseColor())`；关于页故意 `Unspecified`（背景是整屏渐变） | ✅ |
| §2.1 禁止自采样 | 顶栏／底栏／Rail 都是录制层兄弟节点（`App.kt`、`ContentBackdropBox`、`entry<Route.Root>`） | ✅ |
| §2.2 两级采样宿主 | 页面层 `LocalPageBackdrop`（顶栏/卡内下拉）+ 一级页 `LocalRootBackdrop`（Pager 外，真实窗口坐标，供 Dialog/Sheet/下拉） | ✅ |
| §2.3 无模糊降级 | `isGlassSupported()` → 库 `isRuntimeShaderSupported()`；关闭或能力不足时 `backdrop = null`，组件回退不透明材质 | ✅ |
| §3 组件替换表 | 顶栏 `GlassTopAppBar` / 底栏 `GlassNavigationBar` / Rail `GlassNavigationRail` / 返回键 `GlassIconButton` / 下拉 `GlassDropdownPreference` / 弹层 `GlassDialog`·`GlassBottomSheet` / 面板内分组 `GlassCard` | ✅ |
| §3.1 顶栏水平边距 12dp | 不自绘顶栏，边距由 `GlassTopAppBarDefaults.HorizontalPadding` 内部决定 | ✅ |
| §4.1 Rail 层级与跨层弹窗 | Rail 在 `NavDisplay` 外层 `Box`；弹层由最外层 `Scaffold` 托管（`GifApp` 宿主壳） | ✅ |
| §4.1 多窗口圆角 | `cornerClipRadius = if (isInMultiWindowMode()) 0.dp else rememberNavSystemCornerRadius()` | ✅（本轮新增） |
| §4.2 背景全屏、内容避让 | `LocalRailInset` / `LocalTopBarTitleAlpha` / `LocalTopAppBarCenterObstructionStart` 三个 lambda，均量测/绘制期读取 | ✅ |
| §5.1 `layerBackdrop` 先于 inset/padding | `Modifier.fillMaxSize().then(layerBackdrop)`，两处录制层都是这个顺序 | ✅ |
| §5.2 禁止组合期读逐帧状态 | rail inset / 标题透明度 / 折叠胶囊起始偏移都是 `() -> Dp` / `() -> Float`；唯一例外是 `centerObstructionStart` 的 `.current()`，官方 `GlassPage.kt:355` 同样写法 | ✅（与官方一致） |
| §5.3 起始缩进不重复 | `pageContentPadding` 只让 start；`railStartInset(base)` 的 base 含安全区；底栏不再额外补横向安全区（库内部已处理） | ✅ |
| §5.4 滚动阈值 `-1f` | `isScrolled = canScrollBackward \|\| overscrollOffset < -1f`（`PageChrome.kt`） | ✅ |
| §6 `computedStateOf` | 全项目无 `derivedStateOf`；无 `AnimatedVisibility` 调用点 | ✅ |
| §7 图标 28dp | 语义更新：玻璃胶囊内 28dp、列表行 24dp（符号图标画布） | ✅（随 rc04 调整） |
| §7 弹层内输入框 | 弹层内没有输入框 | ✅ |
