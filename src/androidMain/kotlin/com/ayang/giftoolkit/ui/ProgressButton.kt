// 移植自 compose-miuix-ui 生态的 ProgressButton（InstallerX Revived
// `ui/page/miuix/widgets/ProgressButton.kt`，该文件头部声明 Apache-2.0，
// 版权归 compose-miuix-ui contributors）。本工程整体为 GPL-3.0，与 Apache-2.0 兼容。
//
// 本轮（0.9.5-beta02 基线）改动：容器从 `Surface(shape = RoundedCornerShape(...))`
// 换成官方 `Button` 本体的写法 —— `squircleSurface(...)` + `clickable(...)`。
// 官方 `Button.kt:76` 就是这一套，四角是连续曲率（squircle），而 RoundedCornerShape
// 画出来是正圆弧；继续用后者，主操作按钮的圆角会跟同页其它 MIUIX 按钮差一个档。
// 进度填充仍然用 `drawWithContent` 画在 shape 内部，`squircleSurface` 会遮罩内容，
// 所以填充两端照样跟随圆角，不会出现直角切口。

package com.ayang.giftoolkit.ui

import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 自带进度填充的按钮。
 *
 * 关键在于「轨道是按钮本身、填充画在 shape 内部」：
 * 用 `drawWithContent` 先铺一条 `width * progress` 的矩形再画内容，
 * 矩形会被 `squircleSurface` 的遮罩裁掉，所以填充两端自然跟随圆角，
 * 不会出现直角切口 —— 之前那版把填充做成 `Box.fillMaxWidth(p)` 的子节点，
 * 既被父 Box 的 `contentAlignment = Center` 居中，又不受圆角约束，才变成中间一块方块。
 *
 * 容器结构逐字对齐官方 `Button`（`Button.kt:70-90`）：
 * `semantics(role = Button)` → `squircleSurface(color, cornerRadius)` → `clickable(...)`，
 * 不自己拼一套按钮底色/按压反馈。
 *
 * @param progress 0f..1f
 * @param colors 轨道 / 填充 / 文字三色，文字色建议随进度切换（见 [progressButtonColors]）
 */
@Composable
@NonRestartableComposable
fun ProgressButton(
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = ButtonDefaults.CornerRadius,
    minWidth: Dp = ButtonDefaults.MinWidth,
    // 尺寸全部取官方 `ButtonDefaults`：MIUIX 里没有"进度按钮"，但容器与尺寸本来就该跟
    // 普通按钮一致（MinHeight 40dp / InsideMargin 16×13），否则一页里两种高度的按钮并排出现。
    minHeight: Dp = ButtonDefaults.MinHeight,
    colors: ProgressButtonColors = ProgressButtonDefaults.progressButtonColors(),
    insideMargin: PaddingValues = ButtonDefaults.InsideMargin,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication? = LocalIndication.current,
    content: @Composable RowScope.() -> Unit,
) {
    val progressCoerced = progress.coerceIn(0f, 1f)
    val trackColor = if (enabled) colors.trackColor else colors.disabledTrackColor
    val progressColor = if (enabled) colors.progressColor else colors.disabledProgressColor
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    @Suppress("NAME_SHADOWING")
    val interactionSource = interactionSource ?: remember { MutableInteractionSource() }
    // 与官方 `Button.kt` 同构：最小尺寸 + 内边距用 remember 包住，内容色经 `LocalContentColor`
    // 下发。进度填充仍然走 `drawWithContent`，所以它和官方 Button 只差这一层绘制。
    val rowModifier = remember(minWidth, minHeight, insideMargin) {
        Modifier
            .defaultMinSize(minWidth = minWidth, minHeight = minHeight)
            .padding(insideMargin)
    }

    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .semantics { role = Role.Button }
                .squircleSurface(color = trackColor, cornerRadius = cornerRadius)
                .clickable(
                    interactionSource = interactionSource,
                    indication = indication,
                    enabled = enabled,
                    onClick = onClick,
                ),
            propagateMinConstraints = true,
        ) {
            Row(
                modifier = Modifier
                    .drawWithContent {
                        if (progressCoerced > 0f) {
                            drawRect(
                                color = progressColor,
                                size = Size(width = size.width * progressCoerced, height = size.height),
                            )
                        }
                        drawContent()
                    }
                    .then(rowModifier),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/** 进度按钮配色。 */
@Immutable
data class ProgressButtonColors(
    val trackColor: Color,
    val progressColor: Color,
    val contentColor: Color,
    val disabledTrackColor: Color,
    val disabledProgressColor: Color,
    val disabledContentColor: Color,
)

object ProgressButtonDefaults {

    @Composable
    fun progressButtonColors(
        trackColor: Color = MiuixTheme.colorScheme.secondaryVariant,
        progressColor: Color = MiuixTheme.colorScheme.primary,
        contentColor: Color = MiuixTheme.colorScheme.onPrimary,
        disabledTrackColor: Color = MiuixTheme.colorScheme.disabledSecondaryVariant,
        disabledProgressColor: Color = MiuixTheme.colorScheme.disabledPrimaryButton,
        disabledContentColor: Color = MiuixTheme.colorScheme.disabledOnPrimaryButton,
    ): ProgressButtonColors = remember(
        trackColor,
        progressColor,
        contentColor,
        disabledTrackColor,
        disabledProgressColor,
        disabledContentColor,
    ) {
        ProgressButtonColors(
            trackColor = trackColor,
            progressColor = progressColor,
            contentColor = contentColor,
            disabledTrackColor = disabledTrackColor,
            disabledProgressColor = disabledProgressColor,
            disabledContentColor = disabledContentColor,
        )
    }
}
