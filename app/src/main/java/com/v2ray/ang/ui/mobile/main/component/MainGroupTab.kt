package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.ui.mobile.compose.BackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.tactileClick
import com.v2ray.ang.ui.mobile.compose.translucentBlurredOverlay
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.roundToInt

private val TAB_BAR_PADDING = 3.dp
private val TAB_SPACING = 2.dp
private val TAB_HEIGHT = 30.dp
private val SELECTED_TAB_MARGIN = 12.dp

private class IntHolder(var value: Int = 0)

internal fun computeDraggedTabTargetIndex(
    groups: List<GroupMapItem>,
    tabBounds: Map<String, Pair<Int, Int>>,
    draggedId: String,
    dragStartIndex: Int,
    dragDeltaX: Float,
    spacingPx: Float,
): Int {
    if (dragStartIndex !in groups.indices) return dragStartIndex
    val origBounds = tabBounds[draggedId] ?: return dragStartIndex
    val draggedWidth = origBounds.second.toFloat()
    val draggedCenter = origBounds.first.toFloat() + draggedWidth / 2f + dragDeltaX
    val baseX = tabBounds[groups.first().id]?.first?.toFloat() ?: 0f

    val otherWidths = groups.mapIndexedNotNull { idx, item ->
        if (idx == dragStartIndex) null else (tabBounds[item.id]?.second?.toFloat() ?: 0f)
    }

    var bestIndex = dragStartIndex
    var bestDistance = Float.MAX_VALUE
    for (candidateIndex in groups.indices) {
        if (groups[candidateIndex].id.isEmpty()) continue
        var x = baseX
        for (i in 0 until minOf(candidateIndex, otherWidths.size)) {
            x += otherWidths[i] + spacingPx
        }
        val placedCenter = x + draggedWidth / 2f
        val dist = abs(draggedCenter - placedCenter)
        if (dist < bestDistance) {
            bestDistance = dist
            bestIndex = candidateIndex
        }
    }
    return bestIndex
}

internal fun computeTabVisualShiftX(
    groups: List<GroupMapItem>,
    tabBounds: Map<String, Pair<Int, Int>>,
    itemIndex: Int,
    dragStartIndex: Int,
    targetIndex: Int,
    spacingPx: Float,
): Float {
    if (dragStartIndex !in groups.indices || targetIndex !in groups.indices || itemIndex == dragStartIndex) {
        return 0f
    }
    val draggedId = groups[dragStartIndex].id
    val itemId = groups[itemIndex].id
    val origX = tabBounds[itemId]?.first?.toFloat() ?: return 0f
    val baseX = tabBounds[groups.first().id]?.first?.toFloat() ?: 0f

    val visualOrder = groups.indices.filterTo(mutableListOf()) { it != dragStartIndex }
    val insertPos = targetIndex.coerceIn(0, visualOrder.size)
    visualOrder.add(insertPos, dragStartIndex)

    var x = baseX
    for (idx in visualOrder) {
        if (idx == itemIndex) {
            return x - origX
        }
        val width = if (idx == dragStartIndex) {
            tabBounds[draggedId]?.second?.toFloat() ?: 0f
        } else {
            tabBounds[groups[idx].id]?.second?.toFloat() ?: 0f
        }
        x += width + spacingPx
    }
    return 0f
}

/**
 * Subscription group tabs: a floating rounded bar whose selected tab is a tinted pill and whose
 * server count is a small badge.
 *
 * Long-pressing a subscription tab picks it up so it can be dragged left/right and released to
 * reorder subscriptions directly from the top bar.
 */
@Composable
fun GroupTabBar(
    groups: List<GroupMapItem>,
    selectedTabIndex: Int,
    mainViewModel: MainViewModel,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdropSource: BackdropBlurSource? = null,
    onMoveTab: (fromId: String, toId: String) -> Unit = { _, _ -> },
) {
    val selectedIndex = selectedTabIndex.coerceIn(0, groups.lastIndex)
    val colors = MaterialTheme.colorScheme
    // The plain surface color equals the screen background in dark mode, so the bar needs its own tone there.
    val dark = colors.surface.luminance() < 0.5f
    val containerColor = if (dark) colors.surfaceContainerHigh else colors.surface
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val spacingPx = with(density) { TAB_SPACING.toPx() }
    val barPaddingPx = with(density) { TAB_BAR_PADDING.roundToPx() }
    val edgeScrollThresholdPx = with(density) { 28.dp.toPx() }
    val edgeScrollStepPx = with(density) { 8.dp.toPx() }
    val scrollState = rememberScrollState()

    // Non-snapshot map: bounds are only needed during drag gestures and reorder math.
    val tabBounds = remember { HashMap<String, Pair<Int, Int>>() }
    val availableWidthHolder = remember { IntHolder() }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var targetIndex by remember { mutableIntStateOf(-1) }
    var dragDeltaX by remember { mutableFloatStateOf(0f) }

    val latestGroups by rememberUpdatedState(groups)
    val latestOnMoveTab by rememberUpdatedState(onMoveTab)
    val canReorderTabs = groups.count { it.id.isNotEmpty() } > 1

    LaunchedEffect(groups) {
        val validIds = groups.mapTo(HashSet()) { it.id }
        tabBounds.keys.retainAll(validIds)
        if (draggedId != null && draggedId !in validIds) {
            draggedId = null
            dragStartIndex = -1
            targetIndex = -1
            dragDeltaX = 0f
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .translucentBlurredOverlay(
                backdropSource = backdropSource,
                containerColor = containerColor,
                borderColor = colors.outlineVariant.copy(alpha = if (dark) 0.55f else 0.35f),
                shape = CircleShape,
            ),
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.layout { measurable, constraints ->
                availableWidthHolder.value = (constraints.maxWidth - 2 * barPaddingPx).coerceAtLeast(0)
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.place(0, 0)
                }
            }
        ) {
            LaunchedEffect(draggedId) {
                val activeId = draggedId ?: return@LaunchedEffect
                while (draggedId == activeId) {
                    val availablePx = availableWidthHolder.value
                    if (scrollState.maxValue > 0 && availablePx > 0) {
                        val current = latestGroups
                        val origBounds = tabBounds[activeId]
                        if (origBounds != null) {
                            val firstReorderable = current.firstOrNull { it.id.isNotEmpty() }?.let { tabBounds[it.id] }
                            val lastReorderable = current.lastOrNull { it.id.isNotEmpty() }?.let { tabBounds[it.id] }
                            val minDeltaX = if (firstReorderable != null) (firstReorderable.first - origBounds.first).toFloat() else -10000f
                            val maxDeltaX = if (lastReorderable != null) ((lastReorderable.first + lastReorderable.second) - (origBounds.first + origBounds.second)).toFloat() else 10000f

                            val centerInRow = origBounds.first + origBounds.second / 2f + dragDeltaX
                            val viewportLeft = scrollState.value.toFloat()
                            val viewportRight = viewportLeft + availablePx.toFloat()
                            val delta = when {
                                centerInRow < viewportLeft + edgeScrollThresholdPx && scrollState.value > 0 -> -edgeScrollStepPx
                                centerInRow > viewportRight - edgeScrollThresholdPx && scrollState.value < scrollState.maxValue -> edgeScrollStepPx
                                else -> 0f
                            }
                            if (delta != 0f) {
                                val consumed = scrollState.dispatchRawDelta(delta)
                                if (consumed != 0f) {
                                    dragDeltaX = (dragDeltaX + consumed).coerceIn(minDeltaX, maxDeltaX)
                                    targetIndex = computeDraggedTabTargetIndex(
                                        groups = current,
                                        tabBounds = tabBounds,
                                        draggedId = activeId,
                                        dragStartIndex = dragStartIndex,
                                        dragDeltaX = dragDeltaX,
                                        spacingPx = spacingPx,
                                    )
                                }
                            }
                        }
                    }
                    delay(16L)
                }
            }

            Row(
                Modifier
                    .horizontalScroll(scrollState)
                    .padding(TAB_BAR_PADDING)
            ) {
                EqualOrNaturalTabsLayout(availablePxProvider = { availableWidthHolder.value }) {
                    groups.forEachIndexed { index, group ->
                        key(group.id) {
                            val serverFlow = remember(group.id, mainViewModel) {
                                mainViewModel.serversForGroup(group.id)
                            }
                            val isDragged = draggedId == group.id
                            val isAnyDragging = draggedId != null
                            val appliedTranslationX = if (isAnyDragging) {
                                if (isDragged) {
                                    dragDeltaX
                                } else {
                                    val rawShiftX = computeTabVisualShiftX(
                                        groups = groups,
                                        tabBounds = tabBounds,
                                        itemIndex = index,
                                        dragStartIndex = dragStartIndex,
                                        targetIndex = targetIndex,
                                        spacingPx = spacingPx,
                                    )
                                    animateFloatAsState(
                                        targetValue = rawShiftX,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                        label = "TabReorderShift",
                                    ).value
                                }
                            } else {
                                0f
                            }
                            val reorderEnabledForTab = canReorderTabs && group.id.isNotEmpty()
                            val latestIndex by rememberUpdatedState(index)
                            val dragModifier = remember(group.id, reorderEnabledForTab) {
                                if (!reorderEnabledForTab) {
                                    Modifier
                                } else {
                                    Modifier.pointerInput(group.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggedId = group.id
                                                dragStartIndex = latestIndex
                                                targetIndex = latestIndex
                                                dragDeltaX = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val current = latestGroups
                                                val origBounds = tabBounds[group.id]
                                                val firstReorderable = current.firstOrNull { it.id.isNotEmpty() }?.let { tabBounds[it.id] }
                                                val lastReorderable = current.lastOrNull { it.id.isNotEmpty() }?.let { tabBounds[it.id] }
                                                val minDeltaX = if (origBounds != null && firstReorderable != null) {
                                                    (firstReorderable.first - origBounds.first).toFloat()
                                                } else {
                                                    -10000f
                                                }
                                                val maxDeltaX = if (origBounds != null && lastReorderable != null) {
                                                    ((lastReorderable.first + lastReorderable.second) - (origBounds.first + origBounds.second)).toFloat()
                                                } else {
                                                    10000f
                                                }
                                                dragDeltaX = (dragDeltaX + dragAmount.x).coerceIn(minDeltaX, maxDeltaX)
                                                targetIndex = computeDraggedTabTargetIndex(
                                                    groups = current,
                                                    tabBounds = tabBounds,
                                                    draggedId = group.id,
                                                    dragStartIndex = dragStartIndex,
                                                    dragDeltaX = dragDeltaX,
                                                    spacingPx = spacingPx,
                                                )
                                            },
                                            onDragEnd = {
                                                val fromId = draggedId
                                                val toId = latestGroups.getOrNull(targetIndex)?.id
                                                draggedId = null
                                                dragStartIndex = -1
                                                targetIndex = -1
                                                dragDeltaX = 0f
                                                if (fromId != null && toId != null && fromId != toId && toId.isNotEmpty()) {
                                                    latestOnMoveTab(fromId, toId)
                                                }
                                            },
                                            onDragCancel = {
                                                draggedId = null
                                                dragStartIndex = -1
                                                targetIndex = -1
                                                dragDeltaX = 0f
                                            },
                                        )
                                    }
                                }
                            }

                            GroupTabItem(
                                group = group,
                                selected = index == selectedIndex,
                                isDragged = isDragged,
                                isAnyDragging = isAnyDragging,
                                translationX = appliedTranslationX,
                                onBoundsChanged = { leftPx, widthPx ->
                                    tabBounds[group.id] = leftPx to widthPx
                                },
                                dragModifier = dragModifier,
                                serverFlow = serverFlow,
                                onClick = { onTabClick(index) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lays the tabs out in a row. If every tab fits in an equal share of available space they all get
 * that share; otherwise, if they still fit together, the spare space is spread evenly; otherwise
 * they keep their natural width (the parent scrolls).
 */
@Composable
private fun EqualOrNaturalTabsLayout(
    availablePxProvider: () -> Int,
    content: @Composable () -> Unit
) {
    Layout(content = content) { measurables, _ ->
        if (measurables.isEmpty()) return@Layout layout(0, 0) {}

        val availablePx = availablePxProvider()
        val spacing = TAB_SPACING.roundToPx()
        val tabHeight = TAB_HEIGHT.roundToPx()
        val count = measurables.size
        val gaps = spacing * (count - 1)
        val natural = IntArray(count) { i -> measurables[i].maxIntrinsicWidth(tabHeight) }
        var naturalSum = 0
        var maxNatural = 0
        for (w in natural) {
            naturalSum += w
            if (w > maxNatural) maxNatural = w
        }
        val equalShare = (availablePx - gaps) / count

        val widths = when {
            availablePx <= 0 -> natural
            maxNatural <= equalShare -> IntArray(count) { equalShare }
            naturalSum + gaps <= availablePx -> {
                val extra = (availablePx - gaps - naturalSum) / count
                IntArray(count) { i -> natural[i] + extra }
            }
            else -> natural
        }

        var totalWidth = gaps
        val placeables = Array(count) { i ->
            totalWidth += widths[i]
            measurables[i].measure(Constraints.fixed(widths[i], tabHeight))
        }
        layout(totalWidth, tabHeight) {
            var x = 0
            for (placeable in placeables) {
                placeable.placeRelative(x, 0)
                x += placeable.width + spacing
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupTabItem(
    group: GroupMapItem,
    selected: Boolean,
    isDragged: Boolean,
    isAnyDragging: Boolean,
    translationX: Float,
    onBoundsChanged: (leftPx: Int, widthPx: Int) -> Unit,
    dragModifier: Modifier,
    serverFlow: StateFlow<List<ServersCache>>,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val bringIntoView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(LocalDensity.current) { SELECTED_TAB_MARGIN.toPx() }
    val liftScale = if (isAnyDragging) {
        animateFloatAsState(
            targetValue = if (isDragged) 1.06f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "TabPickupScale",
        ).value
    } else {
        1f
    }

    val countFlow: Flow<Int>? = remember(group.id, serverFlow) {
        if (group.id.isEmpty()) null else serverFlow.map { it.size }.distinctUntilChanged()
    }
    val initialCount = remember(group.id, serverFlow) {
        if (group.id.isEmpty()) 0 else serverFlow.value.size
    }

    // Bring the tab in with some room around it so the pill never ends up flush against the bar's
    // rounded edge; at the first and last tab the scroll stops at the bar's own inner padding.
    LaunchedEffect(selected, size, isAnyDragging) {
        if (selected && !isAnyDragging && size != IntSize.Zero) {
            bringIntoView.bringIntoView(
                Rect(-marginPx, 0f, size.width + marginPx, size.height.toFloat())
            )
        }
    }

    val pillColor = when {
        isDragged -> colors.primary.copy(alpha = 0.22f)
        selected -> colors.primary.copy(alpha = 0.12f)
        else -> Color.Transparent
    }

    val transformModifier = if (isAnyDragging) {
        Modifier.graphicsLayer {
            this.translationX = translationX
            scaleX = liftScale
            scaleY = liftScale
        }
    } else {
        Modifier
    }

    // One selectable node: name, count and selected state are announced together.
    Row(
        modifier = Modifier
            .zIndex(if (isDragged) 10f else 0f)
            .bringIntoViewRequester(bringIntoView)
            .onSizeChanged { size = it }
            .onPlaced { coords ->
                onBoundsChanged(coords.positionInParent().x.roundToInt(), coords.size.width)
            }
            .then(dragModifier)
            .then(transformModifier)
            .tactileClick(enabled = !isDragged, pressedScale = 0.97f, overshootScale = 1.0f)
            .clip(CircleShape)
            .background(pillColor)
            .then(
                if (isDragged) {
                    Modifier.border(1.dp, colors.primary.copy(alpha = 0.5f), CircleShape)
                } else {
                    Modifier
                }
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = group.remarks,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (selected || isDragged) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        if (countFlow != null) {
            TabCountBadge(
                countFlow = countFlow,
                initialCount = initialCount,
                active = selected || isDragged,
            )
        }
    }
}

@Composable
private fun TabCountBadge(
    countFlow: Flow<Int>,
    initialCount: Int,
    active: Boolean,
) {
    val count by countFlow.collectAsStateWithLifecycle(initialValue = initialCount)
    if (count <= 0) return
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.width(3.dp))
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            .clip(CircleShape)
            .background(if (active) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = if (active) colors.onPrimary else colors.surface,
            maxLines = 1
        )
    }
}
