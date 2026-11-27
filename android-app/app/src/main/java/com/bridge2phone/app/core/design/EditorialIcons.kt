package com.bridge2phone.app.core.design

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

@Composable
fun ClayIcon(
    @DrawableRes id: Int,
    contentDescription: String? = null,
    tint: Color = LocalEditorialClay.current.text,
    modifier: Modifier = Modifier,
) {
    Icon(
        painter = painterResource(id = id),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier,
    )
}
