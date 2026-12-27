# Miuix 基线 02da3840 → 11f6898c（v0.9.5-rc06 + 48）差异与迁移结论

- **上游**：`11f6898c`（2026-12-27，`library: Add Boolean overload for Checkbox (#553)`），
  `HEAD^{tree} = 4fa7989ea848d57b090ca398f1f34fc57bf8156e`；
  相对上一轮基线 `02da3840`（`v0.9.5-rc04`，2026-12-03）走了 **73 个提交**。
  上游最新 release tag 是 **`v0.9.5-rc06`**（2026-12-10，`5c732e11`），main 在其上多 48 个提交。
- **落地方式**：`git clone https://github.com/compose-miuix-ui/miuix.git ../miuix`（网络直连可用）→
  `scripts/setup-miuix.sh` 切到 `11f6898c`、校验基线、补 `workingDir = rootDir` 两行。
  `PINNED_REF` / `PINNED_TREE` 已同步到脚本。
- **一句话**：这一轮改的是**观感规则**（底栏底部留白改由屏幕圆角推导、全部控件统一平滑圆角与
  边缘高光、`surfaceContainerHigh` 分级、玻璃组件材质收进 `GlassMaterial` 默认值）和
  **工具链外围**（Gradle 9.9.4、activity-compose 1.13.1）；Kotlin 2.5.0 / CMP 1.13.0 / AGP 9.5.3 /
  compileSdk 37.2 不变。

## 1. 工具链

| 项 | 旧 | 新 | 出处 |
| --- | --- | --- | --- |
| Gradle wrapper | 9.9.3 | **9.9.4** | `406d2d1f` |
| `androidx.activity:activity-compose` | 1.13.0 | **1.13.1** | `729f24aa` |
| Kotlin / CMP / AGP | 2.5.0 / 1.13.0 / 9.5.3 | 不变 | — |
| compileSdk / targetSdk（上游） | 37.2 / 37 | 不变（`BuildConfig.kt`） | — |
| nucleus（仅 example desktop） | 3.0.2 | 3.0.10 | `8d5b0a49` 等 |
| `material3-window-size-class` | 依赖 | 上游删除（example） | `db0e6cbc` |

宿主改动：`gradle/wrapper/gradle-wrapper.properties`、`build.gradle.kts` 的 activity-compose。
`AGP / Kotlin / CMP` 插件版本无需动。

## 2. 上游库变化（按类别）

### 2.1 平滑圆角统一（`2e2ca714` / `496f81ae` / `b2c4c115`）

- `GlassShape` 的 `smoothing (0..1)` 换成 **`extension (1..2)`**（1 = 正圆弧）；构造器改为
  `internal`，走 `GlassShape(cornerRadius, extension = GlassDefaults.Extension)` 工厂。
- 新增 `miuix-squircle` 的 **`LocalSquircleEnabled`**（默认 true）与 `rememberSquircleShape(GlassShape)`：
  Miuix 组件与玻璃表面的圆角都跟随这个开关；关闭或设备不支持 RuntimeShader 时退回正圆弧。
- `SquircleGeometry` 移入 `miuix-material/internal`（统一几何，缓存圆角轮廓、保证凸性）。
- 官方 `about` 示例：图标盒 `clip = true; shape = RoundedCornerShape(24.dp)` + `background(White)`
  → **`Modifier.squircleSurface(Color.White, cornerRadius = 24.dp)`**（`fb53914e` / `2e2ca714`）；
  标题 `textureBlur` 的 `shape` 从 `RoundedCornerShape(16.dp)` → `rememberSurfaceShape(16.dp)`
  （= `rememberSquircleShape(remember { GlassShape(16.dp) })`）。

### 2.2 导航条 / 玻璃栏（`ac88df87` / `797f6c2e` / `d035bac1` / `5c732e11` / `3f4bd3ec` / `b377ea89`）

- 浮动玻璃栏（`GlassNavigationBar` / `GlassActionBar` / `FloatingNavigationBar`）的底部留白改为
  `max(系统底部嵌入, (R × 0.38).coerceIn(12.dp, 28.dp))`，`R` 取屏幕圆角（`getRoundedCorner()`；
  未知时 21dp）。旧的三档取整（≤16dp→20dp / ≥28dp→跟随 / 中间→12dp+安全区）删除。
- 贴底 `NavigationBar` 改为 `max(嵌底, (R × 0.25).coerceAtMost(21.dp))` 并新增 label 底部避让。
- `GlassNavigationRail` 展开态开始消费底部 insets；`GlassNavigationRailDefaults` / `GlassTopAppBar`
  的 insets 对齐。
- **`GlassActionBar` 新增**（`b149b24b`）：底栏槽位里的浮动玻璃操作胶囊，与 `GlassNavigationBar`
  共用胶囊与项规格，带按压高亮、`visible` 进出场与 `enterDelayMillis`。官方 `GlassPage` 用它
  在导航栏与上下文操作间切换。
- 官方 `GlassPage` 给 `GlassNavigationBar` 补了
  `Modifier.widthIn(max = GlassNavigationBarDefaults.maxWidth(itemCount) + Height + ActionSpacing)`
  与 `capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(itemCount)`。

### 2.3 色彩分级（`801c18a5` / `19da1585`）

- `surfaceContainerHigh`：浅色 `#E8E8E8` → **`#F0F0F0`**，深色 `#242424` → **`#292929`**；
  用途是玻璃上的控件底色（顶栏按钮 `buttonFill()`、底栏按钮 `GlassBottomSheetDefaults.buttonFill()`、
  搜索条、NavigationRail 指示器）—— 仍是"抬升/控件底"角色，**不是**"比卡片更凹"的档位。
  `surfaceContainerHighest` 不变。
- `GlassDialogDefaults.containerColor()` → `surfaceContainer`；
  `GlassBottomSheetDefaults.containerColor()` → `BottomSheetDefaults.backgroundColor()`。
- `MonetMapping` / `ThemeController`：Monet 模式改走 `dynamicColors()` 私有实现，`keyColor == null`
  仍回落 `platformDynamicColors(dark)`（Android 实现未改为 remember，`AnimatedTheme` 的按值 key 仍需要）。

### 2.4 玻璃材质与弹层（`b149b24b` / `b316aa37` / `07186eb1` / `32c389cf` / `5ff95a6b` / `b7c4c8b9` / `6bd62748` / `518d714e` / `2ff508c5`）

- `GlassTopAppBar` / `GlassNavigationBar` / `GlassNavigationRail` / `GlassDialog` / `GlassBottomSheet`
  统一走 `GlassMaterial` 默认值（`GlassTopAppBarDefaults.buttonMaterial()` 等 `dynamicGlassMaterial`
  包装）；`GlassTopAppBar` 新增 `material` / `fill` / `stroke` / `buttonShadow` / `showAlternateButtons`
  形参，默认值即官方材质，**调用方不传**。
- `GlassTopAppBarDefaults.buttonFill()` → `surfaceContainerHigh`；`buttonPressedOverlay` /
  `PressedContentAlpha = 0.6f` 等按压态收进默认值。
- 下拉组件统一构建（`GlassDropdownPreference` 新增 `DropdownEntry` / `GlassDropdownPopup` 重载，
  `items` 字符串重载仍是官方文档的基本用法）。
- `GlassBottomSheet` 退场回弹动画修复、遮罩/系统栏外观随主题同步；宽屏 `GlassDialog` 动效细化。
- 库内新增 `Prevent backdrop self-sampling`（`2ff508c5`）与节点脱离后跳过 backdrop 遍历
  （`aae541d3`）—— 降低但**不解除** AGENTS 第 1 条的兄弟节点约束。
- `GlassPressGuard` / `GlassFloatingActionButton` 等新增内部件，本项目未用。

### 2.5 控件（`2e2ca714` 等）

- `Checkbox` 新增 Boolean 重载（`11f6898c`），`IconButton` / `Button` / `Card` / `BasicComponent` /
  `SmallTitle` / `TextField` / `TopAppBar` 源码本轮**零变化**。
- `Switch` / `Slider` / `ProgressIndicator`：`ColorPalette` 重写（新增 `cornerRadius: Dp = 16.dp`
  形参，`ColorPalette` 保持 `showPreview` 等默认）；`ProgressIndicator` 的线性/无限进度改为路径绘制
  （`smoothCorners = isSquircleEnabled()`），参数与默认值不变。
- `MiuixTheme(controller)` 现在也提供 `LocalContentColor`（rc04 已有）；`MiuixTheme(colors = …)`
  重载**仍不提供** `LocalContentColor` 与 `LocalColorSchemeMode`（后者仍是 internal）—— 本项目
  `AnimatedTheme` 的补丁继续保留。

### 2.6 动效

- `GlassMotion` 新增若干弹层/底栏专用曲线（`navContentFloat()` / `default()` / `pressDown/Up` 等）。
- 无 `MiuixMotion` 对象；通用元素缓动仍由各组件内部 `folmeSpring` / `tween` 承担。
- 官方示例 `AboutPage.kt` 本轮把分组卡片改为 `GlassCard` 包裹（`ArrowPage` 同款），并新增
  `GlassDialogDemo.kt`（`GlassDialogButton` + `spacedBy(12.dp)`）。

## 3. 本项目的迁移动作（1.19）

| 文件 | 改动 | 依据 |
| --- | --- | --- |
| `scripts/setup-miuix.sh` | `PINNED_REF = 11f6898c`、`PINNED_TREE = 4fa7989e…`、注释更新 | 基线 |
| `gradle-wrapper.properties` | 9.9.3 → 9.9.4 | 上游 `406d2d1f` |
| `build.gradle.kts` | activity-compose 1.13.1；版本 1.19 (21) | 上游 `729f24aa` |
| `App.kt` `PageNavigationBar` | 改为官方 `Box(fillMaxWidth + padding(horizontal = 24.dp), BottomCenter)`；给 `GlassNavigationBar` 传 `widthIn(max = maxWidth(items.size))` 与 `capsuleMaxWidth = maxWidth(items.size)` | 官方 `GlassPage.kt`（rc06）；修掉 411dp 竖屏胶囊 363dp 铺满 |
| `screens/AboutScreen.kt` | 图标盒 `graphicsLayer{clip;shape}` + `background(White)` → `squircleSurface(Color.White, 24.dp)`；标题 `textureBlur` 的 `shape` → `rememberSquircleShape(GlassShape(16.dp))` | 官方 `AboutPage.kt`（`2e2ca714` / `fb53914e`） |
| `ui/Widgets.kt` `ActionButton` | 进度填充动画 `tween(300)` → `GlassMotion.navContentFloat()` | 库官方"按数值过渡"曲线 |
| `ui/AnimatedTheme.kt` | 主题逐色过渡 `tween(320, FastOutSlowInEasing)` → `GlassMotion.default()` | 官方默认弹簧（0.95 / 0.35s） |
| `ui/Widgets.kt` `GroupCard` | 水平外边距 `12.dp` → `GlassTopAppBarDefaults.HorizontalPadding` | 官方 `GlassPage.kt` 同款 token |
| `ui/Widgets.kt` `NoteText` | 内边距 `28.dp / 8.dp` → `SmallTitleDefaults.InsideMargin` | 官方 `SmallTitleDefaults` |
| `ui/Widgets.kt` `IconSizes` | 删除 `Inline = 19.dp` | 行内清除按钮改吃 `Icon` 默认 24dp（官方 IconButton 示例不写 size） |
| `screens/ToolScreen.kt` | 清除图标去掉 `Modifier.size(19.dp)`、补 `tint = onBackground` | 同上 |
| `ui/SystemInsets.kt` `rememberSystemBottomInset` | 补 `displayCutout` 底部，与官方 `rememberNavigationBarBottomInset` 三个来源一致 | `d035bac1` / `NavigationBarInsets.kt` |
| `AGENTS.md` / `README.md` / `CHANGELOG.md` | 基线、工具链、底栏规则、图标尺寸说明更新 | — |

## 4. 核对后不改（结论与依据）

| 项 | 结论 |
| --- | --- |
| `pageColor()` / `cardColor()` / `pageBaseColor()` 三个自推色 | 保留：官方 53 个颜色角色仍是抬升序列，`surfaceContainerHigh` 变成控件底色（12/6 改值）也不是"凹档"；AMOLED 仍是项目特有档。 |
| `PrimaryActionBar` 底部公式 `max(24.dp, 安全区 + 8.dp)` | 保留：它是通栏贴底操作条（不是浮动胶囊），官方圆角推导间距是给浮动胶囊的几何；文档注释改成真实理由。 |
| `GlassActionBar` | 不替换 `PrimaryActionBar`：前者是图标+文字的浮动操作胶囊，后者是带进度填充的主按钮 + 全宽遮挡底。 |
| `CombinedBackdrop` / `bg/BgEffect*` | 官方 example 本轮零改动（ghost 提交未触 `component/effect` / `component/liquid`），继续按移植件维护。 |
| `PreviewStage` / `AnimatedPreview` 的 `squircleSurface(…, CardDefaults.CornerRadius)` | 已在 rc04 轮对齐；本轮 `squircleSurface` 行为随 `LocalSquircleEnabled` 走，无需改。 |
| `ProgressButton` | 库无"进度按钮"；容器已是官方 `squircleSurface` + `ButtonDefaults` 常量。 |
| `DropdownRow` 用 `items` 字符串重载 | 官方文档基本用法仍是它；`DropdownEntry` 重载留给需要单项回调/副标题/图标的场景，当前 2~5 个纯文字选项不需要。 |
| `GlassTopAppBar` 调用点 | 继续吃默认 `material` / `fill` / `stroke` / `buttonShadow`；不新增显式参数。 |
| `GlassScope.kt` 的 `rememberPageBackdrop` | `rememberLayerBackdrop(backgroundColor = …)` 签名未变，仍符合单趟录制。 |
| `ColorPalette` 调用 | 新签名向后兼容（新增 `cornerRadius` 默认 16dp），现有 `showPreview = false` 调用零改动。 |
| `Adaptive.kt` 阈值（840 / 600 / 1.2 / 1200） | 上游 `AdaptiveUtils.kt` 本轮未改，逐字仍一致。 |
| 页面骨架 `Os4ListPage` / `pageContentPadding` | 官方仍是 example 级写法，契约语义不同，继续保留。 |

## 5. 验证

- `:assembleDebug` 与 `:assembleRelease` 通过（Gradle 9.9.4，JDK 21，Android SDK 37.2）。
- Android 16 模拟器（1080×2400 @ 420dpi，`-gpu host`）：首页 / 设置 / 主题（玻璃下拉）/ 关于
  （渐变 + squircle 图标盒 + textureBlur 标题）/ 工具页（视频转 GIF）/ 深色切换 逐页截图确认，
  logcat 无 FATAL、无 libhwui 栈溢出。
- 升级后未改造前先装机一次：确认底栏胶囊铺满（363dp）→ 限宽后为 262dp（3 项官方上限）居中。
