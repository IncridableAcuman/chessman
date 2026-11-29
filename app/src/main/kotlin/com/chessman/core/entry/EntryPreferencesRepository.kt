package com.chessman.core.entry

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

enum class LocalSessionType {
    NONE,
    GUEST,
}

data class EntrySessionState(
    val onboardingCompleted: Boolean = false,
    val sessionType: LocalSessionType = LocalSessionType.NONE,
    val rememberedIdentifier: String? = null,
    val darkThemeOverride: Boolean? = null,
)

/**
 * Lightweight preference abstraction for Milestone 3 entry flow state
 * (onboarding completion, guest session, remembered identifier, and theme preview toggle).
 */
interface EntryPreferencesRepository {
    val entryState: Flow<EntrySessionState>

    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun saveGuestSession(rememberedIdentifier: String? = null)
    suspend fun updateRememberedIdentifier(identifier: String?)
    suspend fun setDarkThemeOverride(darkTheme: Boolean?)
    suspend fun clearSession()
}

@Singleton
class DataStoreEntryPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : EntryPreferencesRepository {

    override val entryState: Flow<EntrySessionState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
        val sessionRaw = prefs[KEY_SESSION_TYPE]
        val sessionType = LocalSessionType.entries.firstOrNull { it.name == sessionRaw }
            ?: LocalSessionType.NONE
        val themeOverride = when (prefs[KEY_THEME_OVERRIDE]) {
            "dark" -> true
            "light" -> false
            else -> null
        }
        EntrySessionState(
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            sessionType = sessionType,
            rememberedIdentifier = prefs[KEY_REMEMBERED_IDENTIFIER],
            darkThemeOverride = themeOverride,
        )
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    override suspend fun saveGuestSession(rememberedIdentifier: String?) {
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = true
            prefs[KEY_SESSION_TYPE] = LocalSessionType.GUEST.name
            if (rememberedIdentifier != null) {
                prefs[KEY_REMEMBERED_IDENTIFIER] = rememberedIdentifier
            }
        }
    }

    override suspend fun updateRememberedIdentifier(identifier: String?) {
        dataStore.edit { prefs ->
            if (identifier.isNullOrBlank()) {
                prefs.remove(KEY_REMEMBERED_IDENTIFIER)
            } else {
                prefs[KEY_REMEMBERED_IDENTIFIER] = identifier.trim()
            }
        }
    }

    override suspend fun setDarkThemeOverride(darkTheme: Boolean?) {
        dataStore.edit { prefs ->
            when (darkTheme) {
                true -> prefs[KEY_THEME_OVERRIDE] = "dark"
                false -> prefs[KEY_THEME_OVERRIDE] = "light"
                null -> prefs.remove(KEY_THEME_OVERRIDE)
            }
        }
    }

    override suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs[KEY_SESSION_TYPE] = LocalSessionType.NONE.name
        }
    }

    private companion object {
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("entry_onboarding_completed")
        val KEY_SESSION_TYPE = stringPreferencesKey("entry_session_type")
        val KEY_REMEMBERED_IDENTIFIER = stringPreferencesKey("entry_remembered_identifier")
        val KEY_THEME_OVERRIDE = stringPreferencesKey("entry_theme_override")
    }
}
