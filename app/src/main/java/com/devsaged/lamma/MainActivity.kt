package com.devsaged.lamma

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.devsaged.lamma.data.prefs.SettingsStore
import com.devsaged.lamma.ui.navigation.LammaNavHost
import com.devsaged.lamma.ui.theme.LammaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        // Language switch applies immediately without reinstalling.
        val lang = runBlocking { (newBase.applicationContext as LammaApp).settings.language.first() }
        val locale = when (lang) {
            SettingsStore.AppLanguage.AR -> Locale("ar")
            SettingsStore.AppLanguage.EN -> Locale("en")
            SettingsStore.AppLanguage.SYSTEM -> Locale.getDefault()
        }
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val app = application as LammaApp
        setContent {
            val themePref by app.settings.theme.collectAsState(initial = SettingsStore.AppTheme.SYSTEM)
            val dark = when (themePref) {
                SettingsStore.AppTheme.SYSTEM -> isSystemInDarkTheme()
                SettingsStore.AppTheme.LIGHT -> false
                SettingsStore.AppTheme.DARK -> true
            }
            LammaTheme(darkTheme = dark) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LammaNavHost(app)
                }
            }
        }
    }
}
