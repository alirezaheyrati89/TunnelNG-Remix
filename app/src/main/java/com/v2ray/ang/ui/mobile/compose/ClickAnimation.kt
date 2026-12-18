package com.v2ray.ang.ui.mobile.compose

import TNG.R
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/**
 * Tailored micro-animations played by action icons on press & release so each icon
 * responds in a physically distinct way matching its meaning.
 */
enum class IconMotion {
    Menu,
    Back,
    Search,
    Add,
    More,
    Refresh,
    Share,
    Edit,
    Delete,
    SaveCheck,
    Copy,
    Download,
    Upload,
    Telegram,
    Globe,
    Settings,
    Flash,
    Clear,
    Routing,
    Subscriptions,
    AppsGrid,
    Document,
    Info,
    Lock,
    Timer,
    SubtlePop,
}

internal fun iconMotionForDrawable(@DrawableRes iconRes: Int): IconMotion = when (iconRes) {
    R.drawable.ic_menu_24dp -> IconMotion.Menu
    R.drawable.ic_arrow_back_24dp, R.drawable.ic_tv_arrow_back_24dp -> IconMotion.Back
    R.drawable.ic_search_24dp -> IconMotion.Search
    R.drawable.ic_add_24dp -> IconMotion.Add
    R.drawable.ic_more_vert_24dp -> IconMotion.More
    R.drawable.ic_refresh_24dp, R.drawable.ic_restore_24dp -> IconMotion.Refresh
    R.drawable.ic_share_24dp -> IconMotion.Share
    R.drawable.ic_edit_24dp -> IconMotion.Edit
    R.drawable.ic_delete_24dp -> IconMotion.Delete
    R.drawable.ic_fab_check, R.drawable.ic_save_24dp, R.drawable.ic_action_done -> IconMotion.SaveCheck
    R.drawable.ic_copy -> IconMotion.Copy
    R.drawable.ic_cloud_download_24dp -> IconMotion.Download
    R.drawable.ic_backup_24dp -> IconMotion.Upload
    R.drawable.ic_telegram_24dp, R.drawable.ic_feedback_24dp -> IconMotion.Telegram
    R.drawable.ic_public_24dp -> IconMotion.Globe
    R.drawable.ic_settings_24dp -> IconMotion.Settings
    R.drawable.ic_flash_on_24dp, R.drawable.ic_flash_off_24dp, R.drawable.ic_scan_24dp, R.drawable.ic_image_24dp -> IconMotion.Flash
    R.drawable.ic_routing_24dp -> IconMotion.Routing
    R.drawable.ic_subscriptions_24dp -> IconMotion.Subscriptions
    R.drawable.ic_per_apps_24dp, R.drawable.ic_select_all_24dp -> IconMotion.AppsGrid
    R.drawable.ic_file_24dp, R.drawable.ic_description_24dp, R.drawable.ic_logcat_24dp, R.drawable.ic_source_code_24dp -> IconMotion.Document
    R.drawable.ic_about_24dp -> IconMotion.Info
    R.drawable.ic_lock_24dp, R.drawable.ic_privacy_24dp -> IconMotion.Lock
    R.drawable.ic_stopwatch_24dp -> IconMotion.Timer
    R.drawable.ic_link_24dp -> IconMotion.Share
    R.drawable.ic_clipboard_paste_24dp -> IconMotion.Copy
    R.drawable.ic_raw_code_24dp, R.drawable.ic_protocol_group_24dp, R.drawable.ic_protocol_chain_24dp -> IconMotion.AppsGrid
    R.drawable.ic_manual_tune_24dp -> IconMotion.Settings
    R.drawable.ic_protocol_bolt_24dp -> IconMotion.Flash
    R.drawable.ic_error_exclamation_24dp -> IconMotion.Info
    R.drawable.ic_restart_service_24dp, R.drawable.ic_sub_update_24dp -> IconMotion.Refresh
    R.drawable.ic_delete_all_24dp, R.drawable.ic_delete_duplicate_24dp, R.drawable.ic_delete_invalid_24dp -> IconMotion.Delete
    R.drawable.ic_export_all_24dp -> IconMotion.Upload
    R.drawable.ic_locate_selected_24dp -> IconMotion.Search
    R.drawable.ic_sort_results_24dp -> IconMotion.AppsGrid
    R.drawable.ic_ping_all_24dp -> IconMotion.Flash
    R.drawable.ic_real_delay_24dp -> IconMotion.Timer
    else -> IconMotion.SubtlePop
}

private val ICON_SETTLE_SPRING = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
private val ICON_CRISP_SPRING = spring<Float>(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
private val BOUNCE_PRESS_SPRING = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMedium,
)
private val BOUNCE_RELEASE_SPRING = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

val LocalClickMotionInteractionSource = staticCompositionLocalOf<InteractionSource?> { null }

/**
 * Lightweight [MutableInteractionSource] supporting synchronous listener callbacks so idle
 * clickable rows, icon buttons, and drawer items allocate ZERO collector coroutines until pressed.
 */
class MotionInteractionSource : MutableInteractionSource {
    private val _interactions = MutableSharedFlow<Interaction>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val interactions: Flow<Interaction> get() = _interactions

    private val listeners = ArrayList<(Interaction) -> Unit>(2)

    fun addListener(listener: (Interaction) -> Unit) {
        if (!listeners.contains(listener)) {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: (Interaction) -> Unit) {
        listeners.remove(listener)
    }

    override suspend fun emit(interaction: Interaction) {
        dispatchToListeners(interaction)
        _interactions.emit(interaction)
    }

    override fun tryEmit(interaction: Interaction): Boolean {
        dispatchToListeners(interaction)
        return _interactions.tryEmit(interaction)
    }

    private fun dispatchToListeners(interaction: Interaction) {
        when (listeners.size) {
            0 -> return
            1 -> listeners[0](interaction)
            else -> {
                val snapshot = listeners.toTypedArray()
                for (i in snapshot.indices) {
                    snapshot[i](interaction)
                }
            }
        }
    }
}

/**
 * Animates an icon's placement layer with a unique motion signature matching [motion] whenever
 * its parent button/control receives a press & release interaction.
 *
 * Implemented as a pure [ModifierNodeElement] that allocates zero [Animatable] objects while idle.
 */
fun Modifier.iconClickAnimation(
    motion: IconMotion,
    interactionSource: InteractionSource? = null,
): Modifier = this.then(IconClickAnimationElement(motion, interactionSource))

private data class IconClickAnimationElement(
    val motion: IconMotion,
    val interactionSource: InteractionSource?,
) : ModifierNodeElement<IconClickAnimationNode>() {
    override fun create(): IconClickAnimationNode = IconClickAnimationNode(motion, interactionSource)

    override fun update(node: IconClickAnimationNode) {
        node.updateParams(motion, interactionSource)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "iconClickAnimation"
        properties["motion"] = motion
    }
}

private class IconMotionAnimState {
    val scaleX = Animatable(1f)
    val scaleY = Animatable(1f)
    val rotZ = Animatable(0f)
    val rotY = Animatable(0f)
    val transX = Animatable(0f)
    val transY = Animatable(0f)
}

private class IconClickAnimationNode(
    private var motion: IconMotion,
    private var explicitSource: InteractionSource?,
) : Modifier.Node(), CompositionLocalConsumerModifierNode, LayoutModifierNode {

    private var activeSource: InteractionSource? = null
    private var collectorJob: Job? = null
    private var animJob: Job? = null
    private var animState: IconMotionAnimState? = null

    private var scaleXVal = 1f
    private var scaleYVal = 1f
    private var rotZVal = 0f
    private var rotYVal = 0f
    private var transXVal = 0f
    private var transYVal = 0f
    private var targetAccRotZ = 0f
    private var targetAccRotY = 0f

    private val motionListener: (Interaction) -> Unit = { interaction ->
        handleInteraction(interaction)
    }

    override fun onAttach() {
        ensureCollector()
    }

    override fun onDetach() {
        detachCollector()
        animJob?.cancel()
        animJob = null
        resetTransforms(invalidate = false)
    }

    fun updateParams(newMotion: IconMotion, newSource: InteractionSource?) {
        val motionChanged = motion != newMotion
        motion = newMotion
        explicitSource = newSource
        val resolved = resolveSource()
        if (resolved !== activeSource || motionChanged) {
            detachCollector()
            animJob?.cancel()
            animJob = null
            resetTransforms(invalidate = true)
            if (isAttached) {
                ensureCollector()
            }
        }
    }

    private fun detachCollector() {
        (activeSource as? MotionInteractionSource)?.removeListener(motionListener)
        collectorJob?.cancel()
        collectorJob = null
        activeSource = null
    }

    private fun resolveSource(): InteractionSource? =
        explicitSource ?: if (isAttached) currentValueOf(LocalClickMotionInteractionSource) else null

    private fun resetTransforms(invalidate: Boolean) {
        scaleXVal = 1f
        scaleYVal = 1f
        rotZVal = 0f
        rotYVal = 0f
        transXVal = 0f
        transYVal = 0f
        targetAccRotZ = 0f
        targetAccRotY = 0f
        animState = null
        if (invalidate && isAttached) {
            invalidatePlacement()
        }
    }

    private fun requestPlacementIfAttached() {
        if (isAttached) {
            invalidatePlacement()
        }
    }

    private fun ensureCollector() {
        val resolved = resolveSource()
        activeSource = resolved
        if (resolved == null || !isAttached) return
        if (resolved is MotionInteractionSource) {
            resolved.addListener(motionListener)
        } else {
            collectorJob = coroutineScope.launch {
                resolved.interactions.collect { interaction ->
                    handleInteraction(interaction)
                }
            }
        }
    }

    private fun handleInteraction(interaction: Interaction) {
        if (!isAttached) return
        val dirSign = if (currentValueOf(LocalLayoutDirection) == LayoutDirection.Rtl) -1f else 1f
        val settleSpring = ICON_SETTLE_SPRING
        val crispSpring = ICON_CRISP_SPRING

        when (interaction) {
            is PressInteraction.Press -> {
                val state = animState ?: IconMotionAnimState().also { animState = it }
                animJob?.cancel()
                animJob = coroutineScope.launch {
                    coroutineScope {
                                launch {
                                    state.scaleX.animateTo(0.92f, tween(70)) {
                                        scaleXVal = value
                                        requestPlacementIfAttached()
                                    }
                                }
                                launch {
                                    state.scaleY.animateTo(0.92f, tween(70)) {
                                        scaleYVal = value
                                        requestPlacementIfAttached()
                                    }
                                }
                                when (motion) {
                                    IconMotion.Back -> launch {
                                        state.transX.animateTo(-2f * dirSign, tween(70)) {
                                            transXVal = value
                                            requestPlacementIfAttached()
                                        }
                                    }
                                    IconMotion.Menu -> launch {
                                        state.transX.animateTo(2f * dirSign, tween(70)) {
                                            transXVal = value
                                            requestPlacementIfAttached()
                                        }
                                    }
                                    IconMotion.Search -> launch {
                                        state.rotZ.animateTo(-8f, tween(70)) {
                                            rotZVal = value
                                            requestPlacementIfAttached()
                                        }
                                    }
                                    IconMotion.Download -> launch {
                                        state.transY.animateTo(2f, tween(70)) {
                                            transYVal = value
                                            requestPlacementIfAttached()
                                        }
                                    }
                                    IconMotion.Upload -> launch {
                                        state.transY.animateTo(-2f, tween(70)) {
                                            transYVal = value
                                            requestPlacementIfAttached()
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }

                    is PressInteraction.Release -> {
                        val state = animState ?: IconMotionAnimState().also { animState = it }
                        animJob?.cancel()
                        animJob = coroutineScope.launch {
                            when (motion) {
                                IconMotion.Menu -> coroutineScope {
                                    launch {
                                        state.transX.animateTo(9f * dirSign, tween(95, easing = FastOutSlowInEasing)) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                        state.transX.animateTo(0f, settleSpring) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleX.animateTo(0.86f, tween(80)) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleX.animateTo(1f, settleSpring) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.06f, tween(80)) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleY.animateTo(1f, settleSpring) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                }

                                IconMotion.Back -> coroutineScope {
                                    launch {
                                        state.transX.animateTo(-10f * dirSign, tween(95, easing = FastOutSlowInEasing)) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                        state.transX.animateTo(0f, settleSpring) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleX.animateTo(1f, settleSpring) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1f, settleSpring) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                }

                                IconMotion.Search -> coroutineScope {
                                    launch {
                                        state.rotZ.animateTo(-18f, tween(110, easing = FastOutSlowInEasing)) {
                                            rotZVal = value; requestPlacementIfAttached()
                                        }
                                        state.rotZ.animateTo(0f, settleSpring) {
                                            rotZVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleX.animateTo(1.18f, tween(110)) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleX.animateTo(1f, settleSpring) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.18f, tween(110)) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleY.animateTo(1f, settleSpring) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                }

                                IconMotion.Add, IconMotion.Clear -> {
                                    targetAccRotZ += 90f
                                    coroutineScope {
                                        launch {
                                            state.rotZ.animateTo(targetAccRotZ, tween(240, easing = FastOutSlowInEasing)) {
                                                rotZVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                        launch {
                                            state.scaleX.animateTo(1.12f, tween(90)) {
                                                scaleXVal = value; requestPlacementIfAttached()
                                            }
                                            state.scaleX.animateTo(1f, settleSpring) {
                                                scaleXVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                        launch {
                                            state.scaleY.animateTo(1.12f, tween(90)) {
                                                scaleYVal = value; requestPlacementIfAttached()
                                            }
                                            state.scaleY.animateTo(1f, settleSpring) {
                                                scaleYVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                    }
                                }

                                IconMotion.More -> coroutineScope {
                                    launch {
                                        state.scaleY.animateTo(1.24f, tween(95, easing = FastOutSlowInEasing)) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleY.animateTo(1f, crispSpring) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleX.animateTo(0.90f, tween(95)) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleX.animateTo(1f, crispSpring) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                }

                                IconMotion.Refresh -> {
                                    targetAccRotZ += 360f
                                    coroutineScope {
                                        launch {
                                            state.rotZ.animateTo(targetAccRotZ, tween(420, easing = FastOutSlowInEasing)) {
                                                rotZVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                        launch {
                                            state.scaleX.animateTo(1f, settleSpring) {
                                                scaleXVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                        launch {
                                            state.scaleY.animateTo(1f, settleSpring) {
                                                scaleYVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                    }
                                }

                                IconMotion.Share -> coroutineScope {
                                    launch {
                                        state.transX.animateTo(6f * dirSign, tween(110, easing = FastOutSlowInEasing)) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                        state.transX.animateTo(0f, settleSpring) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.transY.animateTo(-6f, tween(110, easing = FastOutSlowInEasing)) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                        state.transY.animateTo(0f, settleSpring) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleX.animateTo(1.14f, tween(110)) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleX.animateTo(1f, settleSpring) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.14f, tween(110)) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleY.animateTo(1f, settleSpring) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                }

                                IconMotion.Edit -> coroutineScope {
                                    launch {
                                        state.rotZ.animateTo(-14f, tween(70)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(10f, tween(75)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(-5f, tween(65)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(0f, tween(70)) { rotZVal = value; requestPlacementIfAttached() }
                                    }
                                    launch {
                                        state.transY.animateTo(-3f, tween(90)) { transYVal = value; requestPlacementIfAttached() }
                                        state.transY.animateTo(0f, settleSpring) { transYVal = value; requestPlacementIfAttached() }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.Delete -> coroutineScope {
                                    launch {
                                        state.rotZ.animateTo(-13f, tween(60)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(13f, tween(65)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(-8f, tween(60)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(4f, tween(55)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(0f, tween(60)) { rotZVal = value; requestPlacementIfAttached() }
                                    }
                                    launch {
                                        state.transY.animateTo(-4f, tween(80)) { transYVal = value; requestPlacementIfAttached() }
                                        state.transY.animateTo(0f, settleSpring) { transYVal = value; requestPlacementIfAttached() }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.SaveCheck -> coroutineScope {
                                    launch {
                                        state.scaleX.animateTo(1.18f, tween(100, easing = FastOutSlowInEasing)) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleX.animateTo(1f, crispSpring) {
                                            scaleXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.18f, tween(100, easing = FastOutSlowInEasing)) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                        state.scaleY.animateTo(1f, crispSpring) {
                                            scaleYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.rotZ.animateTo(-9f, tween(90)) {
                                            rotZVal = value; requestPlacementIfAttached()
                                        }
                                        state.rotZ.animateTo(0f, crispSpring) {
                                            rotZVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                }

                                IconMotion.Copy -> coroutineScope {
                                    launch {
                                        state.transX.animateTo(5f * dirSign, tween(90)) { transXVal = value; requestPlacementIfAttached() }
                                        state.transX.animateTo(0f, settleSpring) { transXVal = value; requestPlacementIfAttached() }
                                    }
                                    launch {
                                        state.transY.animateTo(-5f, tween(90)) { transYVal = value; requestPlacementIfAttached() }
                                        state.transY.animateTo(0f, settleSpring) { transYVal = value; requestPlacementIfAttached() }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.Download -> coroutineScope {
                                    launch {
                                        state.transY.animateTo(8f, tween(110, easing = FastOutSlowInEasing)) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                        state.transY.animateTo(0f, settleSpring) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch {
                                        state.scaleY.animateTo(0.88f, tween(90)) { scaleYVal = value; requestPlacementIfAttached() }
                                        state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() }
                                    }
                                }

                                IconMotion.Upload -> coroutineScope {
                                    launch {
                                        state.transY.animateTo(-8f, tween(110, easing = FastOutSlowInEasing)) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                        state.transY.animateTo(0f, settleSpring) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.Telegram -> coroutineScope {
                                    launch {
                                        state.transX.animateTo(8f * dirSign, tween(115, easing = FastOutSlowInEasing)) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                        state.transX.animateTo(0f, settleSpring) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.transY.animateTo(-7f, tween(115, easing = FastOutSlowInEasing)) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                        state.transY.animateTo(0f, settleSpring) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.rotZ.animateTo(-12f * dirSign, tween(115)) {
                                            rotZVal = value; requestPlacementIfAttached()
                                        }
                                        state.rotZ.animateTo(0f, settleSpring) {
                                            rotZVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.Globe -> {
                                    targetAccRotY += 360f
                                    coroutineScope {
                                        launch {
                                            state.rotY.animateTo(targetAccRotY, tween(450, easing = FastOutSlowInEasing)) {
                                                rotYVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                        launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                        launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                    }
                                }

                                IconMotion.Settings -> {
                                    targetAccRotZ += 60f
                                    coroutineScope {
                                        launch {
                                            state.rotZ.animateTo(targetAccRotZ, tween(260, easing = FastOutSlowInEasing)) {
                                                rotZVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                        launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                        launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                    }
                                }

                                IconMotion.Flash -> coroutineScope {
                                    launch {
                                        state.scaleX.animateTo(1.24f, tween(85)) { scaleXVal = value; requestPlacementIfAttached() }
                                        state.scaleX.animateTo(1f, crispSpring) { scaleXVal = value; requestPlacementIfAttached() }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.24f, tween(85)) { scaleYVal = value; requestPlacementIfAttached() }
                                        state.scaleY.animateTo(1f, crispSpring) { scaleYVal = value; requestPlacementIfAttached() }
                                    }
                                }

                                IconMotion.Routing -> coroutineScope {
                                    launch {
                                        state.transX.animateTo(7f * dirSign, tween(110, easing = FastOutSlowInEasing)) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                        state.transX.animateTo(0f, settleSpring) {
                                            transXVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.rotZ.animateTo(-8f * dirSign, tween(110)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(0f, settleSpring) { rotZVal = value; requestPlacementIfAttached() }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.Subscriptions -> coroutineScope {
                                    launch {
                                        state.transY.animateTo(-5f, tween(105, easing = FastOutSlowInEasing)) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                        state.transY.animateTo(0f, settleSpring) {
                                            transYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch {
                                        state.scaleX.animateTo(1.14f, tween(105)) { scaleXVal = value; requestPlacementIfAttached() }
                                        state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.14f, tween(105)) { scaleYVal = value; requestPlacementIfAttached() }
                                        state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() }
                                    }
                                }

                                IconMotion.AppsGrid -> coroutineScope {
                                    launch {
                                        state.scaleX.animateTo(1.18f, tween(95)) { scaleXVal = value; requestPlacementIfAttached() }
                                        state.scaleX.animateTo(1f, crispSpring) { scaleXVal = value; requestPlacementIfAttached() }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.18f, tween(95)) { scaleYVal = value; requestPlacementIfAttached() }
                                        state.scaleY.animateTo(1f, crispSpring) { scaleYVal = value; requestPlacementIfAttached() }
                                    }
                                }

                                IconMotion.Document -> coroutineScope {
                                    launch {
                                        state.rotY.animateTo(-26f, tween(115, easing = FastOutSlowInEasing)) {
                                            rotYVal = value; requestPlacementIfAttached()
                                        }
                                        state.rotY.animateTo(0f, settleSpring) {
                                            rotYVal = value; requestPlacementIfAttached()
                                        }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.Info, IconMotion.Lock -> coroutineScope {
                                    launch {
                                        state.rotZ.animateTo(-11f, tween(70)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(9f, tween(75)) { rotZVal = value; requestPlacementIfAttached() }
                                        state.rotZ.animateTo(0f, settleSpring) { rotZVal = value; requestPlacementIfAttached() }
                                    }
                                    launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                    launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                }

                                IconMotion.Timer -> {
                                    targetAccRotZ += 36f
                                    coroutineScope {
                                        launch {
                                            state.rotZ.animateTo(targetAccRotZ, tween(220, easing = FastOutSlowInEasing)) {
                                                rotZVal = value; requestPlacementIfAttached()
                                            }
                                        }
                                        launch {
                                            state.scaleX.animateTo(1.12f, tween(90)) { scaleXVal = value; requestPlacementIfAttached() }
                                            state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() }
                                        }
                                        launch {
                                            state.scaleY.animateTo(1.12f, tween(90)) { scaleYVal = value; requestPlacementIfAttached() }
                                            state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() }
                                        }
                                    }
                                }

                                IconMotion.SubtlePop -> coroutineScope {
                                    launch {
                                        state.scaleX.animateTo(1.12f, tween(90)) { scaleXVal = value; requestPlacementIfAttached() }
                                        state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() }
                                    }
                                    launch {
                                        state.scaleY.animateTo(1.12f, tween(90)) { scaleYVal = value; requestPlacementIfAttached() }
                                        state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() }
                                    }
                                }
                            }
                        }
                    }

                    is PressInteraction.Cancel -> {
                        val state = animState ?: return
                        animJob?.cancel()
                        animJob = coroutineScope.launch {
                            coroutineScope {
                                launch { state.scaleX.animateTo(1f, settleSpring) { scaleXVal = value; requestPlacementIfAttached() } }
                                launch { state.scaleY.animateTo(1f, settleSpring) { scaleYVal = value; requestPlacementIfAttached() } }
                                launch { state.transX.animateTo(0f, settleSpring) { transXVal = value; requestPlacementIfAttached() } }
                                launch { state.transY.animateTo(0f, settleSpring) { transYVal = value; requestPlacementIfAttached() } }
                                launch { state.rotZ.animateTo(targetAccRotZ, settleSpring) { rotZVal = value; requestPlacementIfAttached() } }
                                launch { state.rotY.animateTo(targetAccRotY, settleSpring) { rotYVal = value; requestPlacementIfAttached() } }
                            }
                        }
                    }
                }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val isIdentity = scaleXVal == 1f &&
                scaleYVal == 1f &&
                (rotZVal % 360f) == 0f &&
                (rotYVal % 360f) == 0f &&
                transXVal == 0f &&
                transYVal == 0f
            if (isIdentity) {
                placeable.place(0, 0)
            } else {
                val densityValue = currentValueOf(LocalDensity).density
                placeable.placeWithLayer(0, 0) {
                    scaleX = scaleXVal
                    scaleY = scaleYVal
                    rotationZ = rotZVal
                    rotationY = rotYVal
                    translationX = transXVal
                    translationY = transYVal
                    if (rotYVal != 0f) {
                        cameraDistance = 12f * densityValue
                    }
                }
            }
        }
    }
}

@Composable
fun MotionIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    interactionSource: MutableInteractionSource = remember { MotionInteractionSource() },
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.tactileClick(enabled = enabled),
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource,
    ) {
        CompositionLocalProvider(LocalClickMotionInteractionSource provides interactionSource) {
            content()
        }
    }
}

@Composable
fun MotionIcon(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    motion: IconMotion = iconMotionForDrawable(iconRes),
    interactionSource: InteractionSource? = null,
) {
    val resolvedSource = interactionSource ?: LocalClickMotionInteractionSource.current
    Icon(
        painter = painterResource(iconRes),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.iconClickAnimation(motion = motion, interactionSource = resolvedSource),
    )
}

@Composable
fun MotionPainterIcon(
    painter: Painter,
    contentDescription: String?,
    motion: IconMotion,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    interactionSource: InteractionSource? = null,
) {
    val resolvedSource = interactionSource ?: LocalClickMotionInteractionSource.current
    Icon(
        painter = painter,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.iconClickAnimation(motion = motion, interactionSource = resolvedSource),
    )
}

/**
 * Adds a gentle spring press-and-release animation to buttons, icon buttons,
 * FABs, toggles, and tabs without consuming or blocking underlying click/drag gestures.
 *
 * Implemented as a pure [ModifierNodeElement] with zero idle coroutines or [Animatable]s.
 */
fun Modifier.tactileClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    overshootScale: Float = 1.0f,
): Modifier = if (!enabled) {
    this
} else {
    this.then(TactileClickElement(pressedScale = pressedScale, overshootScale = overshootScale))
}

private data class TactileClickElement(
    val pressedScale: Float,
    val overshootScale: Float,
) : ModifierNodeElement<TactileClickNode>() {
    override fun create(): TactileClickNode = TactileClickNode(pressedScale, overshootScale)

    override fun update(node: TactileClickNode) {
        node.updateParams(pressedScale, overshootScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tactileClick"
        properties["pressedScale"] = pressedScale
        properties["overshootScale"] = overshootScale
    }
}

private class TactileClickNode(
    private var pressedScale: Float,
    private var overshootScale: Float,
) : Modifier.Node(),
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {

    private var trackedPointerId: PointerId? = null
    private var downPosition: Offset = Offset.Zero
    private var scaleValue: Float = 1f
    private var scaleAnim: Animatable<Float, AnimationVector1D>? = null
    private var animJob: Job? = null

    fun updateParams(newPressedScale: Float, newOvershootScale: Float) {
        pressedScale = newPressedScale
        overshootScale = newOvershootScale
    }

    override fun onDetach() {
        trackedPointerId = null
        animJob?.cancel()
        animJob = null
        scaleAnim = null
        scaleValue = 1f
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Initial) return

        val activeId = trackedPointerId
        if (activeId == null) {
            val down = pointerEvent.changes.firstOrNull { it.pressed && !it.previousPressed } ?: return
            trackedPointerId = down.id
            downPosition = down.position
            startPressAnim()
        } else {
            val change = pointerEvent.changes.firstOrNull { it.id == activeId }
            if (change == null || !change.pressed) {
                trackedPointerId = null
                startReleaseAnim(released = change != null)
            } else {
                val touchSlop = currentValueOf(LocalViewConfiguration).touchSlop
                if ((change.position - downPosition).getDistance() > touchSlop) {
                    trackedPointerId = null
                    startReleaseAnim(released = false)
                }
            }
        }
    }

    override fun onCancelPointerInput() {
        if (trackedPointerId != null) {
            trackedPointerId = null
            startReleaseAnim(released = false)
        }
    }

    private fun startPressAnim() {
        if (!isAttached) return
        val anim = scaleAnim ?: Animatable(scaleValue).also { scaleAnim = it }
        animJob?.cancel()
        animJob = coroutineScope.launch {
            anim.animateTo(
                targetValue = pressedScale,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) {
                scaleValue = value
                if (isAttached) invalidatePlacement()
            }
        }
    }

    private fun startReleaseAnim(released: Boolean) {
        if (!isAttached) return
        val anim = scaleAnim ?: Animatable(scaleValue).also { scaleAnim = it }
        animJob?.cancel()
        animJob = coroutineScope.launch {
            if (released && overshootScale > 1.001f) {
                anim.animateTo(
                    targetValue = overshootScale,
                    animationSpec = tween(durationMillis = 55),
                ) {
                    scaleValue = value
                    if (isAttached) invalidatePlacement()
                }
            }
            anim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) {
                scaleValue = value
                if (isAttached) invalidatePlacement()
            }
            scaleValue = 1f
            if (isAttached) invalidatePlacement()
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val s = scaleValue
            if (s == 1f) {
                placeable.place(0, 0)
            } else {
                placeable.placeWithLayer(0, 0) {
                    scaleX = s
                    scaleY = s
                }
            }
        }
    }
}

/**
 * Default [androidx.compose.foundation.LocalIndication] wrapper combining Material 3 ripple
 * with a subtle, gentle press/release feel for clickable, selectable, and toggleable controls.
 *
 * Lazily allocates its [Animatable] only when the control is actually pressed.
 */
internal data class ClickBounceIndicationNodeFactory(
    private val rippleFactory: IndicationNodeFactory,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        ClickBounceIndicationNode(interactionSource, rippleFactory)

    private class ClickBounceIndicationNode(
        private val interactionSource: InteractionSource,
        rippleFactory: IndicationNodeFactory,
    ) : DelegatingNode(),
        DrawModifierNode,
        PointerInputModifierNode,
        CompositionLocalConsumerModifierNode {

        private val rippleNode: DelegatableNode = delegate(rippleFactory.create(interactionSource))
        private var scaleAnim: Animatable<Float, AnimationVector1D>? = null
        private var currentScale: Float = 1f
        private var animJob: Job? = null
        private var trackedPointerId: PointerId? = null
        private var downPosition: Offset = Offset.Zero

        private val motionListener: (Interaction) -> Unit = { interaction ->
            handleInteraction(interaction)
        }

        override fun onAttach() {
            if (interactionSource is MotionInteractionSource) {
                interactionSource.addListener(motionListener)
            }
        }

        override fun onDetach() {
            (interactionSource as? MotionInteractionSource)?.removeListener(motionListener)
            trackedPointerId = null
            animJob?.cancel()
            animJob = null
            scaleAnim = null
            currentScale = 1f
        }

        override fun onPointerEvent(
            pointerEvent: PointerEvent,
            pass: PointerEventPass,
            bounds: IntSize,
        ) {
            if (interactionSource is MotionInteractionSource) return
            if (pass != PointerEventPass.Initial) return

            val activeId = trackedPointerId
            if (activeId == null) {
                val down = pointerEvent.changes.firstOrNull { it.pressed && !it.previousPressed } ?: return
                trackedPointerId = down.id
                downPosition = down.position
                animateBouncePress()
            } else {
                val change = pointerEvent.changes.firstOrNull { it.id == activeId }
                if (change == null || !change.pressed) {
                    trackedPointerId = null
                    animateBounceRelease(cancelled = change == null)
                } else {
                    val touchSlop = currentValueOf(LocalViewConfiguration).touchSlop
                    if ((change.position - downPosition).getDistance() > touchSlop) {
                        trackedPointerId = null
                        animateBounceRelease(cancelled = true)
                    }
                }
            }
        }

        override fun onCancelPointerInput() {
            if (interactionSource is MotionInteractionSource) return
            if (trackedPointerId != null) {
                trackedPointerId = null
                animateBounceRelease(cancelled = true)
            }
        }

        private fun handleInteraction(interaction: Interaction) {
            if (!isAttached) return
            when (interaction) {
                is PressInteraction.Press -> animateBouncePress()
                is PressInteraction.Release -> animateBounceRelease(cancelled = false)
                is PressInteraction.Cancel -> animateBounceRelease(cancelled = true)
            }
        }

        private fun animateBouncePress() {
            if (!isAttached) return
            val anim = scaleAnim ?: Animatable(currentScale).also { scaleAnim = it }
            animJob?.cancel()
            animJob = coroutineScope.launch {
                anim.animateTo(targetValue = 0.99f, animationSpec = BOUNCE_PRESS_SPRING) {
                    currentScale = value
                    if (isAttached) invalidateDraw()
                }
            }
        }

        private fun animateBounceRelease(cancelled: Boolean) {
            if (!isAttached) return
            val anim = scaleAnim ?: return
            animJob?.cancel()
            val spec = if (cancelled) BOUNCE_PRESS_SPRING else BOUNCE_RELEASE_SPRING
            animJob = coroutineScope.launch {
                anim.animateTo(targetValue = 1f, animationSpec = spec) {
                    currentScale = value
                    if (isAttached) invalidateDraw()
                }
                currentScale = 1f
                if (isAttached) invalidateDraw()
            }
        }

        override fun ContentDrawScope.draw() {
            val s = currentScale
            val rippleDraw = rippleNode as? DrawModifierNode
            if (s == 1f) {
                if (rippleDraw != null) {
                    with(rippleDraw) { this@draw.draw() }
                } else {
                    drawContent()
                }
            } else {
                scale(scaleX = s, scaleY = s, pivot = center) {
                    if (rippleDraw != null) {
                        with(rippleDraw) { this@draw.draw() }
                    } else {
                        this@draw.drawContent()
                    }
                }
            }
        }
    }
}
