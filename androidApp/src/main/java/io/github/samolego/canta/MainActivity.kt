package io.github.samolego.canta

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import io.github.samolego.canta.ui.CantaApp

class MainActivity : FragmentActivity() {
    private val litePermission = "com.android.permission.GET_INSTALLED_APPS"
    private var litePermissionRefresh by mutableIntStateOf(0)
    private var litePermissionGranted: Boolean? = null

    private fun syncLitePermission() {
        val granted = packageManager.checkPermission(litePermission, packageName) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val previous = litePermissionGranted
        litePermissionGranted = granted
        if (previous != null && previous != granted) litePermissionRefresh++
    }

    override fun onResume() {
        super.onResume()
        syncLitePermission()
    }
    private val litePermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { syncLitePermission() }


    private val app: CantaApplication
        get() = application as CantaApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        app.platform.attachActivity(this)
        syncLitePermission()
        val permissionExists = runCatching { packageManager.getPermissionInfo(litePermission, 0) }.isSuccess
        val asked = getSharedPreferences("lite_permissions", MODE_PRIVATE)
        if (permissionExists &&
            packageManager.checkPermission(litePermission, packageName) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            !asked.getBoolean("asked", false)) {
            asked.edit().putBoolean("asked", true).apply()
            runCatching { litePermissionLauncher.launch(litePermission) }
        }

        setContent {
            val darkTheme = isSystemInDarkTheme()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            CantaApp(deps = app.dependencies, closeApp = { finishAndRemoveTask() }, permissionRefresh = litePermissionRefresh)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        app.platform.detachActivity(this)
    }
}
