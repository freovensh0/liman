package dev.freovensh0.liman

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import dev.freovensh0.liman.platform.AndroidShareInbox
import dev.freovensh0.liman.platform.readSharedPayload
import dev.freovensh0.liman.presentation.LimanApp
import dev.freovensh0.liman.service.LimanCompanionService
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        startCompanionService()
        requestNotificationPermissionIfNeeded()
        if (savedInstanceState == null) {
            acceptShareIntent(intent)
        }
        setContent {
            val sharedPayload by AndroidShareInbox.payload.collectAsState()
            LimanApp(
                incomingShare = sharedPayload,
                onConsumeShare = { AndroidShareInbox.consume() },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptShareIntent(intent)
    }

    private fun acceptShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        lifecycleScope.launch {
            val payload = readSharedPayload(applicationContext, intent)
            if (payload != null) {
                AndroidShareInbox.publish(payload)
            } else {
                AndroidShareInbox.publish(
                    dev.freovensh0.liman.core.model.SharedPayload(error = "Paylasim icerigi okunamadi."),
                )
            }
        }
    }

    private fun startCompanionService() {
        runCatching {
            ContextCompat.startForegroundService(
                this,
                Intent(this, LimanCompanionService::class.java),
            )
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
