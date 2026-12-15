package com.englishroad.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.englishroad.app.state.AppStore
import com.englishroad.app.ui.EnglishRoadAppRoot
import com.englishroad.app.ui.theme.EnglishRoadTheme

class MainActivity : ComponentActivity() {
    private lateinit var store: AppStore
    private var pendingMicCallback: ((Boolean) -> Unit)? = null

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val cb = pendingMicCallback
        pendingMicCallback = null
        cb?.invoke(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AppStore(applicationContext)

        setContent {
            EnglishRoadTheme {
                EnglishRoadAppRoot(
                    store = store,
                    onRequestMicPermission = { callback ->
                        val granted = ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            callback(true)
                        } else {
                            pendingMicCallback = callback
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::store.isInitialized) {
            store.shutdown()
        }
    }
}
