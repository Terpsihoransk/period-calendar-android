package com.periodcal.app.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val FILE_NAME = "period-calendar-state.json.gz"
private const val BASE = "https://www.googleapis.com"

@Serializable
private data class DriveFile(val id: String)

@Serializable
private data class DriveList(val files: List<DriveFile> = emptyList())

@Serializable
private data class DriveCreated(val id: String)

/**
 * Минимальный клиент Google Drive для скрытой папки приложения (appDataFolder).
 * Данные не видны в обычном Drive и удаляются вместе с приложением.
 */
class DriveApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(40, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun findFileId(token: String): String? = withContext(Dispatchers.IO) {
        val query = URLEncoder.encode("name='$FILE_NAME'", "UTF-8")
        val request = Request.Builder()
            .url("$BASE/drive/v3/files?spaces=appDataFolder&q=$query&fields=files(id,name)")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Drive list ${response.code}: ${body.take(200)}")
            }
            json.decodeFromString<DriveList>(body).files.firstOrNull()?.id
        }
    }

    suspend fun download(token: String, fileId: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$BASE/drive/v3/files/$fileId?alt=media")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Drive download ${response.code}")
            }
            response.body?.bytes() ?: ByteArray(0)
        }
    }

    suspend fun upload(token: String, fileId: String?, bytes: ByteArray): String =
        withContext(Dispatchers.IO) {
            val boundary = "period-calendar-${UUID.randomUUID()}"
            val metadata = if (fileId == null) {
                """{"name":"$FILE_NAME","parents":["appDataFolder"]}"""
            } else {
                """{"name":"$FILE_NAME"}"""
            }
            val prefix = buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadata)
                append("\r\n--$boundary\r\n")
                append("Content-Type: application/gzip\r\n\r\n")
            }.toByteArray()
            val suffix = "\r\n--$boundary--\r\n".toByteArray()
            val payload = prefix + bytes + suffix

            val url = if (fileId == null) {
                "$BASE/upload/drive/v3/files?uploadType=multipart&fields=id"
            } else {
                "$BASE/upload/drive/v3/files/$fileId?uploadType=multipart&fields=id"
            }
            val body = payload.toRequestBody("multipart/related; boundary=$boundary".toMediaType())
            val builder = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "multipart/related; boundary=$boundary")
            val request = if (fileId == null) builder.post(body).build() else builder.patch(body).build()

            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Drive upload ${response.code}: ${text.take(200)}")
                }
                json.decodeFromString<DriveCreated>(text).id
            }
        }
}
