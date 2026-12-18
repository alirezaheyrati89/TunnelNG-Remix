package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.core.AetherCore
import com.v2ray.ang.dto.LocateTarget
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.enums.AetherProtocol
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.moveItem
import com.v2ray.ang.extension.nullIfBlank
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.ui.mobile.compose.BackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.backdropBlurSource
import com.v2ray.ang.ui.mobile.compose.reorderableDragHandle
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.math.abs

@Immutable
internal data class ServerRowUiModel(
    val guid: String,
    val profile: ProfileItem,
    val remarks: String,
    val statistics: String,
    val typeDescription: String,
    val testDelayMillis: Long,
    val subscriptionBadge: String,
    val countryCode: String? = null,
)

@Immutable
internal data class ServerGroupUiState(
    val servers: List<ServersCache> = emptyList(),
    val rows: List<ServerRowUiModel> = emptyList(),
    val isFiltered: Boolean = false,
) {
    fun canReorder(groupId: String, searchQuery: String): Boolean =
        groupId.isNotEmpty() && searchQuery.isEmpty() && !isFiltered

    fun moveServer(fromGuid: String, toGuid: String): ServerGroupUiState? {
        if (isFiltered) return null
        val from = servers.indexOfFirst { it.guid == fromGuid }
        val to = servers.indexOfFirst { it.guid == toGuid }
        if (from == to || from < 0 || to < 0) return null
        return ServerGroupUiState(
            servers = servers.toMutableList().apply { moveItem(from, to) },
            rows = rows.toMutableList().apply { moveItem(from, to) }
        )
    }
}

internal fun buildServerRowUiModel(
    server: ServersCache,
    subscriptionRemarks: String,
    aetherProtocolLabel: (AetherProtocol) -> String = AetherProtocol::name,
): ServerRowUiModel {
    val profile = server.profile
    return ServerRowUiModel(
        guid = server.guid,
        profile = profile,
        remarks = profile.remarks,
        statistics = profile.description.nullIfBlank()
            ?: AngConfigManager.generateDescription(profile),
        typeDescription = serverProtocolDescription(profile, aetherProtocolLabel),
        testDelayMillis = server.testDelayMillis,
        subscriptionBadge = subscriptionRemarks.firstOrNull()?.toString().orEmpty(),
        countryCode = server.countryCode,
    )
}

/**
 * The type of [profile] as its row names it; an Aether profile's WARP protocol is named by [aetherProtocolLabel], as
 * the editor names it, see [aetherProtocolLabels].
 */
internal fun serverProtocolDescription(
    profile: ProfileItem,
    aetherProtocolLabel: (AetherProtocol) -> String = AetherProtocol::name,
): String {
    if (profile.configType.isComplexType()) return profile.configType.name
    val parts = mutableListOf(profile.configType.name)
    if (profile.configType == EConfigType.AETHER) {
        // The tunnel from the outside in, so a profile that runs Psiphon or Tor alone is not named after a WARP protocol it never opens.
        parts.add(AetherCore.of(profile).path(aetherProtocolLabel).joinToString(" → "))
    }
    profile.network?.let { network ->
        if (network.isNotBlank() && !network.equals("tcp", ignoreCase = true)) {
            parts.add(network)
        }
    }
    profile.security?.let { security ->
        if (security.isNotBlank()) {
            parts.add(
                if (profile.insecure == true && security.equals("tls", ignoreCase = true)) {
                    "$security insecure"
                } else {
                    security
                }
            )
        }
    }
    return parts.joinToString(" / ")
}

/**
 * The names the editor's protocol list gives the WARP protocols, [labels] beside the [values] a profile stores, as a
 * lookup for [serverProtocolDescription]; a protocol the list lacks keeps its own name.
 */
internal fun aetherProtocolLabels(labels: List<String>, values: List<String>): (AetherProtocol) -> String =
    { protocol -> labels.getOrNull(values.indexOf(protocol.type)) ?: protocol.name }

@Composable
fun GroupPagerPage(
    groupId: String,
    groupTitle: String,
    usageInfo: SubscriptionUsageInfo?,
    mainViewModel: MainViewModel,
    selectedGuid: String?,
    locateTarget: LocateTarget?,
    doubleColumnDisplay: Boolean,
    searchQuery: String,
    onSelectServer: (String) -> Unit,
    onEditServer: (String, ProfileItem) -> Unit,
    onShareServer: (String, ProfileItem) -> Unit,
    onMoreServer: (String, ProfileItem) -> Unit,
    onRemoveServer: (String, String) -> Unit,
    onOpenLink: (String) -> Unit,
    contentPadding: PaddingValues,
    topOverlayPadding: Dp = 0.dp,
    showSubscriptionCard: Boolean = usageInfo != null,
    lastUpdated: Long = 0L,
    recordToBackdropSource: BackdropBlurSource? = null,
    recordActiveBackdrop: Boolean = true,
) {
    val groupStateFlow = remember(groupId, mainViewModel) {
        mainViewModel.serverGroupState(groupId)
    }
    val groupState by groupStateFlow.collectAsStateWithLifecycle()
    val canReorder = groupState.canReorder(groupId, searchQuery)
    val groupLocateTarget = locateTarget?.takeIf { it.groupId == groupId }
    val moreDesc = stringResource(R.string.acc_more)
    val shareDesc = stringResource(R.string.title_configuration_share)
    val editDesc = stringResource(R.string.acc_edit)
    val deleteDesc = stringResource(R.string.acc_delete)
    val selectedAccDesc = stringResource(R.string.acc_selected_server)
    val resources = LocalContext.current.resources
    val delayFormat = remember(resources) { resources.getString(R.string.server_test_delay_value) }
    val actions = remember(
        onSelectServer,
        onEditServer,
        onShareServer,
        onMoreServer,
        onRemoveServer,
        moreDesc,
        shareDesc,
        editDesc,
        deleteDesc,
        selectedAccDesc,
        delayFormat,
    ) {
        ServerRowActions(
            select = onSelectServer,
            edit = onEditServer,
            share = onShareServer,
            more = onMoreServer,
            remove = onRemoveServer,
            moreDesc = moreDesc,
            shareDesc = shareDesc,
            editDesc = editDesc,
            deleteDesc = deleteDesc,
            selectedAccDesc = selectedAccDesc,
            delayFormat = delayFormat,
        )
    }

    val shouldShowCard = showSubscriptionCard || usageInfo != null
    var infoHeightPx by remember(groupId) { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val infoHeightDp = if (shouldShowCard) {
        with(density) { infoHeightPx.toDp() }
    } else {
        0.dp
    }
    val topAnchorDp = topOverlayPadding + infoHeightDp
    val listContentPadding = remember(contentPadding, topAnchorDp, shouldShowCard, layoutDirection) {
        PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection) + 12.dp,
            top = contentPadding.calculateTopPadding() + topAnchorDp + if (shouldShowCard) 8.dp else 6.dp,
            end = contentPadding.calculateEndPadding(layoutDirection) + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 10.dp,
        )
    }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val hasRows = groupState.rows.isNotEmpty()

    val isDarkTheme = LocalDarkTheme.current
    val backgroundColor = MaterialTheme.colorScheme.background
    val fadeEdgeColor = remember(isDarkTheme, backgroundColor) {
        if (isDarkTheme) {
            lerp(backgroundColor, Color.Black, 0.42f)
        } else {
            lerp(backgroundColor, Color.White, 0.72f)
        }
    }

    // Keep the shared page backdrop source attached while only toggling enabled state
    // so horizontal swipes avoid tearing down/reattaching the root DrawModifierNode.
    val sharedBackdropSource = recordToBackdropSource

    val onLocateHandled = remember(groupLocateTarget, mainViewModel) {
        { groupLocateTarget?.let { mainViewModel.onAction(MainAction.LocateHandled(it)) } ?: Unit }
    }
    val onMoveServer = remember(groupId, mainViewModel) {
        { from: String, to: String -> mainViewModel.onAction(MainAction.MoveServer(groupId, from, to)) }
    }
    val onRefreshSub = remember(groupId, mainViewModel) {
        { mainViewModel.onAction(MainAction.UpdateGroupSubscription(groupId)) }
    }

    Box(Modifier.fillMaxSize()) {
        // Record list + edge fades together in a single GraphicsLayer when this page is active.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .backdropBlurSource(sharedBackdropSource, enabled = recordActiveBackdrop)
                .background(backgroundColor)
        ) {
            ServerListPage(
                rows = groupState.rows,
                selectedGuid = selectedGuid,
                locateTarget = groupLocateTarget,
                canReorder = canReorder,
                doubleColumnDisplay = doubleColumnDisplay,
                listState = listState,
                gridState = gridState,
                actions = actions,
                onLocateHandled = onLocateHandled,
                onMoveServer = onMoveServer,
                contentPadding = listContentPadding,
                modifier = Modifier.fillMaxSize()
            )

            // Draw-phase edge fades: fade animations are isolated from GroupPagerPage recompositions and
            // per-frame Brush allocations.
            TopEdgeFadeBand(
                hasRows = hasRows,
                doubleColumnDisplay = doubleColumnDisplay,
                listState = listState,
                gridState = gridState,
                fadeEdgeColor = fadeEdgeColor,
                topAnchorDp = topAnchorDp,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            BottomEdgeFadeBand(
                hasRows = hasRows,
                doubleColumnDisplay = doubleColumnDisplay,
                listState = listState,
                gridState = gridState,
                fadeEdgeColor = fadeEdgeColor,
                bottomBarZone = contentPadding.calculateBottomPadding(),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        if (shouldShowCard) {
            SubscriptionInfoCard(
                info = usageInfo ?: SubscriptionUsageInfo(),
                fallbackTitle = groupTitle,
                backdropSource = if (recordActiveBackdrop) sharedBackdropSource else null,
                serverCount = groupState.servers.size,
                lastUpdated = lastUpdated,
                onRefresh = onRefreshSub,
                onOpenLink = onOpenLink,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topOverlayPadding)
                    .onSizeChanged { infoHeightPx = it.height },
            )
        }
    }
}

@Composable
private fun TopEdgeFadeBand(
    hasRows: Boolean,
    doubleColumnDisplay: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    fadeEdgeColor: Color,
    topAnchorDp: Dp,
    modifier: Modifier = Modifier,
) {
    val totalTopFadeHeight = topAnchorDp + 24.dp
    if (totalTopFadeHeight <= 0.dp) return
    val canScrollBackward by remember(doubleColumnDisplay, listState, gridState) {
        derivedStateOf { if (doubleColumnDisplay) gridState.canScrollBackward else listState.canScrollBackward }
    }
    val scrollFadeAlphaState = animateFloatAsState(
        targetValue = if (hasRows && canScrollBackward) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "TopEdgeFadeAlpha",
    )
    val hasAnchor = topAnchorDp > 0.dp
    val anchorFraction = (topAnchorDp / totalTopFadeHeight).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalTopFadeHeight)
            .drawWithCache {
                val anchorBrush = if (hasAnchor && anchorFraction > 0.01f) {
                    Brush.verticalGradient(
                        0f to fadeEdgeColor.copy(alpha = 0.78f),
                        anchorFraction to fadeEdgeColor.copy(alpha = 0.35f),
                        1f to fadeEdgeColor.copy(alpha = 0f),
                    )
                } else if (hasAnchor) {
                    Brush.verticalGradient(
                        0f to fadeEdgeColor.copy(alpha = 0.78f),
                        1f to fadeEdgeColor.copy(alpha = 0f),
                    )
                } else {
                    null
                }
                val scrollBrush = if (hasAnchor && anchorFraction > 0.01f) {
                    Brush.verticalGradient(
                        0f to fadeEdgeColor.copy(alpha = 0.16f),
                        anchorFraction to fadeEdgeColor.copy(alpha = 0.50f),
                        1f to fadeEdgeColor.copy(alpha = 0f),
                    )
                } else {
                    Brush.verticalGradient(
                        0f to fadeEdgeColor.copy(alpha = 0.92f),
                        1f to fadeEdgeColor.copy(alpha = 0f),
                    )
                }
                onDrawBehind {
                    if (anchorBrush != null) {
                        drawRect(anchorBrush)
                    }
                    val scrollAlpha = scrollFadeAlphaState.value
                    if (scrollAlpha > 0.005f) {
                        drawRect(brush = scrollBrush, alpha = scrollAlpha)
                    }
                }
            }
    )
}

@Composable
private fun BottomEdgeFadeBand(
    hasRows: Boolean,
    doubleColumnDisplay: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    fadeEdgeColor: Color,
    bottomBarZone: Dp,
    modifier: Modifier = Modifier,
) {
    val totalBottomFadeHeight = bottomBarZone + 28.dp
    if (!hasRows || totalBottomFadeHeight <= 0.dp) return
    val canScrollForward by remember(doubleColumnDisplay, listState, gridState) {
        derivedStateOf { if (doubleColumnDisplay) gridState.canScrollForward else listState.canScrollForward }
    }
    val scrollFadeAlphaState = animateFloatAsState(
        targetValue = if (canScrollForward) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "BottomEdgeFadeAlpha",
    )
    val midStop = (1f - (bottomBarZone / totalBottomFadeHeight)).coerceIn(0.05f, 0.95f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalBottomFadeHeight)
            .drawWithCache {
                val baseBrush = Brush.verticalGradient(
                    0f to fadeEdgeColor.copy(alpha = 0f),
                    midStop to fadeEdgeColor.copy(alpha = 0f),
                    1f to fadeEdgeColor.copy(alpha = 0.28f),
                )
                val scrollBrush = Brush.verticalGradient(
                    0f to fadeEdgeColor.copy(alpha = 0f),
                    midStop to fadeEdgeColor.copy(alpha = 0.58f),
                    1f to fadeEdgeColor.copy(alpha = 0.68f),
                )
                onDrawBehind {
                    drawRect(baseBrush)
                    val scrollAlpha = scrollFadeAlphaState.value
                    if (scrollAlpha > 0.005f) {
                        drawRect(brush = scrollBrush, alpha = scrollAlpha)
                    }
                }
            }
    )
}

@Stable
internal class ServerRowActions(
    val select: (String) -> Unit,
    val edit: (String, ProfileItem) -> Unit,
    val share: (String, ProfileItem) -> Unit,
    val more: (String, ProfileItem) -> Unit,
    val remove: (String, String) -> Unit,
    val moreDesc: String,
    val shareDesc: String,
    val editDesc: String,
    val deleteDesc: String,
    val selectedAccDesc: String,
    val delayFormat: String = "%1\$d ms",
)

@Composable
private fun ServerListPage(
    rows: List<ServerRowUiModel>,
    selectedGuid: String?,
    locateTarget: LocateTarget?,
    canReorder: Boolean,
    doubleColumnDisplay: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    actions: ServerRowActions,
    onLocateHandled: () -> Unit,
    onMoveServer: (String, String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val cardPainters = rememberServerCardPainters()

    fun move(from: Any?, to: Any?) {
        if (from is String && to is String) onMoveServer(from, to)
    }

    if (doubleColumnDisplay) {
        val reorderableGridState = if (canReorder) {
            rememberReorderableLazyGridState(gridState) { from, to ->
                move(from.key, to.key)
            }
        } else null

        LocateTargetEffect(locateTarget, rows, gridState, onLocateHandled)

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = modifier
                .fillMaxSize()
                .verticalScrollbar(gridState),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(
                items = rows,
                key = { _, item -> item.guid },
                contentType = { _, _ -> "server_grid" },
            ) { _, row ->
                if (canReorder && reorderableGridState != null) {
                    ReorderableItem(
                        reorderableGridState,
                        key = row.guid
                    ) { isDragging ->
                        val dragModifier = Modifier
                            .then(with(this) { reorderableDragHandle() })
                            .then(
                                if (isDragging) {
                                    Modifier.graphicsLayer {
                                        shadowElevation = 10.dp.toPx()
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                } else {
                                    Modifier
                                }
                            )
                        ServerBubbleCard(
                            row = row,
                            isSelected = row.guid == selectedGuid,
                            doubleColumnDisplay = true,
                            actions = actions,
                            painters = cardPainters,
                            modifier = dragModifier,
                        )
                    }
                } else {
                    ServerBubbleCard(
                        row = row,
                        isSelected = row.guid == selectedGuid,
                        doubleColumnDisplay = true,
                        actions = actions,
                        painters = cardPainters,
                    )
                }
            }
        }
    } else {
        val reorderableState = if (canReorder) {
            rememberReorderableLazyListState(listState) { from, to ->
                move(from.key, to.key)
            }
        } else null

        LocateTargetEffect(locateTarget, rows, listState, onLocateHandled)

        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .verticalScrollbar(listState),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(
                items = rows,
                key = { _, item -> item.guid },
                contentType = { _, _ -> "server_row" },
            ) { _, row ->
                if (canReorder && reorderableState != null) {
                    ReorderableItem(
                        reorderableState,
                        key = row.guid
                    ) { isDragging ->
                        val dragModifier = Modifier
                            .then(with(this) { reorderableDragHandle() })
                            .then(
                                if (isDragging) {
                                    Modifier.graphicsLayer {
                                        shadowElevation = 10.dp.toPx()
                                        scaleX = 1.015f
                                        scaleY = 1.015f
                                    }
                                } else {
                                    Modifier
                                }
                            )
                        ServerBubbleCard(
                            row = row,
                            isSelected = row.guid == selectedGuid,
                            doubleColumnDisplay = false,
                            actions = actions,
                            painters = cardPainters,
                            modifier = dragModifier,
                        )
                    }
                } else {
                    ServerBubbleCard(
                        row = row,
                        isSelected = row.guid == selectedGuid,
                        doubleColumnDisplay = false,
                        actions = actions,
                        painters = cardPainters,
                    )
                }
            }
        }
    }
}

@Composable
private fun LocateTargetEffect(
    target: LocateTarget?,
    rows: List<ServerRowUiModel>,
    state: LazyListState,
    onHandled: () -> Unit,
) {
    if (target == null) return
    LaunchedEffect(target, rows) {
        val index = rows.indexOfFirst { it.guid == target.serverGuid }
        if (index < 0) return@LaunchedEffect
        val offset = if (index == 0) 0 else -state.layoutInfo.viewportSize.height / 3
        state.scrollToItem(index, offset)
        onHandled()
    }
}

@Composable
private fun LocateTargetEffect(
    target: LocateTarget?,
    rows: List<ServerRowUiModel>,
    state: LazyGridState,
    onHandled: () -> Unit,
) {
    if (target == null) return
    LaunchedEffect(target, rows) {
        val index = rows.indexOfFirst { it.guid == target.serverGuid }
        if (index < 0) return@LaunchedEffect
        val offset = if (index == 0) 0 else -state.layoutInfo.viewportSize.height / 3
        state.scrollToItem(index, offset)
        onHandled()
    }
}



internal suspend fun PagerState.navigateToPageOptimized(
    targetPage: Int,
    animateAdjacentPage: Boolean = true
) {
    if (pageCount <= 0) return
    val target = targetPage.coerceIn(0, pageCount - 1)
    val current = settledPage.coerceIn(0, pageCount - 1)
    if (target == current) return

    if (abs(target - current) == 1 && animateAdjacentPage) {
        animateScrollToPage(target)
    } else {
        scrollToPage(target)
    }
}
