package com.chessman.core.di

import android.content.Context
import androidx.room.Room
import com.chessman.data.local.dao.GameDao
import com.chessman.data.local.dao.PlayerDao
import com.chessman.data.local.dao.PlayerStatisticsDao
import com.chessman.data.local.dao.SavedGameDao
import com.chessman.data.local.database.ChessmanDatabase
import com.chessman.data.local.database.ChessmanDatabaseMigrations
import com.chessman.data.local.repository.DataStoreAppSettingsRepository
import com.chessman.data.local.repository.RoomGameHistoryRepository
import com.chessman.data.local.repository.RoomLocalPlayerRepository
import com.chessman.data.local.repository.RoomPlayerStatisticsRepository
import com.chessman.data.local.repository.RoomSavedGameRepository
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.GameHistoryRepository
import com.chessman.domain.repository.LocalPlayerRepository
import com.chessman.domain.repository.PlayerStatisticsRepository
import com.chessman.domain.repository.SavedGameRepository
import com.chessman.domain.usecase.CalculatePlayerStatisticsUseCase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideChessmanDatabase(
        @ApplicationContext context: Context,
    ): ChessmanDatabase = Room.databaseBuilder(
        context,
        ChessmanDatabase::class.java,
        ChessmanDatabase.DATABASE_NAME,
    )
        .addMigrations(*ChessmanDatabaseMigrations.ALL_MIGRATIONS)
        .build()

    @Provides
    fun providePlayerDao(database: ChessmanDatabase): PlayerDao = database.playerDao()

    @Provides
    fun provideGameDao(database: ChessmanDatabase): GameDao = database.gameDao()

    @Provides
    fun provideSavedGameDao(database: ChessmanDatabase): SavedGameDao = database.savedGameDao()

    @Provides
    fun providePlayerStatisticsDao(database: ChessmanDatabase): PlayerStatisticsDao =
        database.playerStatisticsDao()

    @Provides
    fun provideCalculatePlayerStatisticsUseCase(): CalculatePlayerStatisticsUseCase =
        CalculatePlayerStatisticsUseCase()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindingsModule {

    @Binds
    @Singleton
    abstract fun bindLocalPlayerRepository(
        impl: RoomLocalPlayerRepository,
    ): LocalPlayerRepository

    @Binds
    @Singleton
    abstract fun bindGameHistoryRepository(
        impl: RoomGameHistoryRepository,
    ): GameHistoryRepository

    @Binds
    @Singleton
    abstract fun bindSavedGameRepository(
        impl: RoomSavedGameRepository,
    ): SavedGameRepository

    @Binds
    @Singleton
    abstract fun bindPlayerStatisticsRepository(
        impl: RoomPlayerStatisticsRepository,
    ): PlayerStatisticsRepository

    @Binds
    @Singleton
    abstract fun bindAppSettingsRepository(
        impl: DataStoreAppSettingsRepository,
    ): AppSettingsRepository
}
