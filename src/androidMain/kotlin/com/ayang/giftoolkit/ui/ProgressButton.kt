// 移植自 compose-miuix-ui 生态的 ProgressButton（InstallerX Revived
// `ui/page/miuix/widgets/ProgressButton.kt`，该文件头部声明 Apache-2.0，
// 版权归 compose-miuix-ui contributors）。本工程整体为 GPL-3.0，与 Apache-2.0 兼容。
//
// 1.21 起不再复刻官方 `Button` 的内部结构（semantics / clickable / Row / min-size / padding），
// 而是直接把官方 `Button` 放进一层 `squircleSurface` 轨道里：
// - 轨道底色与进度填充由外层 `squircleSurface(trackColor, cornerRadius)` 提供并负责裁剪；
// - 进度层是 `matchParentSize()` 的兄弟节点，画在 Button 下面；
// - 官方 `Button` 负责全部交互语义（Role.Button、enabled → disabled 语义、indication、内容色
//   经 LocalContentColor 下发、最小尺寸与内边距）。Button 背景设透明，只借它的容器与内容槽。
// 这样上游改 Button 的内部行为（按压反馈、尺寸默认值等）时这里自动跟随，不再有一份会漂移的副本。

package com.ayang.giftoolkit.ui

import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 自带进度填充的按钮。
 *
 * 关键在于「轨道是按钮本身、填充画在 shape 内部」：外层 `squircleSurface` 同时负责画轨道
 * 与裁剪子节点，进度层铺一个 `width * progress` 的矩形，会被同一形状裁掉，填充两端自然跟随圆角。
 * 交互与排版全部交给官方 [Button]（背景透明、只提供内容槽），
 * 不再自己维护一份 Button 的内部结构。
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
    // 官方 Button 的背景设透明：轨道与进度由外层 squircleSurface 画，Button 只负责
    // 语义 / 点击 / 波纹 / 尺寸内边距 / 内容色下发。透明色不改变 Button 的裁剪与波纹范围。
    val buttonColors = ButtonDefaults.buttonColors(
        color = Color.Transparent,
        disabledColor = Color.Transparent,
        contentColor = contentColor,
        disabledContentColor = colors.disabledContentColor,
    )
    Box(
        modifier = modifier.squircleSurface(color = trackColor, cornerRadius = cornerRadius),
        // 与官方 Button 一样把外层最小宽度约束传下去：调用方 fillMaxWidth 时 Button 撑满整条轨道。
        propagateMinConstraints = true,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    if (progressCoerced > 0f) {
                        drawRect(
                            color = progressColor,
                            size = Size(width = size.width * progressCoerced, height = size.height),
                        )
                    }
                },
        )
        Button(
            onClick = onClick,
            enabled = enabled,
            cornerRadius = cornerRadius,
            minWidth = minWidth,
            minHeight = minHeight,
            colors = buttonColors,
            insideMargin = insideMargin,
            interactionSource = interactionSource,
            indication = indication,
        ) {
            content()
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
