package com.periodcal.app.drive

import android.app.Activity
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.periodcal.app.auth.GoogleConfig
import com.periodcal.app.data.AccountStore
import com.periodcal.app.data.SyncStore
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Тихая синхронизация: без экранов и без запроса согласия.
 *
 * - при старте: если последняя синхронизация была больше 5 минут назад;
 * - после изменений: через 15 секунд после последней правки.
 *
 * Если Google требует показать экран согласия, автосинхронизация молча
 * пропускает шаг — ручная кнопка в настройках остаётся для таких случаев.
 */
class AutoSync(
    private val activity: Activity,
    private val account: AccountStore,
    private val sync: SyncRepository,
    private val syncStore: SyncStore,
    private val trigger: com.periodcal.app.data.SyncTrigger,
) {
    private val mutex = Mutex()

    suspend fun startIfStale() {
        if (!GoogleConfig.isConfigured) return
        val last = syncStore.status.first().lastSyncAt
        if (last != null && System.currentTimeMillis() - last < START_INTERVAL_MS) return
        runSilent()
    }

    @OptIn(FlowPreview::class)
    suspend fun observeChanges() {
        trigger.events.debounce(CHANGE_DEBOUNCE_MS).collect {
            runSilent()
        }
    }

    private suspend fun runSilent(): Boolean = mutex.withLock {
        if (account.account.first() == null) return@withLock false
        val authorization = authorize() ?: return@withLock false
        if (authorization.hasResolution()) return@withLock false
        val token = authorization.accessToken
        if (token.isNullOrBlank()) return@withLock false

        runCatching { sync.sync(token) }
            .onSuccess { syncStore.success(System.currentTimeMillis()) }
            .onFailure { syncStore.failure(friendlySyncError(it.message) ?: "Не удалось синхронизировать") }
            .isSuccess
    }

    private suspend fun authorize(): AuthorizationResult? =
        suspendCancellableCoroutine { continuation ->
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(GoogleConfig.DRIVE_APPDATA_SCOPE)))
                .build()
            Identity.getAuthorizationClient(activity).authorize(request)
                .addOnSuccessListener { result -> continuation.resume(result) }
                .addOnFailureListener { continuation.resume(null) }
        }

    private companion object {
        const val START_INTERVAL_MS = 5 * 60 * 1000L
        const val CHANGE_DEBOUNCE_MS = 15_000L
    }
}

internal fun friendlySyncError(message: String?): String? {
    if (message.isNullOrBlank()) return null
    return when {
        message.contains("Drive API", ignoreCase = true) ->
            "В Google Cloud не включён Drive API"
        message.contains("401") || message.contains("403") ->
            "Нет доступа к Google Drive. Войдите заново."
        message.contains("DEVELOPER_ERROR", ignoreCase = true) || message.startsWith("10:") ->
            "Google-вход настроен неверно: проверьте package name и SHA‑1"
        else -> message.take(200)
    }
}
