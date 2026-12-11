package com.haoan.ahmujw

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.haoan.ahmujw.ui.navigation.AhmuAppRoot
import com.haoan.ahmujw.ui.state.AhmuAppViewModel
import com.haoan.ahmujw.ui.theme.AhmuTheme

class MainActivity : ComponentActivity() {

    private val appViewModel: AhmuAppViewModel by viewModels()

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
            val prefs by appViewModel.preferences.collectAsState()
            AhmuTheme(
                themeMode = prefs.themeMode,
                hasWallpaper = prefs.customBgUri.isNotBlank(),
                wallpaperBrightness = prefs.bgBrightness
            ) {
                AhmuAppRoot(viewModel = appViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appViewModel.updateLiveClassNotification()
    }
}
