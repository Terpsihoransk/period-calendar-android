package com.periodcal.app.drive

import com.periodcal.app.data.DayRecordDao
import com.periodcal.app.data.DayRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable
data class SyncSnapshot(
    val schema: Int = 1,
    val savedAt: Long = 0,
    val records: List<DayRecordEntity> = emptyList(),
)

data class SyncOutcome(
    val uploaded: Boolean,
    val remoteExisted: Boolean,
    val records: Int,
)

class SyncRepository(
    private val dao: DayRecordDao,
    private val drive: DriveApi,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    suspend fun sync(token: String): SyncOutcome = mutex.withLock {
        withContext(Dispatchers.IO) {
            val local = snapshot()
            val remoteId = drive.findFileId(token)
            val remote = remoteId?.let { id ->
                runCatching { decode(drive.download(token, id)) }.getOrNull()
            }

            val merged = if (remote == null) local else mergeSnapshots(local, remote)
            apply(merged)

            val changed = remote == null || merged.records != remote.records
            if (changed) {
                drive.upload(token, remoteId, encode(merged.copy(savedAt = System.currentTimeMillis())))
            }

            SyncOutcome(
                uploaded = changed,
                remoteExisted = remote != null,
                records = merged.records.count { !it.deleted },
            )
        }
    }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        json.encodeToString(snapshot())
    }

    suspend fun importJson(text: String) = withContext(Dispatchers.IO) {
        val remote = json.decodeFromString<SyncSnapshot>(text)
        apply(mergeSnapshots(snapshot(), remote))
    }

    private suspend fun snapshot(): SyncSnapshot = SyncSnapshot(
        savedAt = System.currentTimeMillis(),
        records = dao.getAllIncludingDeleted(),
    )

    private suspend fun apply(snapshot: SyncSnapshot) {
        dao.clear()
        dao.upsertAll(snapshot.records)
    }

    private fun encode(snapshot: SyncSnapshot): ByteArray {
        val raw = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        return ByteArrayOutputStream().use { buffer ->
            GZIPOutputStream(buffer).use { it.write(raw) }
            buffer.toByteArray()
        }
    }

    private fun decode(bytes: ByteArray): SyncSnapshot {
        val raw = GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        return json.decodeFromString(raw.toString(Charsets.UTF_8))
    }
}

internal fun mergeSnapshots(local: SyncSnapshot, remote: SyncSnapshot): SyncSnapshot = SyncSnapshot(
    schema = maxOf(local.schema, remote.schema),
    savedAt = maxOf(local.savedAt, remote.savedAt),
    records = mergeRecords(local.records, remote.records),
)
