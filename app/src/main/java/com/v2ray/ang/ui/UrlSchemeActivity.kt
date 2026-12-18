package com.v2ray.ang.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.main.MainActivity
import com.v2ray.ang.vm.UrlSchemeViewModel
import kotlinx.coroutines.launch

class UrlSchemeActivity : BaseComponentActivity() {

    companion object {
        const val EXTRA_IMPORTED_SERVER_COUNT = "com.v2ray.ang.extra.IMPORTED_SERVER_COUNT"
        const val EXTRA_IMPORTED_SUB_COUNT = "com.v2ray.ang.extra.IMPORTED_SUB_COUNT"
        const val EXTRA_IMPORTED_GUID = "com.v2ray.ang.extra.IMPORTED_GUID"
    }

    private val viewModel: UrlSchemeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeViewModel()
        viewModel.importFromIntent(intent)
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.viewModelEvent.collect { event ->
                    when (event) {
                        is UrlSchemeViewModel.UrlSchemeViewModelEvent.ImportFinished -> {
                            startActivity(Intent(this@UrlSchemeActivity, MainActivity::class.java).apply {
                                if (event.imported) {
                                    putExtra(AppConfig.EXTRA_REFRESH_AFTER_IMPORT, true)
                                    putExtra(EXTRA_IMPORTED_SERVER_COUNT, event.serverCount)
                                    putExtra(EXTRA_IMPORTED_SUB_COUNT, event.subCount)
                                    event.latestGuid?.let { putExtra(EXTRA_IMPORTED_GUID, it) }
                                }
                            })
                            finish()
                        }
                    }
                }
            }
        }
    }

    @Composable
    override fun ScreenContent() {
    }
}
