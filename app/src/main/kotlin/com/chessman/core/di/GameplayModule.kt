package com.chessman.core.di

import com.chessman.core.audio.AndroidGameSoundPlayer
import com.chessman.core.audio.GameSoundPlayer
import com.chessman.core.common.SystemTimeProvider
import com.chessman.core.common.TimeProvider
import com.chessman.domain.usecase.AgreeDrawUseCase
import com.chessman.domain.usecase.ClaimDrawUseCase
import com.chessman.domain.usecase.CreateGameUseCase
import com.chessman.domain.repository.LocalPlayerRepository
import com.chessman.domain.usecase.EnsureLocalPlayerUseCase
import com.chessman.domain.usecase.EvaluatePositionUseCase
import com.chessman.domain.usecase.GetLegalMovesUseCase
import com.chessman.domain.usecase.MakeMoveUseCase
import com.chessman.domain.usecase.RedoMoveUseCase
import com.chessman.domain.usecase.ResignGameUseCase
import com.chessman.domain.usecase.TimeoutGameUseCase
import com.chessman.domain.usecase.UndoMoveUseCase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GameplayUseCaseModule {

    @Provides
    fun provideCreateGameUseCase(): CreateGameUseCase = CreateGameUseCase()

    @Provides
    fun provideGetLegalMovesUseCase(): GetLegalMovesUseCase = GetLegalMovesUseCase()

    @Provides
    fun provideMakeMoveUseCase(): MakeMoveUseCase = MakeMoveUseCase()

    @Provides
    fun provideUndoMoveUseCase(): UndoMoveUseCase = UndoMoveUseCase()

    @Provides
    fun provideRedoMoveUseCase(): RedoMoveUseCase = RedoMoveUseCase()

    @Provides
    fun provideResignGameUseCase(): ResignGameUseCase = ResignGameUseCase()

    @Provides
    fun provideClaimDrawUseCase(): ClaimDrawUseCase = ClaimDrawUseCase()

    @Provides
    fun provideAgreeDrawUseCase(): AgreeDrawUseCase = AgreeDrawUseCase()

    @Provides
    fun provideTimeoutGameUseCase(): TimeoutGameUseCase = TimeoutGameUseCase()

    @Provides
    fun provideEvaluatePositionUseCase(): EvaluatePositionUseCase = EvaluatePositionUseCase()

    @Provides
    fun provideEnsureLocalPlayerUseCase(
        localPlayerRepository: LocalPlayerRepository,
    ): EnsureLocalPlayerUseCase = EnsureLocalPlayerUseCase(localPlayerRepository)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeModule {

    @Binds
    @Singleton
    abstract fun bindTimeProvider(impl: SystemTimeProvider): TimeProvider

    @Binds
    @Singleton
    abstract fun bindGameSoundPlayer(impl: AndroidGameSoundPlayer): GameSoundPlayer
}
