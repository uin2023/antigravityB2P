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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.bridge2phone.app.R
import com.bridge2phone.app.core.haptics.LocalHapticEngine

data class DropdownOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
)

@Composable
fun <T> AnchoredRoundedDropdown(
    label: String,
    selectedValue: T,
    options: List<DropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    val density = LocalDensity.current

    var expanded by remember { mutableStateOf(false) }
    var triggerWidthPx by remember { mutableIntStateOf(0) }

    val selectedOption = options.firstOrNull { it.value == selectedValue }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.985f else 1f,
        animationSpec = EditorialMotion.press(),
        label = "dropdownPressScale",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = EditorialMotion.settle(),
        label = "chevronRotation",
    )
    val menuProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = EditorialMotion.settle(),
        label = "menuProgress",
    )

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    triggerWidthPx = coords.size.width
                }
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(EditorialShapes.Card)
                .background(if (expanded) p.surface else p.card)
                .border(
                    width = 1.dp,
                    color = if (expanded) p.borderStrong else p.border,
                    shape = EditorialShapes.Card,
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
                    color = p.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = selectedOption?.label
                        ?: selectedValue?.toString()?.takeIf { it.isNotBlank() }
                        ?: options.firstOrNull()?.label
                        ?: "未选择",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (enabled) p.text else p.faint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            ClayIcon(
                id = R.drawable.ic_chevron_down,
                contentDescription = null,
                tint = if (expanded) p.text else p.muted,
                modifier = Modifier
                    .size(16.dp)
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
                            val scale = 0.96f + 0.04f * menuProgress
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, if (opensUpward) 1f else 0f)
                        }
                        .border(1.dp, p.borderStrong, EditorialShapes.Card),
                    shape = EditorialShapes.Card,
                    color = p.card,
                    shadowElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(5.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        options.forEach { option ->
                            val isSelected = option.value == selectedValue
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(EditorialShapes.Code)
                                    .background(if (isSelected) p.surface else p.card)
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
                                        color = p.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!option.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = option.subtitle,
                                            style = EditorialTextStyles.MonoMeta.copy(fontSize = 11.sp),
                                            color = p.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    ClayIcon(
                                        id = R.drawable.ic_check,
                                        contentDescription = null,
                                        tint = p.clay,
                                        modifier = Modifier.size(16.dp),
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
