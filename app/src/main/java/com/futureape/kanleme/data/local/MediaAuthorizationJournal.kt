package com.futureape.kanleme.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** A single durable operation slot shared by all entry points to Android media consent. */
@Entity(tableName = "media_authorization_journal")
data class MediaAuthorizationJournalEntry(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "operation_id") val operationId: String,
    val payload: String,
    val launched: Boolean = false,
    val approved: Boolean = false,
)

internal enum class MediaAuthorizationTargetType {
    Restore, PhotoTrash, VideoTrash, Undo, Delete, PhotoMove, VideoMove, PhotoArchive, VideoArchive, UndoPhotoArchive,
}

internal data class MediaAuthorizationPayload(
    val type: MediaAuthorizationTargetType,
    val ids: List<Long>,
    val uris: List<String>,
    val mediaType: String? = null,
    val targetPath: String? = null,
    val originalPath: String? = null,
) {
    fun encode(): String = JSONObject()
        .put("type", type.name)
        .put("ids", JSONArray(ids))
        .put("uris", JSONArray(uris))
        .put("mediaType", mediaType)
        .put("targetPath", targetPath)
        .put("originalPath", originalPath)
        .toString()

    companion object {
        fun decode(encoded: String): MediaAuthorizationPayload {
            val json = JSONObject(encoded)
            val ids = json.getJSONArray("ids")
            val uris = json.getJSONArray("uris")
            return MediaAuthorizationPayload(
                type = MediaAuthorizationTargetType.valueOf(json.getString("type")),
                ids = List(ids.length(), ids::getLong),
                uris = List(uris.length(), uris::getString),
                mediaType = json.optString("mediaType").takeIf(String::isNotEmpty),
                targetPath = json.optString("targetPath").takeIf { json.has("targetPath") },
                originalPath = json.optString("originalPath").takeIf { json.has("originalPath") },
            )
        }
    }
}

@Dao
interface MediaAuthorizationJournalDao {
    @Query("SELECT * FROM media_authorization_journal WHERE id = 1")
    suspend fun current(): MediaAuthorizationJournalEntry?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun reserve(entry: MediaAuthorizationJournalEntry): Long

    @Query("UPDATE media_authorization_journal SET launched = 1 WHERE id = 1 AND operation_id = :operationId AND launched = 0")
    suspend fun markLaunched(operationId: String): Int

    @Query("UPDATE media_authorization_journal SET launched = 0 WHERE id = 1 AND operation_id = :operationId AND approved = 0")
    suspend fun releaseLaunch(operationId: String)

    @Query("UPDATE media_authorization_journal SET approved = 1 WHERE id = 1 AND operation_id = :operationId AND launched = 1 AND approved = 0")
    suspend fun markApproved(operationId: String): Int

    @Query("DELETE FROM media_authorization_journal WHERE id = 1 AND operation_id = :operationId")
    suspend fun clear(operationId: String)
}

@Singleton
class MediaAuthorizationJournal @Inject constructor(database: AppDatabase) {
    private val dao = database.mediaAuthorizationJournalDao()

    suspend fun current(): MediaAuthorizationJournalEntry? = dao.current()

    suspend fun reserve(operationId: String, payload: String): Boolean =
        dao.reserve(MediaAuthorizationJournalEntry(operationId = operationId, payload = payload)) != -1L

    suspend fun markLaunched(operationId: String): Boolean = dao.markLaunched(operationId) == 1

    suspend fun launchWhenReady(operationId: String, isReady: () -> Boolean, launch: () -> Unit): Boolean =
        withContext(NonCancellable) {
            if (!isReady() || !markLaunched(operationId)) return@withContext false
            if (!isReady()) {
                dao.releaseLaunch(operationId)
                return@withContext false
            }
            launch()
            true
        }


    suspend fun markApproved(operationId: String): Boolean = dao.markApproved(operationId) == 1

    suspend fun clear(operationId: String) = dao.clear(operationId)
}
