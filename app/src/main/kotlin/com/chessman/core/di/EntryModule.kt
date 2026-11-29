package com.chessman.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.chessman.core.auth.AuthGateway
import com.chessman.core.auth.PendingBackendAuthGateway
import com.chessman.core.entry.DataStoreEntryPreferencesRepository
import com.chessman.core.entry.EntryPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.entryPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chessman_entry_preferences",
)

@Module
@InstallIn(SingletonComponent::class)
abstract class EntryBindingsModule {

    @Binds
    @Singleton
    abstract fun bindEntryPreferencesRepository(
        impl: DataStoreEntryPreferencesRepository,
    ): EntryPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindAuthGateway(
        impl: PendingBackendAuthGateway,
    ): AuthGateway
}

@Module
@InstallIn(SingletonComponent::class)
object EntryDataStoreModule {

    @Provides
    @Singleton
    fun provideEntryPreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.entryPreferencesDataStore
}
