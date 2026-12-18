package com.v2ray.ang.ui.mobile.compose

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.ViewParent
import android.view.Window
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

internal const val OVERLAY_ALPHA = 0.5f
internal const val DISABLED_BLUR_OVERLAY_ALPHA = 0.9f
private const val BLUR_DOWNSAMPLE_SCALE = 0.125f
internal const val MAX_BLUR_RADIUS_PX = 9f
private const val POPUP_MOTION_TOLERANCE_PX = 2
private const val BACKDROP_MIN_REFRESH_NS = 56_000_000L
private const val BACKDROP_MIN_SKIPPED_DRAWS = 2
private const val OVERLAY_CROP_AREA_THRESHOLD = 0.60f
private val DEFAULT_BLUR_RADIUS = 3.dp

internal fun clampBlurRadiusPx(rawPx: Float): Float = rawPx.coerceIn(0f, MAX_BLUR_RADIUS_PX)

internal fun effectiveOverlayAlpha(blurDisabled: Boolean): Float =
    if (blurDisabled) DISABLED_BLUR_OVERLAY_ALPHA else OVERLAY_ALPHA

fun translucentOverlayColor(color: Color, blurDisabled: Boolean = false): Color =
    color.copy(alpha = effectiveOverlayAlpha(blurDisabled))

/**
 * Coordinates of a Compose backdrop region or overlay in screen pixel space.
 */
internal class ScreenRectHolder {
    var localRootX: Float = 0f
    var localRootY: Float = 0f
    var screenX: Float = 0f
    var screenY: Float = 0f
    var widthPx: Int = 0
    var heightPx: Int = 0

    fun updateFrom(coords: LayoutCoordinates, view: View, scratchLoc: IntArray): Boolean {
        if (!coords.isAttached || !view.isAttachedToWindow) return false
        val rootPos = coords.positionInRoot()
        view.getLocationOnScreen(scratchLoc)
        val newX = scratchLoc[0] + rootPos.x
        val newY = scratchLoc[1] + rootPos.y
        val newW = coords.size.width
        val newH = coords.size.height
        localRootX = rootPos.x
        localRootY = rootPos.y
        val changed = abs(screenX - newX) > 0.5f ||
            abs(screenY - newY) > 0.5f ||
            widthPx != newW ||
            heightPx != newH
        if (changed) {
            screenX = newX
            screenY = newY
            widthPx = newW
            heightPx = newH
        }
        return changed
    }

    fun refreshWindowLocation(view: View, scratchLoc: IntArray) {
        if (!view.isAttachedToWindow) return
        view.getLocationOnScreen(scratchLoc)
        screenX = scratchLoc[0] + localRootX
        screenY = scratchLoc[1] + localRootY
    }
}

internal class BackdropBlurOwnershipState {
    var activeOwner: Any? = null
    var enabled: Boolean = false
    var hasRecordedFrame: Boolean = false
    var frameToken: Long = 0L

    fun update(owner: Any, effectiveEnabled: Boolean): Boolean {
        if (effectiveEnabled) {
            activeOwner = owner
            if (!enabled) {
                enabled = true
            }
            return true
        }
        if (activeOwner === owner || activeOwner == null) {
            activeOwner = null
            enabled = false
            hasRecordedFrame = false
        }
        return false
    }

    fun release(owner: Any) {
        if (activeOwner === owner) {
            activeOwner = null
            enabled = false
            hasRecordedFrame = false
        }
    }
}

/**
 * Holds a GPU-recorded Compose [GraphicsLayer] and a single shared quarter-resolution blurred
 * [GraphicsLayer] for a specific content subtree (e.g. the active server list or drawer backdrop).
 *
 * All floating overlays over the same source (top tab bar, subscription info card, bottom bar)
 * blit their cropped bounds directly from [blurredLayer], running at most ONE downsample +
 * [BlurEffect] pass per frame without mutating Compose Snapshot state during layout or draw.
 */
internal interface BackdropOverlayTarget {
    val lastDrawnFrameToken: Long get() = -1L
    fun onBackdropUpdated()
    fun syncIfStale(latestFrameToken: Long) {
        if (lastDrawnFrameToken != latestFrameToken) {
            onBackdropUpdated()
        }
    }
}

@Stable
class BackdropBlurSource internal constructor(
    internal val layer: GraphicsLayer,
    internal val blurredLayer: GraphicsLayer,
) {
    internal val bounds = ScreenRectHolder()
    internal val ownership = BackdropBlurOwnershipState()
    private val overlays = ArrayList<BackdropOverlayTarget>(4)
    private var pendingOverlaySync = false

    internal var activeOwner: Any?
        get() = ownership.activeOwner
        set(value) {
            ownership.activeOwner = value
        }
    internal var enabled: Boolean
        get() = ownership.enabled
        set(value) {
            ownership.enabled = value
        }
    internal var hasRecordedFrame: Boolean
        get() = ownership.hasRecordedFrame
        set(value) {
            ownership.hasRecordedFrame = value
        }
    internal var frameToken: Long
        get() = ownership.frameToken
        set(value) {
            ownership.frameToken = value
        }

    internal var blurredFrameToken: Long = -1L
    internal var blurredScaledRadius: Float = -1f
    internal var blurredLayerWidth: Int = -1
    internal var blurredLayerHeight: Int = -1
    internal var cachedScaledRadius: Float = -1f
    internal var cachedBlurEffect: BlurEffect? = null
    internal var invalidateSourceDraw: (() -> Unit)? = null

    internal fun hasAttachedOverlays(): Boolean = overlays.isNotEmpty()

    internal fun attachOverlay(target: BackdropOverlayTarget) {
        if (!overlays.contains(target)) {
            val wasEmpty = overlays.isEmpty()
            overlays.add(target)
            if (wasEmpty && enabled && !hasRecordedFrame) {
                invalidateSourceDraw?.invoke()
            }
        }
    }

    internal fun detachOverlay(target: BackdropOverlayTarget) {
        overlays.remove(target)
    }

    internal fun resetBlurCache() {
        blurredFrameToken = -1L
    }

    internal fun notifyOverlays() {
        if (overlays.isEmpty()) return
        for (i in overlays.size - 1 downTo 0) {
            if (i < overlays.size) {
                overlays[i].onBackdropUpdated()
            }
        }
    }

    internal fun notifyStaleOverlays(latestFrameToken: Long = frameToken) {
        if (overlays.isEmpty()) return
        for (i in overlays.size - 1 downTo 0) {
            if (i < overlays.size) {
                overlays[i].syncIfStale(latestFrameToken)
            }
        }
    }

    internal fun scheduleStaleOverlaySync(view: View) {
        if (overlays.isEmpty() || pendingOverlaySync) return
        pendingOverlaySync = true
        val posted = view.post {
            pendingOverlaySync = false
            notifyStaleOverlays(frameToken)
        }
        if (!posted) {
            pendingOverlaySync = false
            notifyStaleOverlays(frameToken)
        }
    }
}

/**
 * Coordinates single-owner activation for a shared [BackdropBlurSource] so adjacent/offscreen
 * pager pages or detaching nodes never wipe the active page's recorded blur state.
 */
internal fun updateBackdropBlurOwnership(
    source: BackdropBlurSource,
    owner: Any,
    effectiveEnabled: Boolean,
): Boolean = source.ownership.update(owner, effectiveEnabled)

internal fun releaseBackdropBlurOwnership(source: BackdropBlurSource, owner: Any) {
    val wasEnabled = source.ownership.enabled && source.ownership.activeOwner === owner
    source.ownership.release(owner)
    if (wasEnabled && !source.ownership.enabled) {
        source.resetBlurCache()
        source.notifyOverlays()
    }
}

@Composable
fun rememberBackdropBlurSource(): BackdropBlurSource {
    val layer = rememberGraphicsLayer()
    val blurredLayer = rememberGraphicsLayer()
    return remember(layer, blurredLayer) { BackdropBlurSource(layer, blurredLayer) }
}

/**
 * Records this composable subtree into [source] when [enabled] is true and blur is not disabled,
 * so floating overlays can crop and blur their bounds without re-recording on every overlay.
 *
 * Implemented as a pure [ModifierNodeElement] (zero `Modifier.composed` overhead).
 */
fun Modifier.backdropBlurSource(
    source: BackdropBlurSource?,
    enabled: Boolean = true,
    enabledProvider: (() -> Boolean)? = null,
): Modifier {
    if (source == null) return this
    return this.then(BackdropBlurSourceElement(source, enabled, enabledProvider))
}

private data class BackdropBlurSourceElement(
    val source: BackdropBlurSource,
    val enabled: Boolean,
    val enabledProvider: (() -> Boolean)? = null,
) : ModifierNodeElement<BackdropBlurSourceNode>() {
    override fun create(): BackdropBlurSourceNode =
        BackdropBlurSourceNode(source, enabled, enabledProvider)

    override fun update(node: BackdropBlurSourceNode) {
        node.updateParams(source, enabled, enabledProvider)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "backdropBlurSource"
        properties["enabled"] = enabled
    }
}

private class BackdropBlurSourceNode(
    private var source: BackdropBlurSource,
    private var enabled: Boolean,
    private var enabledProvider: (() -> Boolean)?,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    GlobalPositionAwareModifierNode,
    LayoutAwareModifierNode,
    DrawModifierNode {

    private val screenLoc = IntArray(2)
    private var lastCoordinates: LayoutCoordinates? = null
    private var lastRecordEndNanos: Long = 0L
    private var skippedDrawCount: Int = 0
    private var isCatchUpPending: Boolean = false
    private var lastRecordedWidth: Int = 0
    private var lastRecordedHeight: Int = 0
    private var catchUpJob: Job? = null
    private val invalidateTrigger: () -> Unit = {
        if (isAttached) {
            invalidateDraw()
        }
    }

    fun updateParams(
        newSource: BackdropBlurSource,
        newEnabled: Boolean,
        newEnabledProvider: (() -> Boolean)?,
    ) {
        val changed = source !== newSource ||
            enabled != newEnabled ||
            enabledProvider !== newEnabledProvider
        if (source !== newSource) {
            if (source.invalidateSourceDraw === invalidateTrigger) {
                source.invalidateSourceDraw = null
            }
            releaseBackdropBlurOwnership(source, this)
            lastRecordEndNanos = 0L
            skippedDrawCount = 0
            isCatchUpPending = false
            lastRecordedWidth = 0
            lastRecordedHeight = 0
        }
        source = newSource
        enabled = newEnabled
        enabledProvider = newEnabledProvider
        if (!newEnabled && newEnabledProvider == null) {
            releaseBackdropBlurOwnership(source, this)
        }
        if (changed && isAttached) {
            invalidateDraw()
        }
    }

    override fun onDetach() {
        catchUpJob?.cancel()
        catchUpJob = null
        isCatchUpPending = false
        skippedDrawCount = 0
        lastCoordinates = null
        if (source.invalidateSourceDraw === invalidateTrigger) {
            source.invalidateSourceDraw = null
        }
        releaseBackdropBlurOwnership(source, this)
    }

    private fun handleLayoutCoordinates(coordinates: LayoutCoordinates) {
        if (!isAttached) return
        lastCoordinates = coordinates
        if (currentValueOf(LocalBlurDisabled)) return
        if (!source.enabled || !source.hasAttachedOverlays()) return
        if (source.activeOwner === this || source.activeOwner == null) {
            val view = currentValueOf(LocalView)
            val changed = source.bounds.updateFrom(coordinates, view, screenLoc)
            if (changed) {
                source.frameToken++
                source.scheduleStaleOverlaySync(view)
            }
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        handleLayoutCoordinates(coordinates)
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        handleLayoutCoordinates(coordinates)
    }

    private fun scheduleCatchUpRecord(remainingNs: Long) {
        if (!isAttached || catchUpJob?.isActive == true) return
        val delayMs = ((remainingNs / 1_000_000L) + 10L).coerceIn(32L, 72L)
        catchUpJob = coroutineScope.launch {
            delay(delayMs)
            catchUpJob = null
            if (isAttached) {
                isCatchUpPending = true
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val blurDisabled = currentValueOf(LocalBlurDisabled)
        val rawEnabled = enabledProvider?.invoke() ?: enabled
        val effectiveEnabled = rawEnabled &&
            !blurDisabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val wasEnabled = source.enabled
        val ownsSource = updateBackdropBlurOwnership(source, this, effectiveEnabled)
        if (ownsSource) {
            source.invalidateSourceDraw = invalidateTrigger
        } else if (source.invalidateSourceDraw === invalidateTrigger) {
            source.invalidateSourceDraw = null
        }
        val validSize = size.width.isFinite() && size.height.isFinite() && size.width >= 1f && size.height >= 1f
        if (ownsSource && validSize && source.hasAttachedOverlays()) {
            val view = currentValueOf(LocalView)
            if (!wasEnabled || !source.hasRecordedFrame || source.bounds.widthPx <= 0) {
                lastCoordinates?.let { coords ->
                    if (coords.isAttached) {
                        source.bounds.updateFrom(coords, view, screenLoc)
                    }
                }
            }
            val now = System.nanoTime()
            val sizeW = size.width.roundToInt()
            val sizeH = size.height.roundToInt()
            val sizeChanged = sizeW != lastRecordedWidth || sizeH != lastRecordedHeight
            val elapsed = now - lastRecordEndNanos
            val catchUpDue = isCatchUpPending
            isCatchUpPending = false
            val cooldownSatisfied = elapsed >= BACKDROP_MIN_REFRESH_NS &&
                (skippedDrawCount >= BACKDROP_MIN_SKIPPED_DRAWS || catchUpDue)
            val mustRecordNow = !wasEnabled ||
                !source.hasRecordedFrame ||
                sizeChanged ||
                cooldownSatisfied
            if (mustRecordNow) {
                catchUpJob?.cancel()
                catchUpJob = null
                skippedDrawCount = 0
                source.layer.record {
                    this@draw.drawContent()
                }
                source.frameToken++
                source.hasRecordedFrame = true
                lastRecordedWidth = sizeW
                lastRecordedHeight = sizeH
                drawLayer(source.layer)
                lastRecordEndNanos = System.nanoTime()
                source.scheduleStaleOverlaySync(view)
            } else {
                skippedDrawCount++
                drawContent()
                scheduleCatchUpRecord(BACKDROP_MIN_REFRESH_NS - elapsed)
            }
        } else {
            catchUpJob?.cancel()
            catchUpJob = null
            isCatchUpPending = false
            skippedDrawCount = 0
            if (wasEnabled && !source.enabled) {
                source.resetBlurCache()
                source.notifyOverlays()
            }
            drawContent()
        }
    }
}

/**
 * Renders a 50% translucent surface with light GPU-accelerated backdrop blur (<= 9px) cropped
 * strictly to [shape] by blitting from [backdropSource]'s single shared downsampled blur pass.
 * When `LocalBlurDisabled.current` is true, fast-paths immediately to 90% opaque transparency
 * with zero offscreen layers or coordinate math.
 */
fun Modifier.translucentBlurredOverlay(
    backdropSource: BackdropBlurSource?,
    containerColor: Color,
    borderColor: Color? = null,
    shape: Shape = RectangleShape,
    blurRadius: Dp = DEFAULT_BLUR_RADIUS,
    fallbackBackground: Color? = null,
    invalidateOnDraw: (() -> Any?)? = null,
    activeProvider: (() -> Boolean)? = null,
): Modifier {
    val clipped = this
        .clip(shape)
        .then(
            TranslucentBlurredOverlayElement(
                backdropSource = backdropSource,
                containerColor = containerColor,
                blurRadius = blurRadius,
                fallbackBackground = fallbackBackground,
                invalidateOnDraw = invalidateOnDraw,
                activeProvider = activeProvider,
            )
        )
    return if (borderColor != null) {
        clipped.border(width = 0.5.dp, color = borderColor, shape = shape)
    } else {
        clipped
    }
}

private data class TranslucentBlurredOverlayElement(
    val backdropSource: BackdropBlurSource?,
    val containerColor: Color,
    val blurRadius: Dp,
    val fallbackBackground: Color?,
    val invalidateOnDraw: (() -> Any?)?,
    val activeProvider: (() -> Boolean)?,
) : ModifierNodeElement<TranslucentBlurredOverlayNode>() {
    override fun create(): TranslucentBlurredOverlayNode = TranslucentBlurredOverlayNode(
        backdropSource = backdropSource,
        containerColor = containerColor,
        blurRadius = blurRadius,
        fallbackBackground = fallbackBackground,
        invalidateOnDraw = invalidateOnDraw,
        activeProvider = activeProvider,
    )

    override fun update(node: TranslucentBlurredOverlayNode) {
        node.updateParams(
            backdropSource = backdropSource,
            containerColor = containerColor,
            blurRadius = blurRadius,
            fallbackBackground = fallbackBackground,
            invalidateOnDraw = invalidateOnDraw,
            activeProvider = activeProvider,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "translucentBlurredOverlay"
        properties["blurRadius"] = blurRadius
    }
}

private class TranslucentBlurredOverlayNode(
    private var backdropSource: BackdropBlurSource?,
    private var containerColor: Color,
    private var blurRadius: Dp,
    private var fallbackBackground: Color?,
    private var invalidateOnDraw: (() -> Any?)?,
    private var activeProvider: (() -> Boolean)?,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    GlobalPositionAwareModifierNode,
    LayoutAwareModifierNode,
    DrawModifierNode,
    BackdropOverlayTarget {

    private val overlayBounds = ScreenRectHolder()
    private val screenLoc = IntArray(2)
    private var lastCoordinates: LayoutCoordinates? = null
    private var attachedSource: BackdropBlurSource? = null
    private var cropLayer: GraphicsLayer? = null
    private var cropFrameToken: Long = -1L
    private var cropScaledRadius: Float = -1f
    private var cropRelX: Float = Float.NaN
    private var cropRelY: Float = Float.NaN
    private var cropOverlayW: Int = -1
    private var cropOverlayH: Int = -1
    private var cropCachedRadius: Float = -1f
    private var cropCachedEffect: BlurEffect? = null

    override var lastDrawnFrameToken: Long = -1L
        private set

    override fun onAttach() {
        syncSourceAttachment()
    }

    override fun onDetach() {
        attachedSource?.detachOverlay(this)
        attachedSource = null
        lastCoordinates = null
        releaseCropLayer()
    }

    private fun releaseCropLayer() {
        cropLayer?.let { layer ->
            runCatching { requireGraphicsContext().releaseGraphicsLayer(layer) }
        }
        cropLayer = null
        cropFrameToken = -1L
    }

    fun updateParams(
        backdropSource: BackdropBlurSource?,
        containerColor: Color,
        blurRadius: Dp,
        fallbackBackground: Color?,
        invalidateOnDraw: (() -> Any?)?,
        activeProvider: (() -> Boolean)?,
    ) {
        val changed = this.backdropSource !== backdropSource ||
            this.containerColor != containerColor ||
            this.blurRadius != blurRadius ||
            this.fallbackBackground != fallbackBackground ||
            this.invalidateOnDraw !== invalidateOnDraw ||
            this.activeProvider !== activeProvider
        if (this.backdropSource !== backdropSource) {
            cropFrameToken = -1L
            lastDrawnFrameToken = -1L
        }
        this.backdropSource = backdropSource
        this.containerColor = containerColor
        this.blurRadius = blurRadius
        this.fallbackBackground = fallbackBackground
        this.invalidateOnDraw = invalidateOnDraw
        this.activeProvider = activeProvider
        if (isAttached) {
            syncSourceAttachment()
            if (changed) {
                invalidateDraw()
            }
        }
    }

    private fun syncSourceAttachment() {
        if (!isAttached) return
        val isActive = activeProvider?.invoke() ?: true
        val desired = if (isActive && !currentValueOf(LocalBlurDisabled) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            backdropSource
        } else {
            null
        }
        if (attachedSource !== desired) {
            attachedSource?.detachOverlay(this)
            attachedSource = desired
            desired?.attachOverlay(this)
            lastDrawnFrameToken = -1L
        }
    }

    override fun onBackdropUpdated() {
        if (!isAttached) return
        if (activeProvider?.invoke() == false) return
        invalidateDraw()
    }

    private fun handleLayoutCoordinates(coordinates: LayoutCoordinates) {
        if (!isAttached) return
        lastCoordinates = coordinates
        if (activeProvider?.invoke() == false) return
        val view = currentValueOf(LocalView)
        if (!currentValueOf(LocalBlurDisabled) && !view.isInEditMode) {
            if (overlayBounds.updateFrom(coordinates, view, screenLoc)) {
                invalidateDraw()
            }
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        handleLayoutCoordinates(coordinates)
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        handleLayoutCoordinates(coordinates)
    }

    override fun ContentDrawScope.draw() {
        val blurDisabled = currentValueOf(LocalBlurDisabled)
        val view = currentValueOf(LocalView)
        syncSourceAttachment()
        val src = backdropSource

        if (activeProvider?.invoke() == false) {
            releaseCropLayer()
            drawContent()
            return
        }

        if (blurDisabled || view.isInEditMode || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || src == null) {
            releaseCropLayer()
            drawRect(translucentOverlayColor(containerColor, blurDisabled))
            drawContent()
            return
        }

        invalidateOnDraw?.invoke()
        if (overlayBounds.widthPx <= 0 || overlayBounds.heightPx <= 0) {
            lastCoordinates?.let { coords ->
                if (coords.isAttached) {
                    overlayBounds.updateFrom(coords, view, screenLoc)
                }
            }
        }
        val frameReady = src.hasRecordedFrame
        val currentFrameToken = src.frameToken
        val validDrawSize = size.width.isFinite() && size.height.isFinite() && size.width >= 1f && size.height >= 1f
        val overlayW = if (validDrawSize) size.width.toInt().coerceAtLeast(overlayBounds.widthPx) else 0
        val overlayH = if (validDrawSize) size.height.toInt().coerceAtLeast(overlayBounds.heightPx) else 0
        val blurRadiusPx = clampBlurRadiusPx(with(currentValueOf(LocalDensity)) { blurRadius.toPx() })

        if (
            src.enabled &&
            frameReady &&
            src.bounds.widthPx > 0 &&
            src.bounds.heightPx > 0 &&
            overlayW > 0 &&
            overlayH > 0 &&
            blurRadiusPx > 0f
        ) {
            val scaledRadius = (blurRadiusPx * BLUR_DOWNSAMPLE_SCALE).coerceIn(0.65f, 1.8f)
            val relX = overlayBounds.screenX - src.bounds.screenX
            val relY = overlayBounds.screenY - src.bounds.screenY
            val srcArea = src.bounds.widthPx.toLong() * src.bounds.heightPx.toLong()
            val overlayArea = overlayW.toLong() * overlayH.toLong()
            val usePerOverlayCrop = invalidateOnDraw == null &&
                srcArea > 0L &&
                overlayArea <= (srcArea * OVERLAY_CROP_AREA_THRESHOLD).toLong()

            if (usePerOverlayCrop) {
                val padPx = ceil(blurRadiusPx).coerceAtLeast(1f)
                val scaledPad = padPx * BLUR_DOWNSAMPLE_SCALE
                val cropBufW = ceil((overlayW + padPx * 2f) * BLUR_DOWNSAMPLE_SCALE).toInt().coerceIn(3, 16384)
                val cropBufH = ceil((overlayH + padPx * 2f) * BLUR_DOWNSAMPLE_SCALE).toInt().coerceIn(3, 16384)
                val layer = cropLayer ?: requireGraphicsContext().createGraphicsLayer().also { cropLayer = it }

                if (
                    cropFrameToken != currentFrameToken ||
                    cropScaledRadius != scaledRadius ||
                    cropOverlayW != overlayW ||
                    cropOverlayH != overlayH ||
                    abs(cropRelX - relX) > 0.5f ||
                    abs(cropRelY - relY) > 0.5f
                ) {
                    val blurEffect = if (cropCachedRadius == scaledRadius && cropCachedEffect != null) {
                        cropCachedEffect!!
                    } else {
                        BlurEffect(
                            radiusX = scaledRadius,
                            radiusY = scaledRadius,
                            edgeTreatment = TileMode.Clamp,
                        ).also {
                            cropCachedRadius = scaledRadius
                            cropCachedEffect = it
                        }
                    }
                    if (layer.renderEffect != blurEffect) {
                        layer.renderEffect = blurEffect
                    }
                    val resolvedFallback = fallbackBackground ?: currentValueOf(LocalOverlayFallbackColor)
                    layer.record(size = IntSize(cropBufW, cropBufH)) {
                        if (resolvedFallback != Color.Unspecified) {
                            drawRect(resolvedFallback)
                        }
                        scale(
                            scaleX = BLUR_DOWNSAMPLE_SCALE,
                            scaleY = BLUR_DOWNSAMPLE_SCALE,
                            pivot = Offset.Zero,
                        ) {
                            translate(
                                left = -(relX - padPx),
                                top = -(relY - padPx),
                            ) {
                                drawLayer(src.layer)
                            }
                        }
                    }
                    cropFrameToken = currentFrameToken
                    cropScaledRadius = scaledRadius
                    cropRelX = relX
                    cropRelY = relY
                    cropOverlayW = overlayW
                    cropOverlayH = overlayH
                }

                clipRect(0f, 0f, size.width, size.height) {
                    scale(
                        scaleX = 1f / BLUR_DOWNSAMPLE_SCALE,
                        scaleY = 1f / BLUR_DOWNSAMPLE_SCALE,
                        pivot = Offset.Zero,
                    ) {
                        translate(
                            left = -scaledPad,
                            top = -scaledPad,
                        ) {
                            drawLayer(layer)
                        }
                    }
                }
            } else {
                val bufW = ceil(src.bounds.widthPx * BLUR_DOWNSAMPLE_SCALE).toInt().coerceIn(1, 16384)
                val bufH = ceil(src.bounds.heightPx * BLUR_DOWNSAMPLE_SCALE).toInt().coerceIn(1, 16384)

                if (
                    src.blurredFrameToken != currentFrameToken ||
                    src.blurredScaledRadius != scaledRadius ||
                    src.blurredLayerWidth != bufW ||
                    src.blurredLayerHeight != bufH
                ) {
                    val blurEffect = if (src.cachedScaledRadius == scaledRadius && src.cachedBlurEffect != null) {
                        src.cachedBlurEffect!!
                    } else {
                        BlurEffect(
                            radiusX = scaledRadius,
                            radiusY = scaledRadius,
                            edgeTreatment = TileMode.Clamp,
                        ).also {
                            src.cachedScaledRadius = scaledRadius
                            src.cachedBlurEffect = it
                        }
                    }
                    if (src.blurredLayer.renderEffect != blurEffect) {
                        src.blurredLayer.renderEffect = blurEffect
                    }
                    val resolvedFallback = fallbackBackground ?: currentValueOf(LocalOverlayFallbackColor)
                    src.blurredLayer.record(size = IntSize(bufW, bufH)) {
                        if (resolvedFallback != Color.Unspecified) {
                            drawRect(resolvedFallback)
                        }
                        scale(
                            scaleX = BLUR_DOWNSAMPLE_SCALE,
                            scaleY = BLUR_DOWNSAMPLE_SCALE,
                            pivot = Offset.Zero,
                        ) {
                            drawLayer(src.layer)
                        }
                    }
                    src.blurredFrameToken = currentFrameToken
                    src.blurredScaledRadius = scaledRadius
                    src.blurredLayerWidth = bufW
                    src.blurredLayerHeight = bufH
                }

                clipRect(0f, 0f, size.width, size.height) {
                    scale(
                        scaleX = 1f / BLUR_DOWNSAMPLE_SCALE,
                        scaleY = 1f / BLUR_DOWNSAMPLE_SCALE,
                        pivot = Offset.Zero,
                    ) {
                        translate(
                            left = -relX * BLUR_DOWNSAMPLE_SCALE,
                            top = -relY * BLUR_DOWNSAMPLE_SCALE,
                        ) {
                            drawLayer(src.blurredLayer)
                        }
                    }
                }
            }
            lastDrawnFrameToken = currentFrameToken
        }

        drawRect(translucentOverlayColor(containerColor, blurDisabled = false))
        drawContent()
    }
}

/**
 * Lightweight frosted translucent fallback surface when no backdrop blur source is available.
 */
fun Modifier.translucentOverlay(
    containerColor: Color,
    borderColor: Color? = null,
    shape: Shape = RectangleShape,
    alpha: Float = OVERLAY_ALPHA,
): Modifier {
    val translucentColor = containerColor.copy(alpha = alpha)
    val base = clip(shape).drawWithContent {
        drawRect(translucentColor)
        drawContent()
    }
    return if (borderColor != null) {
        base.border(width = 0.5.dp, color = borderColor, shape = shape)
    } else {
        base
    }
}

/**
 * Safely captures the underlying Activity window surface into a quarter-resolution [Bitmap] on demand
 * via asynchronous [PixelCopy], completely avoiding synchronous View.draw() or cross-window RenderNode
 * sharing (which can abort HWUI when rendered inside Popup or Dialog windows).
 */
@Stable
class WindowBackdropHost internal constructor() {
    internal var hostView: View? = null
    internal var backdropBitmap: Bitmap? = null
    internal val hostLocation = IntArray(2)
    internal var hostWidth: Int = 0
    internal var hostHeight: Int = 0
    internal var snapshotVersion by mutableIntStateOf(0)
        private set

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeConsumers = 0
    private var captureSeq = 0

    internal fun attachHostView(view: View) {
        hostView = view
    }

    internal fun acquire(consumerView: View) {
        activeConsumers++
        if (activeConsumers == 1) {
            captureNow()
        }
    }

    internal fun release() {
        activeConsumers = (activeConsumers - 1).coerceAtLeast(0)
        if (activeConsumers == 0) {
            captureSeq++
            // Retain backdropBitmap as a reusable allocation across quick menu/dialog opens.
            snapshotVersion = 0
            hostWidth = 0
            hostHeight = 0
        }
    }

    internal fun clear() {
        activeConsumers = 0
        captureSeq++
        backdropBitmap = null
        snapshotVersion = 0
        hostWidth = 0
        hostHeight = 0
    }

    private fun captureNow() {
        val anchor = hostView ?: return
        if (!anchor.isAttachedToWindow) return
        val activity = anchor.context.findActivity() ?: return
        if (activity.isFinishing || activity.isDestroyed) return
        val window = activity.window ?: return
        val decor = window.decorView
        if (!decor.isAttachedToWindow || !decor.isLaidOut || decor.width <= 0 || decor.height <= 0) {
            return
        }

        val w = decor.width
        val h = decor.height
        val scaledW = ceil(w * BLUR_DOWNSAMPLE_SCALE).toInt().coerceAtLeast(1)
        val scaledH = ceil(h * BLUR_DOWNSAMPLE_SCALE).toInt().coerceAtLeast(1)
        val screenLoc = IntArray(2)
        decor.getLocationOnScreen(screenLoc)
        val seq = ++captureSeq

        runCatching {
            val reusable = backdropBitmap
            val dest = if (reusable != null && !reusable.isRecycled && reusable.width == scaledW && reusable.height == scaledH) {
                reusable
            } else {
                Bitmap.createBitmap(scaledW, scaledH, Bitmap.Config.ARGB_8888)
            }
            PixelCopy.request(
                window,
                null,
                dest,
                { result ->
                    if (
                        result == PixelCopy.SUCCESS &&
                        activeConsumers > 0 &&
                        seq == captureSeq &&
                        !activity.isFinishing &&
                        !activity.isDestroyed
                    ) {
                        hostLocation[0] = screenLoc[0]
                        hostLocation[1] = screenLoc[1]
                        hostWidth = w
                        hostHeight = h
                        backdropBitmap = dest
                        snapshotVersion++
                    }
                },
                mainHandler,
            )
        }
    }
}

val LocalWindowBackdropHost = compositionLocalOf<WindowBackdropHost?> { null }

@Composable
fun rememberWindowBackdropHost(rootView: View): WindowBackdropHost {
    val host = remember { WindowBackdropHost() }
    SideEffect {
        if (!rootView.isInEditMode) {
            host.attachHostView(rootView)
        }
    }
    DisposableEffect(host) {
        onDispose { host.clear() }
    }
    return host
}

private class BlurredCropEntry(
    val version: Int,
    val screenX: Int,
    val screenY: Int,
    val width: Int,
    val height: Int,
    val blurRadiusPx: Float,
    val bitmap: Bitmap,
    val srcRect: Rect,
)

private class BlurredCropCache {
    var entry: BlurredCropEntry? = null
    val dstRect = Rect()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun drawBlurredRegion(
        canvas: Canvas,
        host: WindowBackdropHost,
        screenX: Float,
        screenY: Float,
        overlayW: Int,
        overlayH: Int,
        blurRadiusPx: Float,
        fallbackArgb: Int,
    ): Boolean {
        val srcBitmap = host.backdropBitmap ?: return false
        val hostW = host.hostWidth
        val hostH = host.hostHeight
        val version = host.snapshotVersion
        if (version <= 0 || hostW <= 0 || hostH <= 0 || overlayW <= 0 || overlayH <= 0 || blurRadiusPx <= 0f) {
            return false
        }

        val roundedX = screenX.roundToInt()
        val roundedY = screenY.roundToInt()
        val cached = entry
        val resolved = if (
            cached != null &&
            cached.version == version &&
            abs(cached.screenX - roundedX) <= POPUP_MOTION_TOLERANCE_PX &&
            abs(cached.screenY - roundedY) <= POPUP_MOTION_TOLERANCE_PX &&
            abs(cached.width - overlayW) <= POPUP_MOTION_TOLERANCE_PX &&
            abs(cached.height - overlayH) <= POPUP_MOTION_TOLERANCE_PX &&
            cached.blurRadiusPx == blurRadiusPx
        ) {
            cached
        } else {
            createBlurredCrop(
                version = version,
                srcBitmap = srcBitmap,
                hostX = host.hostLocation[0],
                hostY = host.hostLocation[1],
                hostW = hostW,
                hostH = hostH,
                overlayX = roundedX,
                overlayY = roundedY,
                overlayW = overlayW,
                overlayH = overlayH,
                blurRadiusPx = blurRadiusPx,
                fallbackArgb = fallbackArgb,
            )?.also { entry = it }
        } ?: return false

        dstRect.set(0, 0, overlayW, overlayH)
        canvas.drawBitmap(resolved.bitmap, resolved.srcRect, dstRect, paint)
        return true
    }
}

private fun createBlurredCrop(
    version: Int,
    srcBitmap: Bitmap,
    hostX: Int,
    hostY: Int,
    hostW: Int,
    hostH: Int,
    overlayX: Int,
    overlayY: Int,
    overlayW: Int,
    overlayH: Int,
    blurRadiusPx: Float,
    fallbackArgb: Int,
): BlurredCropEntry? {
    val srcW = srcBitmap.width
    val srcH = srcBitmap.height
    if (srcW <= 0 || srcH <= 0) return null

    val scaleX = srcW.toFloat() / hostW.toFloat()
    val scaleY = srcH.toFloat() / hostH.toFloat()
    val radius = (blurRadiusPx * minOf(scaleX, scaleY)).roundToInt().coerceIn(1, 3)
    val pad = radius

    val innerLeft = floor((overlayX - hostX) * scaleX).toInt()
    val innerTop = floor((overlayY - hostY) * scaleY).toInt()
    val innerW = ceil(overlayW * scaleX).toInt().coerceAtLeast(1)
    val innerH = ceil(overlayH * scaleY).toInt().coerceAtLeast(1)

    val cropW = (innerW + pad * 2).coerceAtLeast(3)
    val cropH = (innerH + pad * 2).coerceAtLeast(3)
    val cropLeft = innerLeft - pad
    val cropTop = innerTop - pad

    val pixels = IntArray(cropW * cropH) { fallbackArgb }
    val validLeft = cropLeft.coerceIn(0, srcW)
    val validTop = cropTop.coerceIn(0, srcH)
    val validRight = (cropLeft + cropW).coerceIn(0, srcW)
    val validBottom = (cropTop + cropH).coerceIn(0, srcH)
    val copyW = validRight - validLeft
    val copyH = validBottom - validTop

    if (copyW > 0 && copyH > 0) {
        val srcRow = IntArray(copyW)
        val dstOffsetX = validLeft - cropLeft
        val dstOffsetY = validTop - cropTop
        for (row in 0 until copyH) {
            srcBitmap.getPixels(srcRow, 0, copyW, validLeft, validTop + row, copyW, 1)
            System.arraycopy(srcRow, 0, pixels, (dstOffsetY + row) * cropW + dstOffsetX, copyW)
        }
        val firstRowIdx = dstOffsetY * cropW
        for (y in 0 until dstOffsetY) {
            System.arraycopy(pixels, firstRowIdx, pixels, y * cropW, cropW)
        }
        val lastValidY = dstOffsetY + copyH - 1
        val lastRowIdx = lastValidY * cropW
        for (y in (lastValidY + 1) until cropH) {
            System.arraycopy(pixels, lastRowIdx, pixels, y * cropW, cropW)
        }
        for (y in 0 until cropH) {
            val rowBase = y * cropW
            val leftColor = pixels[rowBase + dstOffsetX]
            for (x in 0 until dstOffsetX) {
                pixels[rowBase + x] = leftColor
            }
            val rightEdge = dstOffsetX + copyW - 1
            val rightColor = pixels[rowBase + rightEdge]
            for (x in (rightEdge + 1) until cropW) {
                pixels[rowBase + x] = rightColor
            }
        }
    }

    stackBlurPixels(pixels, cropW, cropH, radius)
    val blurred = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
    blurred.setPixels(pixels, 0, cropW, 0, 0, cropW, cropH)

    return BlurredCropEntry(
        version = version,
        screenX = overlayX,
        screenY = overlayY,
        width = overlayW,
        height = overlayH,
        blurRadiusPx = blurRadiusPx,
        bitmap = blurred,
        srcRect = Rect(pad, pad, pad + innerW, pad + innerH),
    )
}

/**
 * Fast O(W*H) separable integer StackBlur for tiny 0.25x cropped popup/dialog regions.
 * Works identically on hardware and software canvases on all API levels without cross-window RenderNodes.
 */
internal fun stackBlurPixels(pixels: IntArray, w: Int, h: Int, radius: Int) {
    if (radius < 1 || w <= 0 || h <= 0) return

    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1

    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    var rsum: Int
    var gsum: Int
    var bsum: Int
    var x: Int
    var y: Int
    var i: Int
    var p: Int
    var yp: Int
    var yi = 0
    var yw = 0

    val vmin = IntArray(maxOf(w, h))
    var divsum = (div + 1) shr 1
    divsum *= divsum
    val dv = IntArray(256 * divsum) { idx -> idx / divsum }

    val stack = Array(div) { IntArray(3) }
    var stackpointer: Int
    var stackstart: Int
    var sir: IntArray
    var rbs: Int
    val r1 = radius + 1
    var routsum: Int
    var goutsum: Int
    var boutsum: Int
    var rinsum: Int
    var ginsum: Int
    var binsum: Int

    y = 0
    while (y < h) {
        rinsum = 0; ginsum = 0; binsum = 0
        routsum = 0; goutsum = 0; boutsum = 0
        rsum = 0; gsum = 0; bsum = 0
        i = -radius
        while (i <= radius) {
            p = pixels[yi + i.coerceIn(0, wm)]
            sir = stack[i + radius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rbs = r1 - abs(i)
            rsum += sir[0] * rbs
            gsum += sir[1] * rbs
            bsum += sir[2] * rbs
            if (i > 0) {
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
            } else {
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
            }
            i++
        }
        stackpointer = radius

        x = 0
        while (x < w) {
            r[yi] = dv[rsum]
            g[yi] = dv[gsum]
            b[yi] = dv[bsum]

            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum

            stackstart = stackpointer - radius + div
            sir = stack[stackstart % div]

            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]

            if (y == 0) {
                vmin[x] = minOf(x + radius + 1, wm)
            }
            p = pixels[yw + vmin[x]]

            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff

            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]

            rsum += rinsum
            gsum += ginsum
            bsum += binsum

            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer % div]

            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]

            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]

            yi++
            x++
        }
        yw += w
        y++
    }

    x = 0
    while (x < w) {
        rinsum = 0; ginsum = 0; binsum = 0
        routsum = 0; goutsum = 0; boutsum = 0
        rsum = 0; gsum = 0; bsum = 0
        yp = -radius * w
        i = -radius
        while (i <= radius) {
            yi = maxOf(0, yp) + x
            sir = stack[i + radius]
            sir[0] = r[yi]
            sir[1] = g[yi]
            sir[2] = b[yi]
            rbs = r1 - abs(i)
            rsum += r[yi] * rbs
            gsum += g[yi] * rbs
            bsum += b[yi] * rbs
            if (i > 0) {
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
            } else {
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
            }
            if (i < hm) {
                yp += w
            }
            i++
        }
        yi = x
        stackpointer = radius
        y = 0
        while (y < h) {
            pixels[yi] = (0xff shl 24) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum

            stackstart = stackpointer - radius + div
            sir = stack[stackstart % div]

            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]

            if (x == 0) {
                vmin[y] = minOf(y + r1, hm) * w
            }
            p = x + vmin[y]

            sir[0] = r[p]
            sir[1] = g[p]
            sir[2] = b[p]

            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]

            rsum += rinsum
            gsum += ginsum
            bsum += binsum

            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer]

            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]

            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]

            yi += w
            y++
        }
        x++
    }
}

internal fun withinPopupMotionTolerance(
    aX: Int,
    aY: Int,
    aW: Int,
    aH: Int,
    bX: Int,
    bY: Int,
    bW: Int,
    bH: Int,
    tolerancePx: Int = POPUP_MOTION_TOLERANCE_PX,
): Boolean = abs(aX - bX) <= tolerancePx &&
    abs(aY - bY) <= tolerancePx &&
    abs(aW - bW) <= tolerancePx &&
    abs(aH - bH) <= tolerancePx

private class WindowGpuBlurState {
    var version: Int = -1
    var screenX: Int = Int.MIN_VALUE
    var screenY: Int = Int.MIN_VALUE
    var width: Int = -1
    var height: Int = -1
    var cropLeft: Int = 0
    var cropTop: Int = 0
    val srcRect = Rect()
    val dstRect = Rect()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun matchesWithinTolerance(version: Int, x: Int, y: Int, w: Int, h: Int): Boolean =
        this.version == version &&
            withinPopupMotionTolerance(screenX, screenY, width, height, x, y, w, h)

    fun update(version: Int, x: Int, y: Int, w: Int, h: Int, cropLeft: Int, cropTop: Int) {
        this.version = version
        screenX = x
        screenY = y
        width = w
        height = h
        this.cropLeft = cropLeft
        this.cropTop = cropTop
    }
}

/**
 * Renders the lightly blurred region (<= 9px) behind a separate Popup/Dialog surface strictly
 * inside its [shape] using the safe [PixelCopy] Activity Bitmap held by [LocalWindowBackdropHost].
 *
 * Uses a window-local GPU [GraphicsLayer] with [BlurEffect] on API 31+ hardware canvases
 * (zero cross-window RenderNode sharing), tolerance-guarded against popup open/close scale jitter
 * so blur records at most once per snapshot. When blur is disabled, fast-paths directly to 90%
 * opaque transparency without acquiring [PixelCopy] or allocating GPU layers.
 */
fun Modifier.translucentWindowBlurredOverlay(
    containerColor: Color,
    borderColor: Color? = null,
    shape: Shape = RectangleShape,
    blurRadius: Dp = DEFAULT_BLUR_RADIUS,
    fallbackBackground: Color? = null,
): Modifier {
    val clipped = this
        .clip(shape)
        .then(
            TranslucentWindowBlurredOverlayElement(
                containerColor = containerColor,
                blurRadius = blurRadius,
                fallbackBackground = fallbackBackground,
            )
        )
    return if (borderColor != null) {
        clipped.border(width = 0.5.dp, color = borderColor, shape = shape)
    } else {
        clipped
    }
}

private data class TranslucentWindowBlurredOverlayElement(
    val containerColor: Color,
    val blurRadius: Dp,
    val fallbackBackground: Color?,
) : ModifierNodeElement<TranslucentWindowBlurredOverlayNode>() {
    override fun create(): TranslucentWindowBlurredOverlayNode =
        TranslucentWindowBlurredOverlayNode(containerColor, blurRadius, fallbackBackground)

    override fun update(node: TranslucentWindowBlurredOverlayNode) {
        node.updateParams(containerColor, blurRadius, fallbackBackground)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "translucentWindowBlurredOverlay"
        properties["blurRadius"] = blurRadius
    }
}

private class TranslucentWindowBlurredOverlayNode(
    private var containerColor: Color,
    private var blurRadius: Dp,
    private var fallbackBackground: Color?,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    GlobalPositionAwareModifierNode,
    LayoutAwareModifierNode,
    DrawModifierNode {

    private var acquiredHost: WindowBackdropHost? = null
    private var gpuLayer: GraphicsLayer? = null
    private var cachedScaledRadius: Float = -1f
    private var cachedBlurEffect: BlurEffect? = null
    private var cropCache: BlurredCropCache? = null
    private var gpuState: WindowGpuBlurState? = null
    private val overlayBounds = ScreenRectHolder()
    private val screenLoc = IntArray(2)

    override fun onAttach() {
        syncHostAcquisition()
    }

    override fun onDetach() {
        acquiredHost?.release()
        acquiredHost = null
        gpuLayer?.let { layer ->
            runCatching { requireGraphicsContext().releaseGraphicsLayer(layer) }
        }
        gpuLayer = null
        cropCache = null
        gpuState = null
    }

    fun updateParams(newColor: Color, newBlurRadius: Dp, newFallback: Color?) {
        val changed = containerColor != newColor || blurRadius != newBlurRadius || fallbackBackground != newFallback
        containerColor = newColor
        blurRadius = newBlurRadius
        fallbackBackground = newFallback
        if (isAttached) {
            syncHostAcquisition()
            if (changed) invalidateDraw()
        }
    }

    private fun syncHostAcquisition() {
        if (!isAttached) return
        val blurDisabled = currentValueOf(LocalBlurDisabled)
        val view = currentValueOf(LocalView)
        val host = currentValueOf(LocalWindowBackdropHost)
        val desiredHost = if (!blurDisabled && !view.isInEditMode) host else null

        if (acquiredHost !== desiredHost) {
            acquiredHost?.release()
            acquiredHost = desiredHost
            desiredHost?.acquire(view)
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!isAttached) return
        val view = currentValueOf(LocalView)
        if (!currentValueOf(LocalBlurDisabled) && !view.isInEditMode) {
            if (overlayBounds.updateFrom(coordinates, view, screenLoc)) {
                invalidateDraw()
            }
        }
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        if (!isAttached) return
        val view = currentValueOf(LocalView)
        if (!currentValueOf(LocalBlurDisabled) && !view.isInEditMode) {
            if (overlayBounds.updateFrom(coordinates, view, screenLoc)) {
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val blurDisabled = currentValueOf(LocalBlurDisabled)
        val view = currentValueOf(LocalView)
        syncHostAcquisition()
        val host = acquiredHost

        if (blurDisabled || view.isInEditMode || host == null) {
            drawRect(translucentOverlayColor(containerColor, blurDisabled))
            drawContent()
            return
        }

        overlayBounds.refreshWindowLocation(view, screenLoc)
        val version = host.snapshotVersion
        val overlayW = size.width.toInt().coerceAtLeast(overlayBounds.widthPx)
        val overlayH = size.height.toInt().coerceAtLeast(overlayBounds.heightPx)
        val nativeCanvas = drawContext.canvas.nativeCanvas
        val blurRadiusPx = clampBlurRadiusPx(with(currentValueOf(LocalDensity)) { blurRadius.toPx() })
        val resolvedFallback = fallbackBackground ?: currentValueOf(LocalOverlayFallbackColor)

        if (version > 0 && overlayW > 0 && overlayH > 0 && blurRadiusPx > 0f) {
            val srcBitmap = host.backdropBitmap
            val hostW = host.hostWidth
            val hostH = host.hostHeight
            val canUseGpuBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && nativeCanvas.isHardwareAccelerated

            if (canUseGpuBlur && srcBitmap != null && !srcBitmap.isRecycled && hostW > 0 && hostH > 0) {
                val layer = gpuLayer ?: requireGraphicsContext().createGraphicsLayer().also { gpuLayer = it }
                val state = gpuState ?: WindowGpuBlurState().also { gpuState = it }
                val scaledRadius = (blurRadiusPx * BLUR_DOWNSAMPLE_SCALE).coerceIn(0.8f, 2.5f)
                val blurEffect = if (cachedScaledRadius == scaledRadius && cachedBlurEffect != null) {
                    cachedBlurEffect!!
                } else {
                    BlurEffect(
                        radiusX = scaledRadius,
                        radiusY = scaledRadius,
                        edgeTreatment = TileMode.Clamp,
                    ).also {
                        cachedScaledRadius = scaledRadius
                        cachedBlurEffect = it
                    }
                }

                val roundedX = overlayBounds.screenX.roundToInt()
                val roundedY = overlayBounds.screenY.roundToInt()
                val padPx = ceil(blurRadiusPx)
                val invScaleX = hostW.toFloat() / srcBitmap.width.toFloat()
                val invScaleY = hostH.toFloat() / srcBitmap.height.toFloat()
                val originHostX = overlayBounds.screenX - host.hostLocation[0]
                val originHostY = overlayBounds.screenY - host.hostLocation[1]
                if (!state.matchesWithinTolerance(version, roundedX, roundedY, overlayW, overlayH)) {
                    val scaleX = srcBitmap.width.toFloat() / hostW.toFloat()
                    val scaleY = srcBitmap.height.toFloat() / hostH.toFloat()
                    val bufW = ceil((overlayW + padPx * 2f) * scaleX).toInt().coerceAtLeast(1)
                    val bufH = ceil((overlayH + padPx * 2f) * scaleY).toInt().coerceAtLeast(1)
                    val left = floor((originHostX - padPx) * scaleX).roundToInt()
                    val top = floor((originHostY - padPx) * scaleY).roundToInt()
                    val right = left + bufW
                    val bottom = top + bufH
                    state.srcRect.set(
                        left.coerceIn(0, srcBitmap.width),
                        top.coerceIn(0, srcBitmap.height),
                        right.coerceIn(0, srcBitmap.width),
                        bottom.coerceIn(0, srcBitmap.height),
                    )
                    val dstLeft = (state.srcRect.left - left).coerceAtLeast(0)
                    val dstTop = (state.srcRect.top - top).coerceAtLeast(0)
                    val dstRight = dstLeft + state.srcRect.width()
                    val dstBottom = dstTop + state.srcRect.height()
                    state.dstRect.set(dstLeft, dstTop, dstRight, dstBottom)

                    if (layer.renderEffect != blurEffect) {
                        layer.renderEffect = blurEffect
                    }
                    layer.record(size = IntSize(bufW, bufH)) {
                        if (resolvedFallback != Color.Unspecified) {
                            drawRect(resolvedFallback)
                        }
                        if (state.srcRect.width() > 0 && state.srcRect.height() > 0) {
                            drawContext.canvas.nativeCanvas.drawBitmap(
                                srcBitmap,
                                state.srcRect,
                                state.dstRect,
                                state.paint,
                            )
                        }
                    }
                    state.update(version, roundedX, roundedY, overlayW, overlayH, left, top)
                }

                translate(
                    left = state.cropLeft * invScaleX - originHostX,
                    top = state.cropTop * invScaleY - originHostY,
                ) {
                    scale(
                        scaleX = invScaleX,
                        scaleY = invScaleY,
                        pivot = Offset.Zero,
                    ) {
                        drawLayer(layer)
                    }
                }
            } else {
                val fallbackArgb = if (resolvedFallback == Color.Unspecified) 0 else resolvedFallback.toArgb()
                val cache = cropCache ?: BlurredCropCache().also { cropCache = it }
                cache.drawBlurredRegion(
                    canvas = nativeCanvas,
                    host = host,
                    screenX = overlayBounds.screenX,
                    screenY = overlayBounds.screenY,
                    overlayW = overlayW,
                    overlayH = overlayH,
                    blurRadiusPx = blurRadiusPx,
                    fallbackArgb = fallbackArgb,
                )
            }
        }

        drawRect(translucentOverlayColor(containerColor, blurDisabled = false))
        drawContent()
    }
}

/**
 * Keeps dialog window backgrounds transparent so [TranslucentAlertDialog] renders its
 * own rounded 50% translucent + backdrop-blurred surface cleanly without full-window artifacts.
 */
@Composable
fun ApplyTranslucentDialogWindowBlur() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = findDialogWindow(view)
        if (window != null) {
            runCatching {
                window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.setBackgroundBlurRadius(0)
                }
            }
        }
        onDispose {}
    }
}

/**
 * Legacy popup blur hook retained as a safe no-op; popup menus should use [TranslucentDropdownMenu]
 * so backdrop blur stays inside Compose without mutating Compose `PopupLayout` view trees.
 */
@Composable
fun ApplyTranslucentPopupWindowBlur(
    blurRadius: Dp = DEFAULT_BLUR_RADIUS,
    cornerRadius: Dp = 18.dp,
) {
    // No-op: mutating PopupLayout children throws UnsupportedOperationException in AbstractComposeView.
}

/**
 * State slot for an in-window dropdown menu rendered inside [MenuOverlayHostLayer].
 * Keeping menus inside the root host eliminates native [Popup] window creation and
 * [PixelCopy] IPC while using Compose's hardware-backed [graphicsLayer] for transitions.
 */
@Stable
internal class MenuOverlayEntry {
    var expanded by mutableStateOf(false)
    var prewarm by mutableStateOf(false)
    var hasComposedOnce by mutableStateOf(false)
    var isActiveForDraw by mutableStateOf(false)
    var anchorBoundsInRoot by mutableStateOf(IntRect.Zero)
    var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
    var contentModifier by mutableStateOf<Modifier>(Modifier)
    var surfaceModifier by mutableStateOf<Modifier>(Modifier)
    var offset by mutableStateOf(DpOffset.Zero)
    var scrollState by mutableStateOf(ScrollState(0))
    var shape by mutableStateOf<Shape>(RoundedCornerShape(18.dp))
    var containerColor by mutableStateOf(Color.Unspecified)
    var borderColor by mutableStateOf(Color.Unspecified)
    var onDismissRequest: () -> Unit = {}
    var content by mutableStateOf<@Composable ColumnScope.() -> Unit>({})
}

@Stable
class MenuOverlayHost internal constructor() {
    internal var hostView: View? = null
    internal val entries = mutableStateListOf<MenuOverlayEntry>()

    val hasVisibleMenu: Boolean by derivedStateOf {
        entries.any { it.expanded || it.isActiveForDraw }
    }

    internal val hasExpandedMenu: Boolean by derivedStateOf {
        entries.any { it.expanded }
    }

    internal fun attachHostView(view: View) {
        hostView = view
    }

    internal fun register(entry: MenuOverlayEntry) {
        if (entry !in entries) {
            entries.add(entry)
        }
    }

    internal fun unregister(entry: MenuOverlayEntry) {
        entry.isActiveForDraw = false
        entries.remove(entry)
    }

    internal fun dismissTopmost() {
        entries.lastOrNull { it.expanded }?.onDismissRequest?.invoke()
    }

    internal fun clear() {
        entries.forEach { it.isActiveForDraw = false }
        entries.clear()
    }
}

val LocalMenuOverlayHost = compositionLocalOf<MenuOverlayHost?> { null }

@Composable
fun rememberMenuOverlayHost(rootView: View): MenuOverlayHost {
    val host = remember { MenuOverlayHost() }
    SideEffect {
        if (!rootView.isInEditMode) {
            host.attachHostView(rootView)
        }
    }
    DisposableEffect(host) {
        onDispose { host.clear() }
    }
    return host
}

@Composable
fun MenuOverlayHostLayer(
    host: MenuOverlayHost,
    backdropSource: BackdropBlurSource,
    modifier: Modifier = Modifier,
) {
    if (host.entries.isEmpty()) return

    val hasExpanded = host.hasExpandedMenu
    BackHandler(enabled = hasExpanded) {
        host.dismissTopmost()
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (hasExpanded) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = { host.dismissTopmost() },
                    )
            )
        }

        host.entries.forEach { entry ->
            androidx.compose.runtime.key(entry) {
                CachedMenuOverlaySlot(
                    entry = entry,
                    backdropSource = backdropSource,
                )
            }
        }
    }
}

@Composable
private fun CachedMenuOverlaySlot(
    entry: MenuOverlayEntry,
    backdropSource: BackdropBlurSource,
) {
    val expandedState = remember(entry) { MutableTransitionState(false) }
    expandedState.targetState = entry.expanded
    val isVisible = expandedState.currentState || expandedState.targetState
    val keepComposed = isVisible || entry.prewarm || entry.hasComposedOnce

    SideEffect {
        if (entry.isActiveForDraw != isVisible) {
            entry.isActiveForDraw = isVisible
        }
        if (keepComposed && !entry.hasComposedOnce) {
            entry.hasComposedOnce = true
        }
    }
    DisposableEffect(entry) {
        onDispose { entry.isActiveForDraw = false }
    }

    if (!keepComposed) return

    val density = LocalDensity.current
    val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navBarHeight = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val maxPopupHeight = (LocalConfiguration.current.screenHeightDp.dp - statusBarHeight - navBarHeight - 20.dp)
        .coerceAtLeast(160.dp)
    val transformOriginState = remember(entry) { mutableStateOf(TransformOrigin.Center) }
    val positionProvider = remember(entry.offset, density) {
        TranslucentDropdownPositionProvider(
            contentOffset = entry.offset,
            density = density,
            onPositionCalculated = { parentBounds, menuBounds ->
                transformOriginState.value = calculateMenuTransformOrigin(parentBounds, menuBounds)
            },
        )
    }

    val transition = rememberTransition(expandedState, label = "CachedDropdownTransition")
    val alphaState = transition.animateFloat(
        transitionSpec = {
            if (false isTransitioningTo true) tween(durationMillis = 100) else tween(durationMillis = 65)
        },
        label = "CachedDropdownAlpha",
    ) { isExpanded -> if (isExpanded) 1f else 0f }
    val scaleState = transition.animateFloat(
        transitionSpec = {
            if (false isTransitioningTo true) tween(durationMillis = 100) else tween(durationMillis = 65)
        },
        label = "CachedDropdownScale",
    ) { isExpanded -> if (isExpanded) 1f else 0.94f }

    Layout(
        modifier = if (isVisible) Modifier.fillMaxSize() else Modifier,
        content = {
            MenuCardSurface(
                shape = entry.shape,
                containerColor = entry.containerColor,
                borderColor = entry.borderColor,
                surfaceModifier = entry.surfaceModifier,
                contentModifier = entry.contentModifier,
                maxPopupHeight = maxPopupHeight,
                scrollState = entry.scrollState,
                backdropModifier = Modifier.translucentBlurredOverlay(
                    backdropSource = backdropSource,
                    containerColor = entry.containerColor,
                    borderColor = entry.borderColor,
                    shape = entry.shape,
                    activeProvider = { isVisible },
                ),
                graphicsLayerModifier = Modifier.graphicsLayer {
                    if (!isVisible) {
                        alpha = 0f
                    } else {
                        val s = scaleState.value
                        scaleX = s
                        scaleY = s
                        alpha = alphaState.value
                        transformOrigin = transformOriginState.value
                    }
                },
                content = entry.content,
            )
        },
    ) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(0, 0) {}
        }
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeable = measurables[0].measure(childConstraints)
        if (!isVisible) {
            // Keep composition & measured sizes cached in memory without placing or drawing while closed.
            return@Layout layout(0, 0) {}
        }
        val windowSize = IntSize(constraints.maxWidth, constraints.maxHeight)
        val pos = positionProvider.calculatePosition(
            anchorBounds = entry.anchorBoundsInRoot,
            windowSize = windowSize,
            layoutDirection = entry.layoutDirection,
            popupContentSize = IntSize(placeable.width, placeable.height),
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place(pos.x, pos.y)
        }
    }
}

@Composable
private fun MenuCardSurface(
    shape: Shape,
    containerColor: Color,
    borderColor: Color,
    surfaceModifier: Modifier,
    contentModifier: Modifier,
    maxPopupHeight: Dp,
    scrollState: ScrollState,
    backdropModifier: Modifier,
    graphicsLayerModifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = surfaceModifier
            .then(graphicsLayerModifier)
            .then(backdropModifier),
    ) {
        Column(
            modifier = contentModifier
                .heightIn(max = maxPopupHeight)
                .width(IntrinsicSize.Max)
                .padding(vertical = 8.dp)
                .verticalScroll(scrollState),
            content = content,
        )
    }
}

/**
 * Pure-Compose frosted translucent dropdown menu.
 *
 * When hosted inside an [AppTheme] window with `properties.focusable == true`, renders through the
 * in-window [LocalMenuOverlayHost] with single-pass backdrop blur and zero [Popup] window or
 * [PixelCopy] overhead. Automatically falls back to [Popup] + [translucentWindowBlurredOverlay] for
 * non-focusable editable dropdowns, dialogs, or standalone hosts.
 */
@Composable
fun TranslucentDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier.widthIn(min = 112.dp, max = 320.dp),
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = RoundedCornerShape(18.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    prewarm: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val menuHost = LocalMenuOverlayHost.current
    val view = LocalView.current
    val useCachedHost = menuHost != null &&
        menuHost.hostView === view &&
        properties.focusable &&
        !view.isInEditMode

    if (useCachedHost) {
        val host = menuHost!!
        val entry = remember { MenuOverlayEntry() }
        val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        val layoutDirection = LocalLayoutDirection.current

        DisposableEffect(host, entry) {
            host.register(entry)
            onDispose { host.unregister(entry) }
        }

        SideEffect {
            if (entry.expanded != expanded) entry.expanded = expanded
            if (entry.prewarm != prewarm) entry.prewarm = prewarm
            if (entry.layoutDirection != layoutDirection) entry.layoutDirection = layoutDirection
            if (entry.contentModifier !== modifier) entry.contentModifier = modifier
            if (entry.surfaceModifier !== surfaceModifier) entry.surfaceModifier = surfaceModifier
            if (entry.offset != offset) entry.offset = offset
            if (entry.scrollState !== scrollState) entry.scrollState = scrollState
            if (entry.shape !== shape) entry.shape = shape
            if (entry.containerColor != containerColor) entry.containerColor = containerColor
            if (entry.borderColor != borderColor) entry.borderColor = borderColor
            entry.onDismissRequest = onDismissRequest
            entry.content = content
        }

        Box(
            modifier = Modifier
                .size(0.dp)
                .onGloballyPositioned { coords ->
                    val target = coords.parentLayoutCoordinates ?: coords
                    if (target.isAttached) {
                        val pos = target.positionInRoot()
                        val sz = target.size
                        val left = pos.x.roundToInt()
                        val top = pos.y.roundToInt()
                        val rect = IntRect(left, top, left + sz.width, top + sz.height)
                        if (entry.anchorBoundsInRoot != rect) {
                            entry.anchorBoundsInRoot = rect
                        }
                    }
                }
        )
        return
    }

    val expandedState = remember { MutableTransitionState(false) }
    expandedState.targetState = expanded
    if (!expandedState.currentState && !expandedState.targetState) return

    val transformOriginState = remember { mutableStateOf(TransformOrigin.Center) }
    val density = LocalDensity.current
    val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navBarHeight = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val maxPopupHeight = (LocalConfiguration.current.screenHeightDp.dp - statusBarHeight - navBarHeight - 20.dp)
        .coerceAtLeast(160.dp)
    val positionProvider = remember(offset, density) {
        TranslucentDropdownPositionProvider(
            contentOffset = offset,
            density = density,
            onPositionCalculated = { parentBounds, menuBounds ->
                transformOriginState.value = calculateMenuTransformOrigin(parentBounds, menuBounds)
            },
        )
    }

    val transition = rememberTransition(expandedState, label = "TranslucentDropdownTransition")
    val alphaState = transition.animateFloat(
        transitionSpec = {
            if (false isTransitioningTo true) tween(durationMillis = 110) else tween(durationMillis = 70)
        },
        label = "TranslucentDropdownAlpha",
    ) { isExpanded -> if (isExpanded) 1f else 0f }
    val scaleState = transition.animateFloat(
        transitionSpec = {
            if (false isTransitioningTo true) tween(durationMillis = 110) else tween(durationMillis = 70)
        },
        label = "TranslucentDropdownScale",
    ) { isExpanded -> if (isExpanded) 1f else 0.94f }

    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        MenuCardSurface(
            shape = shape,
            containerColor = containerColor,
            borderColor = borderColor,
            surfaceModifier = surfaceModifier,
            contentModifier = modifier,
            maxPopupHeight = maxPopupHeight,
            scrollState = scrollState,
            backdropModifier = Modifier.translucentWindowBlurredOverlay(
                containerColor = containerColor,
                borderColor = borderColor,
                shape = shape,
            ),
            graphicsLayerModifier = Modifier.graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
                alpha = alphaState.value
                transformOrigin = transformOriginState.value
            },
            content = content,
        )
    }
}

private class TranslucentDropdownPositionProvider(
    private val contentOffset: DpOffset,
    private val density: Density,
    private val verticalMargin: Dp = 8.dp,
    private val onPositionCalculated: (parentBounds: IntRect, menuBounds: IntRect) -> Unit,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val marginPx = with(density) { verticalMargin.roundToPx() }
        val offsetXPx = with(density) { contentOffset.x.roundToPx() } *
            if (layoutDirection == LayoutDirection.Ltr) 1 else -1
        val offsetYPx = with(density) { contentOffset.y.roundToPx() }

        val toRight = anchorBounds.left + offsetXPx
        val toLeft = anchorBounds.right - popupContentSize.width + offsetXPx
        val toDisplayRight = windowSize.width - popupContentSize.width - marginPx
        val toDisplayLeft = marginPx
        val xCandidates = if (layoutDirection == LayoutDirection.Ltr) {
            listOf(toRight, toLeft, if (anchorBounds.left >= 0) toDisplayRight else toDisplayLeft)
        } else {
            listOf(toLeft, toRight, if (anchorBounds.right <= windowSize.width) toDisplayLeft else toDisplayRight)
        }
        val x = xCandidates.firstOrNull { candidate ->
            candidate >= marginPx && candidate + popupContentSize.width <= windowSize.width - marginPx
        } ?: toRight.coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))

        val toBottom = anchorBounds.bottom + offsetYPx
        val toTop = anchorBounds.top - popupContentSize.height + offsetYPx
        val toCenter = anchorBounds.top - popupContentSize.height / 2 + offsetYPx
        val toDisplayBottom = windowSize.height - popupContentSize.height - marginPx
        val yCandidates = listOf(toBottom, toTop, toCenter, toDisplayBottom)
        val y = yCandidates.firstOrNull { candidate ->
            candidate >= marginPx && candidate + popupContentSize.height <= windowSize.height - marginPx
        } ?: toBottom.coerceIn(marginPx, (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))

        onPositionCalculated(
            anchorBounds,
            IntRect(x, y, x + popupContentSize.width, y + popupContentSize.height),
        )
        return IntOffset(x, y)
    }
}

private fun calculateMenuTransformOrigin(parentBounds: IntRect, menuBounds: IntRect): TransformOrigin {
    val pivotX = when {
        menuBounds.left >= parentBounds.right -> 0f
        menuBounds.right <= parentBounds.left -> 1f
        menuBounds.width == 0 -> 0f
        else -> {
            val intersectionCenter = (maxOf(parentBounds.left, menuBounds.left) + minOf(parentBounds.right, menuBounds.right)) / 2
            ((intersectionCenter - menuBounds.left).toFloat() / menuBounds.width).coerceIn(0f, 1f)
        }
    }
    val pivotY = when {
        menuBounds.top >= parentBounds.bottom -> 0f
        menuBounds.bottom <= parentBounds.top -> 1f
        menuBounds.height == 0 -> 0f
        else -> {
            val intersectionCenter = (maxOf(parentBounds.top, menuBounds.top) + minOf(parentBounds.bottom, menuBounds.bottom)) / 2
            ((intersectionCenter - menuBounds.top).toFloat() / menuBounds.height).coerceIn(0f, 1f)
        }
    }
    return TransformOrigin(pivotX, pivotY)
}

/**
 * Drop-in translucent frosted dialog built on [BasicAlertDialog] whose [Surface] renders
 * backdrop blur cropped strictly inside [AlertDialogDefaults.shape] while keeping the
 * surrounding GUI sharp.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TranslucentAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = translucentOverlayColor(MaterialTheme.colorScheme.surfaceContainerHigh),
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    properties: DialogProperties = DialogProperties(),
) {
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        properties = properties,
    ) {
        ApplyTranslucentDialogWindowBlur()
        Surface(
            shape = shape,
            color = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .widthIn(min = 280.dp, max = 560.dp)
                .translucentWindowBlurredOverlay(
                    containerColor = containerColor,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    shape = shape,
                )
        ) {
            Column(
                modifier = Modifier.padding(PaddingValues(all = 24.dp))
            ) {
                title?.let { titleContent ->
                    CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                        val textStyle = MaterialTheme.typography.headlineSmall
                        ProvideTextStyle(textStyle) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .align(Alignment.Start)
                            ) {
                                titleContent()
                            }
                        }
                    }
                }
                text?.let { textContent ->
                    CompositionLocalProvider(LocalContentColor provides textContentColor) {
                        val textStyle = MaterialTheme.typography.bodyMedium
                        ProvideTextStyle(textStyle) {
                            Box(
                                modifier = Modifier
                                    .weight(weight = 1f, fill = false)
                                    .padding(bottom = 24.dp)
                                    .align(Alignment.Start)
                            ) {
                                textContent()
                            }
                        }
                    }
                }
                Box(modifier = Modifier.align(Alignment.End).fillMaxWidth()) {
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.primary,
                        LocalTextStyle provides MaterialTheme.typography.labelLarge,
                    ) {
                        FlowRow(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun findDialogWindow(view: View): Window? {
    var current: ViewParent? = view.parent
    while (current != null) {
        if (current is DialogWindowProvider) {
            return current.window
        }
        current = current.parent
    }
    return null
}
