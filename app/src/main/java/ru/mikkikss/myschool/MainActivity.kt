package ru.mikkikss.myschool

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.mikkikss.myschool.notifications.MarkNotifier
import ru.mikkikss.myschool.ui.MainTab
import ru.mikkikss.myschool.ui.MainViewModel
import ru.mikkikss.myschool.ui.components.AuthWebViewOverlay
import ru.mikkikss.myschool.ui.components.MaterialWebViewOverlay
import ru.mikkikss.myschool.ui.components.UpdateDialog
import ru.mikkikss.myschool.ui.screens.LoginScreen
import ru.mikkikss.myschool.ui.screens.MainAppShell
import ru.mikkikss.myschool.ui.screens.SettingsOverlay
import ru.mikkikss.myschool.ui.theme.MySchoolTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val requestNotifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            MySchoolTheme(
                themeMode = uiState.settings.themeMode,
                amoledBlack = uiState.settings.amoledBlack,
                dynamicColor = uiState.settings.dynamicColor,
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (uiState.session == null) {
                        LoginScreen(uiState = uiState, viewModel = viewModel)
                    } else {
                        MainAppShell(uiState = uiState, viewModel = viewModel)
                    }

                    uiState.authWebOverlay?.let { auth ->
                        AuthWebViewOverlay(
                            region = auth.region,
                            initialUrl = auth.url,
                            onCodeCaptured = { code, state ->
                                viewModel.handleAuthCallbackCode(code, state)
                            },
                            onDismiss = { viewModel.dismissAuthWebOverlay() },
                        )
                    }

                    uiState.materialWebOverlay?.let { mat ->
                        MaterialWebViewOverlay(
                            title = mat.title,
                            initialUrl = mat.url,
                            cookieDomain = uiState.session?.region?.cookieDomain ?: ".tatar.ru",
                            authToken = uiState.session?.token,
                            onDismiss = { viewModel.closeMaterialWeb() },
                        )
                    }

                    if (uiState.showSettings) {
                        SettingsOverlay(
                            uiState = uiState,
                            viewModel = viewModel,
                            onDismiss = { viewModel.setSettingsVisible(false) },
                        )
                    }

                    val upd = uiState.availableUpdate
                    if (uiState.showUpdateDialog && upd != null) {
                        UpdateDialog(
                            update = upd,
                            installState = uiState.updateInstallState,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data
        if (data != null && (data.scheme == "dnevnik-mes" || data.scheme == "dnevnik-myschool")) {
            val code = data.getQueryParameter("code")
            val state = data.getQueryParameter("state")
            if (!code.isNullOrBlank()) {
                viewModel.handleAuthCallbackCode(code, state)
            }
        }
        val tabExtra = intent?.getStringExtra(MarkNotifier.EXTRA_OPEN_TAB)
        if (tabExtra == "MARKS") {
            viewModel.selectTab(MainTab.MARKS)
        }
    }
}
