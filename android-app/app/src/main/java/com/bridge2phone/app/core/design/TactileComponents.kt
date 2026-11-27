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
import androidx.compose.ui.unit.sp
import com.bridge2phone.app.core.haptics.LocalHapticEngine

@Composable
fun AnthropicCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalEditorialClay.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(EditorialShapes.Card)
            .background(p.card)
            .border(1.dp, p.border, EditorialShapes.Card)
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
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = EditorialMotion.press(),
        label = "actionScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(EditorialShapes.ActionButton)
            .background(if (isPrimary) p.clay else p.surface)
            .border(
                width = if (isPrimary) 0.dp else 1.dp,
                color = if (isPrimary) p.clay else p.border,
                shape = EditorialShapes.ActionButton,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptics.confirm()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isPrimary) p.onClay else p.text,
        )
    }
}

@Composable
fun ThemeSegmentedControl(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(EditorialShapes.Card)
            .background(p.surface2)
            .border(1.dp, p.border, EditorialShapes.Card)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            val isSelected = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(EditorialShapes.Code)
                    .background(if (isSelected) p.card else p.surface2)
                    .then(
                        if (isSelected) {
                            Modifier.border(1.dp, p.border, EditorialShapes.Code)
                        } else {
                            Modifier
                        },
                    )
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
                    color = if (isSelected) p.text else p.muted,
                )
            }
        }
    }
}

@Composable
fun ContextUsageMiniRing(
    usedTokens: Int,
    contextWindowTokens: Int,
    modifier: Modifier = Modifier,
) {
    val p = LocalEditorialClay.current
    val ratio = (usedTokens.toFloat() / contextWindowTokens.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = EditorialMotion.settle(),
        label = "contextRatio",
    )
    val ringColor = when {
        ratio >= 0.85f -> p.red
        ratio >= 0.65f -> p.amber
        else -> p.clay
    }

    Canvas(modifier = modifier.size(12.dp)) {
        drawArc(
            color = p.borderStrong,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = 360f * animatedRatio,
            useCenter = false,
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun QuotaCountdownBadge(
    remainingLabel: String,
    refreshCountdown: String,
    modifier: Modifier = Modifier,
    headerLabel: String = "配额",
    onClick: (() -> Unit)? = null,
) {
    val p = LocalEditorialClay.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(EditorialShapes.ToolRow)
            .background(p.surface)
            .border(1.dp, p.border, EditorialShapes.ToolRow)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = headerLabel.uppercase(),
                style = EditorialTextStyles.SectionEyebrow.copy(fontSize = 10.5.sp),
                color = p.muted,
            )
            Text(
                text = remainingLabel,
                style = EditorialTextStyles.MonoMeta.copy(fontWeight = FontWeight.Medium),
                color = p.text,
            )
        }
        Row(
            modifier = Modifier
                .clip(EditorialShapes.Pill)
                .background(p.card)
                .border(1.dp, p.border, EditorialShapes.Pill)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = refreshCountdown,
                style = EditorialTextStyles.MonoMeta,
                color = p.muted,
            )
        }
    }
}
