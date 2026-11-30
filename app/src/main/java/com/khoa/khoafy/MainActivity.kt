package com.khoa.khoafy

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.khoa.khoafy.data.PrefsStore
import com.khoa.khoafy.player.PlayerStateHolder
import com.khoa.khoafy.ui.KhoaFyApp
import com.khoa.khoafy.ui.KhoaFyTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : AppCompatActivity() {

    private lateinit var playerHolder: PlayerStateHolder
    private val openNowPlayingSignal = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100
                )
            }
        }

        handleNotificationIntent(intent)

        val prefs = PrefsStore(applicationContext)
        playerHolder = PlayerStateHolder.getInstance(applicationContext, prefs)

        setContent {
            val openTrigger by openNowPlayingSignal.collectAsState()
            KhoaFyTheme {
                KhoaFyApp(
                    prefs = prefs,
                    player = playerHolder,
                    openNowPlayingSignal = openTrigger,
                    onKeepScreenOnChanged = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("open_now_playing", false) == true) {
            openNowPlayingSignal.value = openNowPlayingSignal.value + 1
            intent.removeExtra("open_now_playing")
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::playerHolder.isInitialized && playerHolder.isRemoteCasting()) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        playerHolder.adjustRemoteVolume(+5)
                    }
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        playerHolder.adjustRemoteVolume(-5)
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        if (::playerHolder.isInitialized) {
            playerHolder.syncFromControllerIfNeeded()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Keep PlayerStateHolder singleton alive across Activity recreations so MiniPlayerBar never disappears
        // while KhoaFyPlaybackService continues playing in the background.
    }
}
