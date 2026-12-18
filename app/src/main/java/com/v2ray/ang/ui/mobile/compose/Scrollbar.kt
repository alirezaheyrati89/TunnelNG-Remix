package com.v2ray.ang.ui.mobile.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.v2ray.ang.extension.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

data class ScrollbarConfig(
    val thickness: Dp = 4.dp,
    val minThumbSize: Dp = 24.dp,
    val thumbColor: Color = Color.Unspecified,
    val trackColor: Color = Color.Transparent,
    val padding: Dp = 2.dp,
    val cornerRadius: Dp = 2.dp,
    val fadeOutDurationMs: Int = 1500,
    val fadeAnimDurationMs: Int = 300,
)

private data class ScrollbarThumb(val offset: Float, val length: Float, val trackLength: Float)

private fun calculateThumb(
    viewport: Float,
    contentLength: Float,
    scrolled: Float,
    minLength: Float,
): ScrollbarThumb? {
    if (viewport <= 0f || contentLength <= viewport) return null
    val length = (viewport * viewport / contentLength).coerceAtLeast(minLength).coerceAtMost(viewport * 0.5f)
    val offset = (scrolled / (contentLength - viewport)).coerceIn(0f, 1f) * (viewport - length)
    return ScrollbarThumb(offset, length, viewport)
}

private fun DrawScope.drawVerticalScrollbar(
    thumb: ScrollbarThumb,
    alpha: Float,
    config: ScrollbarConfig,
    thumbColor: Color,
) {
    val thickness = config.thickness.toPx()
    val padding = config.padding.toPx()
    val radius = CornerRadius(config.cornerRadius.toPx())
    val x = if (layoutDirection == LayoutDirection.Rtl) padding else size.width - thickness - padding
    if (config.trackColor != Color.Transparent) {
        drawRoundRect(
            config.trackColor.copy(alpha = config.trackColor.alpha * alpha),
            Offset(x, 0f),
            Size(thickness, thumb.trackLength),
            radius,
        )
    }
    drawRoundRect(
        thumbColor.copy(alpha = thumbColor.alpha * alpha),
        Offset(x, thumb.offset),
        Size(thickness, thumb.length),
        radius,
    )
}

private fun DrawScope.drawHorizontalScrollbar(
    thumb: ScrollbarThumb,
    alpha: Float,
    config: ScrollbarConfig,
    thumbColor: Color,
) {
    val thickness = config.thickness.toPx()
    val y = size.height - thickness - config.padding.toPx()
    val radius = CornerRadius(config.cornerRadius.toPx())
    if (config.trackColor != Color.Transparent) {
        drawRoundRect(
            config.trackColor.copy(alpha = config.trackColor.alpha * alpha),
            Offset(0f, y),
            Size(thumb.trackLength, thickness),
            radius,
        )
    }
    drawRoundRect(
        thumbColor.copy(alpha = thumbColor.alpha * alpha),
        Offset(thumb.offset, y),
        Size(thumb.length, thickness),
        radius,
    )
}

fun Modifier.verticalScrollbar(
    scrollState: ScrollState,
    config: ScrollbarConfig = ScrollbarConfig(),
): Modifier = this.then(ScrollbarElement(ScrollbarTarget.VerticalScroll(scrollState), config))

fun Modifier.horizontalScrollbar(
    scrollState: ScrollState,
    config: ScrollbarConfig = ScrollbarConfig(),
): Modifier = this.then(ScrollbarElement(ScrollbarTarget.HorizontalScroll(scrollState), config))

fun Modifier.verticalScrollbar(
    lazyListState: LazyListState,
    config: ScrollbarConfig = ScrollbarConfig(),
): Modifier = this.then(ScrollbarElement(ScrollbarTarget.VerticalLazyList(lazyListState), config))

fun Modifier.verticalScrollbar(
    lazyGridState: LazyGridState,
    config: ScrollbarConfig = ScrollbarConfig(),
): Modifier = this.then(ScrollbarElement(ScrollbarTarget.VerticalLazyGrid(lazyGridState), config))

private sealed interface ScrollbarTarget {
    data class VerticalScroll(val state: ScrollState) : ScrollbarTarget
    data class HorizontalScroll(val state: ScrollState) : ScrollbarTarget
    data class VerticalLazyList(val state: LazyListState) : ScrollbarTarget
    data class VerticalLazyGrid(val state: LazyGridState) : ScrollbarTarget
}

private data class ScrollbarElement(
    val target: ScrollbarTarget,
    val config: ScrollbarConfig,
) : ModifierNodeElement<ScrollbarNode>() {
    override fun create(): ScrollbarNode = ScrollbarNode(target, config)

    override fun update(node: ScrollbarNode) {
        node.updateParams(target, config)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "scrollbar"
        properties["target"] = target
        properties["config"] = config
    }
}

private class ScrollbarNode(
    private var target: ScrollbarTarget,
    private var config: ScrollbarConfig,
) : Modifier.Node(), CompositionLocalConsumerModifierNode, DrawModifierNode {

    private var alphaValue: Float = 0f
    private var lastScrollNanos: Long = 0L
    private var observerJob: Job? = null
    private var fadeJob: Job? = null

    override fun onAttach() {
        startObserver()
    }

    override fun onDetach() {
        observerJob?.cancel()
        observerJob = null
        fadeJob?.cancel()
        fadeJob = null
        alphaValue = 0f
    }

    fun updateParams(newTarget: ScrollbarTarget, newConfig: ScrollbarConfig) {
        val targetChanged = target != newTarget
        target = newTarget
        config = newConfig
        if (targetChanged && isAttached) {
            observerJob?.cancel()
            fadeJob?.cancel()
            fadeJob = null
            alphaValue = 0f
            startObserver()
            invalidateDraw()
        }
    }

    private fun readPackedPosition(): Long = when (val t = target) {
        is ScrollbarTarget.VerticalScroll -> t.state.value.toLong()
        is ScrollbarTarget.HorizontalScroll -> t.state.value.toLong()
        is ScrollbarTarget.VerticalLazyList ->
            (t.state.firstVisibleItemIndex.toLong() shl 32) or
                (t.state.firstVisibleItemScrollOffset.toLong() and 0xFFFFFFFFL)
        is ScrollbarTarget.VerticalLazyGrid ->
            (t.state.firstVisibleItemIndex.toLong() shl 32) or
                (t.state.firstVisibleItemScrollOffset.toLong() and 0xFFFFFFFFL)
    }

    private fun startObserver() {
        observerJob = coroutineScope.launch {
            snapshotFlow { readPackedPosition() }
                .drop(1)
                .collect {
                    lastScrollNanos = System.nanoTime()
                    if (alphaValue != 1f) {
                        alphaValue = 1f
                        invalidateDraw()
                    }
                    ensureFadeLoop()
                }
        }
    }

    private fun ensureFadeLoop() {
        if (fadeJob?.isActive == true) return
        fadeJob = coroutineScope.launch {
            val fadeOutNs = config.fadeOutDurationMs.toLong() * 1_000_000L
            while (true) {
                val elapsedNs = System.nanoTime() - lastScrollNanos
                val remainingMs = (fadeOutNs - elapsedNs) / 1_000_000L
                if (remainingMs > 0L) {
                    delay(remainingMs)
                    continue
                }
                val startNanos = lastScrollNanos
                val anim = Animatable(alphaValue)
                anim.animateTo(0f, tween(config.fadeAnimDurationMs)) {
                    alphaValue = value
                    if (isAttached) invalidateDraw()
                }
                if (lastScrollNanos == startNanos) {
                    alphaValue = 0f
                    if (isAttached) invalidateDraw()
                    break
                } else {
                    alphaValue = 1f
                    if (isAttached) invalidateDraw()
                }
            }
            fadeJob = null
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = alphaValue
        if (alpha <= 0f) return
        val lifecycleState = currentValueOf(LocalLifecycleOwner).lifecycle.currentState
        if (lifecycleState != Lifecycle.State.RESUMED) return

        val thumbColor = if (config.thumbColor == Color.Unspecified) {
            currentValueOf(LocalScrollbarThumbColor)
        } else {
            config.thumbColor
        }
        val minThumbPx = config.minThumbSize.toPx()

        when (val t = target) {
            is ScrollbarTarget.VerticalScroll -> {
                val viewport = size.height
                val contentLength = viewport + t.state.maxValue
                val thumb = calculateThumb(viewport, contentLength, t.state.value.toFloat(), minThumbPx) ?: return
                drawVerticalScrollbar(thumb, alpha, config, thumbColor)
            }

            is ScrollbarTarget.HorizontalScroll -> {
                val viewport = size.width
                val contentLength = viewport + t.state.maxValue
                val thumb = calculateThumb(viewport, contentLength, t.state.value.toFloat(), minThumbPx) ?: return
                drawHorizontalScrollbar(thumb, alpha, config, thumbColor)
            }

            is ScrollbarTarget.VerticalLazyList -> {
                val layout = t.state.layoutInfo
                val visible = layout.visibleItemsInfo
                if (visible.isEmpty()) return
                var totalSize = 0
                for (i in visible.indices) {
                    totalSize += visible[i].size
                }
                val averageItemHeight = totalSize / visible.size.toFloat()
                val first = visible[0]
                val scrolled = first.index * averageItemHeight + layout.viewportStartOffset - first.offset
                val viewport = layout.viewportSize.height.toFloat()
                val contentLength = averageItemHeight * layout.totalItemsCount
                val thumb = calculateThumb(viewport, contentLength, scrolled, minThumbPx) ?: return
                drawVerticalScrollbar(thumb, alpha, config, thumbColor)
            }

            is ScrollbarTarget.VerticalLazyGrid -> {
                val layout = t.state.layoutInfo
                val visible = layout.visibleItemsInfo
                if (visible.isEmpty()) return

                // Allocation-free row aggregation over visible grid items.
                var rowCount = 0
                var rowHeightSum = 0L
                var firstRowColumns = 0
                var currentRow = Int.MIN_VALUE
                var currentRowMaxHeight = 0
                var firstRow = Int.MIN_VALUE

                for (i in visible.indices) {
                    val item = visible[i]
                    val row = item.row
                    val h = item.size.height
                    if (firstRow == Int.MIN_VALUE) {
                        firstRow = row
                    }
                    if (row == firstRow) {
                        firstRowColumns++
                    }
                    if (row != currentRow) {
                        if (currentRow != Int.MIN_VALUE) {
                            rowCount++
                            rowHeightSum += currentRowMaxHeight
                        }
                        currentRow = row
                        currentRowMaxHeight = h
                    } else if (h > currentRowMaxHeight) {
                        currentRowMaxHeight = h
                    }
                }
                if (currentRow != Int.MIN_VALUE) {
                    rowCount++
                    rowHeightSum += currentRowMaxHeight
                }
                if (rowCount == 0 || firstRowColumns <= 0) return

                val averageRowHeight = rowHeightSum.toFloat() / rowCount.toFloat()
                val totalRows = (layout.totalItemsCount + firstRowColumns - 1) / firstRowColumns
                val first = visible[0]
                val scrolled = first.row * averageRowHeight + layout.viewportStartOffset - first.offset.y
                val viewport = layout.viewportSize.height.toFloat()
                val contentLength = averageRowHeight * totalRows
                val thumb = calculateThumb(viewport, contentLength, scrolled, minThumbPx) ?: return
                drawVerticalScrollbar(thumb, alpha, config, thumbColor)
            }
        }
    }
}
