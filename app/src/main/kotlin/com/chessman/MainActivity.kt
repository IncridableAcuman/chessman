package com.chessman

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.core.entry.EntryPreferencesRepository
import com.chessman.core.entry.EntrySessionState
import com.chessman.core.navigation.ChessmanNavHost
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val entryState by entryPreferencesRepository.entryState.collectAsStateWithLifecycle(
                initialValue = EntrySessionState(),
            )
            val useDarkTheme = entryState.darkThemeOverride ?: isSystemInDarkTheme()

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
