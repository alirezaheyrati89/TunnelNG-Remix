package com.v2ray.ang.ui.mobile.compose

import TNG.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class SettingsSegmentPosition {
    Single,
    Top,
    Middle,
    Bottom,
}

private val SingleSegmentShape = RoundedCornerShape(20.dp)
private val TopSegmentShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
private val MiddleSegmentShape = RoundedCornerShape(4.dp)
private val BottomSegmentShape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
private val TextBoxShape = RoundedCornerShape(14.dp)

internal fun settingsSegmentShape(position: SettingsSegmentPosition): Shape = when (position) {
    SettingsSegmentPosition.Single -> SingleSegmentShape
    SettingsSegmentPosition.Top -> TopSegmentShape
    SettingsSegmentPosition.Middle -> MiddleSegmentShape
    SettingsSegmentPosition.Bottom -> BottomSegmentShape
}

@Composable
private fun SettingsSegmentContainer(
    segmentPosition: SettingsSegmentPosition?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (segmentPosition == null) {
        Box(modifier = modifier) { content() }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = settingsSegmentShape(segmentPosition),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            content = content,
        )
    }
}

@Composable
fun PreferenceGroupHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.secondary,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun CollapsiblePreferenceGroupHeader(
    title: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "PreferenceExpandArrow",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onExpandedChange(!expanded) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(R.drawable.ic_expand_more_24dp),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .size(24.dp)
                .rotate(arrowRotation)
        )
    }
}

/**
 * Material 3 Expressive segmented expandable category header designed for virtualized LazyColumn lists.
 * Uses pure tonal surface layering and expressive spring corner/chevron morphing with zero borders.
 */
@Composable
fun SettingsCategoryHeaderItem(
    icon: Painter,
    title: String,
    summary: String? = null,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val colors = MaterialTheme.colorScheme

    val bottomCorner by animateDpAsState(
        targetValue = if (expanded) 4.dp else 20.dp,
        animationSpec = ExpressiveMotionSpecs.fastSpatial(),
        label = "CategoryBottomCorner",
    )
    val containerColor by animateColorAsState(
        targetValue = if (expanded) colors.surfaceContainerHigh else colors.surfaceContainer,
        animationSpec = ExpressiveMotionSpecs.fastEffects(),
        label = "CategoryHeaderContainer",
    )
    val iconContainerColor by animateColorAsState(
        targetValue = if (expanded) colors.secondaryContainer else colors.surfaceContainerHighest,
        animationSpec = ExpressiveMotionSpecs.fastEffects(),
        label = "CategoryHeaderIconContainer",
    )
    val iconTint by animateColorAsState(
        targetValue = if (expanded) colors.onSecondaryContainer else colors.onSurfaceVariant,
        animationSpec = ExpressiveMotionSpecs.fastEffects(),
        label = "CategoryHeaderIconTint",
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = ExpressiveMotionSpecs.fastSpatial(),
        label = "CategoryHeaderChevronRotation",
    )

    val cardShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = bottomCorner,
        bottomEnd = bottomCorner,
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = cardShape,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onExpandedChange(!expanded) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!summary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                painter = painterResource(R.drawable.ic_expand_more_24dp),
                contentDescription = null,
                tint = if (expanded) colors.secondary else colors.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(arrowRotation),
            )
        }
    }
}

/**
 * Legacy card wrapper retained for standalone non-LazyColumn screens.
 */
@Composable
fun ExpressiveSettingsCategoryCard(
    icon: Painter,
    title: String,
    summary: String? = null,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SettingsCategoryHeaderItem(
            icon = icon,
            title = title,
            summary = summary,
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            testTag = testTag,
        )
        if (expanded) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = BottomSegmentShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
    }
}

@Composable
fun SettingsCategoryDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
    )
}

/**
 * Native Material 3 Expressive switch with spring thumb morph and check glyph.
 */
@Composable
fun ExpressiveM3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_action_done),
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onSecondary,
            checkedTrackColor = colors.secondary,
            checkedIconColor = colors.secondary,
            uncheckedThumbColor = colors.outline,
            uncheckedTrackColor = colors.surfaceContainerHighest,
            uncheckedBorderColor = colors.outline,
        ),
        modifier = modifier,
    )
}

@Composable
private fun SettingsItemRow(
    icon: Painter?,
    title: String,
    description: String?,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val titleColor = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)
    val descriptionColor = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.38f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = titleColor
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor
            )
            if (!description.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = descriptionColor
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun SettingsEditItem(
    icon: Painter? = null,
    title: String,
    value: String,
    onValueChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    keyboardNumber: Boolean = false,
    segmentPosition: SettingsSegmentPosition? = null,
) {
    var showDialog by remember { mutableStateOf(false) }
    val description = if (isPassword) {
        if (value.isEmpty()) null else "******"
    } else {
        value.ifEmpty { null }
    }

    SettingsSegmentContainer(segmentPosition = segmentPosition, modifier = modifier) {
        SettingsItemRow(
            icon = icon,
            title = title,
            description = description,
            enabled = enabled,
            onClick = if (enabled) {
                { showDialog = true }
            } else null,
        )
    }

    if (showDialog) {
        var text by remember { mutableStateOf(value) }
        InputDialog(
            title = title,
            fields = listOf(
                InputField(
                    label = title,
                    value = text,
                    visualTransformation = VisualTransformation.None
                )
            ),
            onFieldChange = { _, v -> text = v },
            confirmText = stringResource(R.string.action_ok),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { showDialog = false; onValueChanged(text) },
            onDismiss = { showDialog = false }
        )
    }
}

/**
 * Inline M3 Expressive filled tonal text box inside expanded settings segments.
 */
@Composable
fun SettingsTextBoxItem(
    title: String,
    value: String,
    onValueChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String? = null,
    supportingText: String? = null,
    isPassword: Boolean = false,
    keyboardNumber: Boolean = false,
    commitOnValueChange: Boolean = true,
    segmentPosition: SettingsSegmentPosition? = null,
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var draft by remember(value) { mutableStateOf(value) }
    var passwordVisible by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val isDirty = draft != value

    val titleColor = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)

    fun commitDraft() {
        if (draft != value) {
            onValueChanged(draft)
        }
    }

    SettingsSegmentContainer(segmentPosition = segmentPosition, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor,
                    modifier = Modifier.weight(1f),
                )
                if (!commitOnValueChange && isDirty && enabled) {
                    TextButton(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            commitDraft()
                        },
                        modifier = Modifier.tactileClick(),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_action_apply),
                            color = colors.secondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            TextField(
                value = draft,
                onValueChange = { next ->
                    draft = next
                    if (commitOnValueChange) {
                        onValueChanged(next)
                    }
                },
                enabled = enabled,
                singleLine = true,
                placeholder = placeholder?.let { hint ->
                    {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                supportingText = supportingText?.let { text ->
                    {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                },
                visualTransformation = if (isPassword && !passwordVisible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                trailingIcon = when {
                    isPassword -> {
                        {
                            val toggleLabel = stringResource(R.string.acc_toggle_password_visibility)
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                enabled = enabled,
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (passwordVisible) R.drawable.ic_privacy_24dp else R.drawable.ic_lock_24dp
                                    ),
                                    contentDescription = toggleLabel,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    !commitOnValueChange && isDirty && enabled -> {
                        {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    commitDraft()
                                }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_action_done),
                                    contentDescription = stringResource(R.string.settings_action_apply),
                                    tint = colors.secondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    else -> null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = when {
                        keyboardNumber -> KeyboardType.Number
                        isPassword -> KeyboardType.Password
                        else -> KeyboardType.Text
                    },
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus(force = true)
                        commitDraft()
                    }
                ),
                shape = TextBoxShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHighest,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    disabledContainerColor = colors.surfaceContainerHigh.copy(alpha = 0.45f),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    cursorColor = colors.secondary,
                    selectionColors = TextSelectionColors(
                        handleColor = colors.secondary,
                        backgroundColor = colors.secondary.copy(alpha = 0.35f),
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            hadFocus = true
                        } else if (hadFocus) {
                            hadFocus = false
                            commitDraft()
                        }
                    },
            )
        }
    }
}

/**
 * Material 3 Expressive Slider setting with a live tappable tonal pill (tap pill for exact entry).
 */
@Composable
fun SettingsSliderItem(
    title: String,
    value: String,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    summary: String? = null,
    defaultValueFallback: Float = valueRange.start,
    steps: Int = 0,
    formatValue: (Int) -> String = { it.toString() },
    segmentPosition: SettingsSegmentPosition? = null,
) {
    val colors = MaterialTheme.colorScheme
    val parsed = value.trim().toFloatOrNull()
    val clampedExternal = (parsed ?: defaultValueFallback).coerceIn(valueRange.start, valueRange.endInclusive)
    var sliderPosition by remember { mutableFloatStateOf(clampedExternal) }
    var isDragging by remember { mutableStateOf(false) }
    var showExactInput by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (!isDragging) {
            sliderPosition = (value.trim().toFloatOrNull() ?: defaultValueFallback)
                .coerceIn(valueRange.start, valueRange.endInclusive)
        }
    }

    val displayedInt = sliderPosition.roundToInt()
    val badgeText = if (isDragging || parsed != null) formatValue(displayedInt) else formatValue(defaultValueFallback.roundToInt())
    val titleColor = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)
    val summaryColor = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.38f)

    SettingsSegmentContainer(segmentPosition = segmentPosition, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                    )
                    if (!summary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = summaryColor,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (enabled) colors.secondaryContainer else colors.surfaceContainerHigh
                        )
                        .clickable(enabled = enabled) { showExactInput = true }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (enabled) colors.onSecondaryContainer else colors.onSurface.copy(alpha = 0.38f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Slider(
                value = sliderPosition,
                onValueChange = {
                    isDragging = true
                    sliderPosition = it
                },
                onValueChangeFinished = {
                    isDragging = false
                    onValueChanged(sliderPosition.roundToInt().toString())
                },
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = colors.secondary,
                    activeTrackColor = colors.secondary,
                    inactiveTrackColor = colors.surfaceContainerHighest,
                    activeTickColor = colors.onSecondary.copy(alpha = 0.65f),
                    inactiveTickColor = colors.outline.copy(alpha = 0.45f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showExactInput) {
        var text by remember(value) { mutableStateOf(value.ifBlank { displayedInt.toString() }) }
        InputDialog(
            title = title,
            fields = listOf(
                InputField(
                    label = title,
                    value = text,
                    visualTransformation = VisualTransformation.None,
                )
            ),
            onFieldChange = { _, v -> text = v },
            confirmText = stringResource(R.string.action_ok),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                showExactInput = false
                onValueChanged(text.trim())
            },
            onDismiss = { showExactInput = false },
        )
    }
}

@Composable
fun SettingsListItem(
    icon: Painter? = null,
    title: String,
    entries: List<String>,
    values: List<String>,
    selectedValue: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    segmentPosition: SettingsSegmentPosition? = null,
) {
    var showDialog by remember { mutableStateOf(false) }
    val options = remember(entries, values) { entries.zip(values) }
    val selectedOption = options.find { it.second == selectedValue } ?: options.firstOrNull()
    val summary = selectedOption?.first.orEmpty()

    SettingsSegmentContainer(segmentPosition = segmentPosition, modifier = modifier) {
        SettingsItemRow(
            icon = icon,
            title = title,
            description = summary.ifEmpty { null },
            enabled = enabled,
            onClick = if (enabled) {
                { showDialog = true }
            } else null,
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_expand_more_24dp),
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(-90f),
                )
            }
        )
    }

    if (showDialog) {
        SelectListDialog(
            title = title,
            options = options,
            optionText = { it.first },
            selectedOption = selectedOption,
            onSelected = { option ->
                showDialog = false
                onSelected(option.second)
            },
            onDismiss = { showDialog = false },
            showRadio = true
        )
    }
}

@Composable
fun SettingsMenuItem(
    icon: Painter? = null,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    segmentPosition: SettingsSegmentPosition? = null,
) {
    SettingsSegmentContainer(segmentPosition = segmentPosition, modifier = modifier) {
        SettingsItemRow(
            icon = icon,
            title = title,
            description = subtitle,
            enabled = true,
            onClick = onClick,
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_expand_more_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(-90f),
                )
            }
        )
    }
}

@Composable
fun SettingsSwitchItem(
    icon: Painter? = null,
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    segmentPosition: SettingsSegmentPosition? = null,
) {
    SettingsSegmentContainer(segmentPosition = segmentPosition, modifier = modifier) {
        SettingsItemRow(
            icon = icon,
            title = title,
            description = summary,
            enabled = enabled,
            onClick = if (enabled) {
                { onCheckedChange(!checked) }
            } else null,
            modifier = LocalEditorFocus.current?.target() ?: Modifier,
            trailing = {
                ExpressiveM3Switch(
                    checked = checked,
                    onCheckedChange = if (enabled) onCheckedChange else null,
                    enabled = enabled,
                    modifier = LocalEditorFocus.current?.target() ?: Modifier,
                )
            }
        )
    }
}
