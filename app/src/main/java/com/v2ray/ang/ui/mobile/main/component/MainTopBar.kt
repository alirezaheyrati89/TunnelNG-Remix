package com.v2ray.ang.ui.mobile.main.component

import TNG.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.MotionIcon
import com.v2ray.ang.ui.mobile.compose.MotionIconButton
import com.v2ray.ang.ui.mobile.compose.TranslucentDropdownMenu
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.ui.mobile.main.MainAction

@Composable
fun MainTopBar(
    isLoading: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onMenuClick: () -> Unit,
    onAction: (MainAction) -> Unit,
    onMoreMenuAction: (MainMoreMenuAction) -> Unit
) {
    var showAddPopup by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val moreMenuScrollState = rememberScrollState()

    if (showAddPopup) {
        AddConfigPopupDialog(
            onDismiss = { showAddPopup = false },
            onAction = onAction,
        )
    }

    AppTopBar(
        title = stringResource(R.string.title_server),
        onBackClick = {},
        isLoading = isLoading,
        isSearchActive = showSearch,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onSearchClose = onSearchClose,
        searchPlaceholder = stringResource(R.string.menu_item_search),
        navigationIcon = {
            if (showSearch) {
                MotionIconButton(onClick = onSearchClose) {
                    MotionIcon(R.drawable.ic_arrow_back_24dp, contentDescription = stringResource(R.string.acc_back))
                }
            } else {
                MotionIconButton(onClick = onMenuClick) {
                    MotionIcon(R.drawable.ic_menu_24dp, contentDescription = stringResource(R.string.acc_open_menu))
                }
            }
        },
        actions = {
            if (!showSearch) {
                MotionIconButton(onClick = { onSearchToggle(true) }) {
                    MotionIcon(R.drawable.ic_search_24dp, contentDescription = stringResource(R.string.acc_search))
                }
            }
            MotionIconButton(
                onClick = { showAddPopup = true },
                modifier = Modifier.testTag("main_add_button"),
            ) {
                MotionIcon(R.drawable.ic_add_24dp, contentDescription = stringResource(R.string.acc_add))
            }
            Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                MotionIconButton(onClick = { showMenu = true }) {
                    MotionIcon(R.drawable.ic_more_vert_24dp, contentDescription = stringResource(R.string.acc_more))
                }
                TranslucentDropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    scrollState = moreMenuScrollState,
                    prewarm = true,
                    modifier = Modifier.verticalScrollbar(moreMenuScrollState)
                ) {
                    MoreMenuContent { action ->
                        showMenu = false
                        onMoreMenuAction(action)
                    }
                }
            }
        }
    )
}
