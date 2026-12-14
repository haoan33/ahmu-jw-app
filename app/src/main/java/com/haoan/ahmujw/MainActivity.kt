package com.haoan.ahmujw

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.haoan.ahmujw.ui.navigation.AhmuAppRoot
import com.haoan.ahmujw.ui.state.AhmuAppViewModel
import com.haoan.ahmujw.ui.state.MainTab
import com.haoan.ahmujw.ui.theme.AhmuTheme

class MainActivity : ComponentActivity() {

    private val appViewModel: AhmuAppViewModel by viewModels()
    private var isFirstContentComposed = false
    private val requestedTab = mutableStateOf<MainTab?>(null)
    private val requestedTabSeq = mutableIntStateOf(0)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            appViewModel.updateLiveClassNotification()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntentTab(intent)

        // Eagerly initialize ViewModel so preferences & custom wallpaper decode start immediately
        appViewModel.isStartupReady

        // Hold first frame behind the Android 13+ system splash screen until preferences and
        // custom wallpaper (if configured) are decoded and composed, avoiding a default-background flash.
        val contentView = findViewById<View>(android.R.id.content)
        val startTimeMs = SystemClock.uptimeMillis()
        contentView.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (isFirstContentComposed || SystemClock.uptimeMillis() - startTimeMs >= 1600L) {
                    contentView.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
                return false
            }
        })

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val isStartupReady by appViewModel.isStartupReady.collectAsState()
            val prefs by appViewModel.preferences.collectAsState()
            if (isStartupReady) {
                SideEffect {
                    isFirstContentComposed = true
                }
                AhmuTheme(
                    themeMode = prefs.themeMode,
                    hasWallpaper = prefs.customBgUri.isNotBlank(),
                    wallpaperBrightness = prefs.bgBrightness
                ) {
                    AhmuAppRoot(
                        viewModel = appViewModel,
                        externalTabRequest = requestedTab.value,
                        externalTabSeq = requestedTabSeq.intValue
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentTab(intent)
    }

    override fun onResume() {
        super.onResume()
        appViewModel.updateLiveClassNotification()
    }

    private fun consumeIntentTab(intent: Intent?) {
        val raw = intent?.getStringExtra(EXTRA_START_TAB) ?: return
        if (raw == TAB_SCHEDULE) {
            requestedTab.value = MainTab.SCHEDULE
            requestedTabSeq.intValue += 1
        }
    }

    companion object {
        const val EXTRA_START_TAB = "extra_start_tab"
        const val TAB_SCHEDULE = "schedule"
    }
}
