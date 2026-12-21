package com.futureape.kanleme.data.repository

import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.SimilarGroupEntity
import com.futureape.kanleme.data.local.SimilarAnalysisRunResult
import com.futureape.kanleme.data.local.SimilarAnalysisTaskEntity
import com.futureape.kanleme.data.local.TrashItemEntity
import com.futureape.kanleme.data.local.UserStatsEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.media.MediaAuthorizationResult
import com.futureape.kanleme.data.media.LiveMediaState
import com.futureape.kanleme.data.media.MediaIdentity
import com.futureape.kanleme.data.media.MediaOperationKind
import kotlinx.coroutines.flow.Flow

// Scope recovered from APK business keys and expanded to match the public feature docs.
data class CleaningScope(
    val dateMode: String = "all", // Presets or a calendar selection.
    val folderPaths: Set<String> = emptySet(),
    val mediaType: String = "all", // all, normal, screenshot, selfie, motion, long, gif, raw
    val sortOrder: String = "random", // newest, random
    val todayInHistory: Boolean = false,
    /** User-facing number of items to aim for in this cleaning session. */
    val sessionTarget: Int = 0,
    /** Internal load window used to keep the continuous deck responsive. */
    val deckLoadWindow: Int = 0,
    val randomSeed: Long = 1L, // stable random order seed; changes only when the user explicitly toggles random again
)

data class DashboardStats(
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val processedPhotoCount: Int = 0,
    val processedVideoCount: Int = 0,
    val favoriteCount: Int = 0,
    val trashCount: Int = 0,
    val pendingDeleteCount: Int = 0,
    val pendingDeleteBytes: Long = 0L,
    val photoPendingDeleteCount: Int = 0,
    val videoPendingDeleteCount: Int = 0,
    val photoPendingDeleteBytes: Long = 0L,
    val videoPendingDeleteBytes: Long = 0L,
    val todayPhotoCount: Int = 0,
    val todayVideoCount: Int = 0,
    val todayActionCount: Int = 0,
    val userStats: UserStatsEntity? = null,
) {
    val totalCount: Int get() = photoCount + videoCount
    val processedCount: Int get() = processedPhotoCount + processedVideoCount
    val progress: Float get() = if (totalCount == 0) 0f else processedCount.toFloat() / totalCount.toFloat()
}

data class PhotoTypeStats(
    val all: Int = 0,
    val normal: Int = 0,
    val screenshot: Int = 0,
    val selfie: Int = 0,
    val motion: Int = 0,
    val gif: Int = 0,
    val longImage: Int = 0,
)

data class SimilarGroupDetail(
    val group: SimilarGroupEntity,
    val photos: List<PhotoEntity>,
)

data class AnnualReport(
    val year: Int,
    val photoCount: Int,
    val videoCount: Int,
    val clearedCount: Int,
    val favoriteCount: Int,
    val deletedCount: Int,
    val freedBytes: Long,
    val topFolder: String,
    val styleTitle: String,
    val styleDescription: String,
    val actionCount: Int = 0,
    val restoredCount: Int = 0,
    val monthlyClearedCounts: List<Int> = emptyList(),
    val hasData: Boolean = false,
)

data class AchievementUi(
    val id: String,
    val title: String,
    val description: String,
    val difficulty: String,
    val target: Int,
    val current: Int,
    val category: String = "整理",
    val rarity: String = "普通",
    val xp: Int = 10,
    val iconKey: String = "trophy",
    val unlockedOverride: Boolean? = null,
) {
    val unlocked: Boolean get() = unlockedOverride ?: (current >= target)
    val progress: Float get() = if (unlocked || target == 0) 1f else (current.toFloat() / target).coerceIn(0f, 1f)
    val remaining: Int get() = if (unlocked) 0 else (target - current).coerceAtLeast(0)
}

data class MediaLibrarySyncOptions(
    /** Mark unseen photos as missing only when the current permission covers all photos. */
    val markMissingPhotos: Boolean = true,
    /** Mark unseen videos as missing only when the current permission covers all videos. */
    val markMissingVideos: Boolean = true,
    /** Stable permission-scope snapshot used to distinguish a complete scan from a partial one. */
    val permissionScopeFingerprint: String = "",
    /** Only full visual access can safely use generation-based deletion reconciliation. */
    val allowIncrementalSync: Boolean = false,
)

enum class SwipeAction { Keep, Favorite, Delete }

data class MovePhotoResult(
    val success: Boolean,
    val message: String,
)

data class TrashRestoreAuthorizationPlan(
    val localOnlyTrashIds: List<Long>,
    val systemTrashIds: List<Long>,
    val authorization: MediaAuthorizationResult,
)

data class PermanentDeleteFinalization(
    val deletedTrashIds: List<Long>,
    val failedTrashIds: List<Long>,
    val result: MediaAuthorizationResult,
)

data class CleanupUndoPlan(
    val operationId: Long?,
    val authorization: MediaAuthorizationResult,
)

interface AppRepository {
    suspend fun advancedPhotoFolders(): List<com.futureape.kanleme.data.media.PhotoFolder>
    suspend fun prepareAdvancedPhotoAction(photo: com.futureape.kanleme.data.media.AdvancedPhoto, requireUnchanged: Boolean = true): PhotoEntity
    suspend fun scanAdvancedPhotos(
        folders: Set<com.futureape.kanleme.data.media.PhotoFolderKey>?,
        includeSubfolders: Boolean = true,
        onProgress: (Int) -> Unit,
    ): List<com.futureape.kanleme.data.media.AdvancedPhoto>
    suspend fun advancedVideoFolders(): List<com.futureape.kanleme.data.media.VideoFolder>
    suspend fun prepareAdvancedVideoAction(video: com.futureape.kanleme.data.media.AdvancedVideo, requireUnchanged: Boolean = true): VideoEntity
    suspend fun scanAdvancedVideos(
        folders: Set<com.futureape.kanleme.data.media.VideoFolderKey>?,
        includeSubfolders: Boolean = true,
        onProgress: (Int) -> Unit,
    ): List<com.futureape.kanleme.data.media.AdvancedVideo>

    fun observeDashboard(now: Long = System.currentTimeMillis()): Flow<DashboardStats>
    fun observePhotoTypeStats(): Flow<PhotoTypeStats>
    fun observeRecentPhotos(limit: Int = 50): Flow<List<PhotoEntity>>
    fun observeViewablePhoto(id: Long): Flow<PhotoEntity?>
    fun observeTimelinePhotos(limit: Int = 5000): Flow<List<PhotoEntity>>
    fun observeTimelineVideos(limit: Int = 5000): Flow<List<VideoEntity>>
    fun observeCleanedPhotoHistory(limit: Int = 1200): Flow<List<PhotoEntity>>
    fun observeTodayInHistory(limit: Int = 400, now: Long = System.currentTimeMillis()): Flow<List<PhotoEntity>>
    fun observeTodayInHistoryVideos(limit: Int = 400, now: Long = System.currentTimeMillis()): Flow<List<VideoEntity>>
    fun observeRecentlyAddedPhotos(days: Int = 7, limit: Int = 120, now: Long = System.currentTimeMillis()): Flow<List<PhotoEntity>>
    fun observePhotoFolders(): Flow<List<String>>
    fun observeVideoFolders(): Flow<List<String>>
    fun observeRecentVideos(limit: Int = 30): Flow<List<VideoEntity>>
    fun observeFavoritePhotos(limit: Int = 1000): Flow<List<PhotoEntity>>
    fun observeFavoriteVideos(limit: Int = 500): Flow<List<VideoEntity>>
    fun observeTrash(): Flow<List<TrashItemEntity>>
    fun observeSimilarGroups(): Flow<List<SimilarGroupEntity>>
    fun observeSimilarGroupPhotos(groupId: String, limit: Int = -1): Flow<List<PhotoEntity>>
    fun observeSimilarAnalysisTask(): Flow<SimilarAnalysisTaskEntity?>

    suspend fun refreshMediaLibrary(options: MediaLibrarySyncOptions = MediaLibrarySyncOptions()): Pair<Int, Int>
    suspend fun visibleQueueIds(photoIds: List<Long>, videoIds: List<Long>): Pair<Set<Long>, Set<Long>>
    suspend fun readableMediaUris(uris: Collection<String>): Set<String>
    /** Returns a prefix of the same deck when only a preview is needed. */
    suspend fun loadPhotoDeck(scope: CleaningScope, resultLimit: Int = Int.MAX_VALUE): List<PhotoEntity>
    suspend fun loadVideoDeck(scope: CleaningScope): List<VideoEntity>
    suspend fun loadPhotoMemoryWindow(currentPhoto: PhotoEntity, dayCount: Int = 7, limit: Int = 420): List<PhotoEntity>
    suspend fun handlePhotoAction(photo: PhotoEntity, action: SwipeAction, systemTrashAuthorized: Boolean = false, appTrashOnly: Boolean = false): Long
    suspend fun handleVideoAction(video: VideoEntity, action: SwipeAction, systemTrashAuthorized: Boolean = false, appTrashOnly: Boolean = false): Long
    suspend fun commitVideoKeeps(videos: Collection<VideoEntity>): Set<Long>
    suspend fun createMediaAuthorizationRequest(
        kind: MediaOperationKind,
        mediaUris: Collection<String>,
        isTrashed: Boolean = false,
    ): MediaAuthorizationResult
    suspend fun prepareTrashRestore(trashIds: Collection<Long>): TrashRestoreAuthorizationPlan
    suspend fun preparePermanentDelete(trashIds: Collection<Long>): MediaAuthorizationResult
    suspend fun photoForMediaOperation(id: Long): PhotoEntity?
    suspend fun videoForMediaOperation(id: Long): VideoEntity?
    suspend fun trashForMediaOperation(ids: Collection<Long>): List<TrashItemEntity>
    suspend fun inspectMedia(identity: MediaIdentity, displayName: String, size: Long): LiveMediaState?
    suspend fun movePhotoToFolder(
        photo: PhotoEntity,
        targetRelativePath: String,
        writeAuthorized: Boolean = false,
    ): MovePhotoResult
    suspend fun moveVideoToFolder(
        video: VideoEntity,
        targetRelativePath: String,
        writeAuthorized: Boolean = false,
    ): MovePhotoResult
    suspend fun similarAnalysisTask(): SimilarAnalysisTaskEntity?
    suspend fun prepareSimilarAnalysis(
        accessKey: String,
        limit: Int = 3600,
        forceRestart: Boolean = false,
    ): SimilarAnalysisTaskEntity
    suspend fun cancelSimilarAnalysis()
    suspend fun markSimilarAnalysisCancelled()
    suspend fun pauseSimilarAnalysis(stage: String)
    suspend fun runSimilarAnalysis(
        task: SimilarAnalysisTaskEntity,
        onProgress: (processed: Int, total: Int, stage: String) -> Unit = { _, _, _ -> },
    ): SimilarAnalysisRunResult
    suspend fun similarGroupDetail(groupId: String): SimilarGroupDetail?
    suspend fun setSimilarGroupKeeper(groupId: String, photoId: Long): Boolean
    /** A null result means the visible group or keeper changed before confirmation. */
    suspend fun trashSimilarGroupPhotos(groupId: String, keeperId: Long, photoIds: Set<Long>): Set<Long>?
    suspend fun restoreTrashItem(trashId: Long)
    suspend fun restoreTrashItemsAfterSystemAuthorization(trashIds: Collection<Long>): Set<Long>
    suspend fun finalizePermanentDelete(
        trashIds: Collection<Long>,
        approvedUris: Collection<String> = emptyList(),
    ): PermanentDeleteFinalization
    suspend fun prepareUndoOperation(operationId: Long? = null, mediaType: String? = null): CleanupUndoPlan
    suspend fun restoreAllTrash()
    suspend fun undoOperationAfterSystemAuthorization(operationId: Long): Boolean
    suspend fun undoLastAction(mediaType: String? = null): Boolean
    suspend fun undoOperation(operationId: Long): Boolean
    suspend fun buildAnnualReport(year: Int): AnnualReport
    suspend fun buildAchievements(): List<AchievementUi>
}
