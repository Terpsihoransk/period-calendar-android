package com.periodcal.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.syncDataStore by preferencesDataStore(name = "sync")

data class SyncStatus(
    val lastSyncAt: Long? = null,
    val error: String? = null,
)

class SyncStore(private val context: Context) {

    private object Keys {
        val LastSyncAt = longPreferencesKey("last_sync_at")
        val Error = stringPreferencesKey("last_error")
    }

    val status: Flow<SyncStatus> = context.syncDataStore.data.map { prefs ->
        SyncStatus(
            lastSyncAt = prefs[Keys.LastSyncAt],
            error = prefs[Keys.Error],
        )
    }

    suspend fun success(timestamp: Long) {
        context.syncDataStore.edit {
            it[Keys.LastSyncAt] = timestamp
            it.remove(Keys.Error)
        }
    }

    suspend fun failure(message: String) {
        context.syncDataStore.edit {
            it[Keys.Error] = message.take(300)
        }
    }
}
