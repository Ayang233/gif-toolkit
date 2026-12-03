package com.ayang.giftoolkit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 一个页面自己的玻璃作用域。
 *
 * **硬约束**：这里提供的 [contentBackdrop] 只能用来给「画在录制层外面」的顶栏/底栏采样。
 * 玻璃容器必须是录制层的**兄弟节点**，一旦成为子节点就会采样到自己，
 * libhwui 的 `RenderNode::prepareTreeImpl` 原生栈溢出直接闪退（AGENTS.md 第 1 条）。
 * 所以页面结构必须是：
 *
 * ```
 * Scaffold(topBar = { GlassTopAppBar(backdrop = contentBackdrop) }) { padding ->
 *     Box(Modifier.contentBackdropModifier) { ...滚动内容... }
 * }
 * ```
 */
@Stable
class GlassScope internal constructor(
    val enabled: Boolean,
    val contentBackdrop: LayerBackdrop?,
) {
    /** 加在「要被采样的内容」上的录制层。 */
    val contentBackdropModifier: Modifier
        get() = if (enabled && contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier
}

/**
 * 页面正文录制层，供**页面内弹层**（下拉）采样。
 *
 * 官方 `GlassPage.kt:447` 给 `GlassDropdownPreference` 传的就是整页的 `backdrop`，
 * 不是卡片自己的局部层 —— 这是本轮改掉的一处偏差。
 *
 * 为什么必须用整页而不是卡片局部层：卡内弹层会**伸出卡片边界**，局部录制层没有那部分像素，
 * 采样到边界之外就只剩一圈材质、没有背景模糊。实测「预测性返回动画」那张单行卡片
 * （卡片只有 ~56dp 高，弹层有 5 项）弹层下半截明显发灰、能看出一条横向硬边；
 * 而「主题模式」那张三行卡片高得多，弹层基本落在卡片里，所以看起来是正常的 ——
 * 两个菜单的「不一致」就是这么来的，不是它们用了不同组件。
 *
 * 坐标不是问题：库内部用 `layerCoordinates.localPositionOf(...)`（`LayerBackdrop.kt:81`）
 * 换算，跨容器是精确的。早期那次的脏斑是录制层**没垫底色**（`rememberPageBackdrop` 已补上
 * `drawRect(pageColor())`），与容器层级无关。
 *
 * **不能**把录制层做进弹层宿主里：弹层由 Scaffold 的 popup 层绘制，是 `ContentBackdropBox` 的
 * 兄弟节点；一旦录制层包含弹层就会采样到自己 → libhwui 原生栈溢出（AGENTS.md 第 1 条）。
 */
val LocalPageBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * 一级页（Pager 之外）的录制层，**弹层的采样源**。
 *
 * 与 [LocalPageBackdrop] 的差别只有一处，但很关键：它录在 Pager 外面，所以它的窗口坐标是
 * 真实的屏幕坐标（x 从 0 开始）。
 *
 * 为什么弹层不能用页面里那一层：`HorizontalPager` 的每一页是按页宽错位摆的，
 * 页面内录制层上报的窗口坐标是"槽位坐标"——第 2 个 tab 报 x = 1080（实测），
 * 而弹层（由最外层 Scaffold 的弹层宿主绘制）上报的是真实坐标 (0, y)。
 * 两者相减正好差一整页宽，采样区间整块落在录制区之外，玻璃只剩材质、背景一点也采不到。
 * 换了这一层以后 offset 变成 (0, y)，采样才落在屏幕上的真实位置。
 *
 * 二级页没有 Pager，页面自己那一层的坐标就是真实坐标，所以那边继续用 [LocalPageBackdrop]。
 */
val LocalRootBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * 页面级录制层：先铺一层页面底色，再录内容。
 *
 * **必须垫底色**：裸的 `rememberLayerBackdrop()` 只录内容，卡片之间的空隙、列表 padding 区
 * 都是透明的；玻璃采样并模糊后，这些位置仍然是透明 —— 于是顶上那条带上内容原样透出来
 * （看着像"糊影/重影"），而不是被糊成一层柔和的底色。
 *
 * v0.9.5-rc04 起库直接提供了这件事：`rememberLayerBackdrop(backgroundColor = …)` 会在
 * 录制时先 `drawRect(背景色)` 再画内容，**且保持单趟录制**（`onDrawUnderlay` 那条路径能复用
 * 同一次录制的图层）。所以这里不再手写 `{ drawRect(surfaceColor); drawContent() }` ——
 * 那是上一版唯一的"自己拼录制流程"，自定义 `onDraw` 会绕过库的单趟优化。
 * 官方 `utils/PageUtils.kt:322` 的 `rememberBlurBackdrop()` 现在就是这一行。
 *
 * 底色用页面**真实**底色 [pageBaseColor]（= `MiuixTheme.colorScheme.surface`）：
 * 玻璃在没有内容可采的地方只能看到这层垫色，垫色与页面不一致就会显出一块色差方块。
 */
@Composable
fun rememberPageBackdrop(opaqueBase: Boolean = true): LayerBackdrop =
    rememberLayerBackdrop(
        // opaqueBase = false 只给「背景本身不透明」的页面用（目前只有关于页：
        // 它背后是一整块动态渐变，录制层再垫一层页面色会把渐变整块盖掉）。
        // `backgroundColor` 由库通过 rememberUpdatedState 读取，AMOLED 切换会即时跟随。
        backgroundColor = if (opaqueBase) pageBaseColor() else Color.Unspecified,
    )

/**
 * @param opaqueBase 录制层是否先垫一层页面底色。默认 true；只有背景自己已经铺满不透明像素的
 *   页面（关于页的渐变）才传 false —— 垫了会把背景盖住。
 */
@Composable
fun rememberGlassScope(
    enabled: Boolean = LocalGlassEnabled.current,
    opaqueBase: Boolean = true,
): GlassScope {
    // 无论开不开都建一个实例：创建本身只是分配对象，
    // 真正花 GPU 的是 layerBackdrop 这个 Modifier，只在 enabled 时才挂上去。
    val backdrop = rememberPageBackdrop(opaqueBase)
    return remember(enabled, backdrop) { GlassScope(enabled, backdrop) }
}

/**
 * 页面顶栏：玻璃可用时用 [GlassTopAppBar]，否则退回普通 [TopAppBar]。
 *
 * 颜色与间距都交给 Miuix 自己的两套实现，调用方不要再叠 padding，
 * 否则玻璃的 band 会和标题错位（大标题折叠动画按顶栏自身高度计算）。
 */
/**
 * 页面顶栏。
 *
 * 返回键统一走 [onBack]，不再让每个页面自己写一个 `IconButton` —— 玻璃档下要包成
 * [GlassIconButton] 才能拿到 OS4 那种「图标浮在小玻璃胶囊里」的观感，
 * 而它的大小/材质/投影全都从 `LocalGlassTopAppBarContext` 继承，
 * 页面里手写一个裸 `IconButton` 是拿不到这些的（这也是之前顶栏不像 OS4 的原因之一）。
 */
@Composable
fun PageTopBar(
    title: String,
    glass: GlassScope,
    isScrolled: Boolean,
    onBack: (() -> Unit)? = null,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior? = null,
    largeTitle: String = title,
    subtitle: String = "",
    /**
     * 大标题是否可展开。
     *
     * 宽屏下必须传 `false`：平板/横屏的顶栏是「居中窄标题」，没有大标题这一档
     * （官方 `AdaptiveTopAppBar` 传的就是 `expandable = !isWideScreen`）。
     * 手机上传 `true`，于是「滚动 → 大标题收起成小标题」这套折叠动画照常工作。
     */
    expandable: Boolean = true,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    /**
     * 标题透明度的覆盖值。
     *
     * 默认吃 [LocalTopBarTitleAlpha]（宽屏折叠胶囊让标题淡出）。关于页要另接一套：
     * 官方那边的标题透明度跟着**页面滚动进度**走，首屏干脆不显示标题。
     * 传 `null` 就用默认那一套。
     */
    titleAlpha: (() -> Float)? = null,
    /**
     * **非玻璃档**的顶栏底色。默认吃 `TopAppBar` 的默认值（`surface`，不透明）。
     *
     * 只有"背景自己铺满不透明像素"的页面要传别的值 —— 目前只有关于页：
     * 它背后是整块动态渐变，非玻璃档下不透明的白条会把渐变从顶部切断
     * （`docs/os4-round10-audit.md` §3.5）。参考项目写的是"滚动到顶栏收起后才是实色"，
     * 所以那边传 `if (collapsed) surface else Transparent`。
     *
     * 玻璃档不看这个参数：它的背景带由库按滚动进度自己上色。
     */
    background: Color? = null,
    /**
     * 顶栏玻璃的采样源，默认是页面正文录制层（[GlassScope.contentBackdrop]）。
     *
     * **只有"正文录制层在某些状态下覆盖不到顶栏区域"的页面需要覆盖它** —— 目前只有关于页：
     * 它的正文录制层刻意不垫底色（渐变在页面根部，垫了会盖住），首屏顶栏那块区域是透明的；
     * 而它的渐变层在列表滚到底后又整体淡出。两层各缺一段时间，所以关于页传的是
     * `rememberCombinedBackdrop(渐变层, 正文层)` —— 任何时刻至少一层有真实像素。
     *
     * 采到空像素的后果很直接：`progressiveTextureBlur` 贴图全透明，顶栏会画成一条边缘生硬的
     * 深色带，返回键的玻璃胶囊会变成一小块错位色斑（真机截图见 `_archive/round11/`）。
     */
    backdrop: Backdrop? = null,
) {
    // 返回键照官方 `component/BackNavigationIcon.kt` 逐行写：
    // 玻璃档用 `Symbol.ChevronBackward` + 28dp + GlassIconButton，
    // 非玻璃档用 `Symbol.Back` + 24dp + IconButton，两档各给一个图标色
    // （玻璃 onSurface / 非玻璃 onBackground）。
    // v0.9.5-rc03 起官方把 Glass/extended 两族图标合并成可变符号图标，这条写法原样保留，
    // 只是取图方式从 `imageVector = MiuixIcons.Glass.X` 换成 `painter = rememberSymbolPainter(...)`。
    val layoutDirection = LocalLayoutDirection.current
    val backIcon: @Composable () -> Unit = {
        if (onBack != null) {
            val glassIcon: @Composable () -> Unit = {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                    contentDescription = "返回",
                    modifier = Modifier
                        .size(IconSizes.Action)
                        .graphicsLayer {
                            // RTL 下箭头要跟着反向（官方同款处理）
                            if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                        },
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            if (glass.enabled) {
                GlassIconButton(onClick = onBack) { glassIcon() }
            } else {
                IconButton(onClick = onBack) {
                    // 非玻璃档的图标色也要显式给：官方 `BackNavigationIcon.kt` 两档各给一个
                    // （玻璃 onSurface / 非玻璃 onBackground），不吃 LocalContentColor ——
                    // 顶栏 slot 里的 LocalContentColor 是标题色（onSurface），
                    // 不写就会和标题同色，而不是官方那个"比标题深一档"的图标色。
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                        contentDescription = "返回",
                        modifier = Modifier
                            .size(IconSizes.Row)
                            .graphicsLayer {
                                if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                            },
                        tint = MiuixTheme.colorScheme.onBackground,
                    )
                }
            }
        } else {
            navigationIcon()
        }
    }
    // 宽屏折叠态：标题让位给顶部胶囊（官方 LocalTopAppBarTitleAlpha 同款机制）。
    // 关于页传自己的实现（跟滚动进度走），其余页面用默认。
    val effectiveTitleAlpha = titleAlpha ?: LocalTopBarTitleAlpha.current
    // 宽屏展开态：顶栏内容也要跟页面内容一起让位，标题才会居中在「卡片所在的那块区域」里。
    // 官方 `GlassPage.kt:334` 给 `contentModifier` 挂 `appPageTopBarInsets()` 就是这件事。
    // 玻璃档只挪前景、不挪背景带（`contentModifier` 的语义），状态栏下那层模糊仍然满宽；
    // 非玻璃档没有 contentModifier，只能整个条一起挪。
    // 量测期读取（railStartInset 内部 layout），侧栏展开动画期间不重组。
    val contentInset: Modifier = Modifier.railStartInset()
    if (glass.enabled) {
        // 渐变带画笔必须**显式**传：默认值取 `MiuixTheme.colorScheme.surface`，
        // 而本项目 AMOLED + 深色把页面压成纯黑、surface 仍是 #131316/#000000 档，
        // 用默认值画出来的带子会在纯黑页面上显出一条比页面亮的色带（AGENTS 第 2 条）。
        //
        // `GlassTopAppBar` 内部（`GlassTopAppBar.kt:404-480`）是二选一：
        //   progressiveBlur && backdrop != null → 走 progressiveTextureBlur（AGSL 运行时着色器）
        //   否则                                → 走 bandBrush 渐变（零 AGSL）
        // 而 `bandBrush` 的类型决定走哪条绘制路径：传 `TopAppBarBandBrush`（bandBrush() 的返回值）
        // 时库会用 `TopAppBarFadeBrush`，渐变高度 = bandOverhang + 12dp，尾部是 17 段平滑衰减，
        // **这才是"看不到边界"的关键**；传其它 Brush 就退化成 `background(brush)` 的拉伸平涂。
        //
        // 所以哪怕当前走了 progressive 分支，也要把 bandBrush 备好：
        // AGSL 在个别 GPU 上编译失败是**静默**的（图层不产出内容，不抛异常），
        // 那时库会落回这条分支，画笔不对就会露出生硬的矩形边。
        // `bandOverhang` / `backgroundAlpha` 不再显式传，直接吃库的默认值
        // （`BandOverhang` 常量 / `{ 1f }`）—— 之前把这两个默认值抄进了调用点，上游一改就脱节。
        val bandColor = pageBaseColor()
        val bandBrush = remember(bandColor) { GlassTopAppBarDefaults.bandBrush(bandColor) }
        GlassTopAppBar(
            title = title,
            isContentScrolled = isScrolled,
            expandable = expandable,
            // 渐进模糊（AGSL）走库自己的能力判断：`GlassTopAppBar` 内部用
            // `isRuntimeShaderSupported()` 决定要不要用 progressiveTextureBlur，
            // 不支持时自动落回 bandBrush 渐变带（两条都是同一个组件的官方绘制路径）。
            // 默认开启，与官方 example 的 `appState.enableBlur = true` 同义 ——
            // 0.9.5-beta02 的性能优化就是冲着这条管线来的（2x bridge / 着色器特化 /
            // cascade[0] 复用 / NoiseDither 折进最终 pass）。
            // 这里**不再**自己判断渲染器 —— 之前用 `Build.HARDWARE` 里的 ranchu/goldfish
            // 当"软件渲染"判据，结果 `-gpu host` 的硬件加速模拟器也被误判，
            // 连真机级的模糊都被关掉了。
            progressiveBlur = true,
            backdrop = backdrop ?: glass.contentBackdrop,
            contentModifier = contentInset,
            largeTitle = largeTitle,
            subtitle = subtitle,
            scrollBehavior = scrollBehavior,
            // 不传 style，吃 `GlassDefaults.Style`（= CommonMediumRegularLowLight），
            // 与官方 `AdaptiveTopAppBar` 一致 —— 它也不按明暗分档。
            // 之前用 `GlassDefaults.style(isDark)`，深色下取的是 CommonMediumRegularDark，
            // 玻璃厚度/高光与官方不同；明暗由材质内部的 `isDarkTheme()` 处理，不需要调用方判断。
            // 背景带与标题的透明度乘子吃库的默认值（`{ 1f }`），不再显式传。
            bandBrush = bandBrush,
            navigationIcon = backIcon,
            actions = actions,
            // 绘制期读取，折叠动画期间不重组。
            titleAlpha = effectiveTitleAlpha,
            centerObstructionStart = LocalTopAppBarCenterObstructionStart.current(),
        )
    } else {
        TopAppBar(
            title = title,
            modifier = contentInset,
            // 非玻璃档的底色同样只用 `pageBaseColor()`：这里以前写的是 `colorScheme.surface`，
            // 在「AMOLED + 动态取色 + 深色」下 surface(#131316) 与页面(#000000) 不同值，
            // 滚动后顶栏就是一条比页面亮 19/255 的实色带（实测见 docs/os4-round12-audit.md §8）。
            color = background ?: pageBaseColor(),
            expandable = expandable,
            largeTitle = largeTitle,
            largeTitleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = effectiveTitleAlpha()),
            titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = effectiveTitleAlpha()),
            subtitle = subtitle,
            scrollBehavior = scrollBehavior,
            navigationIcon = backIcon,
            actions = actions,
            // 两档顶栏都吃同一个绕行偏移：折叠态顶部胶囊不该压住居中标题（官方同款参数）。
            centerObstructionStart = LocalTopAppBarCenterObstructionStart.current(),
        )
    }
}

/**
 * 包住页面正文的录制层。
 *
 * 用 Box 而不是给 LazyColumn 加 Modifier：懒列表的 item 在滚动时才会被组合，
 * 录制层挂在列表上会在滑动过程中反复重建渲染节点。
 */
@Composable
fun ContentBackdropBox(
    glass: GlassScope,
    content: @Composable () -> Unit,
) {
    val backdrop = glass.contentBackdrop.takeIf { glass.enabled }
    // 页面内弹层（下拉）采样同一个录制层：官方 GlassPage 也是给弹层传整页 backdrop。
    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Box(Modifier.fillMaxSize().then(glass.contentBackdropModifier)) { content() }
    }
}
