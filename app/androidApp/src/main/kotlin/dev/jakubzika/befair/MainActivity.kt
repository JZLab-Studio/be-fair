package dev.jakubzika.befair

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.jakubzika.befair.data.storage.BeFairAndroidContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Provide the application context to core (needed by EncryptedSharedPreferences-backed
        // TokenStorage) before any AppContainer / TokenStorage is constructed in App().
        BeFairAndroidContext.init(applicationContext)

        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            App(appConfig)
        }
    }
}

internal val appConfig = AppConfig(
    apiBaseUrl = BuildConfig.API_BASE_URL,
    isDebug = BuildConfig.DEBUG,
)
