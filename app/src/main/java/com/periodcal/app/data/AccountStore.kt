package com.periodcal.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.accountDataStore by preferencesDataStore(name = "account")

data class Account(
    val email: String,
    val name: String = "",
    val picture: String = "",
)

class AccountStore(private val context: Context) {

    private object Keys {
        val Email = stringPreferencesKey("email")
        val Name = stringPreferencesKey("name")
        val Picture = stringPreferencesKey("picture")
    }

    val account: Flow<Account?> = context.accountDataStore.data.map { prefs ->
        prefs[Keys.Email]?.takeIf { it.isNotBlank() }?.let { email ->
            Account(
                email = email,
                name = prefs[Keys.Name].orEmpty(),
                picture = prefs[Keys.Picture].orEmpty(),
            )
        }
    }

    suspend fun save(account: Account) {
        context.accountDataStore.edit {
            it[Keys.Email] = account.email
            it[Keys.Name] = account.name
            it[Keys.Picture] = account.picture
        }
    }

    suspend fun clear() {
        context.accountDataStore.edit { it.clear() }
    }
}
