package com.periodcal.app.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.periodcal.app.data.Account

class AuthRepository(private val context: Context) {

    private val manager = CredentialManager.create(context)

    suspend fun signIn(activity: Activity): Account {
        check(GoogleConfig.isConfigured) {
            "Google-вход не настроен: укажите WEB_CLIENT_ID в config.properties"
        }
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(GoogleConfig.webClientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        val response = manager.getCredential(activity, request)
        val google = GoogleIdTokenCredential.createFrom(response.credential.data)

        return Account(
            email = google.id,
            name = google.displayName.orEmpty(),
            picture = google.profilePictureUri?.toString().orEmpty(),
        )
    }

    suspend fun signOut() {
        runCatching { manager.clearCredentialState(ClearCredentialStateRequest()) }
    }
}
