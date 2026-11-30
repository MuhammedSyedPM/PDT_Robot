package com.technowave.trolley_robo.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "settings")

@Singleton
class PreferenceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val BASE_URL_KEY = stringPreferencesKey("base_url")
        val CUSTOMER_ID_KEY = stringPreferencesKey("customer_id")
        val USER_ID_KEY = stringPreferencesKey("user_id")
        val LOCATION_ID_KEY = stringPreferencesKey("location_id")
        val LOCATION_NAME_KEY = stringPreferencesKey("location_name")
        val DEVICE_ID_KEY = stringPreferencesKey("device_id")
        val DEVICE_NAME_KEY = stringPreferencesKey("device_name")
        val SCHEDULER_ID_KEY = stringPreferencesKey("scheduler_id")
        val EPC_FILTER_KEY = stringPreferencesKey("epc_filter")
        val AUTH_TOKEN_KEY = stringPreferencesKey("auth_token")
        val IS_DARK_MODE_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("is_dark_mode")
        val PRIMARY_COLOR_KEY = androidx.datastore.preferences.core.longPreferencesKey("primary_color")
        val DEFAULT_BASE_URL = "https://dstore.technowavegroup.com/api/"
        val DEFAULT_CUSTOMER_ID = "00"
    }

    val baseUrl: Flow<String> = context.dataStore.data.map { preferences ->
        val saved = preferences[BASE_URL_KEY]
        if (saved == null || saved.contains("stockbotapi.technowavegroup.com")) {
            DEFAULT_BASE_URL
        } else {
            saved
        }
    }

    val authToken: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[AUTH_TOKEN_KEY] ?: ""
    }

    val customerId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[CUSTOMER_ID_KEY] ?: DEFAULT_CUSTOMER_ID
    }

    val userId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[USER_ID_KEY] ?: "admin"
    }

    val locationId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[LOCATION_ID_KEY] ?: ""
    }

    val locationName: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[LOCATION_NAME_KEY] ?: ""
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[IS_DARK_MODE_KEY] ?: true // Default to Dark Mode as requested before
    }

    val primaryColor: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[PRIMARY_COLOR_KEY] ?: 0xFF00D09CL // Default to GrowwGreen
    }

    val deviceId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[DEVICE_ID_KEY] ?: ""
    }

    val deviceName: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[DEVICE_NAME_KEY] ?: ""
    }

    val schedulerId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[SCHEDULER_ID_KEY] ?: "1" // Default to 1
    }

    val epcFilter: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[EPC_FILTER_KEY] ?: ""
    }

    suspend fun saveBaseUrl(url: String) {
        context.dataStore.edit { preferences ->
            preferences[BASE_URL_KEY] = url
        }
    }

    suspend fun saveCustomerId(customerId: String) {
        context.dataStore.edit { preferences ->
            preferences[CUSTOMER_ID_KEY] = customerId
        }
    }

    suspend fun saveTheme(isDark: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_DARK_MODE_KEY] = isDark
        }
    }

    suspend fun savePrimaryColor(color: Long) {
        context.dataStore.edit { preferences ->
            preferences[PRIMARY_COLOR_KEY] = color
        }
    }

    suspend fun saveLocation(id: String, name: String) {
        context.dataStore.edit { preferences ->
            preferences[LOCATION_ID_KEY] = id
            preferences[LOCATION_NAME_KEY] = name
        }
    }

    suspend fun saveUserId(userId: String) {
        context.dataStore.edit { preferences ->
            preferences[USER_ID_KEY] = userId
        }
    }

    suspend fun clearDevice() {
        context.dataStore.edit { preferences ->
            preferences.remove(DEVICE_ID_KEY)
            preferences.remove(DEVICE_NAME_KEY)
        }
    }

    suspend fun saveDevice(id: String, name: String) {
        context.dataStore.edit { preferences ->
            preferences[DEVICE_ID_KEY] = id
            preferences[DEVICE_NAME_KEY] = name
        }
    }

    suspend fun saveSchedulerId(id: String) {
        context.dataStore.edit { preferences ->
            preferences[SCHEDULER_ID_KEY] = id
        }
    }

    suspend fun saveEpcFilter(filter: String) {
        context.dataStore.edit { preferences ->
            preferences[EPC_FILTER_KEY] = filter
        }
    }

    suspend fun saveAuthToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[AUTH_TOKEN_KEY] = token
        }
    }

    suspend fun clearAuthToken() {
        context.dataStore.edit { preferences ->
            preferences.remove(AUTH_TOKEN_KEY)
        }
    }
}
