package dev.abdus.apps.shimmer.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import dev.abdus.apps.shimmer.Actions
import dev.abdus.apps.shimmer.WallpaperUtil

class AddToFavoritesShortcutActivity : ComponentActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private val timeoutRunnable = Runnable { finish() }
    private var receiverRegistered = false

    private val favoriteAddedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        Log.d(TAG, "Shortcut requested add to favorites")

        if (WallpaperUtil.isActiveWallpaper(this)) {
            ContextCompat.registerReceiver(
                this,
                favoriteAddedReceiver,
                IntentFilter(Actions.ACTION_FAVORITE_ADDED),
                ContextCompat.RECEIVER_EXPORTED,
            )
            receiverRegistered = true
            handler.postDelayed(timeoutRunnable, FINISH_TIMEOUT_MS)
            Actions.requestAddToFavorites(this)
        } else {
            startActivity(Intent(this, SplashActivity::class.java))
            finish()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeoutRunnable)
        if (receiverRegistered) {
            unregisterReceiver(favoriteAddedReceiver)
            receiverRegistered = false
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AddFavShortcutAct"
        private const val FINISH_TIMEOUT_MS = 2_000L
    }
}
