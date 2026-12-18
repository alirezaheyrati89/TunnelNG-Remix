package com.v2ray.ang.ui.mobile.compose

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import TNG.R

private val DialogPillOptionShape = RoundedCornerShape(14.dp)
private val QRContainerOuterShape = RoundedCornerShape(22.dp)
private val QRBitmapShape = RoundedCornerShape(16.dp)
private val SlideUpSheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 20.dp, bottomEnd = 20.dp)

@Composable
fun TranslucentDialogPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.textButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .tactileClick(pressedScale = 0.96f, overshootScale = 1.0f)
            .border(width = 0.5.dp, color = borderColor, shape = CircleShape),
        content = content,
    )
}

@Composable
fun ConfirmDialog(
    title: String? = null,
    message: String,
    confirmText: String = stringResource(R.string.action_ok),
    dismissText: String? = stringResource(R.string.action_cancel),
    confirmIcon: @Composable (() -> Unit)? = null,
    confirmContainerColor: Color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.88f),
    confirmContentColor: Color = MaterialTheme.colorScheme.onSecondary,
    messageTextAlign: TextAlign = TextAlign.Start,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val confirmFocusRequester = remember { FocusRequester() }
    val dismissFocusRequester = remember { FocusRequester() }

    LaunchedEffect(dismissText) {
        if (dismissText != null) dismissFocusRequester.requestFocus()
        else confirmFocusRequester.requestFocus()
    }

    TranslucentAlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = {
            Text(
                text = message,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = messageTextAlign
            )
        },
        confirmButton = {
            TranslucentDialogPillButton(
                onClick = { onConfirm(); onDismiss() },
                containerColor = confirmContainerColor,
                contentColor = confirmContentColor,
                borderColor = confirmContainerColor,
                modifier = Modifier.focusRequester(confirmFocusRequester),
            ) {
                confirmIcon?.invoke()
                if (confirmIcon != null) Spacer(Modifier.width(8.dp))
                Text(confirmText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = dismissText?.let { text ->
            {
                TranslucentDialogPillButton(
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(dismissFocusRequester),
                ) {
                    Text(text)
                }
            }
        },
        containerColor = translucentOverlayColor(MaterialTheme.colorScheme.surfaceContainerHigh)
    )
}

@Composable
fun DeleteConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    itemName: String? = null,
) {
    ConfirmDialog(
        message = if (itemName.isNullOrBlank()) message else "$message\n\n$itemName",
        messageTextAlign = TextAlign.Center,
        confirmText = stringResource(R.string.action_delete),
        confirmContainerColor = colorConfigType.copy(alpha = 0.90f),
        confirmContentColor = Color.White,
        confirmIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_delete_24dp),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/**
 * Frosted confirmation popup sliding smoothly up from the bottom of the screen for item deletions.
 */
@Composable
fun SlideUpDeleteConfirmPopup(
    visible: Boolean,
    message: String,
    itemName: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    backdropSource: BackdropBlurSource? = null,
    onActiveChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var cachedMessage by remember { mutableStateOf(message) }
    var cachedItemName by remember { mutableStateOf(itemName) }
    if (visible) {
        cachedMessage = message
        cachedItemName = itemName
    }

    val sheetState = remember { MutableTransitionState(false) }
    sheetState.targetState = visible
    val isActive = sheetState.currentState || sheetState.targetState
    SideEffect {
        onActiveChanged?.invoke(isActive)
    }
    DisposableEffect(Unit) {
        onDispose { onActiveChanged?.invoke(false) }
    }

    BackHandler(enabled = visible, onBack = onDismiss)

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(150)),
        ) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .testTag("slide_up_delete_scrim")
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismiss,
                    )
            )
        }

        AnimatedVisibility(
            visibleState = sheetState,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = ExpressiveMotionSpecs.fastSpatial(),
            ) + fadeIn(animationSpec = tween(160)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(160),
            ) + fadeOut(animationSpec = tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val colors = MaterialTheme.colorScheme
            val sheetInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("slide_up_delete_sheet")
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null,
                        onClick = {},
                    )
                    .translucentBlurredOverlay(
                        backdropSource = backdropSource,
                        containerColor = colors.surfaceContainerHigh,
                        borderColor = colors.outlineVariant.copy(alpha = 0.48f),
                        shape = SlideUpSheetShape,
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.onSurfaceVariant.copy(alpha = 0.35f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.title_delete_confirm),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = cachedMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (!cachedItemName.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = DialogPillOptionShape,
                            color = colors.surfaceContainerHighest.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 0.5.dp,
                                    color = colors.outlineVariant.copy(alpha = 0.45f),
                                    shape = DialogPillOptionShape,
                                ),
                        ) {
                            Text(
                                text = cachedItemName.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TranslucentDialogPillButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slide_up_delete_cancel"),
                        ) {
                            Text(stringResource(R.string.action_cancel), fontWeight = FontWeight.Medium)
                        }
                        TranslucentDialogPillButton(
                            onClick = onConfirm,
                            containerColor = colorConfigType.copy(alpha = 0.92f),
                            contentColor = Color.White,
                            borderColor = colorConfigType,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slide_up_delete_confirm"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete_24dp),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_delete), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

data class InputField(
    val label: String,
    val value: String,
    val singleLine: Boolean = true,
    val visualTransformation: VisualTransformation = VisualTransformation.None
)

@Composable
fun InputDialog(
    title: String,
    fields: List<InputField>,
    onFieldChange: (Int, String) -> Unit,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    TranslucentAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fields.forEachIndexed { index, field ->
                    OutlinedTextField(
                        value = field.value,
                        onValueChange = { onFieldChange(index, it) },
                        label = { Text(field.label) },
                        singleLine = false,
                        maxLines = 5,
                        visualTransformation = field.visualTransformation,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.secondary,
                            selectionColors = TextSelectionColors(
                                handleColor = MaterialTheme.colorScheme.secondary,
                                backgroundColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                            )
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TranslucentDialogPillButton(
                onClick = onConfirm,
                containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.88f),
                contentColor = MaterialTheme.colorScheme.onSecondary,
                borderColor = MaterialTheme.colorScheme.secondary,
            ) {
                Text(confirmText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TranslucentDialogPillButton(onClick = onDismiss) {
                Text(dismissText)
            }
        },
        containerColor = translucentOverlayColor(MaterialTheme.colorScheme.surfaceContainerHigh)
    )
}

@Composable
fun QRCodeDialog(
    bitmap: Bitmap?,
    onDismiss: () -> Unit
) {
    if (bitmap == null) return
    TranslucentAlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Surface(
                shape = QRContainerOuterShape,
                color = Color.White,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .testTag("qr_code_rounded_container")
                    .border(
                        width = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        shape = QRContainerOuterShape,
                    ),
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.acc_qr_code),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .clip(QRBitmapShape),
                )
            }
        },
        confirmButton = {
            TranslucentDialogPillButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), fontWeight = FontWeight.Medium)
            }
        },
        containerColor = translucentOverlayColor(MaterialTheme.colorScheme.surfaceContainerHigh)
    )
}

/**
 * When showRadio is true, displays RadioButton (single selection mode);
 * otherwise, plain clickable list mode.
 * The selectedOption parameter is used to highlight the selected item only when showRadio is true.
 */
@Composable
fun <T> SelectListDialog(
    options: List<T>,
    optionText: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    selectedOption: T? = null,
    showRadio: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    TranslucentAlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(options) { option ->
                    val isSelected = option == selectedOption
                    val pillColor = if (showRadio && isSelected) {
                        colors.secondaryContainer.copy(alpha = 0.72f)
                    } else {
                        colors.surfaceContainerHighest.copy(alpha = 0.52f)
                    }
                    val borderColor = if (showRadio && isSelected) {
                        colors.secondary.copy(alpha = 0.7f)
                    } else {
                        colors.outlineVariant.copy(alpha = 0.42f)
                    }

                    Surface(
                        shape = DialogPillOptionShape,
                        color = pillColor,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactileClick(pressedScale = 0.98f, overshootScale = 1.0f)
                            .border(width = 0.5.dp, color = borderColor, shape = DialogPillOptionShape),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .then(
                                    if (showRadio) Modifier.selectable(
                                        selected = isSelected,
                                        onClick = { onSelected(option) },
                                        role = Role.RadioButton
                                    ) else Modifier.clickable { onSelected(option) }
                                )
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showRadio) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = optionText(option),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TranslucentDialogPillButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        containerColor = translucentOverlayColor(MaterialTheme.colorScheme.surfaceContainerHigh)
    )
}
