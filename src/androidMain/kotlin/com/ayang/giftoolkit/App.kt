package com.ayang.giftoolkit

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.ayang.giftoolkit.data.SettingsStore
import com.ayang.giftoolkit.screens.AboutScreen
import com.ayang.giftoolkit.screens.HomeScreen
import com.ayang.giftoolkit.screens.LibraryScreen
import com.ayang.giftoolkit.screens.LicenseDetailScreen
import com.ayang.giftoolkit.screens.LicensesScreen
import com.ayang.giftoolkit.screens.SettingsScreen
import com.ayang.giftoolkit.screens.ThemeScreen
import com.ayang.giftoolkit.screens.ToolScreen
import com.ayang.giftoolkit.ui.AnimatedMiuixTheme
import com.ayang.giftoolkit.ui.LocalAmoled
import com.ayang.giftoolkit.ui.LocalGlassEnabled
import com.ayang.giftoolkit.ui.LocalPageBottomInset
import com.ayang.giftoolkit.ui.LocalRailInset
import com.ayang.giftoolkit.ui.LocalTopAppBarCenterObstructionStart
import com.ayang.giftoolkit.ui.LocalTopBarTitleAlpha
import com.ayang.giftoolkit.ui.LocalRootBackdrop
import com.ayang.giftoolkit.ui.LocalWideLayout
import com.ayang.giftoolkit.ui.Tool
import com.ayang.giftoolkit.ui.backTransition
import com.ayang.giftoolkit.ui.isGlassSupported
import com.ayang.giftoolkit.ui.isInMultiWindowMode
import com.ayang.giftoolkit.ui.pageBaseColor
import com.ayang.giftoolkit.ui.rememberPageBackdrop
import com.ayang.giftoolkit.ui.rememberWideLayout
import com.ayang.giftoolkit.ui.shouldExpandNavigationRail
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.All
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
fun GifApp() {
    // 不再在根部套 `BoxWithConstraints` 注入 `LocalContainerSize`：
    // 官方 `utils/AdaptiveUtils.kt` 在 0.9.5-beta04 把那一层删了，宽屏判定直接读
    // `LocalWindowInfo.current.containerSize`（见 `ui/Adaptive.kt`）。
    // 这里保留一层函数只是为了让 `App.kt` 的组合入口名字不变，下面是真正的装配。
    GifAppContent()
}

@Composable
private fun GifAppContent() {
    val context = LocalContext.current
    val app = remember(context) { AppState(SettingsStore(context)) }

    val mode = when {
        !app.monetEnabled -> when (app.themeMode) {
            ThemeMode.System -> ColorSchemeMode.System
            ThemeMode.Light -> ColorSchemeMode.Light
            ThemeMode.Dark -> ColorSchemeMode.Dark
        }

        else -> when (app.themeMode) {
            ThemeMode.System -> ColorSchemeMode.MonetSystem
            ThemeMode.Light -> ColorSchemeMode.MonetLight
            ThemeMode.Dark -> ColorSchemeMode.MonetDark
        }
    }
    val controller = remember(mode) { ThemeController(colorSchemeMode = mode) }

    // 玻璃只有一个决策点：用户开关 && 设备能力。
    // Miuix 的能力检测只是版本号判断（SDK>=31），查不出某台 GPU 上模糊会不会翻车，
    // 所以"关掉玻璃"必须一直留给用户当降级手段。
    val glassEnabled = app.glassEnabled && isGlassSupported()

    // 宽屏：≥840dp（或横向 ≥600dp）改用侧边 Rail，底栏让位。
    // 阈值与官方 utils/AdaptiveUtils.kt 一致，保证和生态里其它应用同时切换。
    val wide = rememberWideLayout()

    // 页面栈与一级导航的在场条件在这里就定，供下面的 CompositionLocal 使用。
    val stack: NavBackStack = remember { navBackStackOf(Route.Root) }
    // 一级导航是否在场：只有 Rail 需要这个判据（底栏已经跟着一级页走了，见下）。
    val showPrimaryNav = stack.size <= 1
    // 侧栏展开与否跟官方同一档阈值（≥1200dp 才展开，见 ui/Adaptive.kt 的 shouldExpandNavigationRail）。
    // 手机横屏约 900dp，官方在那里是**折叠成顶部胶囊**（只显示文字），不是左侧面板；
    // 之前写死 `initialExpanded = true` + `showToggle = false`，等于自己造了一套"常驻展开"的规则。
    val expandRail = shouldExpandNavigationRail()
    val railState = rememberGlassNavigationRailState(initialExpanded = expandRail)
    LaunchedEffect(expandRail) { railState.expanded = expandRail }
    val railVisible = wide && showPrimaryNav
    // 内容让位：跟着侧栏的形变进度走（官方 AppContent.kt:219-229 同款式子），
    // 折叠态 progress = 0，页面不需要让出任何宽度。
    // 下发的是**函数**：progress 逐帧变化，这里若解包成 Dp，`LocalRailInset` 的每个消费者
    // （页面内边距、底部主操作条）会在侧栏展开的每一帧重组。读取统一推到量测/绘制期。
    val railInset: () -> Dp = remember(railVisible) {
        if (railVisible) {
            ({
                (GlassNavigationRailDefaults.ExpandedWidth + GlassNavigationRailDefaults.Margin) * railState.progress
            })
        } else {
            ({ 0.dp })
        }
    }

    // 折叠态侧栏是顶部居中胶囊，会盖住顶栏中间那条位置：把它的起始偏移下发，
    // 顶栏用官方 `centerObstructionStart` 让标题绕开（官方 `AppContent.kt:226-232` 同款）。
    val centerObstructionStart = if (
        railVisible && !railState.expanded && railState.collapsedWidth > 0.dp
    ) {
        railState.collapsedStart
    } else {
        Dp.Unspecified
    }

    CompositionLocalProvider(
        LocalGlassEnabled provides glassEnabled,
        // 超圆角开关独立于玻璃开关：miuix-skills `theme.md` 要求「Store blur and smooth
        // corners separately」，并在每个 Compose 根部下发。默认 true，与官方 example 一致；
        // 关掉后库组件、玻璃表面与 squircle modifier 全部退回正圆弧。
        LocalSquircleEnabled provides app.squircleEnabled,
        LocalAmoled provides app.amoledEnabled,
        LocalWideLayout provides wide,
        LocalRailInset provides railInset,
        // 折叠态（顶部居中胶囊）与居中标题抢同一条位置：标题透明度跟着折叠进度走，
        // 官方 `AppContent.kt:208-214` 就是这么接的。二级页没有 Rail，标题恒为 1。
        LocalTopBarTitleAlpha provides { if (railVisible) railState.progress else 1f },
        LocalTopAppBarCenterObstructionStart provides { if (railVisible) centerObstructionStart else Dp.Unspecified },
    ) {
        AnimatedMiuixTheme(controller) {
            val view = LocalView.current

            // 状态栏 / 导航栏图标跟随主题明暗反色：之前窗口主题固定浅色，浅色下图标还是白的，几乎看不见
            val isDarkSurface = MiuixTheme.colorScheme.background.luminance() < 0.5f
            SideEffect {
                val window = (context as? Activity)?.window ?: return@SideEffect
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDarkSurface
                    isAppearanceLightNavigationBars = !isDarkSurface
                }
            }

            // 一级页（三个 tab）共用的录制层：录 **Pager 以外** 的内容，见下面 entry<Route.Root>。
            // 为什么不在这一层录：底栏要跟着一级页一起被二级页盖住（官方底栏就在一级页内部），
            // 所以底栏必须进 NavDisplay；一旦它成为录制层的子节点就会采样到自己 → libhwui 闪退。
            // 把录制层下沉到一级页内部、底栏做它的兄弟，两个条件才同时满足。
            val rootBackdrop = rememberPageBackdrop()

            var tab by rememberSaveable { mutableIntStateOf(0) }
            val scope = rememberCoroutineScope()
            // 三个一级页用 Pager 承载：切 tab 时是连续位移（还能左右滑），
            // 不是原来 Crossfade 那种纯淡入淡出 —— 这是"切页面生硬"的直接原因。
            val pagerState = rememberPagerState(initialPage = tab, pageCount = { 3 })
            // 滑动结束后把 tab 拉回一致；用 settledPage 而不是 currentPage，
            // 否则快速滑动时底栏高亮会在中途页码之间闪。
            LaunchedEffect(pagerState.settledPage) {
                if (tab != pagerState.settledPage) tab = pagerState.settledPage
            }
            val pop: () -> Unit = { stack.removeLastOrNull() }

            // 切 tab：先置高亮，再启动弹簧滚动 —— 指示器与页面同时起步，
            // 用库自己的 springAnimateToPage（stiffness 322.2），不再手写 EaseInOut 曲线。
            val goTab: (Int) -> Unit = { index ->
                tab = index
                scope.launch { pagerState.springAnimateToPage(index) }
            }

            // NavDisplay 的预测性返回只在 stack.size > 1 时启用（源码 enabled = backStack.size > 1），
            // 到栈底就交还给系统 → 直接 finish。这里只接管一件事：栈底时先回第一个 tab。
            //
            // 回到 tab 0 之后**不再拦**（enabled 里带上 tab != 0）：交还给系统，
            // 预测性返回 → Activity finish → 回桌面。官方示例 `MainScreenBackHandler`
            // （AppContent.kt:910）就是这么写的：`isBackEnabled` 带 `selectedPage != 0`，
            // 一级页按返回直接退到桌面，没有二次确认。之前那句「退出 GifToolkit？」确认弹窗
            // 是本项目自己加的拦截，与官方行为不一致，本轮移除（见 docs/os4-round5-audit.md）。
            BackHandler(enabled = stack.size <= 1 && tab != 0) {
                goTab(0)
            }

            // 页面底色见 ui/Widgets.kt 的 pageBaseColor()：卡片是 surfaceContainer，
            // 页面是 surface，两套配色（Miuix 静态 / Monet）都不同值，层次成立。
            //
            // 这一层 Scaffold 是**弹层宿主**，不负责布局（contentWindowInsets = 0、底色透明）。
            // 官方 `GlassPageHost`（GlassPage.kt:652）就是这层壳：GlassDialog / GlassBottomSheet /
            // GlassDropdownPreference 的 `renderInRootScaffold` 默认为 true，会去找**最外层** Scaffold 的
            // `LocalRootDialogStates` 并由它绘制。没有这层壳时它们退回页面自己的 Scaffold ——
            // 而页面在 HorizontalPager 里，弹层的窗口坐标和页面录制层的坐标会差整整一页宽
            // （实测 offset.x = -1080），玻璃采样落在录制区之外，面板只剩材质、看不到背景。
            //
            // 顺带解决压盖：弹层现在画在最外层，永远在底栏之上，不再需要 `modalOverlayOpen`
            // 那种"开面板就把导航让出去"的状态联动。
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
            ) {
                Box(Modifier.fillMaxSize().background(pageBaseColor())) {
                    // 转场档位来自主题设置；圆角裁剪半径取设备真实屏幕圆角 ——
                    // 用库的 `rememberNavSystemCornerRadius()`（官方 example `AppContent.kt:286` 同款），
                    // 不再自己读 RoundedCorner / framework dimen。
                    // 多窗口下置 0：屏幕圆角是整机几何，套到分屏窗口上会把内容四角切掉一大块。
                    val pageBackground = pageBaseColor()
                    val pageTransition = remember(app.backAnimation) {
                        backTransition(app.backAnimation)
                    }
                    val cornerRadius = if (isInMultiWindowMode()) 0.dp else rememberNavSystemCornerRadius()
                    val navEffects = remember(cornerRadius, pageBackground) {
                        // enableCornerClip / dimAmount 都吃 `NavDisplayEffects` 的默认值，不重复声明。
                        NavDisplayEffects(
                            cornerClipRadius = cornerRadius,
                            backdropColor = pageBackground,
                        )
                    }
                    NavDisplay(
                        backStack = stack,
                        onBack = pop,
                        transition = pageTransition,
                        effects = navEffects,
                    ) {
                        entry<Route.Root> {
                            // 一级页 = Pager + 底栏，结构照官方 `CompactScreenLayout`
                            // （AppContent.kt:685-727）：底栏进 `Scaffold` 的 `bottomBar` 槽位，
                            // 内容（Pager 与它的录制层）在槽位之外的 content 里。
                            //
                            // 这样底栏高度由 Scaffold 自己量、以 `innerPadding` 下发；
                            // 底部留白（nav / caption bar）与横向挖孔全由 `GlassNavigationBar`
                            // 自己的 `defaultWindowInsetsPadding` 处理，我们只给 24dp 横向边距。
                            // 历史上这里复刻过库内的 floatingMargin（`rememberBottomBarClearance`）
                            // 和手写 `layout { offset(-bottom) }`，两套都已删除（见 AGENTS 第 9/12 条）。
                            // 底栏仍然与录制层是**兄弟**节点：它在 bottomBar 槽位、不在录制层里，
                            // 所以不会采样到自己（AGENTS.md 第 1 条）。
                            //
                            // 底栏属于一级页：二级页压栈时它跟着一级页一起被**盖住**，
                            // 没有任何自己的进退场动画（官方实测行为）。
                            Scaffold(
                                containerColor = Color.Transparent,
                                contentWindowInsets = WindowInsets(0),
                                bottomBar = {
                                    if (!wide) {
                                        PageNavigationBar(
                                            items = navItems,
                                            selectedIndex = tab,
                                            onSelect = goTab,
                                            backdrop = rootBackdrop.takeIf { glassEnabled },
                                        )
                                    }
                                },
                            ) { rootPadding ->
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .then(if (glassEnabled) Modifier.layerBackdrop(rootBackdrop) else Modifier),
                                ) {
                                    // 弹层的采样源 = 这一层（Pager 之外、x 从 0 开始）。
                                    // 用页面自己的录制层不行：Pager 的每一页是按页宽错位的，
                                    // 页面内录制层上报的窗口坐标是"槽位坐标"（第 2 页 x = 1080），
                                    // 而弹层上报的是真实坐标 —— 两者相减正好差一页宽，采样全落在外面。
                                    CompositionLocalProvider(
                                        LocalRootBackdrop provides rootBackdrop.takeIf { glassEnabled },
                                        // 一级页正文要给底栏让位：高度就是上面那个 Scaffold 的
                                        // bottomBar 实测值，页面不再自己算。
                                        LocalPageBottomInset provides rootPadding.calculateBottomPadding(),
                                    ) {
                                        // 吸附曲线与手势接管器必须共用**同一个** flingBehavior 实例，
                                        // 否则松手后的吸附和手势识别器算出来的目标页会是两套物理参数。
                                        // 注意 `PagerDefaults.flingBehavior` 本身就是 @Composable（内部已 remember），
                                        // 不能再套一层 remember。
                                        val flingBehavior = PagerDefaults.flingBehavior(
                                            state = pagerState,
                                            snapAnimationSpec = PagerNavigationSpringSpec,
                                        )
                                        HorizontalPager(
                                            state = pagerState,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                // Cross-Axis 接管：官方 example 的 pagerInterceptionMode 默认值就是
                                                // CrossAxis（AppState.kt:34 → 1），只有这条路径才是"首尾页拖不动"。
                                                //
                                                // 为什么原生 Pager 拖得动：MiuixTheme 全局注入了
                                                // `LocalOverscrollFactory = MiuixOverscrollFactory`（MiuixTheme.kt:40），
                                                // 原生 Pager 到边界时被拒的位移会交给 overscroll 工厂做弹性过冲 ——
                                                // 那个"还在动"是过冲动画，不是翻页。CrossAxis 模式下 Pager 自身的
                                                // scrollable 被整个移除（见下面的 userScrollEnabled = false），
                                                // 位移不再经过 overscroll 工厂，边界就是死的。
                                                .pagerGestureOverride(
                                                    pagerState = pagerState,
                                                    flingBehavior = flingBehavior,
                                                    mode = PagerInterceptionMode.CrossAxis,
                                                ),
                                            // 必须关掉：CrossAxis 靠 pagerGestureOverride 装的识别器驱动，
                                            // 两个识别器同时存在会互相抢手势。
                                            userScrollEnabled = false,
                                            // CrossAxis 下垂直滚动与速度交给页面内容自己处理（含跨页时）。
                                            pageNestedScrollConnection = PagerGestureNestedScrollConnection,
                                            verticalAlignment = Alignment.Top,
                                            // 只多留一页：0 会让首次横滑出现白帧（滑入中的页面还没组合），
                                            // 官方给 4 是因为它每页都轻；我们每页挂一个玻璃录制层，
                                            // 多留一页就多一次整屏 GPU 录制，所以取 1 而不是照抄 4。
                                            beyondViewportPageCount = 1,
                                            flingBehavior = flingBehavior,
                                        ) { index ->
                                            when (index) {
                                                0 -> HomeScreen(onOpen = { tool -> stack.add(Route.Tool(tool.id)) })
                                                1 -> LibraryScreen(app = app)
                                                else -> SettingsScreen(
                                                    app = app,
                                                    onOpenTheme = { stack.add(Route.Theme) },
                                                    onOpenAbout = { stack.add(Route.About) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        entry<Route.Tool> { route ->
                            val tool = Tool.fromId(route.id)
                            if (tool != null) {
                                ToolScreen(
                                    tool = tool,
                                    onBack = pop,
                                    onExported = { app.libraryToken++ },
                                )
                            }
                        }
                        entry<Route.Theme> {
                            ThemeScreen(
                                app = app,
                                onBack = pop,
                            )
                        }
                        entry<Route.About> {
                            AboutScreen(
                                onBack = pop,
                                onOpenLicenses = { stack.add(Route.Licenses) },
                            )
                        }
                        entry<Route.Licenses> {
                            LicensesScreen(
                                onBack = pop,
                                onOpen = { index -> stack.add(Route.License(index)) },
                            )
                        }
                        entry<Route.License> { route ->
                            LicenseDetailScreen(index = route.index, onBack = pop)
                        }
                    }

                    // 侧栏必须与一级页的录制层**不是父子**关系：它采样那一层，自己不能在里面，
                    // 否则采样到自己 → libhwui 原生栈溢出闪退。
                    // 它在一级页外面，所以只在栈底（`showPrimaryNav`）挂载；
                    // 二级页按官方以外的约定不显示一级导航（见 docs/os4-round6-audit.md §1.1）。
                    if (railVisible) {
                        GlassNavigationRail(
                            items = navItems,
                            selectedIndex = tab,
                            onSelect = { goTab(it) },
                            backdrop = if (glassEnabled) rootBackdrop else null,
                            // 与底栏同一条规则：选中色吃库默认（Rail 的静态档是 onSurface）。
                            state = railState,
                            // 折叠态就是官方的"顶部居中胶囊"（只显示文字），左侧那个方块按钮
                            // 是库自带的展开/收起入口 —— 交回默认值，不再用 showToggle = false 把它藏起来。
                        )
                    }
                }
            }
        }
    }
}

/**
 * 底栏 / 侧边栏的两组目标。
 *
 * 图标走库内置的可变符号图标（`MiuixIcons.Symbol`）：v0.9.5-rc03 起 `miuix-glass-icons`
 * 与 `miuix-icons` 两个模块被移除，`GlassNavigationItem` 仍吃 `ImageVector`，
 * 所以这里用官方的 `toImageVector()` 转换（官方 `AppContent.kt:215-219` 同款写法）。
 */
private val navItems = listOf(
    GlassNavigationItem(
        icon = MiuixIcons.Symbol.All.toImageVector(),
        label = "工具",
        contentDescription = "工具",
    ),
    GlassNavigationItem(
        // 底栏 / 侧栏是「目的地」入口：按 miuix-skills 的图标规范优先用填充形态
        // （官方 example `AppContent.kt:214-218` 的底栏也是 HomeFill / SettingsFill）。
        // `All` 是四宫格，本身已是实心块，符号集里没有对应的 Fill 变体。
        icon = MiuixIcons.Symbol.FolderFill.toImageVector(),
        label = "作品",
        contentDescription = "作品",
    ),
    GlassNavigationItem(
        icon = MiuixIcons.Symbol.SettingsFill.toImageVector(),
        label = "设置",
        contentDescription = "设置",
    ),
)


/**
 * 一级页底栏容器。
 *
 * 结构照官方 `GlassPage.kt` 的 `bottomBar`：`Box(fillMaxWidth + padding(horizontal = 24.dp),
 * contentAlignment = BottomCenter)` 只给横向 24dp，
 * **底部留白与横向安全区一概不自己算** —— `GlassNavigationBar` 的
 * `defaultWindowInsetsPadding` 默认为 true，内部会：
 * - 底部留白取 `max(navigationBars, displayCutout, captionBar)` 与屏幕圆角推导出的最小间距
 *   `(R × 0.38).coerceIn(12.dp, 28.dp)` 中的较大值（rc06 起；`captionBar` 进出场仍用
 *   `animateDpAsState` 跟随）；
 * - 给自身加 `displayCutout ∪ navigationBars` 的横向 padding（横屏挖孔就在起始边）。
 *
 * 0.9.5-rc04 官方把示例里那段手写 `layout { offset(-bottom) }` + `defaultWindowInsetsPadding = false`
 * 删掉了，本项目跟着删除：那是我们最后一处复刻库内部浮起公式的地方。
 * 也**不要**在调用点再补横向安全区，否则会和库内部那一层叠成双重留白。
 *
 * **宽度要按官方示例限住**（v0.9.5-rc06 起）：`GlassNavigationBar` 根节点是 `fillMaxWidth()`，
 * 不限宽就会在 411dp 竖屏上拉到 363dp，比官方胶囊上限宽出一大截。
 * 官方 `GlassPage.kt` 传 `capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(itemCount)`，
 * 并用 `widthIn(max = …)` 把布局盒也收到同一档。`maxWidth(itemCount)` 是库按项数算的上限
 * （3 项 = 8×2 + 82×3 = 262dp），不要再抄公式里的数字。
 */
@Composable
private fun PageNavigationBar(
    items: List<GlassNavigationItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop?,
) {
    val capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(items.size)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassNavigationBar(
            modifier = Modifier.widthIn(max = capsuleMaxWidth),
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            // 关掉玻璃时由库的 fallback 兜底：仍然是浮起胶囊 + 阴影 + 指示器。
            backdrop = backdrop,
            // 胶囊宽上限同样吃官方公式：不给就会铺满整个布局盒。
            capsuleMaxWidth = capsuleMaxWidth,
        )
    }
}
