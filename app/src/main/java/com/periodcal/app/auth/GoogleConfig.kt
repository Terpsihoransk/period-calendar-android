package com.periodcal.app.auth

import com.periodcal.app.BuildConfig

/**
 * Настройки Google-авторизации.
 *
 * WEB_CLIENT_ID берётся из `config.properties` (в репозиторий не коммитится).
 * Это OAuth client ID типа «Web application» из Google Cloud Console; секрет не нужен.
 *
 * Чтобы вход заработал, в том же проекте Google Cloud должен быть создан
 * Android OAuth client с package name приложения и SHA-1 подписи, включён Drive API.
 */
object GoogleConfig {

    val webClientId: String = BuildConfig.WEB_CLIENT_ID.trim()

    val isConfigured: Boolean get() = webClientId.isNotBlank()

    const val DRIVE_APPDATA_SCOPE: String = "https://www.googleapis.com/auth/drive.appdata"

    const val DRIVE_API_CONSOLE_URL: String =
        "https://console.cloud.google.com/apis/library/drive.googleapis.com"
}
