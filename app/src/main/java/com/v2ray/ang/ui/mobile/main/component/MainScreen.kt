package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.dto.ClipboardSubscriptionPreview
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.LiveVpnTelemetry
import com.v2ray.ang.dto.LocateTarget
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.toastError
import com.v2ray.ang.ui.mobile.compose.BackdropBlurSource
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SlideUpDeleteConfirmPopup
import com.v2ray.ang.ui.mobile.compose.backdropBlurSource
import com.v2ray.ang.ui.mobile.compose.rememberBackdropBlurSource
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.ui.mobile.main.MainUiState
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private data class MainContentProjection(
    val groups: List<GroupMapItem>,
    val selectedGroupId: String,
    val selectedGuid: String?,
    val searchQuery: String,
    val locateTarget: LocateTarget?,
    val doubleColumnDisplay: Boolean,
    val shareQRCodeBitmap: android.graphics.Bitmap?,
    val clipboardSubscriptionPreview: ClipboardSubscriptionPreview?,
    val moveRefusal: Int?,
) {
    companion object {
        fun from(state: MainUiState): MainContentProjection = MainContentProjection(
            groups = state.groups,
            selectedGroupId = state.selectedGroupId,
            selectedGuid = state.selectedGuid,
            searchQuery = state.searchQuery,
            locateTarget = state.locateTarget,
            doubleColumnDisplay = state.doubleColumnDisplay,
            shareQRCodeBitmap = state.shareQRCodeBitmap,
            clipboardSubscriptionPreview = state.clipboardSubscriptionPreview,
            moveRefusal = state.moveRefusal,
        )
    }
}

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val contentStateFlow = remember(mainViewModel) {
        mainViewModel.uiState
            .map(MainContentProjection::from)
            .distinctUntilChanged()
    }
    val initialProjection = remember(mainViewModel) {
        MainContentProjection.from(mainViewModel.uiState.value)
    }
    val uiState by contentStateFlow.collectAsStateWithLifecycle(initialValue = initialProjection)
    val groups = uiState.groups
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap
    val clipboardSubscriptionPreview = uiState.clipboardSubscriptionPreview

    // PattNG: a move of a profile the storage refused is told once, each refusal by its number, so that one set again
    // right after the last was told is told too; the groups are shown anew, as stored.
    val context = LocalContext.current
    val failureText = stringResource(R.string.toast_failure)
    val moveRefusal = uiState.moveRefusal
    LaunchedEffect(moveRefusal) {
        if (moveRefusal != null) {
            context.toastError(failureText)
            onAction(MainAction.MoveRefusalShown(moveRefusal))
        }
    }

    val isDarkTheme = LocalDarkTheme.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val activePageBackdropSource = rememberBackdropBlurSource()
    val pagerSwipeBackdropSource = rememberBackdropBlurSource()
    val drawerBackdropSource = rememberBackdropBlurSource()
    val deletePopupBackdropSource = rememberBackdropBlurSource()
    var deletePopupActive by remember { mutableStateOf(false) }
    var drawerWidthPx by remember { mutableIntStateOf(0) }
    val drawerBlurEnabled by remember(drawerState) {
        derivedStateOf {
            val width = drawerWidthPx
            val dragging = !drawerState.currentOffset.isNaN() &&
                width > 0 &&
                drawerState.currentOffset > -(width - 1f)
            drawerState.currentValue != DrawerValue.Closed ||
                drawerState.targetValue != DrawerValue.Closed ||
                drawerState.isAnimationRunning ||
                dragging
        }
    }
    val scope = rememberCoroutineScope()
    var showSearch by rememberSaveable { mutableStateOf(false) }
    val searchQuery = uiState.searchQuery
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }

    var shareTarget by remember { mutableStateOf<Triple<String, ProfileItem, Boolean>?>(null) }
    val removeServer: (String, String) -> Unit = remember {
        { guid, profileName ->
            showRemoveConfirm = ServerDeleteTarget(guid, profileName)
        }
    }
    val onSelectServer: (String) -> Unit = remember(onAction) {
        { guid -> onAction(MainAction.SelectServer(guid)) }
    }
    val onEditServer: (String, ProfileItem) -> Unit = remember(onAction) {
        { guid, profile -> onAction(MainAction.EditServer(guid, profile)) }
    }
    val onShareServer: (String, ProfileItem) -> Unit = remember {
        { guid, profile -> shareTarget = Triple(guid, profile, false) }
    }
    val onMoreServer: (String, ProfileItem) -> Unit = remember {
        { guid, profile -> shareTarget = Triple(guid, profile, true) }
    }
    val onOpenLink: (String) -> Unit = remember(onAction) {
        { url -> onAction(MainAction.OpenSubscriptionLink(url)) }
    }
    val onMoveTab: (String, String) -> Unit = remember(onAction) {
        { fromId, toId -> onAction(MainAction.MoveGroup(fromId, toId)) }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { groups.size.coerceAtLeast(1) }
    )
    val isPagerScrolling by remember(pagerState) {
        derivedStateOf { pagerState.isScrollInProgress }
    }

    LaunchedEffect(groups, uiState.selectedGroupId) {
        if (groups.isEmpty()) return@LaunchedEffect
        val selectedIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }
            .takeIf { it >= 0 } ?: 0
        if (!pagerState.isScrollInProgress && pagerState.settledPage != selectedIndex) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    val latestGroups by rememberUpdatedState(groups)
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val currentGroups = latestGroups
                if (page in currentGroups.indices) {
                    onAction(MainAction.SelectGroup(currentGroups[page].id))
                }
            }
    }

    MainDialogs(
        showDelAllConfirm = showDelAllConfirm,
        onDismissDelAll = { showDelAllConfirm = false },
        onConfirmDelAll = { showDelAllConfirm = false; onAction(MainAction.RemoveAllServers) },
        showDelDuplicateConfirm = showDelDuplicateConfirm,
        onDismissDelDuplicate = { showDelDuplicateConfirm = false },
        onConfirmDelDuplicate = { showDelDuplicateConfirm = false; onAction(MainAction.RemoveDuplicateServers) },
        showDelInvalidConfirm = showDelInvalidConfirm,
        onDismissDelInvalid = { showDelInvalidConfirm = false },
        onConfirmDelInvalid = { showDelInvalidConfirm = false; onAction(MainAction.RemoveInvalidServers) },
    )

    if (shareTarget != null) {
        val (guid, profile, more) = shareTarget!!
        ShareMethodDialog(
            guid = guid,
            profile = profile,
            more = more,
            onDismiss = { shareTarget = null },
            onAction = onAction,
            onRemove = removeServer,
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }
    if (clipboardSubscriptionPreview != null) {
        ClipboardSubscriptionPreviewDialog(
            preview = clipboardSubscriptionPreview,
            onDismiss = { onAction(MainAction.DismissClipboardSubscriptionPreview) },
            onSave = { remarks, enabled, autoUpdate, updateInterval ->
                onAction(
                    MainAction.SaveClipboardSubscriptionPreview(
                        remarks = remarks,
                        enabled = enabled,
                        autoUpdate = autoUpdate,
                        updateInterval = updateInterval,
                    )
                )
            },
        )
    }

    val onSearchQueryChange = remember(onAction) {
        { query: String -> onAction(MainAction.Search(query)) }
    }
    val onSearchClose = remember(onAction) {
        {
            onAction(MainAction.Search(""))
            showSearch = false
        }
    }
    val onSearchToggle = remember {
        { show: Boolean -> showSearch = show }
    }
    val onMenuClick = remember(scope, drawerState) {
        {
            scope.launch { drawerState.open() }
            Unit
        }
    }
    val onMoreMenuAction = remember(onAction) {
        { action: MainMoreMenuAction ->
            when (action) {
                MainMoreMenuAction.RestartService -> onAction(MainAction.RestartService)
                MainMoreMenuAction.DeleteAll -> showDelAllConfirm = true
                MainMoreMenuAction.DeleteDuplicate -> showDelDuplicateConfirm = true
                MainMoreMenuAction.DeleteInvalid -> showDelInvalidConfirm = true
                MainMoreMenuAction.ExportAll -> onAction(MainAction.ExportAll)
                MainMoreMenuAction.LocateSelected -> onAction(MainAction.LocateSelectedServer)
                MainMoreMenuAction.SortByTestResults -> onAction(MainAction.SortByTestResults)
                MainMoreMenuAction.TestAll -> onAction(MainAction.TestAllServers)
                MainMoreMenuAction.TestAllRealPing -> onAction(MainAction.TestRealAllServers)
                MainMoreMenuAction.UpdateSubscriptions -> onAction(MainAction.UpdateSubscriptions)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            modifier = Modifier.backdropBlurSource(
                deletePopupBackdropSource,
                enabled = showRemoveConfirm != null || deletePopupActive,
            ),
            drawerContent = {
                MainDrawerContent(
                    drawerState = drawerState,
                    backdropSource = drawerBackdropSource,
                    onDrawerWidthChanged = { drawerWidthPx = it },
                    onNavigate = { route ->
                        scope.launch { drawerState.close() }
                        onNavigate(route)
                    },
                )
            }
        ) {
            Scaffold(
                modifier = Modifier.backdropBlurSource(drawerBackdropSource, enabled = drawerBlurEnabled),
                contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                topBar = {
                    MainTopBarHost(
                        mainViewModel = mainViewModel,
                        showSearch = showSearch,
                        searchQuery = searchQuery,
                        onSearchQueryChange = onSearchQueryChange,
                        onSearchClose = onSearchClose,
                        onSearchToggle = onSearchToggle,
                        onMenuClick = onMenuClick,
                        onAction = onAction,
                        onMoreMenuAction = onMoreMenuAction,
                    )
                },
                floatingActionButton = {},
            ) { innerPadding ->
                val density = LocalDensity.current
                val bottomBarHeight = with(density) { bottomBarHeightPx.toDp() }
                val overlayBackdropSource = when {
                    groups.isEmpty() -> null
                    isPagerScrolling -> pagerSwipeBackdropSource
                    else -> activePageBackdropSource
                }

                Box(Modifier.fillMaxSize()) {
                    MainContentArea(
                        groups = groups,
                        pagerState = pagerState,
                        isPagerScrolling = isPagerScrolling,
                        innerPadding = innerPadding,
                        bottomBarHeight = bottomBarHeight,
                        mainViewModel = mainViewModel,
                        selectedGuid = selectedGuid,
                        locateTarget = uiState.locateTarget,
                        doubleColumnDisplay = doubleColumnDisplay,
                        searchQuery = searchQuery,
                        activePageBackdropSource = activePageBackdropSource,
                        pagerSwipeBackdropSource = pagerSwipeBackdropSource,
                        overlayBackdropSource = overlayBackdropSource,
                        onSelectServer = onSelectServer,
                        onEditServer = onEditServer,
                        onShareServer = onShareServer,
                        onMoreServer = onMoreServer,
                        onRemoveServer = removeServer,
                        onOpenLink = onOpenLink,
                        onMoveTab = onMoveTab,
                    )

                    MainBottomBarHost(
                        mainViewModel = mainViewModel,
                        isDarkTheme = isDarkTheme,
                        backdropSource = overlayBackdropSource,
                        onAction = onAction,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { bottomBarHeightPx = it.height },
                    )
                }
            }
        }

        SlideUpDeleteConfirmPopup(
            visible = showRemoveConfirm != null,
            message = stringResource(R.string.confirm_delete_profile),
            itemName = showRemoveConfirm?.profileName,
            onConfirm = {
                val target = showRemoveConfirm
                showRemoveConfirm = null
                if (target != null) {
                    onAction(MainAction.RemoveServer(target.guid))
                }
            },
            onDismiss = { showRemoveConfirm = null },
            backdropSource = deletePopupBackdropSource,
            onActiveChanged = { deletePopupActive = it },
        )
    }
}

@Composable
private fun MainTopBarHost(
    mainViewModel: MainViewModel,
    showSearch: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onMenuClick: () -> Unit,
    onAction: (MainAction) -> Unit,
    onMoreMenuAction: (MainMoreMenuAction) -> Unit,
) {
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    MainTopBar(
        isLoading = isLoading,
        showSearch = showSearch,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onSearchClose = onSearchClose,
        onSearchToggle = onSearchToggle,
        onMenuClick = onMenuClick,
        onAction = onAction,
        onMoreMenuAction = onMoreMenuAction,
    )
}

private data class BottomBarProjection(
    val isRunning: Boolean,
    val connectionFailed: Boolean,
    val status: MainStatus,
    val liveTelemetry: LiveVpnTelemetry?,
)

@Composable
private fun MainBottomBarHost(
    mainViewModel: MainViewModel,
    isDarkTheme: Boolean,
    backdropSource: BackdropBlurSource?,
    onAction: (MainAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusFlow = remember(mainViewModel) {
        mainViewModel.uiState
            .map { BottomBarProjection(it.isRunning, it.connectionFailed, it.status, it.liveTelemetry) }
            .distinctUntilChanged()
    }
    val initialStatus = remember(mainViewModel) {
        mainViewModel.uiState.value.let {
            BottomBarProjection(it.isRunning, it.connectionFailed, it.status, it.liveTelemetry)
        }
    }
    val projection = statusFlow.collectAsStateWithLifecycle(initialValue = initialStatus).value
    val displayText = mainViewModel.formatStatus(projection.status)
    val visibleTelemetry = if (projection.isRunning && projection.status is MainStatus.Connected) {
        projection.liveTelemetry
    } else {
        null
    }
    MainBottomBar(
        displayText = displayText,
        isRunning = projection.isRunning,
        connectionFailed = projection.connectionFailed,
        liveTelemetry = visibleTelemetry,
        isDarkTheme = isDarkTheme,
        backdropSource = backdropSource,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
private fun MainContentArea(
    groups: List<GroupMapItem>,
    pagerState: PagerState,
    isPagerScrolling: Boolean,
    innerPadding: PaddingValues,
    bottomBarHeight: Dp,
    mainViewModel: MainViewModel,
    selectedGuid: String?,
    locateTarget: LocateTarget?,
    doubleColumnDisplay: Boolean,
    searchQuery: String,
    activePageBackdropSource: BackdropBlurSource,
    pagerSwipeBackdropSource: BackdropBlurSource,
    overlayBackdropSource: BackdropBlurSource?,
    onSelectServer: (String) -> Unit,
    onEditServer: (String, ProfileItem) -> Unit,
    onShareServer: (String, ProfileItem) -> Unit,
    onMoreServer: (String, ProfileItem) -> Unit,
    onRemoveServer: (String, String) -> Unit,
    onOpenLink: (String) -> Unit,
    onMoveTab: (String, String) -> Unit,
) {
    if (groups.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var tabBarHeightPx by remember { mutableIntStateOf(0) }
    val topTabOverlayHeight = if (groups.size > 1) with(density) { tabBarHeightPx.toDp() } else 0.dp
    val selectedTabIndex by remember(pagerState, groups.size) {
        derivedStateOf { pagerState.currentPage.coerceIn(0, groups.lastIndex) }
    }
    val pageContentPadding = remember(bottomBarHeight) {
        PaddingValues(
            start = 0.dp,
            top = 0.dp,
            end = 0.dp,
            bottom = bottomBarHeight + 16.dp
        )
    }
    val onTabClick: (Int) -> Unit = remember(pagerState, scope) {
        { targetIndex ->
            scope.launch {
                pagerState.navigateToPageOptimized(
                    targetPage = targetIndex,
                    animateAdjacentPage = true
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // No bottom padding: the lists run behind the floating connection bar.
            .padding(
                start = innerPadding.calculateStartPadding(layoutDirection),
                top = innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(layoutDirection)
            )
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                // Only record the whole pager while horizontally swiping between tabs; at rest and
                // during vertical scroll, only the active page records once for all floating bars.
                .backdropBlurSource(pagerSwipeBackdropSource, enabled = isPagerScrolling),
            userScrollEnabled = true,
            beyondViewportPageCount = 1,
            key = { page -> groups.getOrNull(page)?.id ?: "group-page-$page" }
        ) { page ->
            val group = groups.getOrNull(page) ?: return@HorizontalPager
            val isActivePage by remember(page, pagerState) {
                derivedStateOf { page == pagerState.currentPage && !pagerState.isScrollInProgress }
            }

            GroupPagerPage(
                groupId = group.id,
                groupTitle = group.remarks,
                usageInfo = group.usageInfo,
                showSubscriptionCard = group.hasSubscription || group.usageInfo != null,
                lastUpdated = group.lastUpdated,
                mainViewModel = mainViewModel,
                selectedGuid = selectedGuid,
                locateTarget = locateTarget,
                doubleColumnDisplay = doubleColumnDisplay,
                searchQuery = searchQuery,
                onSelectServer = onSelectServer,
                onEditServer = onEditServer,
                onShareServer = onShareServer,
                onMoreServer = onMoreServer,
                onRemoveServer = onRemoveServer,
                onOpenLink = onOpenLink,
                contentPadding = pageContentPadding,
                topOverlayPadding = topTabOverlayHeight,
                recordToBackdropSource = activePageBackdropSource,
                recordActiveBackdrop = isActivePage,
            )
        }

        if (groups.size > 1) {
            GroupTabBar(
                groups = groups,
                selectedTabIndex = selectedTabIndex,
                mainViewModel = mainViewModel,
                backdropSource = overlayBackdropSource,
                onTabClick = onTabClick,
                onMoveTab = onMoveTab,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .onSizeChanged { tabBarHeightPx = it.height },
            )
        }
    }
}
