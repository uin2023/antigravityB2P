package com.bridge2phone.app.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bridge2phone.app.core.haptics.LocalHapticEngine

@Composable
fun AnthropicCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalAnthropicColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AnthropicShapes.Card)
            .background(colors.card)
            .border(1.dp, colors.border, AnthropicShapes.Card)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun BouncyPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = MotionTokens.pressScaleSpring(),
        label = "pillScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(AnthropicShapes.Pill)
            .background(if (isPrimary) colors.accent else colors.surfaceSubtle)
            .border(
                width = if (isPrimary) 0.dp else 1.dp,
                color = if (isPrimary) colors.accent else colors.border,
                shape = AnthropicShapes.Pill,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptics.confirm()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isPrimary) colors.onAccent else colors.textPrimary,
        )
    }
}

@Composable
fun ThemeSegmentedControl(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AnthropicShapes.Pill)
            .background(colors.surfaceSubtle)
            .border(1.dp, colors.border, AnthropicShapes.Pill)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            val isSelected = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .background(if (isSelected) colors.card else colors.surfaceSubtle)
                    .clickable {
                        haptics.tick()
                        onSelect(mode)
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSelected) colors.accent else colors.textSecondary,
                )
            }
        }
    }
}

@Composable
fun ContextUsageRing(
    usedTokens: Int,
    contextWindowTokens: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAnthropicColors.current
    val ratio = (usedTokens.toFloat() / contextWindowTokens.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = MotionTokens.gentleSpring(),
        label = "contextRatio",
    )
    val ringColor = when {
        ratio >= 0.85f -> colors.danger
        ratio >= 0.65f -> colors.warning
        else -> colors.accent
    }
    val remainingPct = ((1f - ratio) * 100).toInt()
    val usedLabel = if (usedTokens >= 1000) "${usedTokens / 1000}K" else "$usedTokens"
    val maxLabel = if (contextWindowTokens >= 1_000_000) {
        "${contextWindowTokens / 1_000_000}M"
    } else {
        "${contextWindowTokens / 1000}K"
    }

    Row(
        modifier = modifier
            .clip(AnthropicShapes.Badge)
            .background(colors.surfaceSubtle)
            .border(1.dp, colors.border, AnthropicShapes.Badge)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            drawArc(
                color = colors.border,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedRatio,
                useCenter = false,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = "剩余 $remainingPct% · $usedLabel/$maxLabel",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
        )
    }
}

@Composable
fun QuotaCountdownBadge(
    remainingLabel: String,
    refreshCountdown: String,
    modifier: Modifier = Modifier,
    headerLabel: String = "配额",
) {
    val colors = LocalAnthropicColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AnthropicShapes.Pill)
            .background(colors.surfaceSubtle)
            .border(1.dp, colors.border, AnthropicShapes.Pill)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = headerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
            Text(
                text = remainingLabel,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
            )
        }
        Text(
            text = refreshCountdown,
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent,
        )
    }
}
