package com.chessman.presentation.game

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Emits periodic pulse events for live chess clock UI updates while actual elapsed
 * time is measured monotonically via [com.chessman.core.common.TimeProvider].
 */
interface GameClockTicker {
    fun ticks(): Flow<Unit>
}

@Singleton
class DefaultGameClockTicker @Inject constructor() : GameClockTicker {
    override fun ticks(): Flow<Unit> = flow {
        while (true) {
            delay(TICK_INTERVAL_MS)
            emit(Unit)
        }
    }

    private companion object {
        const val TICK_INTERVAL_MS = 100L
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class GameTickerModule {

    @Binds
    @Singleton
    abstract fun bindGameClockTicker(impl: DefaultGameClockTicker): GameClockTicker
}
