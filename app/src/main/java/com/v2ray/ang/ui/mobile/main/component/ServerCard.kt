package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.ui.mobile.compose.ExpressiveMotionSpecs
import com.v2ray.ang.ui.mobile.compose.IconMotion
import com.v2ray.ang.ui.mobile.compose.LeftStripBubbleFrame
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.MotionIconButton
import com.v2ray.ang.ui.mobile.compose.MotionInteractionSource
import com.v2ray.ang.ui.mobile.compose.MotionPainterIcon
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.rotateCounterClockwise90
import com.v2ray.ang.ui.mobile.compose.tactileClick
import com.v2ray.ang.util.CountryFlagResolver
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

internal enum class PingTier {
    UNTESTED,
    GOOD,
    HIGH,
    FAILED,
}

internal data class PingPillStyle(
    val background: Color,
    val content: Color,
)

@Immutable
internal class ServerCardPainters(
    val name: Painter,
    val address: Painter,
    val more: Painter,
    val share: Painter,
    val edit: Painter,
    val delete: Painter,
)

@Composable
internal fun rememberServerCardPainters(): ServerCardPainters {
    val name = painterResource(R.drawable.ic_server_name_24dp)
    val address = painterResource(R.drawable.ic_server_address_24dp)
    val more = painterResource(R.drawable.ic_more_vert_24dp)
    val share = painterResource(R.drawable.ic_share_24dp)
    val edit = painterResource(R.drawable.ic_edit_24dp)
    val delete = painterResource(R.drawable.ic_delete_24dp)
    return remember(name, address, more, share, edit, delete) {
        ServerCardPainters(
            name = name,
            address = address,
            more = more,
            share = share,
            edit = edit,
            delete = delete,
        )
    }
}

private val BubbleCornerRadius = 18.dp
private val BubbleShape = RoundedCornerShape(BubbleCornerRadius)
private val SelectedBorderWidth = 1.75.dp
private val DefaultBorderWidth = 1.dp

private val BubbleDarkBackground = Color(0xFF141418)
private val BubbleDarkSelectedBackground = Color(0xFF1B1B22)
private val BubbleDarkBorder = Color(0xFF282830)
private val BubbleLightBackground = Color(0xFFF3F3F7)
private val BubbleLightSelectedBackground = Color(0xFFECECF5)
private val BubbleLightBorder = Color(0xFFDCDCE6)

private val ProtocolStripDarkBg = Color(0xFFA0A0AA)
private val ProtocolStripLightBg = Color(0xFFD0D0D8)
private val ProtocolStripText = Color(0xFF222228)

private val PingRedStyle = PingPillStyle(background = Color(0xFFD32F2F), content = Color.White)
private val PingGreenStyle = PingPillStyle(background = Color(0xFF2E7D32), content = Color.White)
private val PingOrangeStyle = PingPillStyle(background = Color(0xFFEF6C00), content = Color.White)

internal fun resolvePingTier(delayMillis: Long): PingTier = when {
    delayMillis == 0L -> PingTier.UNTESTED
    delayMillis < 0L -> PingTier.FAILED
    delayMillis <= 200L -> PingTier.GOOD
    else -> PingTier.HIGH
}

internal fun pingPillStyleFor(delayMillis: Long): PingPillStyle? = when (resolvePingTier(delayMillis)) {
    PingTier.UNTESTED -> null
    PingTier.FAILED -> PingRedStyle
    PingTier.GOOD -> PingGreenStyle
    PingTier.HIGH -> PingOrangeStyle
}

internal fun resolvedFlagEmoji(delayMillis: Long, countryCode: String?): String? {
    if (delayMillis <= 0L) return null
    return CountryFlagResolver.toFlagEmoji(countryCode)
}

internal fun protocolStripLabel(configType: EConfigType): String = when (configType) {
    EConfigType.CUSTOM_OUTBOUND -> "CUSTOM"
    else -> configType.name.uppercase(Locale.US)
}

private data class AnimatedSelectionBubbleElement(
    val isSelected: Boolean,
    val unselectedContainerColor: Color,
    val selectedContainerColor: Color,
    val unselectedBorderColor: Color,
    val selectedBorderColor: Color,
    val defaultBorderWidth: Dp,
    val selectedBorderWidth: Dp,
    val cornerRadius: Dp,
) : ModifierNodeElement<AnimatedSelectionBubbleNode>() {
    override fun create(): AnimatedSelectionBubbleNode = AnimatedSelectionBubbleNode(
        isSelected = isSelected,
        unselectedContainerColor = unselectedContainerColor,
        selectedContainerColor = selectedContainerColor,
        unselectedBorderColor = unselectedBorderColor,
        selectedBorderColor = selectedBorderColor,
        defaultBorderWidth = defaultBorderWidth,
        selectedBorderWidth = selectedBorderWidth,
        cornerRadius = cornerRadius,
    )

    override fun update(node: AnimatedSelectionBubbleNode) {
        node.updateParams(
            newIsSelected = isSelected,
            newUnselectedBg = unselectedContainerColor,
            newSelectedBg = selectedContainerColor,
            newUnselectedBorder = unselectedBorderColor,
            newSelectedBorder = selectedBorderColor,
            newDefaultBorderWidth = defaultBorderWidth,
            newSelectedBorderWidth = selectedBorderWidth,
            newCornerRadius = cornerRadius,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "animatedSelectionBubble"
        properties["isSelected"] = isSelected
    }
}

private class AnimatedSelectionBubbleNode(
    private var isSelected: Boolean,
    private var unselectedContainerColor: Color,
    private var selectedContainerColor: Color,
    private var unselectedBorderColor: Color,
    private var selectedBorderColor: Color,
    private var defaultBorderWidth: Dp,
    private var selectedBorderWidth: Dp,
    private var cornerRadius: Dp,
) : Modifier.Node(), DrawModifierNode {

    private var selectionProgress: Float = if (isSelected) 1f else 0f
    private var progressAnim: Animatable<Float, AnimationVector1D>? = null
    private var animJob: Job? = null

    override fun onAttach() {
        selectionProgress = if (isSelected) 1f else 0f
    }

    override fun onDetach() {
        animJob?.cancel()
        animJob = null
        progressAnim = null
    }

    fun updateParams(
        newIsSelected: Boolean,
        newUnselectedBg: Color,
        newSelectedBg: Color,
        newUnselectedBorder: Color,
        newSelectedBorder: Color,
        newDefaultBorderWidth: Dp,
        newSelectedBorderWidth: Dp,
        newCornerRadius: Dp,
    ) {
        val visualChanged = unselectedContainerColor != newUnselectedBg ||
            selectedContainerColor != newSelectedBg ||
            unselectedBorderColor != newUnselectedBorder ||
            selectedBorderColor != newSelectedBorder ||
            defaultBorderWidth != newDefaultBorderWidth ||
            selectedBorderWidth != newSelectedBorderWidth ||
            cornerRadius != newCornerRadius

        unselectedContainerColor = newUnselectedBg
        selectedContainerColor = newSelectedBg
        unselectedBorderColor = newUnselectedBorder
        selectedBorderColor = newSelectedBorder
        defaultBorderWidth = newDefaultBorderWidth
        selectedBorderWidth = newSelectedBorderWidth
        cornerRadius = newCornerRadius

        val selectionChanged = isSelected != newIsSelected
        isSelected = newIsSelected

        if (selectionChanged && isAttached) {
            val target = if (newIsSelected) 1f else 0f
            val anim = progressAnim ?: Animatable(selectionProgress).also { progressAnim = it }
            animJob?.cancel()
            animJob = coroutineScope.launch {
                anim.animateTo(
                    targetValue = target,
                    animationSpec = ExpressiveMotionSpecs.fastEffects(),
                ) {
                    selectionProgress = value
                    if (isAttached) invalidateDraw()
                }
                selectionProgress = target
                if (isAttached) invalidateDraw()
            }
        } else if (visualChanged && isAttached) {
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        val p = selectionProgress
        val bgColor = lerp(unselectedContainerColor, selectedContainerColor, p)
        val borderColor = lerp(unselectedBorderColor, selectedBorderColor, p)
        val strokePx = lerp(defaultBorderWidth, selectedBorderWidth, p).toPx()
        val halfStroke = strokePx * 0.5f
        val radiusPx = (cornerRadius.toPx() - halfStroke).coerceAtLeast(0f)

        drawRect(bgColor)
        drawContent()
        if (strokePx > 0f && size.width > strokePx && size.height > strokePx) {
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(halfStroke, halfStroke),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx),
            )
        }
    }
}

@Composable
internal fun ServerBubbleCard(
    row: ServerRowUiModel,
    isSelected: Boolean,
    doubleColumnDisplay: Boolean,
    actions: ServerRowActions,
    painters: ServerCardPainters = rememberServerCardPainters(),
    modifier: Modifier = Modifier,
) {
    val isDarkTheme = LocalDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val unselectedContainerColor = if (isDarkTheme) BubbleDarkBackground else BubbleLightBackground
    val selectedContainerColor = if (isDarkTheme) BubbleDarkSelectedBackground else BubbleLightSelectedBackground
    val unselectedBorderColor = if (isDarkTheme) BubbleDarkBorder else BubbleLightBorder
    val selectedBorderColor = colors.secondary
    val stripBgColor = if (isDarkTheme) ProtocolStripDarkBg else ProtocolStripLightBg

    val protocolLabel = protocolStripLabel(row.profile.configType)
    val pingStyle = pingPillStyleFor(row.testDelayMillis)
    val pingText = remember(row.testDelayMillis, actions.delayFormat) {
        if (row.testDelayMillis == 0L) {
            ""
        } else {
            String.format(Locale.getDefault(), actions.delayFormat, row.testDelayMillis)
        }
    }
    val flagEmoji = resolvedFlagEmoji(row.testDelayMillis, row.countryCode)
    val selectedStateDescription = if (isSelected) actions.selectedAccDesc else null
    val primaryColor = colors.primary
    val badgeBgColor = remember(primaryColor) { primaryColor.copy(alpha = 0.2f) }
    val baseBodyMedium = typography.bodyMedium
    val rowTitleStyle = remember(baseBodyMedium, doubleColumnDisplay) {
        baseBodyMedium.copy(
            fontSize = if (doubleColumnDisplay) 12.5.sp else 13.5.sp,
            lineHeight = if (doubleColumnDisplay) 16.sp else 18.sp,
            lineBreak = LineBreak.Paragraph,
        )
    }
    val rowInteractionSource = remember { MotionInteractionSource() }
    val cardRipple = remember { ripple() }
    val onCardClick = remember(row.guid, actions) { { actions.select(row.guid) } }
    val displayName = row.remarks.ifBlank { row.statistics.ifBlank { protocolLabel } }
    val displayAddress = row.statistics.ifBlank { "-" }
    val hasRightOverlay = flagEmoji != null || pingStyle != null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("server_card_${row.guid}")
            .tactileClick(pressedScale = 0.975f, overshootScale = 1.0f)
            .clip(BubbleShape)
            .then(
                AnimatedSelectionBubbleElement(
                    isSelected = isSelected,
                    unselectedContainerColor = unselectedContainerColor,
                    selectedContainerColor = selectedContainerColor,
                    unselectedBorderColor = unselectedBorderColor,
                    selectedBorderColor = selectedBorderColor,
                    defaultBorderWidth = DefaultBorderWidth,
                    selectedBorderWidth = SelectedBorderWidth,
                    cornerRadius = BubbleCornerRadius,
                )
            )
            .semantics {
                if (selectedStateDescription != null) {
                    stateDescription = selectedStateDescription
                }
            }
            .clickable(
                interactionSource = rowInteractionSource,
                indication = cardRipple,
                onClick = onCardClick,
            )
    ) {
        LeftStripBubbleFrame(
            stripWidth = if (doubleColumnDisplay) 24.dp else 28.dp,
            minBubbleHeight = if (doubleColumnDisplay) 92.dp else 88.dp,
            strip = {
                Box(
                    modifier = Modifier
                        .background(stripBgColor)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = protocolLabel,
                        modifier = Modifier.rotateCounterClockwise90(),
                        color = ProtocolStripText,
                        fontSize = if (doubleColumnDisplay) 9.sp else 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            },
            centerBody = {
                Column(
                    modifier = Modifier.padding(
                        start = 12.dp,
                        end = if (hasRightOverlay) 6.dp else 12.dp,
                        top = 10.dp,
                        bottom = 6.dp,
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painters.name,
                            contentDescription = null,
                            tint = if (isSelected) colors.secondary else colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = displayName,
                            modifier = Modifier.weight(1f),
                            style = rowTitleStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = if (doubleColumnDisplay) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painters.address,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        if (row.subscriptionBadge.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(19.dp)
                                    .clip(CircleShape)
                                    .background(badgeBgColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = row.subscriptionBadge.uppercase(Locale.US),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = displayAddress,
                            modifier = Modifier.weight(1f),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (doubleColumnDisplay) {
                            MotionIconButton(
                                onClick = { actions.more(row.guid, row.profile) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("server_more_button_${row.guid}"),
                            ) {
                                MotionPainterIcon(
                                    painter = painters.more,
                                    contentDescription = actions.moreDesc,
                                    motion = IconMotion.More,
                                    modifier = Modifier.size(18.dp),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                        } else {
                            MotionIconButton(
                                onClick = { actions.share(row.guid, row.profile) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("server_share_button_${row.guid}"),
                            ) {
                                MotionPainterIcon(
                                    painter = painters.share,
                                    contentDescription = actions.shareDesc,
                                    motion = IconMotion.Share,
                                    modifier = Modifier.size(18.dp),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                            MotionIconButton(
                                onClick = { actions.edit(row.guid, row.profile) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("server_edit_button_${row.guid}"),
                            ) {
                                MotionPainterIcon(
                                    painter = painters.edit,
                                    contentDescription = actions.editDesc,
                                    motion = IconMotion.Edit,
                                    modifier = Modifier.size(18.dp),
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                            MotionIconButton(
                                onClick = { actions.remove(row.guid, row.remarks) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("server_delete_button_${row.guid}"),
                            ) {
                                MotionPainterIcon(
                                    painter = painters.delete,
                                    contentDescription = actions.deleteDesc,
                                    motion = IconMotion.Delete,
                                    modifier = Modifier.size(18.dp),
                                    tint = colorConfigType,
                                )
                            }
                        }
                    }
                }
            },
            rightTop = if (flagEmoji != null) {
                {
                    val countryTag = row.countryCode.orEmpty()
                    Box(
                        modifier = Modifier
                            .widthIn(min = if (doubleColumnDisplay) 46.dp else 56.dp)
                            .padding(end = 10.dp, top = 10.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        Text(
                            text = flagEmoji,
                            fontSize = if (doubleColumnDisplay) 17.sp else 20.sp,
                            modifier = Modifier
                                .testTag("server_flag_${row.guid}")
                                .semantics {
                                    contentDescription = countryTag
                                },
                        )
                    }
                }
            } else null,
            rightBottom = if (pingStyle != null) {
                {
                    Box(
                        modifier = Modifier
                            .widthIn(min = if (doubleColumnDisplay) 46.dp else 56.dp)
                            .padding(end = 10.dp, bottom = 10.dp),
                        contentAlignment = Alignment.BottomEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .testTag("server_ping_pill_${row.guid}")
                                .clip(CircleShape)
                                .background(pingStyle.background)
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = pingText,
                                color = pingStyle.content,
                                fontSize = if (doubleColumnDisplay) 9.5.sp else 10.sp,
                                lineHeight = if (doubleColumnDisplay) 12.sp else 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else null,
        )
    }
}
