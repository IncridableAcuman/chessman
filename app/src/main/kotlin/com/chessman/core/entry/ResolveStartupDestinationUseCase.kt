package com.chessman.core.entry

import com.chessman.core.navigation.ChessmanRoute
import javax.inject.Inject

/**
 * Deterministic startup destination resolver kept independent from [android.app.Activity].
 */
class ResolveStartupDestinationUseCase @Inject constructor() {

    operator fun invoke(state: EntrySessionState): ChessmanRoute = when {
        !state.onboardingCompleted -> ChessmanRoute.Onboarding
        state.sessionType == LocalSessionType.GUEST ||
            state.sessionType == LocalSessionType.AUTHENTICATED -> ChessmanRoute.Home
        else -> ChessmanRoute.Login
    }
}
