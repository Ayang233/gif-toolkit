package com.ayang.giftoolkit.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/**
 * 横向系统安全区（挖孔、侧边系统栏），与页面 Scaffold 的 `contentWindowInsets` 同一套来源：
 * `systemBars ∪ displayCutout`。
 *
 * 横屏时挖孔落在起始边（本机 128px = 64dp）。Scaffold 的 `innerPadding` 已经带了这段，
 * 但**不在 Scaffold 内容槽位里**的控件（底部主操作条、页面根部自绘列表）拿不到 `innerPadding`，
 * 只能自己取一次。抽出来是为了让全项目对"横向安全区"只有一个定义。
 *
 * 屏幕圆角不要在这里再算一遍 —— 直接用库的 `rememberNavSystemCornerRadius()`
 * （`top.yukonga.miuix.kmp.nav.core`，官方 example `AppContent.kt:267` 同款）。
 */
@Composable
fun rememberHorizontalSafeInsets(): PaddingValues =
    WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()

/**
 * 底部系统安全区：`navigationBars` / `displayCutout` / `captionBar` 三者的较大值。
 *
 * 三个来源与官方 `internal/NavigationBarInsets.kt` 的 `rememberNavigationBarBottomInset()`
 * 一致（v0.9.5-rc06 起把 `displayCutout` 也并进来，本函数跟着补齐 —— 横屏挖孔落在底边时
 * 只有算它才不会压住底部按钮；`captionBar` 的进出场由库用 `animateDpAsState` 跟，这里读当前值）。
 *
 * 这里只负责"系统占掉多少"，不定义控件间距：通栏贴底操作条的 `max(24.dp, 安全区 + 8.dp)`
 * 是 `PrimaryActionBar` 自己的公式（见 `Widgets.kt`）；浮动玻璃胶囊的圆角推导间距由库组件
 * 内部按 `max(系统底部嵌入, (R × 0.38).coerceIn(12.dp, 28.dp))` 自己算。
 */
@Composable
fun rememberSystemBottomInset(): Dp = maxOf(
    WindowInsets.navigationBars
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding(),
    WindowInsets.displayCutout
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding(),
    WindowInsets.captionBar
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding(),
)
