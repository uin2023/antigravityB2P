package com.bridge2phone.app.core.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.bridge2phone.app.core.haptics.LocalHapticEngine

data class DropdownOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
)

/**
 * Anthropic-styled anchored dropdown whose popup menu strictly matches the trigger pill width
 * and shares the unified 16.dp rounded geometry with spring expand/collapse motion and haptics.
 */
@Composable
fun <T> AnchoredRoundedDropdown(
    label: String,
    selectedValue: T,
    options: List<DropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    val density = LocalDensity.current

    var expanded by remember { mutableStateOf(false) }
    var triggerWidthPx by remember { mutableIntStateOf(0) }
    var triggerHeightPx by remember { mutableIntStateOf(0) }

    val selectedOption = options.firstOrNull { it.value == selectedValue }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.985f else 1f,
        animationSpec = MotionTokens.pressScaleSpring(),
        label = "dropdownPressScale",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MotionTokens.snappySpring(),
        label = "chevronRotation",
    )
    val menuProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = MotionTokens.snappySpring(),
        label = "menuProgress",
    )

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    triggerWidthPx = coords.size.width
                    triggerHeightPx = coords.size.height
                }
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(AnthropicShapes.Dropdown)
                .background(if (expanded) colors.surfaceSubtle else colors.card)
                .border(
                    width = 1.dp,
                    color = if (expanded) colors.accent else colors.border,
                    shape = AnthropicShapes.Dropdown,
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                ) {
                    haptics.softExpand()
                    expanded = !expanded
                }
                .padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = selectedOption?.label
                        ?: selectedValue?.toString()?.takeIf { it.isNotBlank() }
                        ?: options.firstOrNull()?.label
                        ?: "未选择",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = if (expanded) colors.accent else colors.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronRotation),
            )
        }

        if (expanded || menuProgress > 0.02f) {
            val gapPx = with(density) { 6.dp.roundToPx() }
            val triggerWidthDp = with(density) { triggerWidthPx.toDp() }
            var opensUpward by remember { mutableStateOf(false) }

            val positionProvider = remember(gapPx) {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize,
                    ): IntOffset {
                        val spaceBelow = windowSize.height - anchorBounds.bottom - gapPx
                        val spaceAbove = anchorBounds.top - gapPx
                        val flipUp = spaceBelow < popupContentSize.height && spaceAbove > spaceBelow
                        opensUpward = flipUp
                        val y = if (flipUp) {
                            (anchorBounds.top - gapPx - popupContentSize.height).coerceAtLeast(8)
                        } else {
                            (anchorBounds.bottom + gapPx).coerceAtMost(
                                (windowSize.height - popupContentSize.height - 8).coerceAtLeast(0),
                            )
                        }
                        val x = anchorBounds.left.coerceIn(
                            0,
                            (windowSize.width - popupContentSize.width).coerceAtLeast(0),
                        )
                        return IntOffset(x, y)
                    }
                }
            }

            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = {
                    if (expanded) {
                        haptics.softExpand()
                        expanded = false
                    }
                },
                properties = PopupProperties(focusable = expanded),
            ) {
                Surface(
                    modifier = Modifier
                        .width(triggerWidthDp)
                        .graphicsLayer {
                            alpha = menuProgress.coerceIn(0f, 1f)
                            val scale = 0.94f + 0.06f * menuProgress
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, if (opensUpward) 1f else 0f)
                        }
                        .border(1.dp, colors.border, AnthropicShapes.Dropdown),
                    shape = AnthropicShapes.Dropdown,
                    color = colors.card,
                    shadowElevation = 8.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        options.forEach { option ->
                            val isSelected = option.value == selectedValue
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShapeCompat)
                                    .background(if (isSelected) colors.accentSoft else colors.card)
                                    .clickable {
                                        haptics.tick()
                                        onSelect(option.value)
                                        expanded = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (isSelected) colors.accent else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!option.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = option.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val RoundedCornerShapeCompat = androidx.compose.foundation.shape.RoundedCornerShape(11.dp)
