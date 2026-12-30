# AGENTS.md

给接手这个仓库的人（或 AI 助手）看的上下文。README 讲「是什么、怎么构建」，这里讲「改的时候要注意什么」。

## 一句话

单模块 Kotlin Multiplatform 工程，**全部实现放在 `androidMain`**，`commonMain` 只用来声明依赖；
UI 全部基于 [Miuix](https://github.com/compose-miuix-ui/miuix)，**不引入 Material 组件**。

## 目录地图

```
src/androidMain/kotlin/com/ayang/giftoolkit/
├── App.kt                主题装配、NavDisplay 路由、一级页（Pager + 玻璃底栏）/宽屏侧栏、最外层弹层宿主
├── Route.kt              路由定义（Root / Tool / About / Licenses / License）
├── AppState.kt           全局状态 + 每个工具一份 ToolForm（表单状态）
├── data/SettingsStore.kt 外观设置持久层（SharedPreferences）
├── ui/
│   ├── ToolCatalog.kt    十个工具的元数据（id / 标题 / 说明 / 分组 / 图标 / 按钮文案）
│   ├── Widgets.kt        分组卡片、行、下拉、预览舞台、主操作条、pageColor/cardColor、图标尺寸（LeadingIcon 走 MiuixIcons.Symbol）
│   ├── PageChrome.kt     页面骨架 Os4ListPage（整屏背景 / 固定大标题区 / 顶栏采样源）+ pageScrollModifiers + pageContentPadding
│   ├── Adaptive.kt       宽屏判定（阈值与官方 AdaptiveUtils 一致）
│   ├── GlassScope.kt     页面玻璃作用域 + PageTopBar（玻璃/普通两态）
│   ├── GlassSupport.kt   玻璃开关与能力检测的**唯一决策点**
│   ├── AppInfo.kt        版本号串（关于页与设置页副标题共用）
│   ├── bg/                关于页的 OS3 动态渐变背景（移植自 miuix 示例，Apache-2.0）
│   │                      + BgEffectBackground 的 bgModifier：给关于页标题的 textureBlur 挂录制层
│   ├── ProgressButton.kt 自带进度填充的按钮（移植自 miuix 生态，Apache-2.0；容器形状走官方 Button 的 squircleSurface + clickable）
│   └── LicenseCatalog.kt 许可清单：本项目 / 第三方组件 / NOTICE
├── screens/              主页 / 工具页 / 作品页 / 设置 / 主题 / 关于 / 开源许可
├── task/TaskRunner.kt    任务分发 + 进度 + 预览取帧
└── core/                 GifCodec / GifTasks / MediaTools / Stabilizer / ColorKey / MotionPhoto
```

仓库根目录还有：`docs/`（审计与基线维护）、`scripts/`（`setup-miuix.sh` 准备源码、`push_via_api_curl.py` 受限网络下推提交）、
`README.md` / `AGENTS.md` / `CHANGELOG.md`。

> **`_archive/` 不在仓库里。** 文档里引用的截图、diff、perf 数据都在本机归档目录，只做线索用；
> 只拿到仓库（例如从 GitHub clone）时看不到这些文件，别把它当成"仓库缺文件"。

## 常用命令

```bash
./scripts/setup-miuix.sh                 # 首次：准备 Miuix 源码并打补丁
./gradlew :assembleDebug                 # 调试包
./gradlew :assembleRelease               # 发布包（R8，约 3MB）
adb install -r build/outputs/apk/debug/GifToolkit-debug.apk
adb shell am start -n com.ayang.giftoolkit/.MainActivity
```

环境：JDK 21、Android SDK Platform 37、Build-Tools 37.0.0。
没有 `local.properties` 时用 `ANDROID_HOME` 环境变量也能构建（已验证）。

## 硬约束（违反会出事，不是风格问题）

1. **玻璃容器必须是 `layerBackdrop` 录制层的兄弟节点，不能是子节点。**
   子是采样到自己 → `libhwui` 的 `RenderNode::prepareTreeImpl` 原生栈溢出 → 直接闪退。
   这是项目历史上真实发生过的崩溃。现在全项目有两类录制层，各自的"兄弟"是谁：

   - **一级页录制层**（`App.kt` 的 `entry<Route.Root>`，包住 Pager）：兄弟是底栏、Rail、
     以及所有页面级弹层（弹层由最外层 Scaffold 绘制，本来就在它外面）。
   - **页面正文录制层**（`GlassScope.contentBackdrop`，落在 `ContentBackdropBox`）：兄弟是顶栏。

   **录制层仍然不能上移到 `Scaffold` 自身。** 官方 `GlassPage.kt` 敢那么写，是因为它顶栏采的是
   `LocalTopAppBarBackdrop`（另一个 backdrop）；我们顶栏与内容**共用** `contentBackdrop`，
   录制层一旦包含顶栏，顶栏采样就会把正在采样的自己录进去 —— 1.4 试过，SIGSEGV。

   **录制层垫底色只走库的 `backgroundColor`，不要手写 `drawRect + drawContent`。**
   `rememberLayerBackdrop(backgroundColor = pageBaseColor())` 会在录制时先铺这层色再画内容，
   而且**保持单趟录制**（`onDrawUnderlay` 那条路径复用同一次录制的图层）。自定义 `onDraw`
   会绕过这个优化、多录一遍内容。官方 `utils/PageUtils.kt:322` 的 `rememberBlurBackdrop()`
   就是这一行。关于页刻意不垫（背景是整屏渐变），传 `Color.Unspecified`。

   **新增一条坐标硬约束：弹层的采样源必须录在 `HorizontalPager` 外面。**
   Pager 的每一页按页宽错位摆放，页面内录制层上报的窗口坐标是**槽位坐标**
   （第 2 个 tab 报 x = 1080），而弹层上报的是真实坐标（x = 0）—— 两者相减差一整页宽，
   采样区间整块落在录制层之外，玻璃只剩材质、看不到背景（第六轮"作品菜单不模糊"的真因，
   `docs/os4-round7-audit.md` §3 有实测数字）。所以弹层用 `LocalRootBackdrop`（录在 Pager 外），
   不用页面自己那一层。二级页没有 Pager，才回落到页面录制层。

   **新增一条覆盖硬约束：采样源必须在组件的整个绘制区域里都有像素。**
   录制层比组件小、或在某些状态下是空的（透明度归零、区域内没有不透明内容）时，
   `textureBlur` / `progressiveTextureBlur` 会采到全透明，画出来是**边缘生硬的深色带**
   或**一小块错位色斑**，而不是"没有模糊"。
   已经踩过的两个例子：
   - 关于页顶栏原来采正文录制层，而正文层刻意不垫底色（渐变在页面根部）、顶部还有 40dp 图标留白
     → 顶栏区域全透明 → 真机上顶栏一条黑带 + 返回键胶囊花屏（`_archive/round11/`）。
     修法：`Os4ListPage(topBarBackdrop = rememberCombinedBackdrop(渐变层, 正文层))`。
   - 渐变层自己会在滚动到底后淡出，所以**不能**只采它 —— 这就是要叠两层的理由（`ui/CombinedBackdrop.kt`）。
   判断方法：问一句"这个组件所在的位置，在被采样的那层里是谁画的？画了没有？"
2. **颜色分三层，别混用：`pageBaseColor()` / `pageColor()` / `cardColor()`。**
   - `pageBaseColor()` = 页面**真正铺在屏幕上**的那层（= `MiuixTheme.colorScheme.surface`，AMOLED 下纯黑）。
     玻璃录制层垫底色、底部主操作条遮挡、`Os4ListPage` 的 `containerColor` 只用这一个。
     用错会在页面上留一块比页面亮的方块：深色静态下 `pageColor()` 是 `#1E1E1E`、页面是 `#000000`
     （第十轮实测，`docs/os4-round10-audit.md` §1.3）。
   - `pageColor()` = 由卡片色反推的**次级表面**（比页面深/浅一档），给预览舞台这类
     "要跟页面拉开一档"的位置。它不是页面底色。
   - `cardColor()` = `surfaceContainer`，卡片用。
   旧结论「Monet 会把 `surface`/`surfaceContainer` 压成同一个值」在 `3177a684` 上**已不成立**
   （第十轮四套配色实测都不同值），所以页面直接用 `surface` 不会和卡片糊在一起。
3. **玻璃只有一个决策点：`ui/GlassSupport.kt` 的 `LocalGlassEnabled`。**
   页面里不许再出现 `isRenderEffectSupported()` / `isRuntimeShaderSupported()` 之类的判断 ——
   一度 `App.kt`、`GlassScope`、`Widgets.kt` 各判各的，就出过「顶栏玻璃、底栏实心」的割裂。
   **`isGlassSupported()` 现在只调库的 `isRuntimeShaderSupported()`**（`SDK_INT >= 33`）——
   这正是官方 example 的判断点（`LicensePage.kt:53`、`PageUtils.kt` 的 `rememberBlurBackdrop()`）。
   以前还叠了一个 `isRenderEffectSupported()`（`SDK_INT >= 31`），在 `minSdk 33` 下恒为 true，
   0.9.5-beta02 那轮已删掉。
   **注意它查不出某台 GPU 上模糊会不会翻车**（真机上出现过「内容不糊开、只被压暗」），
   所以"关掉玻璃"这个开关必须一直留给用户。
4. **弹层的 `backdrop` 用 `pageOverlay` 传进来的那个（= `LocalRootBackdrop ?: 页面正文录制层`），
   不要用卡片局部层，也不要用 `null` 一躲了事。**
   `pageOverlay` 已经按页面类型选好了采样源，调用方直接传，不要再自己挑。
   卡片局部录制层必翻车：`GroupCard` 自建 `layerBackdrop` 时，弹层伸出行边界后没有像素可采，
   下半截只剩材质、还带一条横向硬边（`docs/os4-round5-audit.md` §1.3 有对照图）。
   **不要以为 `localPositionOf` 一定能算对坐标**：它只在同一条布局链上自洽。
   `HorizontalPager` 的页面按页宽错位，页面内录制层上报槽位坐标（第 2 个 tab x = 1080），
   弹层上报真实坐标 —— 差一整页宽，采样整块落在录制层之外
   （第六轮"作品面板不模糊"的真因，第七轮用探针实测，见 `docs/os4-round7-audit.md` §3）。
   所以一级页的弹层必须采 `LocalRootBackdrop`（录在 Pager 外面）。
   1.4 之前一律传 `null` 是躲脏斑的补丁；脏斑的真实成因是录制层没垫底色，
   `rememberPageBackdrop` 现在先 `drawRect(pageBaseColor())`，前提已经不成立。
   **前提**：弹层宿主不能在被采样的录制层里面（第 1、11 条）。
   **下拉走同一条规则**：`DropdownRow` 的 `backdrop` = `LocalRootBackdrop ?: LocalPageBackdrop`，
   不是只看页面层 —— `GlassDropdownPreference` 默认 `renderInRootScaffold = true`，
   弹层由最外层 Scaffold 绘制、上报真实坐标（第十轮修，`docs/os4-round10-audit.md` §4.2 #5）。
5. **离散选项（2~4 个）优先用 `DropdownRow`；做分段控件时用上游的 `GlassSegmentedTabRow`。**
   库里三个页签组件（`TabRow` / `TabRowWithContour` / `GlassTabRow`）都是**可横向滚动的页签**，
   不是「一整条凹槽 + 一个滑块」的分段控件；`TabRowWithContour` 还会额外画 5dp 轮廓 padding，
   看起来像一排小按钮。上游后来补了 `GlassSegmentedTabRow`（`GlassTabRow.kt`），那才是分段控件。
   > 第十轮更正：本条以前写「分段控件用自绘的 `SegmentedControl`」，
   > 但源码里**从来没有**这个组件（全项目 grep 零命中），属于文档漂移，已改写。
   滑块取色也不能用 `colorScheme.background`（Monet 下不是白色），要取 `cardColor()`。
6. **卡片内不加 `HorizontalDivider`。** 靠 56dp 最小行高 + 16dp 内边距区分，这与 KernelSU / HyperOS 设置页一致。
7. **不要引入 `androidx.compose.material3`。** 会和 Miuix 的设计语言打架，且显著增大包体。
8. **`GlassNavigationRail` 必须叠放在内容之上，不能进 `Row` 当兄弟。**
   它的根节点是 `BoxWithConstraints(fillMaxSize())`，自己决定面板位置（左边距 12dp + 宽 250dp）。
   一旦用 `Row` + `weight` 排列，它会吃掉整行宽度，内容被挤成 0 宽 —— 实机上就是"侧栏在、内容全白"。
   正确结构：`Box { Box(fillMaxSize + padding(start = 侧栏宽) + layerBackdrop) { NavDisplay } ; Rail }`。
   官方 `AppContent` 也是这个结构（`useGlassSidebar` 分支）。
9. **内边距只走 `pageContentPadding()`。** 页面里不要再手写 `+2.dp` 或固定 `128.dp` 底部留白：
   一级页底栏放进 `entry<Route.Root>` 那个 `Scaffold` 的 `bottomBar` 槽位（官方
   `CompactScreenLayout` 结构），高度由 Scaffold 量测、以 `innerPadding` 经
   `LocalPageBottomInset` 单点下发（`App.kt` 的 `rootPadding`）。
   **不要再复刻 `GlassNavigationBar` 内部的 floatingMargin 公式** —— 上一版
   `rememberBottomBarClearance()` 就是干这个的，已删除。
   二级页（工具页 / 主题 / 关于 / 许可）不在那个 Scaffold 里，读到 0，不需要 `reserveNavBar` 之类的开关。
   **横向安全区也归它管**：左右 = `innerPadding.calculate{Left,Right}Padding + railInset()`。
   `innerPadding` 的横向部分就是 `systemBars ∪ displayCutout`，横屏时挖孔落在起始边（本机 64dp）。
   曾经只让 `railInset`、把这段丢掉，结果侧栏自己吃了安全区、内容没跟上，横屏下被压住 52dp
   （`docs/os4-round9-audit.md` §1）。**不在 Scaffold 内容槽位里的控件**（底部主操作条、
   页面级浮层控件等）用 `rememberHorizontalSafeInsets()` 自己取。
   **底栏是例外**：`GlassNavigationBar` 的 `defaultWindowInsetsPadding` 默认为 true，
   它自己会吃掉 `displayCutout ∪ navigationBars` 的横向 padding，也会按
   `max(navigationBars, displayCutout, captionBar)` 与屏幕圆角推导的最小间距
   `(R × 0.38).coerceIn(12.dp, 28.dp)` 取较大值作底部留白（v0.9.5-rc06 起；旧的三档取整已作废，
   captionBar 进出场仍用 `animateDpAsState` 跟随）。
   所以 `PageNavigationBar` 只写 `padding(horizontal = 24.dp)`，**不要**再补横向安全区或底部
   公式 —— 叠一层就是双重留白。**底栏宽度也要按官方示例限住**：`GlassNavigationBar` 根节点是
   `fillMaxWidth()`，要传 `capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(itemCount)`
   并用 `Modifier.widthIn(max = 同一值)` 把布局盒收到同档，否则 411dp 竖屏上胶囊会拉到 363dp。
   `PrimaryActionBar` 不在库里（通栏贴底操作条，不是浮动胶囊），才继续用
   `rememberSystemBottomInset()`（= navigationBars / displayCutout / captionBar 三者取大）
   + `max(24.dp, 安全区 + 8.dp)`。
10. **图标只用库内置的可变符号图标（`MiuixIcons.Symbol`），不自绘、不分族。**
    v0.9.5-rc03 起上游删掉了 `miuix-glass-icons` 与 `miuix-icons`（extended 线框集）两个模块，
    统一成 `miuix-icons-symbol`：一套图形 + `150f..700f` 连续字重，用
    `MiuixIcons.Symbol.X` + `rememberSymbolPainter(symbol, weight)`（或 `toImageVector()`）取用。
    层级靠**字重**表达，不再靠"Glass 族 / extended 族"：
    主入口、底栏、核心行用 `SymbolWeights.Regular`（330f，`LeadingIcon` 默认值），
    设置 / 关于 / 文件这类次级入口用 `SymbolWeights.Light`（250f）。
    尺寸只有 `IconSizes` 一个出处：`Row` 24（= 符号图标默认画布，官方
    `ArrowPreference(startAction=…)` 同值）/ `Action` 28（顶栏玻璃胶囊，官方
    `GlassPage.kt` 同值）/ `Empty` 44 / `Media` 24（媒体区占位）。
    **行内小动作（如素材行「清除」）不另给尺寸**，吃 `Icon` 默认 24dp（`Icon.kt` 的
    `DefaultIconSizeModifier`）—— 官方 `IconButton` 示例都不写 `Modifier.size(...)`；
    旧的 `IconSizes.Inline = 19.dp` 已删除。
    **旧的 28dp 行首尺寸已作废**：那是给 Glass 族 28dp 画布用的，套到符号图标上会明显偏大。
    改名对照：`Glass.Folder*` → `Symbol.Folder`、`Glass.Settings*` → `Symbol.Settings`、
    `Glass.Album` → `Symbol.Album1`、`Glass.ImageOutline` → `Symbol.Image`、`Glass.Close` → `Symbol.Close1`。
    顶栏返回键玻璃档用 `Symbol.ChevronBackward`（28dp），非玻璃档用 `Symbol.Back`（24dp），
    官方 `component/BackNavigationIcon.kt` 两档就是这么分的。
    `GlassNavigationItem` 仍然吃 `ImageVector`，传 `symbol.toImageVector()`（官方 `AppContent.kt:215` 同款）。
11. **`GlassDialog` / `GlassBottomSheet` 靠 Scaffold 宿主绘制，`GifApp` 最外层就是那个宿主。**
    它们通过 `MiuixPopupUtils.DialogLayout` 找到**最外层** Scaffold 的 `LocalRootDialogStates`，
    由那个 Scaffold 的 `MiuixPopupHost` 绘制。`GifApp` 因此套了一层
    `Scaffold(containerColor = Transparent, contentWindowInsets = 0)`——只当宿主、不管布局，
    与官方 `GlassPageHost`（`GlassPage.kt:652`）同一个用意。
    **去掉这层壳会同时坏三件事**：弹层退回到页面自己的 Scaffold（被页面录制层包住 → 有采样到自己的风险），
    坐标差一整页宽（第 1 条），以及底栏会压住弹层。
    `GifApp` 自己那一层真要弹系统级窗口，仍然用 `WindowDialog`；页面级弹层走 `pageOverlay`（第 14 条）。
12. **底栏属于一级页，Rail 属于 App 层，两者的在场条件不是一回事。**
    - **底栏**（`GlassNavigationBar`）放在 `entry<Route.Root>` 里那个 `Scaffold` 的 `bottomBar` 槽位
      （`App.kt` 的 `PageNavigationBar`），和官方 `CompactScreenLayout`（`AppContent.kt:685-727`）
      同一个结构。它在槽位里、不在录制层的子树里，所以录制层仍然与它是兄弟关系（第 1 条）。
      二级页的组合里根本没有它 —— **不要**再用 `stack.size` 去挂载/卸载它：
      那样进二级页会在新页盖上来之前就"闪没"，返回时又会浮在退出中的二级页之上。
      官方实测的行为是"被新页盖住 / 被揭开"，没有自己的进退场动画。
    - **Rail**（`GlassNavigationRail`）在一级页外面，仍由 `wide && stack.size <= 1` 控制。
      官方宽屏二级页是保留 Rail 的，我们故意不保留（见 `docs/os4-round7-audit.md` §2.3）。
    - **不要用 `visible = false` 关导航**：库里是 `showScale` 缩到 `NAV_HIDE_SCALE` + 淡出 +
      自身模糊一起收（`GlassNavigationBar.kt:200`、`:256-266`），那就是"缩一下"的来源。
    - 一级页的 `BackHandler` 只在 `tab != 0` 时启用：tab 0 交还系统直接退出，
      官方 `MainScreenBackHandler`（`AppContent.kt:910`）就是这么写的，不要加退出确认框。
    - **底栏的 insets 归组件自己**：`defaultWindowInsetsPadding` 默认 true 时
      `GlassNavigationBar` 同时处理 `displayCutout ∪ navigationBars` 横向 padding 与
      `max(系统底部嵌入, (R × 0.38).coerceIn(12.dp, 28.dp))` 底部留白（rc06 起）。
      官方示例把底栏包在 `Box(fillMaxWidth + padding(horizontal = 24.dp), contentAlignment = BottomCenter)`
      里，并给 `GlassNavigationBar` 传 `widthIn(max = GlassNavigationBarDefaults.maxWidth(itemCount))`
      + `capsuleMaxWidth = …`（rc06 起；不限宽胶囊会铺满整行）。0.9.5-rc04 官方把示例里手写的
      `layout { offset(-bottom) }` + `defaultWindowInsetsPadding = false` 删了，本项目跟着删；
      调用点只剩 `padding(horizontal = 24.dp)`。
    - **多窗口下圆角裁剪置 0**：`NavDisplayEffects.cornerClipRadius` 取
      `if (isInMultiWindowMode()) 0.dp else rememberNavSystemCornerRadius()`
      （官方 `AppContent.kt:286`）。屏幕圆角是整机几何，套到分屏窗口上会把内容四角切掉一大块。
13. **横屏导航形态照官方两档阈值走，不要自己定规则。**
    宽屏判定 `shouldShowSplitPane` = `≥840dp` 或（`≥600dp` 且高宽比 < 1.2）→ 用 `GlassNavigationRail`；
    是否展开看 `shouldExpandNavigationRail` = **`≥1200dp`**。手机横屏约 900dp，落在"有 Rail 但折叠"，
    折叠态就是**顶部居中胶囊、只显示文字**（`GlassNavigationRail.kt:276`）——
    那不是顶部导航栏，是 Rail 的另一种形态。不要写死 `initialExpanded = true`，
    也不要用 `showToggle = false` 把折叠入口藏掉（1.5 之前就是这么写的）。
    内容让位由 `LocalRailInset`（**函数**，`() -> Dp`）下发：
    `{ (ExpandedWidth + Margin) * railState.progress }`。
    `progress` 是逐帧动画值，**不许在组合期解包**：`pageContentPadding` 在
    `PaddingValues.calculate*Padding` 里读、`PrimaryActionBar` 与顶栏走 `Modifier.railStartInset()`
    在量测期读。写成 `val inset = LocalRailInset.current()` 再 `padding(start = ...)`，
    侧栏展开的每一帧都会重组整个页面并重排列表（迁移指南第 2 条红线）。
    `railStartInset(base)` 的 `base` 是**起始边基准**（常规边距 + 安全区），它和 `railInset` 相加；
    这个参数曾经被忽略过，后果是窄屏下底部主操作条左端贴屏幕边缘（R9 §2.2 #5）。
    顶栏也要让位：玻璃档传 `contentModifier`（只挪前景，背景带仍满宽），非玻璃档挂 `modifier`。
    **录制层不许跟着收窄** —— 收窄会让 Rail 左半段没有像素可采，玻璃只剩一块平色。
    官方 `AppContent.kt:300-350` 也是"满宽录制 + 页面内边距让位"。
   **`derivedStateOf` 换成 `computedStateOf`（Compose 1.13 新增）。**
   官方 0.9.5-beta02 已把 `GlassTopAppBar`、`AboutPage`、`MainPage` 等处的
   `derivedStateOf` 全部换掉，本项目跟随（`ui/PageChrome.kt` 两处）。
   两者语义差别只有一条：`computedStateOf` **每次读都重新计算、不缓存**，
   但**仍然只在计算结果变化时才让组合失效**；`derivedStateOf` 会缓存结果，
   适合"计算本身很贵、同一趟组合里被读很多次"的场景。
   所以像 `canScrollBackward`、`progress == 1f` 这种廉价判据用 `computedStateOf`，
   省掉缓存簿记与失效写回；昂贵的多重读取仍用 `derivedStateOf`。
   无论哪个，**逐帧变化的值（`railState.progress`）都不能在组合期解包** ——
   这条和下面的让位规则是同一个原因。

14. **页面级弹层（Dialog / BottomSheet）走 `Os4ListPage` 的 `pageOverlay` 槽位，不要挂在页面外面。**
    槽位在页面 Scaffold **内部**、`ContentBackdropBox` **外部**：拿得到宿主，又不会被录进页面录制层。
    槽位参数是**弹层采样源**，`Os4ListPage` 已经按 `LocalRootBackdrop ?: 页面录制层` 选好了（第 1 条），
    调用方直接把它传给 `backdrop` 即可，不要再自己挑录制层。
    **不再有 `modalOverlayOpen`**：弹层由最外层 Scaffold 绘制，永远在底栏之上，
    面板开着时底栏只是被遮罩压暗（与官方一致）。之前那套"开面板就把一层导航让出去"的联动已删除，
    不要加回来 —— 它会在面板异常关闭时把导航留在隐藏状态。

15. **关于页走 `Os4ListPage`，它是唯一"自己铺背景"的页面；不要退回自建 Scaffold。**
    整屏渐变 + 固定大标题 + 可滚动内容，现在由骨架的三个参数表达：
    - `background = { progress -> ... }`：渐变（`ui/bg/BgEffectBackground`）铺在**页面根部、Scaffold 之外**，
      骨架负责把 Scaffold 设成 `containerColor = Transparent` + `contentWindowInsets = 0`。
      渐变要一直延伸到状态栏下面，放进 Scaffold 内容区会在顶栏下方切出一条硬边。
      传了 `background` 的页面，顶栏在收起前**完全透明**，`progress == 1f` 后才上 `surface` 实色。
    - `largeHeader = { progress -> ... }`：固定在列表**下面**的图标 / 名称 / 版本。骨架自动在列表首项
      插一块与头部等高的透明占位（初值 300dp，`onSizeChanged` 回填），头部因此不会被卡片压住；
      `progress` = 首项滚动偏移 / 头部高度，`progress == 1f` 之后顶栏才浮起。
      关于页 `AboutHeader` 的淡出阈值：版本 0.05、标题 0.20、图标 0.35（各 0.15 宽），
      图标 / 标题另缩到 0.95。
    - `topBarBackdrop`：顶栏采样源覆盖。关于页的正文层不垫底色（`opaqueBase = false`），
      顶部 40dp 又是图标留白 → 正文层在顶栏区域没有像素；渐变层滚到底又会淡出。
      传 `rememberCombinedBackdrop(bgBackdrop, contentBackdrop)`（`ui/CombinedBackdrop.kt`），
      任何滚动位置至少有一层有像素。玻璃关时传 `null`（走库的渐变带）。
      **不要**为了"让顶栏采到渐变"在页面根部再套一层 `layerBackdrop`：
      那样顶栏就成了录制层的子节点，采样到自己 → libhwui 栈溢出。
    - 短内容也要能滚：内容 item 外先放 `Spacer(Modifier.fillParentMaxHeight())` 撑满一屏，
      否则列表不可滚，头部永远收不回去（1.10 的 `fillParentMaxHeight`）。
    - 卡片用 **`GlassCard`（`miuix-glass`，官方组件）**：0.9.5-beta04 起官方 `AboutPage` 用它承载
      关于页的内容组（`GlassCard(modifier = Modifier.padding(horizontal = 12.dp)) { ArrowPreference… }`）。
      它不采样、不模糊，只画一层官方半透明填充，所以玻璃关掉时也不会消失（不需要 `backdrop = null` 的兜底分支）。
      **不要**退回 `Card + textureBlur` 的自造玻璃卡（1.14 之前那套已删除），
      也不要自造卡片渐变或第二套卡片色。
    - 图标是**普通静态图标，不走 `textureBlur`**：88dp 白底圆角盒（`RoundedCornerShape(24.dp)`、
      `clip = true`，官方 `AboutPage.kt:243-262`）+ 88dp `ic_app_badge`（完整 72dp 可视区图标），
      不 tint、不采样、不跟背景渐变。官方 AboutPage 的图标就是白底盒 + launcher 图，
      我们直接放完整图标，让主体与桌面图标等比例；不要换成透明前景层或 74dp 整图，都会显小。
    - **标题**才走官方原生 `textureBlur`：一份背景录制层
      （`rememberLayerBackdrop()` 挂在 `BgEffectBackground` 的 `bgModifier` 上）、
      `BlurColors(blendColors = logoBlend)`、`contentBlendMode = DstIn`、`blurRadius = 150f`。
      三档混合色与 KSU `AboutMiuix.kt:189-203` / InstallerX `MiuixAboutPage.kt:420-431` 逐字相同。
      标题 35sp Bold、同 backdrop 同混合色。
      **不要**把图标改回 `textureBlur` / `gradientFilled` / `SrcIn` / ShaderBrush / 自制渐变，
      也不要给图标加 `ColorFilter.tint`：它现在是正常应用图标，跟随渐变是 1.16 及之前的行为。
    - 本机模拟器**必须用 `-gpu host` 启动**（`emulator -avd android16 -gpu host`）：
      此时 `textureBlur` / AGSL 渐进模糊与真机一致，**标题**会真的跟随背景渐变。
      早先用 `-gpu swiftshader_indirect` 时 `textureBlur` 不产出像素，一度在代码里加了
      "软件渲染器就跳过模糊"的判据 —— 那条判据把 `-gpu host` 也误判掉，导致图标/标题退化成纯色、
      顶栏关掉渐进模糊，**已删除**。能力判断一律交给库（`isRuntimeShaderSupported()`），
      不要在业务代码里猜渲染器。
    - 图标外层的 88dp 白底圆角盒是官方结构，不要删成透明底；图标也不再是单色剪影。
    - 入口行**不带前置图标**，描述写在 `ArrowPreference` 的 `summary`（InstallerX 同款）；
      许可只有一个入口，本项目 GPL-3.0 / 第三方 Apache-2.0 / NOTICE 都在同一页分组里，
      不要再拆成两个 Route。

16. **"内容放在玻璃表面上"和"卡片内的自定义内容"各有一个官方槽位，不要再手写内边距/底色。**
    - 玻璃弹层（`GlassBottomSheet` / `GlassDialog`）里的内容组用 **`miuix-glass` 的 `GlassCard`** 包住，
      收尾用 `navigationBarsPadding() + padding(bottom = 16.dp)`。官方
      `component/GlassBottomSheetDemo.kt:46-56` 就是这个结构；三行直接铺在材质上会让文字对比度
      全靠玻璃自己撑，且底部 inset 要手算 `navigationBars + captionBar`（已删）。
    - 卡片里的整块自定义内容（预览画布、结果卡）用 **`Card(insideMargin = PaddingValues(16.dp))`**
      表达内边距（官方 `component/CardSection.kt:43`、`ColorPickerSection.kt:55`），
      不要套 `Box(Modifier.padding(16.dp))`；`GroupCard` 已透传 `insideMargin`。
    - 行式内容（Preference / `BasicComponent`）保持 `insideMargin = 0` —— 行自己带 16dp。

17. **页面转场只映射官方 `NavTransitions` 预设，不自造动画。**
    `ui/BackTransitions.kt` 现在只做 `BackAnimation` → `NavTransitions.MiuixDefault / Modal`
    的映射（1.16 之前自造过 AOSP 缩放 / 经典平移 / 跟随手势缩放三套 `navGraphicsTransition`，已删除）。
    **`BackAnimation.None` 不是"没有动画"**：它只关掉系统级预测性返回
    （`GifApplication` 反射置 `enableOnBackInvokedCallback = false`），
    转场仍然映射到 `MiuixDefault`；不要把它改成 `NavTransitions.None`，那会变成硬切。
    要加新档位，先确认官方 `NavTransitions` 里有对应预设或可直接用 `navGraphicsTransition` 表达；
    曲线、位移比例、被覆盖页处理一律照官方预设，不要手调。`NavTransitions.Expansion` 需要页面
    用 `Modifier.navTransitionSource(route)` 绑定源，本项目没有这种入口，别硬塞进选项。

## 常见改动怎么下手
| 要做的事 | 改哪里 |
| --- | --- |
| 加一个工具 | `ToolCatalog` 加枚举项和图标 → `TaskRunner` 加分支 → `ToolScreen.ParamPanel` 加参数行 |
| 加一项设置 | `SettingsStore` 加字段 → `AppState` 加代理属性（读写联动） → `SettingsScreen` / `ThemeScreen` 加行 |
| 加一个页面 | `Route` 加 object → `App.kt` 的 NavDisplay 加 `entry<Route.X>` → `screens/` 新建文件（列表页直接套 `Os4ListPage`） |
| 加整屏背景 / 固定大标题 | 用 `Os4ListPage` 的 `background` / `largeHeader` / `topBarBackdrop`，不要自建 Scaffold（见第 15 条） |
| 加输入框 | `basic.TextField` **独立一条**，`padding(horizontal = 12.dp).padding(bottom = 12.dp)`；它自己就是一张卡（16dp 圆角 / `secondaryContainer` 底色 / 16dp 内边距），**不要塞进 `GroupCard`**（两层圆角会套在一起、底部会被卡片圆角裁掉） |
| 改配色层次 | 只动 `pageBaseColor()` / `pageColor()` / `cardColor()`，不要在各处散写 `colorScheme.*`（分工见硬约束 2） |
| 加离散选项（2~4 个） | `DropdownRow`（玻璃浮层下拉），不要做"点一下轮换到下一个" |
| 加/改页面转场 | 只在 `ui/BackTransitions.kt` 映射官方 `NavTransitions` 预设（见第 17 条），不要自写 `navGraphicsTransition` |
| 加弹层 | 页面级弹层传给 `Os4ListPage(pageOverlay = ...)`（Scaffold 内、录制层外，玻璃版可用，见第 14 条）；`GifApp` 自己那层只能用 `WindowDialog` |
| 加一个第三方依赖 / 改许可 | `ui/LicenseCatalog.kt` 的 `thirdPartyLibraries` 补一行；正文放 `assets/licenses/`。不要新开 Route，`licenseEntries` 的下标就是 `Route.License(index)` |

## 文案与对外内容

界面上和对外发布的内容都用普通开发者的写法，不要写成产品宣传稿。具体：

1. **副标题只放标题没说的事。** 「水平镜像 / 左右翻转」这种同义复述直接不传 `summary`
   （`SwitchRow` 的 summary 可空）。没有增量信息就不要为了"显得丰富"加一行。
2. **错误提示要说清"发生了什么 + 下一步"。** 「无法读取该视频，换一个文件试试」是合格写法，
   「读取失败」不合格。涉及删除、覆盖、权限的提示必须保留完整说明。
3. **同一功能在不同页面叫法一致。** 例如"保存到相册"「生成」页与作品面板同名；
   Monet 取色统一叫「动态取色」（不叫"自定义颜色"，那不是自定义）。
4. **不用空泛宣传词**：智能、高效、便捷、一站式、全方位、轻松实现。
5. **CHANGELOG / Release / README 只写实际改动**：新增什么、调整什么、修复什么。
   不写背景介绍、不写口号、不写"进一步提升稳定性"这种没有具体内容的话。
   技术细节进 `docs/`，对外内容一句话能说清就一句话。
6. **README 里的数字与清单要跟代码同步**（硬约束条数、依赖列表、已删功能）。过期的介绍比没有更糟。

## 判定基准（IMPORTANT）

**"像不像 OS4 / 是不是 MIUIX 原生写法"只有一个基准：MIUIX 官方源码 + 官方 example 的编译产物。**

- 需要视觉真值时，直接编译官方 example：`./gradlew :example:android:assembleDebug`（在 `../miuix` 里），
  装机对照；源码依据用 `miuix/example/shared` 与 `miuix/docs/demo`。
- **不要拿第三方 App 当标准**（包括上一轮参考过的 Glacier 等下游项目）：它们只是"别人怎么组合"，
  可能本身就是错的。之前从 Glacier 抄来的脚注行、24dp 行图标都已按 MIUIX 改回/删除。
- 组件默认值、尺寸、动画一律从 MIUIX 源码取；库里没有明确证据的，按官方 example 的调用点取。

## 产物与版本约定

- 版本号在 `build.gradle.kts` 的 `versionCode` / `versionName`
- release 使用 **debug 签名**，只为方便装机试用；正式分发必须换 keystore
- debug 包约 45MB（未混淆），release 约 3.3MB
- 改完 UI 要跑一遍「静态 / Monet × 明 / 暗」四种组合，只看一种会漏掉配色塌陷

## 构建环境的两个坑

1. 基线是 Miuix **`beb68883`**（= `v0.9.5-rc08` + 1 个提交，2026-12-30，
   `fix(basic): Add squircle clip to TabRow (#564)`），相对上一轮 `2cbbe810`（`v0.9.5-rc07` + 4）
   走了 13 个提交；逐项差异见 `docs/miuix-baseline-2cbbe810-to-beb68883-diff.md`。
   更早的 `2cbbe810`（见 `docs/miuix-baseline-11f6898c-to-2cbbe810-diff.md`）、
   `11f6898c`（见 `docs/miuix-baseline-02da3840-to-11f6898c-diff.md`）、
   `02da3840`（见 `docs/miuix-baseline-e7c108ee-to-02da3840-diff.md`）、
   `e7c108ee`（见 `docs/miuix-baseline-3c560868-to-e7c108ee-diff.md`）、
   `3c560868`（见 `docs/miuix-baseline-b00169ba-to-3c560868-diff.md`）、
   `b00169ba`、`3526cfe2`（= `v0.9.5-beta03`）、`f3829d3d`（见 `docs/os4-round12-audit.md`）、
   `3177a684`（见 `docs/miuix-baseline-3177a684-to-5ff41ba9-diff.md`），升级前定制面清单见
   `docs/upgrade-prep-customization-inventory.md`。
   **`beb68883` 这一轮工具链零变化**（AGP 9.5.3 / Kotlin 2.5.0 / Compose Multiplatform 1.13.0 /
   compileSdk 37.2 / Gradle 9.9.4 全部不变）。KGP / `org.jetbrains.kotlin.plugin.compose` /
   `org.jetbrains.compose` 以及 `compose.runtime|foundation|ui` 这几处版本号必须**一起改**，
   漏一处会在编译器插件阶段报 "Compose compiler 与 runtime 版本不匹配"。
   升级前先看上游 `GlassTopAppBar` / `GlassNavigationBar` / `GlassBottomSheet` 的默认值有没有变 ——
   这几处我们**故意**不传参数、吃默认值，上游一改观感就跟着变。
   `beb68883` 这一轮的观感/API 变化都已在 `docs/os4-round14-audit.md` 对账：
   - **玻璃着色器合并与特化**（`5f9d8ace` / `db780fdf` / `48795841` / `b87a3499` / `41c85734`）：
     新增内部 `GlassColorBlend`，删除 `GlassShader` / `GlassUniforms`；公开新增
     `RenderEffect.chainWith`。内置材质自动生效；本项目不传 `material`，无调用点改动。
   - **玻璃底栏/侧栏徽标保圆**（`cc064acc`）：本项目导航项不带 `badge`，未使用 `Badge`，无改动。
   - **squircle 缓存与文档**（`40b062d8` / `3834c4f7` / `f68fd9fb` / `beb68883`）：API 未变，
     `LocalSquircleEnabled` 默认 `true`；`TabRow` 加 squircle 裁剪（未使用）。本轮补「平滑圆角」
     独立开关并在根部下发 `LocalSquircleEnabled`（与玻璃开关分开持久化，符合 miuix-skills `theme.md`）。
   - **玻璃下拉快速连点修复**（`ad63f881`）：`GlassDropdownPreference` 等自动生效。
   - **弹层内容 / IME 修复**（`9584eaf5` / `14a5fe7c`）：`MiuixPopupUtils` 用 `movableContentOf`
     延迟插入内容、只在关闭有焦点的对话框时隐藏 IME；自动生效。
   - **没有破坏性 API 变更**：切到 `beb68883` 后未改源码即编译通过。
   上一轮 `2cbbe810` 的对账记录（保留）：
   - **符号图标名称归一化**（`45e8c6bc`）：`Album1` → `SmartAlbum`、`Album2` → `Album`、`Close1` → `Close` 等。
     本项目只命中 `ToolCatalog.kt` 的 `Album1`，已改为 `SmartAlbum`（同一图形）；其余用到的符号名未变。
   - **新增 `TextFieldPreference`**（`bc8c16f1`）：单行「标题 + 右对齐输入」偏好行。本项目的字幕输入是
     多行 `TextField`（GIF 字幕按行绘制），不适用，继续用官方 `TextField` + 独立卡片摆法。
   - **`GlassBottomSheet` 静止头部上下文**（`fafcda2e` / `bd59d5be`）：`progressiveBlur = false` 时
     头部 `GlassIconButton` 不再显示玻璃材质；progress scrim 改取 `surfaceContainer`。本项目面板
     没有头部动作按钮，照旧吃默认，无改动。
   - **玻璃 / 模糊 / squircle 性能优化**（`abf5e6d5`、`7dd643f7`、`4e515834`、`9d4a4042`、`4129aef7`、
     `4297de6d`、`b6fe0599`、`3552609e`、`332b4480`、`b461048b`、`c169fe86`、`b4d4fc0a`、`fefae382`、
     `3072499a`）：API 未变；`GlassTopAppBarDefaults.ProgressiveBlurRadius` 32dp → 20dp、新增
     `ProgressiveBlurOverhang = 18dp`。调用方没有写死这两个值。
   - **导航中断吸附与弹层退场触摸**（`0897f512` / `73b8e854`）：修复类提交，调用点无需改动。
   - **`NumberPicker` 拖动/惯性释放发出数值变化**（`c27bc93b`）：本项目未使用。
   - `GlassTopAppBar` / `GlassNavigationBar` / `GlassBottomSheet` 的 `material` / `fill` / `stroke` /
     `buttonShadow` 等官方默认材质照旧不传。
   历史上踩过的默认值漂移（`e7c108ee` / `b461048b`）：`BandOverhang` 36dp → 10dp、`ProgressiveBlurRadius`
   80dp → 32dp → 20dp、渐进曲线改线性；`GlassBottomSheet` 的 `progressiveBlur` 默认变 false。
   底栏高度不再由我们复刻库内的 `floatingMargin` 公式（那条镜像已随 1.16 的
   `Scaffold.bottomBar` 结构删除，rc04 又删掉了手写 bottom inset）；
   若将来又要在槽位外画导航，先想清楚这条公式怎么来。
   **从 0.9.5-beta01 起上游把 `compileSdk` 提到 37.2**，下游必须同步：
   `compileSdk { version = release(37) { minorApiLevel = 2 } }`，否则 AGP 配置期直接拒绝
   （`requires ... compile against version 37.2 or later`）。`targetSdk` 可以继续停在 36。
   **模块清单也变了**：`miuix-glass-icons` 与 `miuix-icons` 被删除，新增 `miuix-icons-symbol`
   与 `miuix-window`。依赖里还写着旧模块名会在配置期报
   "Could not find top.yukonga.miuix.kmp:miuix-glass-icons"，看着像没同步源码，其实是模块没了。
   **还要同步 AGP 版本。** composite build 里宿主与 `../miuix` 是两个独立构建，
   但 AGP 只允许全构建一个版本：上游 `gradle/libs.versions.toml` 的 `agp` 一变，
   `build.gradle.kts` 不同步就会在依赖解析期失败
   （`Using multiple versions of the Android Gradle plugin (9.5.2, 9.5.1) in the same build is not allowed`，
   报错落在 `:debugCompileClasspath` 上，看着像依赖坏了，其实只是版本没对齐）。
   0.9.5-beta03 把上游 AGP 从 9.5.1 提到了 9.5.2，`3526cfe2` 那一轮就是这么对齐的。
   **`3526cfe2` 还删掉了 `GlassTopAppBar` 的 `visualContentOffset` 参数**，并把顶栏 band 的透明度
   驱动源从 `maskProgress` 换成 `scrollBehavior.state.collapsedFraction`（渐进模糊沿用 `bandActive`）。
   本项目前者没用到（零改动），后者吃默认值 —— 于是折叠/滚动时 band 的浓淡会更贴合折叠进度。
   这是**观感变化**，升级后要真机看一眼，别当成回归。
   **`b00169ba` 这一轮改了顶栏渐进模糊带的高度算法**（取 `max(顶栏实际高度, 状态栏+折叠高度+底栏内容)`
   再加 `gradientOverhang`），并新增 `miuix-glass` 的 `GlassCard`、`DialogMotion.Glass`；
   `GlassBottomSheet` 去掉了底边描边、无标题时不再占头部空间、`insideMargin` 默认从 (24,0) 收成 (12,0)。
   本项目用到的部分：底部操作面板（有标题，行内边距变宽 12dp）、删除确认框（进出的弹簧换成官方
   HyperOS 预设）、顶栏（band 高度算法）。**升级后要真机看一眼玻璃带厚度与弹层动效。**
   **`3c560868`（beta04）这一轮**：官方 `GlassCard` 被用到页面内容卡（关于页）、
   `DialogMotion` / `SheetMotion` 全面对齐 HyperOS、`Switch` 拖拽与 `Slider` 点击定位重写、
   `miuix-blur` 特化 1D 着色器（观感不变、开销下降）、玻璃图标两处改名。
   **同一轮官方 `utils/AdaptiveUtils.kt` 删掉了 `LocalContainerSize`**，改回
   `LocalWindowInfo.current.containerSize` + `computedStateOf` —— 本项目 1.14 自造的那层注入
   已跟着删除，不要再加回来（`docs/miuix-baseline-b00169ba-to-3c560868-diff.md` §3）。
   composite build 换基线后若报
   `The given file ... is located outside the root directory ...bundleLibRuntimeToDirAndroidMain`，
   是 `../miuix/*/build` 里残留了旧基线的 class，删掉这些 `build/` 目录即可（不是代码问题）。
   每轮升级的差异与结论见 `docs/os4-round*-audit.md`。
2. Miuix 的 `miuix-glass` / `miuix-icons-symbol` 没有发布到 Maven Central，只能源码引入；
   且它的 `build-logic` 在配置阶段调 git，composite build 下必须补 `workingDir = rootDir`。
   `scripts/setup-miuix.sh` 会把这两件事都做掉。
   脚本的基线校验分两级：先认 `PINNED_REF`（commit 对象在就连 HEAD 一起比）；
   受限网络下本机没有该 commit 时（例如基线是用 release tarball 落地的），
   退一步比 `PINNED_TREE`（上游该提交的 git tree 哈希）—— tree 相同即"代码就是这一版"。
   **不要**再退回 `fetch 失败也 checkout main`：本地 `main` 可能是半年前的，
   源码会被静默退回到 beta03 而脚本还打印"已退回到上游 main"（这轮真踩到了）。
3. **带输入框的页面不要再自己加 `imePadding()`**：`Os4ListPage` 的 Scaffold 已经挂了
   （官方 `ComponentPage.kt:148` 同款），edge-to-edge 下 `adjustResize` 不会缩窗口。
   有底栏的页面，底栏高度要做成**真实布局内边距**（`LazyColumn(modifier = Modifier.padding(bottom = barHeight))`
   + `pageContentPadding(barReserved = barHeight)`），否则列表视口一直延伸到屏幕底，
   输入框获得焦点时框架会把它滚到**底栏背后**。
   再叠加两件官方能力：`LocalBringIntoViewSpec` 告诉框架"可视下边界要扣掉底栏"、
   `Modifier.bringIntoViewRequester` 把请求打在**整个输入框外层**（`TextField` 自己只请求文本行）。
   **不要自己写 `scrollBy` 循环补差量**（写过，已删除）：那是重复实现框架已有的能力，上游一升级就失真。
   `TextFieldState` 必须建在**页面级**，不要建在 LazyColumn 的 item 里：item 被回收后
   `remember` 会重建，刚输入还没同步回表单的内容会丢。
4. 在受限网络下 `git push` 可能报 `CONNECT tunnel failed` / `Empty reply from server`，
   而 `api.github.com` 仍然可用（`gh api` 能通）。必要时走 REST API 推送：
   对每个待推提交，用 `git show <sha>:<path>` 取内容 → `POST /git/blobs`（base64）→
   `POST /git/trees`（`base_tree` = 远端当前 tree）→ `POST /git/commits`（parent = 远端当前 head）→
   最后 `PATCH /git/refs/heads/main`。**远端与本地 commit SHA 会不同源**（tree 相同、SHA 不同），
   网络恢复后本地要先 `git fetch` 再 `git reset --hard origin/main` 才不会撞 non-fast-forward。
   1.6 的发布就是这么推的：本地 `b055db7` ↔ 远端 `a43e6029`。
   **走 API 上传 Release 资产时必须二进制直传**（`Content-Type: application/vnd.android.package-archive`，
   body 就是 APK 字节）。手搓 `multipart/form-data` 会被 GitHub 原样存成资产（开头是边界串 `----wb…`
   而不是 `PK`），下载下来根本装不上。上传完**必须下载回来比一次 SHA**。
