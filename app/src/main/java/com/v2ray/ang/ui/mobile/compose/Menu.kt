package com.v2ray.ang.ui.mobile.compose

import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

private val MenuItemPillShape = RoundedCornerShape(14.dp)

@Composable
fun FrostedDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconTint: Color? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val pillColor = colors.surfaceContainerHighest.copy(alpha = 0.52f)
    val borderColor = colors.outlineVariant.copy(alpha = 0.42f)
    val itemInteractionSource = remember { MotionInteractionSource() }
    val resolvedLeadingIcon: (@Composable () -> Unit)? = leadingIcon ?: iconRes?.let { res ->
        {
            MotionIcon(
                iconRes = res,
                contentDescription = null,
                tint = iconTint ?: colors.onSurface,
                interactionSource = itemInteractionSource,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    Surface(
        shape = MenuItemPillShape,
        color = pillColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .tactileClick(pressedScale = 0.975f, overshootScale = 1.0f)
            .border(width = 0.5.dp, color = borderColor, shape = MenuItemPillShape),
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                )
            },
            leadingIcon = resolvedLeadingIcon,
            onClick = onClick,
            interactionSource = itemInteractionSource as MutableInteractionSource,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        )
    }
}

@Composable
fun <T> AppDropdownMenuItems(
    items: List<T>,
    labelRes: (T) -> Int,
    iconRes: ((T) -> Int?)? = null,
    iconTint: ((T) -> Color?)? = null,
    onSelected: (T) -> Unit,
) {
    items.forEach { item ->
        FrostedDropdownMenuItem(
            text = stringResource(labelRes(item)),
            iconRes = iconRes?.invoke(item),
            iconTint = iconTint?.invoke(item),
            onClick = { onSelected(item) },
        )
    }
}
