package com.hubmoney.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.hubmoney.app.core.security.AndroidBiometricHost
import com.hubmoney.app.data.repository.AndroidReminderHelper
import com.mmk.kmpauth.google.GoogleAuthCredentials
import com.mmk.kmpauth.google.GoogleAuthProvider
import com.mmk.kmpnotifier.KMPNotifier
import com.mmk.kmpnotifier.notification.configuration.NotificationPlatformConfiguration
import com.mmk.kmpnotifier.push.firebase.FirebasePush
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.init

class MainActivity : FragmentActivity() {

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* izin ditangani oleh pengguna */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        AndroidReminderHelper.appContext = applicationContext
        AndroidReminderHelper.ensureChannel(applicationContext)
        AndroidBiometricHost.setActivity(this)
        FileKit.init(this)

        if (BuildConfig.FIREBASE_CONFIGURED) {
            runCatching {
                KMPNotifier.initialize(
                    NotificationPlatformConfiguration.Android(
                        notificationIconResId = R.drawable.ic_stat_hub_money,
                        showPushNotification = true
                    ),
                    FirebasePush
                )
            }
            // GoogleAuthProvider membutuhkan default_web_client_id yang dibuat otomatis dari google-services.json.
            val webClientIdRes = resources.getIdentifier("default_web_client_id", "string", packageName)
            if (webClientIdRes != 0) {
                val webClientId = getString(webClientIdRes)
                if (webClientId.isNotBlank()) {
                    GoogleAuthProvider.create(credentials = GoogleAuthCredentials(serverId = webClientId))
                }
            }
            requestNotificationsIfNeeded()
        }

        setContent {
            App(
                firebaseConfigured = BuildConfig.FIREBASE_CONFIGURED,
                onDarkThemeChanged = { isDark ->
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                },
                onScreenProtectionChanged = { enabled ->
                    if (enabled) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            )
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onDestroy() {
        AndroidBiometricHost.clearActivity(this)
        super.onDestroy()
    }
}
