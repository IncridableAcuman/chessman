package com.chessman

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.core.entry.EntryPreferencesRepository
import com.chessman.core.entry.EntrySessionState
import com.chessman.core.locale.AppLocaleController
import com.chessman.core.navigation.ChessmanNavHost
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.repository.AppSettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Root Activity hosting the Chessman theme and centralized Navigation Compose graph.
 * Startup routing decisions live in [com.chessman.presentation.splash.SplashViewModel]
 * and [com.chessman.core.entry.ResolveStartupDestinationUseCase].
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var entryPreferencesRepository: EntryPreferencesRepository

    @Inject
    lateinit var appSettingsRepository: AppSettingsRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val entryState by entryPreferencesRepository.entryState.collectAsStateWithLifecycle(
                initialValue = EntrySessionState(),
            )
            val appSettings by appSettingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = null,
            )

            LaunchedEffect(appSettings?.language) {
                val selectedLanguage = appSettings?.language ?: return@LaunchedEffect
                val selectedTag = selectedLanguage.tag
                val storedTag = AppLocaleController.storedLanguageTag(this@MainActivity)
                if (storedTag != selectedTag) {
                    AppLocaleController.persistLanguageTag(this@MainActivity, selectedTag)
                    val activeLanguage = resources.configuration.locales.get(0)?.language
                    if (storedTag != null || activeLanguage != selectedTag) {
                        recreate()
                    }
                }
            }

            val resolvedSettings = appSettings ?: AppSettings()
            val useDarkTheme = when (resolvedSettings.themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> entryState.darkThemeOverride ?: isSystemInDarkTheme()
            }

            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            ChessmanTheme(darkTheme = useDarkTheme) {
                ChessmanNavHost()
            }
        }
    }
}
