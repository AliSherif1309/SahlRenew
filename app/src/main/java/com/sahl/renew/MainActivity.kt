package com.sahl.renew

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sahl.renew.notifications.ReminderNotifier
import com.sahl.renew.ui.navigation.SahlRenewNavHost
import com.sahl.renew.ui.theme.SahlRenewTheme
import com.sahl.renew.ui.viewmodel.RenewViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: RenewViewModel by viewModels()
    private var deepLinkItemId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        deepLinkItemId = extractItemId(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            SahlRenewTheme(themeMode = settings.themeMode) {
                SahlRenewNavHost(
                    viewModel = viewModel,
                    deepLinkItemId = deepLinkItemId,
                    onDeepLinkConsumed = { deepLinkItemId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractItemId(intent)?.let { deepLinkItemId = it }
    }

    private fun extractItemId(intent: Intent?): Long? {
        val id = intent?.getLongExtra(ReminderNotifier.EXTRA_ITEM_ID, -1L) ?: -1L
        return if (id > 0L) id else null
    }
}
