package com.chessman.core.di

import android.content.Context
import com.chessman.domain.gateway.ChessEngineGateway
import com.chessman.domain.usecase.FindBestAiMoveUseCase
import com.chessman.engine.StockfishChessEngineGateway
import com.chessman.engine.jni.StockfishJniTransport
import com.chessman.engine.jni.UciEngineTransport
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object EngineModule {

    @Provides
    @Singleton
    fun provideUciEngineTransport(
        @ApplicationContext context: Context,
    ): UciEngineTransport = StockfishJniTransport(context)

    @Provides
    @Singleton
    fun provideChessEngineGateway(
        transport: UciEngineTransport,
    ): ChessEngineGateway = StockfishChessEngineGateway(transport)

    @Provides
    fun provideFindBestAiMoveUseCase(
        engineGateway: ChessEngineGateway,
    ): FindBestAiMoveUseCase = FindBestAiMoveUseCase(engineGateway)
}
