package com.futureape.kanleme.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.futureape.kanleme.data.media.AdvancedVideoScanner
import com.futureape.kanleme.data.media.AdvancedVideo
import com.futureape.kanleme.data.media.AdvancedPhotoScanner
import com.futureape.kanleme.data.media.AdvancedPhoto
import com.futureape.kanleme.data.media.PhotoFolder
import com.futureape.kanleme.data.media.PhotoFolderKey
import com.futureape.kanleme.data.media.VideoFolder
import com.futureape.kanleme.data.media.VideoFolderKey
import com.futureape.kanleme.data.local.AppDatabase
import com.futureape.kanleme.data.local.AchievementProgressEntity
import com.futureape.kanleme.data.local.CleanupEventEntity
import com.futureape.kanleme.data.local.CleanupEventMetrics
import com.futureape.kanleme.data.local.CleanupEventSourceType
import com.futureape.kanleme.data.local.CleanupEventType
import com.futureape.kanleme.data.local.DeletionStatus
import com.futureape.kanleme.data.local.OperationHistoryEntity
import com.futureape.kanleme.data.local.OperationHistoryRetention
import com.futureape.kanleme.data.local.PhotoDeckCandidate
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.ProcessingStatus
import com.futureape.kanleme.data.local.SimilarGroupEntity
import com.futureape.kanleme.data.local.SimilarAnalysisContract
import com.futureape.kanleme.data.local.SimilarAnalysisInputChangedException
import com.futureape.kanleme.data.local.SimilarAnalysisRunResult
import com.futureape.kanleme.data.local.SimilarAnalysisTaskEntity
import com.futureape.kanleme.data.local.SimilarAnalysisTaskStatus
import com.futureape.kanleme.data.local.MediaSyncStateEntity
import com.futureape.kanleme.data.local.MediaSyncCheckpointState
import com.futureape.kanleme.data.local.TrashItemEntity
import com.futureape.kanleme.data.local.TrashRetentionPolicy
import com.futureape.kanleme.data.local.UserStatsEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.local.cleanupEventTypeForAction
import com.futureape.kanleme.data.media.LiveMediaState
import com.futureape.kanleme.data.media.MediaAddress
import com.futureape.kanleme.data.media.MediaAuthorizationResult
import com.futureape.kanleme.data.media.MediaIdentity
import com.futureape.kanleme.data.media.MediaOperationKind
import com.futureape.kanleme.data.media.MediaOperationResult
import com.futureape.kanleme.data.media.MediaStoreActions
import com.futureape.kanleme.data.media.MediaStoreScanner
import com.futureape.kanleme.data.media.incrementalAfterGeneration
import com.futureape.kanleme.data.media.mediaIdentity
import com.futureape.kanleme.data.media.SimilarPhotoAnalyzer
import com.futureape.kanleme.data.settings.AppSettingsRepository
import com.futureape.kanleme.data.settings.DeleteMode
import com.futureape.kanleme.performance.StartupTrace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.UUID
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppRepositoryImpl @Inject constructor(
    private val db: AppDatabase,
    private val scanner: MediaStoreScanner,
    private val mediaStoreActions: MediaStoreActions,
    private val settingsRepository: AppSettingsRepository,
    private val similarPhotoAnalyzer: SimilarPhotoAnalyzer,
    private val advancedVideoScanner: AdvancedVideoScanner,
    private val advancedPhotoScanner: AdvancedPhotoScanner,
) : AppRepository {
    override suspend fun advancedPhotoFolders(): List<PhotoFolder> = advancedPhotoScanner.folders()
    override suspend fun scanAdvancedPhotos(
        folders: Set<PhotoFolderKey>?, includeSubfolders: Boolean, onProgress: (Int) -> Unit,
    ): List<AdvancedPhoto> = withContext(Dispatchers.IO) {
        val scanned = advancedPhotoScanner.scan(folders, includeSubfolders, onProgress)
        val trashed = scanned.map { it.mediaStoreId }.chunked(SQLITE_BIND_BATCH_SIZE)
            .flatMap { photoDao.byMediaStoreIds(it) }.filter { it.deletionStatus != DeletionStatus.NONE }
            .mapTo(mutableSetOf()) { it.mediaStoreId }
        scanned.filterNot { it.mediaStoreId in trashed }
    }

    override suspend fun prepareAdvancedPhotoAction(photo: AdvancedPhoto, requireUnchanged: Boolean): PhotoEntity = withContext(Dispatchers.IO) {
        val scannedFrom = System.currentTimeMillis()
        val fresh = scanner.scanImages(limit = 1, itemUri = photo.uri).singleOrNull()
            ?: throw IllegalStateException("照片已移除或无法读取，请重新扫描")
        if (requireUnchanged) check(fresh.displayName == photo.name && fresh.size == photo.sizeBytes &&
            fresh.folderPath == photo.folder.relativePath &&
            (photo.dateModifiedMs <= 0L || fresh.dateModified * 1000L == photo.dateModifiedMs)) {
            "照片信息已变化，请重新扫描后再操作"
        }
        db.withTransaction {
            val old = photoDao.byMediaStoreIds(listOf(fresh.mediaStoreId)).singleOrNull()
            if (old != null) {
                check(old.mediaIdentity.verifies(fresh.mediaIdentity, old.displayName == fresh.displayName && old.size == fresh.size)) {
                    "媒体身份已变化，请刷新媒体库后重试"
                }
                check(old.deletionStatus == DeletionStatus.NONE) { "媒体已经在回收站中" }
                val merged = old.mergeCatalogMetadata(fresh, scannedFrom, incremental = true)
                photoDao.updateMetadata(merged)
                merged
            } else {
                photoDao.upsertAll(listOf(fresh))
                requireNotNull(photoDao.byMediaStoreIds(listOf(fresh.mediaStoreId)).singleOrNull())
            }
        }
    }

    override suspend fun advancedVideoFolders(): List<VideoFolder> = advancedVideoScanner.folders()
    override suspend fun scanAdvancedVideos(
        folders: Set<VideoFolderKey>?, includeSubfolders: Boolean, onProgress: (Int) -> Unit,
    ): List<AdvancedVideo> = withContext(Dispatchers.IO) {
        val scanned = advancedVideoScanner.scan(folders, includeSubfolders, onProgress)
        val trashed = scanned.map { it.mediaStoreId }.chunked(SQLITE_BIND_BATCH_SIZE)
            .flatMap { videoDao.byMediaStoreIds(it) }.filter { it.deletionStatus != DeletionStatus.NONE }
            .mapTo(mutableSetOf()) { it.mediaStoreId }
        scanned.filterNot { it.mediaStoreId in trashed }
    }

    override suspend fun prepareAdvancedVideoAction(video: AdvancedVideo, requireUnchanged: Boolean): VideoEntity = withContext(Dispatchers.IO) {
        val scannedFrom = System.currentTimeMillis()
        val fresh = scanner.scanVideos(limit = 1, itemUri = video.uri).singleOrNull()
            ?: throw IllegalStateException("视频已移除或无法读取，请重新扫描")
        if (requireUnchanged) check(fresh.displayName == video.name && fresh.size == video.sizeBytes &&
            fresh.folderPath == video.folder.relativePath &&
            (video.dateModifiedMs <= 0 || fresh.dateModified * 1000L == video.dateModifiedMs)) {
            "视频信息已变化，请重新扫描后再操作"
        }
        db.withTransaction {
            val old = videoDao.byMediaStoreIds(listOf(fresh.mediaStoreId)).singleOrNull()
            if (old != null) {
                check(old.mediaIdentity.verifies(fresh.mediaIdentity, old.displayName == fresh.displayName && old.size == fresh.size)) {
                    "媒体身份已变化，请刷新媒体库后重试"
                }
                check(old.deletionStatus == DeletionStatus.NONE) { "媒体已经在回收站中" }
                val merged = old.mergeCatalogMetadata(fresh, scannedFrom, incremental = true)
                videoDao.updateMetadata(merged)
                merged
            } else {
                videoDao.upsertAll(listOf(fresh))
                requireNotNull(videoDao.byMediaStoreIds(listOf(fresh.mediaStoreId)).singleOrNull())
            }
        }
    }

    private companion object {
        const val SQLITE_BIND_BATCH_SIZE = 900
        val TRASH_STATUSES = setOf(DeletionStatus.PENDING, DeletionStatus.TRASHED)
    }

    private val photoDao = db.photoDao()
    private val videoDao = db.videoDao()
    private val trashDao = db.trashDao()
    private val statsDao = db.statsDao()
    private val similarDao = db.similarDao()
    private val operationDao = db.operationDao()
    private val mediaSyncStateDao = db.mediaSyncStateDao()
    private val catalogSyncMutex = Mutex()

    override fun observeDashboard(now: Long): Flow<DashboardStats> = combine(
        statsDao.observeDashboardCounts(todayLocalDate(now)),
        statsDao.observeUserStats(),
    ) { counts, userStats ->
        DashboardStats(
            photoCount = counts.photoCount,
            videoCount = counts.videoCount,
            processedPhotoCount = counts.processedPhotoCount,
            processedVideoCount = counts.processedVideoCount,
            favoriteCount = counts.photoFavoriteCount + counts.videoFavoriteCount,
            trashCount = counts.trashCount,
            pendingDeleteCount = counts.photoPendingDeleteCount + counts.videoPendingDeleteCount,
            pendingDeleteBytes = counts.photoPendingDeleteBytes + counts.videoPendingDeleteBytes,
            photoPendingDeleteCount = counts.photoPendingDeleteCount,
            videoPendingDeleteCount = counts.videoPendingDeleteCount,
            photoPendingDeleteBytes = counts.photoPendingDeleteBytes,
            videoPendingDeleteBytes = counts.videoPendingDeleteBytes,
            todayPhotoCount = counts.todayPhotoCount,
            todayVideoCount = counts.todayVideoCount,
            todayActionCount = counts.todayActionCount,
            userStats = userStats,
        )
    }

    override fun observePhotoTypeStats(): Flow<PhotoTypeStats> = photoDao.observeTypeStats().map { counts ->
        PhotoTypeStats(
            all = counts.allCount,
            normal = counts.normalCount,
            screenshot = counts.screenshotCount,
            selfie = counts.selfieCount,
            motion = counts.motionCount,
            gif = counts.gifCount,
            longImage = counts.longCount,
        )
    }

    override fun observeRecentPhotos(limit: Int): Flow<List<PhotoEntity>> = photoDao.observeRecent(limit)
    override fun observeViewablePhoto(id: Long): Flow<PhotoEntity?> = photoDao.observeViewablePhoto(id)
    override fun observeTimelinePhotos(limit: Int): Flow<List<PhotoEntity>> = photoDao.observeTimeline(limit)
    override fun observeTimelineVideos(limit: Int): Flow<List<VideoEntity>> = videoDao.observeTimeline(limit)
    override fun observeCleanedPhotoHistory(limit: Int): Flow<List<PhotoEntity>> = photoDao.observeCleanedHistory(limit)
    override fun observeTodayInHistory(limit: Int, now: Long): Flow<List<PhotoEntity>> = photoDao.observeTodayInHistory(now, limit)
    override fun observeTodayInHistoryVideos(limit: Int, now: Long): Flow<List<VideoEntity>> = videoDao.observeTodayInHistory(now, limit)
    override fun observeRecentlyAddedPhotos(days: Int, limit: Int, now: Long): Flow<List<PhotoEntity>> {
        val sinceSeconds = (now - days * 24L * 60L * 60L * 1000L) / 1000L
        return photoDao.observeRecentlyAdded(sinceSeconds, limit)
    }
    override fun observePhotoFolders(): Flow<List<String>> = photoDao.observeFolderPaths()
    override fun observeVideoFolders(): Flow<List<String>> = videoDao.observeFolderPaths()
    override fun observeRecentVideos(limit: Int): Flow<List<VideoEntity>> = videoDao.observeRecent(limit)
    override fun observeFavoritePhotos(limit: Int): Flow<List<PhotoEntity>> = photoDao.observeFavorites(limit)
    override fun observeFavoriteVideos(limit: Int): Flow<List<VideoEntity>> = videoDao.observeFavorites(limit)
    override fun observeTrash(): Flow<List<TrashItemEntity>> = trashDao.observeTrash()
    override fun observeSimilarGroups(): Flow<List<SimilarGroupEntity>> = similarDao.observeGroups()
    override fun observeSimilarGroupPhotos(groupId: String, limit: Int): Flow<List<PhotoEntity>> =
        similarDao.observeGroupPhotoEntities(groupId, limit)
    override fun observeSimilarAnalysisTask(): Flow<SimilarAnalysisTaskEntity?> = similarDao.observeAnalysisTask()

    override suspend fun similarAnalysisTask(): SimilarAnalysisTaskEntity? = withContext(Dispatchers.IO) {
        similarDao.analysisTask()
    }

    override suspend fun prepareSimilarAnalysis(
        accessKey: String,
        limit: Int,
        forceRestart: Boolean,
    ): SimilarAnalysisTaskEntity = withContext(Dispatchers.IO) {
        db.withTransaction { prepareSimilarAnalysisInTransaction(accessKey, limit, forceRestart, similarMediaVersion()) }
    }

    private suspend fun prepareSimilarAnalysisInTransaction(
        accessKey: String,
        limit: Int,
        forceRestart: Boolean,
        mediaVersion: String,
    ): SimilarAnalysisTaskEntity {
        val normalizedLimit = limit.coerceIn(2, 10_000)
        val now = System.currentTimeMillis()
        val existing = similarDao.analysisTask()
        val compatibleInput = existing != null &&
            existing.runToken.isNotBlank() &&
            existing.mediaVersion == mediaVersion &&
            existing.accessKey == accessKey &&
            existing.algorithmVersion == SimilarAnalysisContract.ALGORITHM_VERSION

        if (compatibleInput && !forceRestart) {
            val resumed = when (existing.status) {
                SimilarAnalysisTaskStatus.COMPLETED,
                SimilarAnalysisTaskStatus.RUNNING,
                SimilarAnalysisTaskStatus.QUEUED,
                -> existing.copy(requestedLimit = maxOf(existing.requestedLimit, normalizedLimit))
                else -> existing.copy(
                    status = SimilarAnalysisTaskStatus.QUEUED,
                    cancelRequested = false,
                    lastError = null,
                    requestedLimit = maxOf(existing.requestedLimit, normalizedLimit),
                    updatedAt = now,
                )
            }
            if (resumed != existing) similarDao.upsertAnalysisTask(resumed)
            return resumed
        }

        // A new media/permission/algorithm input invalidates cached fingerprints.
        // Existing groups remain visible until the replacement run completes.
        similarDao.clearFingerprints()
        val next = SimilarAnalysisTaskEntity(
            status = SimilarAnalysisTaskStatus.QUEUED,
            runToken = UUID.randomUUID().toString(),
            mediaVersion = mediaVersion,
            accessKey = accessKey,
            algorithmVersion = SimilarAnalysisContract.ALGORITHM_VERSION,
            requestedLimit = normalizedLimit,
            stage = "准备读取媒体库",
            lastResultCount = existing?.lastResultCount ?: 0,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        similarDao.upsertAnalysisTask(next)
        return next
    }

    override suspend fun cancelSimilarAnalysis() = updateSimilarTask { current ->
        if (!SimilarAnalysisTaskStatus.isCancellable(current.status)) null else current.copy(
            status = SimilarAnalysisTaskStatus.CANCEL_REQUESTED,
            cancelRequested = true,
            stage = "正在停止检测",
            updatedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun markSimilarAnalysisCancelled() = updateSimilarTask { current ->
        if (SimilarAnalysisTaskStatus.isCancellable(current.status)) cancelledSimilarTask(current) else null
    }

    override suspend fun pauseSimilarAnalysis(stage: String) = updateSimilarTask { current ->
        when {
            current.cancelRequested -> cancelledSimilarTask(current)
            SimilarAnalysisTaskStatus.isRunning(current.status) -> current.copy(
                status = SimilarAnalysisTaskStatus.PAUSED, stage = stage, updatedAt = System.currentTimeMillis(),
            )
            else -> null
        }
    }

    private suspend fun updateSimilarTask(transform: (SimilarAnalysisTaskEntity) -> SimilarAnalysisTaskEntity?) {
        db.withTransaction {
            val current = similarDao.analysisTask() ?: return@withTransaction
            transform(current)?.let { similarDao.upsertAnalysisTask(it) }
        }
    }

    private fun cancelledSimilarTask(task: SimilarAnalysisTaskEntity) = task.copy(
        status = SimilarAnalysisTaskStatus.CANCELLED,
        cancelRequested = false,
        stage = "检测已取消",
        updatedAt = System.currentTimeMillis(),
    )

    override suspend fun refreshMediaLibrary(options: MediaLibrarySyncOptions): Pair<Int, Int> =
        StartupTrace.asyncSection("kanleme.mediaLibrary.refresh") {
            withContext(Dispatchers.IO) { catalogSyncMutex.withLock { syncMediaCatalog(options) } }
        }

    private suspend fun syncMediaCatalog(options: MediaLibrarySyncOptions): Pair<Int, Int> {
        val access = scanner.currentAccess()
        check(options.permissionScopeFingerprint.isBlank() || options.permissionScopeFingerprint == access.key)
        val markMissingPhotos = options.markMissingPhotos && access.canReadImages
        val markMissingVideos = options.markMissingVideos && access.canReadVideos
        val startedAt = System.currentTimeMillis()
        val epochs = scanner.currentIdentityEpochs()
        val snapshot = runCatching { scanner.currentSyncSnapshot(epochs) }.getOrNull()
        val previous = snapshot?.let { mediaSyncStateDao.bySyncKey(it.volumeName) }
        val afterGeneration = snapshot?.incrementalAfterGeneration(
            previous, access.key, options.allowIncrementalSync && markMissingPhotos && markMissingVideos,
        )
        val incremental = afterGeneration != null
        val throughGeneration = snapshot?.generation?.takeIf { incremental }
        val hasGenerationChanges = afterGeneration != null && throughGeneration != null && throughGeneration > afterGeneration

        val running = snapshot?.let {
            MediaSyncStateEntity(
                syncKey = it.volumeName,
                volumeName = it.volumeName,
                mediaStoreVersion = it.mediaStoreVersion,
                lastGeneration = previous?.lastGeneration ?: -1L,
                permissionScopeFingerprint = access.key,
                updatedAt = startedAt,
                checkpointState = MediaSyncCheckpointState.RUNNING,
                checkpointGeneration = it.generation,
            )
        }
        if (running != null) mediaSyncStateDao.upsert(running)
        val photoScan = runCatching {
            scanner.scanImages(afterGeneration = afterGeneration, throughGeneration = throughGeneration, epochs = epochs)
                .distinctBy { it.mediaStoreId }
        }.onFailure { if (it is CancellationException) throw it }
        val videoScan = runCatching {
            scanner.scanVideos(afterGeneration = afterGeneration, throughGeneration = throughGeneration, epochs = epochs)
                .distinctBy { it.mediaStoreId }
        }.onFailure { if (it is CancellationException) throw it }
        val (photos, videos) = linkSeparateDynamicPhotoPairs(photoScan.getOrDefault(emptyList()), videoScan.getOrDefault(emptyList()))

        currentCoroutineContext().ensureActive()
        val unavailablePhotos = runCatching {
            if (hasGenerationChanges && photoScan.isSuccess) scanner.findUnavailableImageIds(photoDao.activeMediaStoreIds())
            else emptySet()
        }.onFailure { if (it is CancellationException) throw it }
        val unavailableVideos = runCatching {
            if (hasGenerationChanges && videoScan.isSuccess) scanner.findUnavailableVideoIds(videoDao.activeMediaStoreIds())
            else emptySet()
        }.onFailure { if (it is CancellationException) throw it }
        val systemPhotos = runCatching { scanner.readSystemTrash(photos = true, epochs = epochs) }
        val systemVideos = runCatching { scanner.readSystemTrash(photos = false, epochs = epochs) }
        check(scanner.currentIdentityEpochs() == epochs)
        val now = System.currentTimeMillis()

        db.withTransaction {
            check(scanner.currentAccess().key == access.key)
            if (!markMissingPhotos) photoDao.hideForLimitedAccess()
            else if (!incremental && photoScan.isSuccess) photoDao.markAllMissing(now)
            if (!markMissingVideos) videoDao.hideForLimitedAccess()
            else if (!incremental && videoScan.isSuccess) videoDao.markAllMissing(now)

            systemPhotos.getOrNull()?.let { states ->
                photoDao.hideSystemTrashBeforeRevalidation()
                states.keys.toList().chunked(SQLITE_BIND_BATCH_SIZE).forEach { ids ->
                    val verified = photoDao.byMediaStoreIds(ids).filter { photo ->
                        val live = states.getValue(photo.mediaStoreId)
                        photo.deletionStatus == DeletionStatus.TRASHED &&
                            photo.mediaIdentity.verifies(live.identity, photo.displayName == live.displayName && photo.size == live.sizeBytes)
                    }
                    photoDao.showReadableSystemTrash(verified.map { it.mediaStoreId })
                    verified.forEach { photo ->
                        states.getValue(photo.mediaStoreId).expiresAt?.let { trashDao.recordSystemExpiry(photo.id, "photo", it) }
                    }
                }
            }
            systemVideos.getOrNull()?.let { states ->
                videoDao.hideSystemTrashBeforeRevalidation()
                states.keys.toList().chunked(SQLITE_BIND_BATCH_SIZE).forEach { ids ->
                    val verified = videoDao.byMediaStoreIds(ids).filter { video ->
                        val live = states.getValue(video.mediaStoreId)
                        video.deletionStatus == DeletionStatus.TRASHED &&
                            video.mediaIdentity.verifies(live.identity, video.displayName == live.displayName && video.size == live.sizeBytes)
                    }
                    videoDao.showReadableSystemTrash(verified.map { it.mediaStoreId })
                    verified.forEach { video ->
                        states.getValue(video.mediaStoreId).expiresAt?.let { trashDao.recordSystemExpiry(video.id, "video", it) }
                    }
                }
            }
            unavailablePhotos.getOrDefault(emptySet()).toList().chunked(SQLITE_BIND_BATCH_SIZE).forEach {
                photoDao.markMissingByMediaStoreIds(it, now)
            }
            unavailableVideos.getOrDefault(emptySet()).toList().chunked(SQLITE_BIND_BATCH_SIZE).forEach {
                videoDao.markMissingByMediaStoreIds(it, now)
            }

            // Re-read each row inside the write transaction. A concurrent swipe, undo, or
            // archive owns newer app state, even if the provider scan was already in flight.
            photos.chunked(SQLITE_BIND_BATCH_SIZE).forEach { batch ->
                val existing = photoDao.byMediaStoreIds(batch.map { it.mediaStoreId }).associateBy { it.mediaStoreId }
                val inserts = mutableListOf<PhotoEntity>()
                val updates = mutableListOf<PhotoEntity>()
                for (fresh in batch) {
                    val old = existing[fresh.mediaStoreId]
                    if (old == null || !old.mediaIdentity.matchesCatalogRow(fresh.mediaIdentity)) {
                        if (old != null) photoDao.retireReplacedMedia(old.id, now)
                        inserts += fresh
                    } else {
                        val merged = old.mergeCatalogMetadata(fresh, startedAt, incremental)
                        if (merged != old) updates += merged
                    }
                }
                if (inserts.isNotEmpty()) photoDao.insertCatalogRows(inserts)
                if (updates.isNotEmpty()) photoDao.updateCatalogRows(updates)
            }
            videos.chunked(SQLITE_BIND_BATCH_SIZE).forEach { batch ->
                val existing = videoDao.byMediaStoreIds(batch.map { it.mediaStoreId }).associateBy { it.mediaStoreId }
                val inserts = mutableListOf<VideoEntity>()
                val updates = mutableListOf<VideoEntity>()
                for (fresh in batch) {
                    val old = existing[fresh.mediaStoreId]
                    if (old == null || !old.mediaIdentity.matchesCatalogRow(fresh.mediaIdentity)) {
                        if (old != null) videoDao.retireReplacedMedia(old.id, now)
                        inserts += fresh
                    } else {
                        val merged = old.mergeCatalogMetadata(fresh, startedAt, incremental)
                        if (merged != old) updates += merged
                    }
                }
                if (inserts.isNotEmpty()) videoDao.insertCatalogRows(inserts)
                if (updates.isNotEmpty()) videoDao.updateCatalogRows(updates)
            }

            if (running != null && photoScan.isSuccess && videoScan.isSuccess &&
                unavailablePhotos.isSuccess && unavailableVideos.isSuccess &&
                systemPhotos.isSuccess && systemVideos.isSuccess
            ) {
                mediaSyncStateDao.upsert(
                    running.copy(
                        lastGeneration = running.checkpointGeneration,
                        updatedAt = now,
                        checkpointState = MediaSyncCheckpointState.COMPLETE,
                    ),
                )
            }
        }
        if (markMissingPhotos && photoScan.isFailure || videoScan.isFailure && photoScan.isFailure) {
            throw requireNotNull(photoScan.exceptionOrNull())
        }
        if (markMissingVideos && videoScan.isFailure) throw requireNotNull(videoScan.exceptionOrNull())
        return photos.size to videos.size
    }

    override suspend fun loadPhotoDeck(scope: CleaningScope, resultLimit: Int): List<PhotoEntity> = withContext(Dispatchers.IO) {
        if (resultLimit <= 0) return@withContext emptyList()
        val settings = settingsRepository.settings.first()
        val range = if (scope.dateMode.startsWith(PhotoDateRange.PREFIX)) {
            val selectedDates = PhotoDateRange.fromDateMode(scope.dateMode) ?: return@withContext emptyList()
            selectedDates.queryBounds()
        } else rangeFor(scope.dateMode)
        val monthTokens = monthTokensForDateMode(scope.dateMode)
        val loadLimit = (
            scope.deckLoadWindow.takeIf { it > 0 }
                ?: scope.sessionTarget.takeIf { it > 0 }
                ?: settings.photoBatchSize
            ).coerceAtLeast(1)
        val count = minOf(loadLimit, resultLimit)
        val randomMode = scope.sortOrder == "random"
        val randomQueryLimit = if (loadLimit <= 24) {
            (loadLimit * 120).coerceIn(240, 1200)
        } else {
            (loadLimit * 18).coerceIn(4000, 16000)
        }
        val queryLimit = if (randomMode) randomQueryLimit else count
        val queryNow = System.currentTimeMillis()
        val folderPath = scope.folderPaths.firstOrNull()
        val todayOnly = scope.todayInHistory || scope.dateMode == "today_history"
        val months = monthTokens.ifEmpty { listOf("") }

        if (randomMode && count < loadLimit) {
            // Preserve the random candidate pool, then fetch full metadata for the selected cards only.
            return@withContext db.withTransaction {
                val candidates = loadFolderFilteredCandidates(
                    queryLimit, settings.excludedFolderPaths, PhotoDeckCandidate::folderPath,
                ) { limit, offset ->
                    photoDao.nextFilteredDeckCandidates(
                        folderPath = folderPath,
                        startMillis = range?.first,
                        endMillis = range?.second,
                        multiMonthEnabled = monthTokens.isNotEmpty(),
                        monthTokens = months,
                        mediaType = scope.mediaType,
                        randomOrder = true,
                        randomSeed = scope.randomSeed,
                        todayOnly = todayOnly,
                        now = queryNow,
                        limit = limit,
                        offset = offset,
                    )
                }
                val ids = spreadRandomPhotosForCleaning(candidates, scope.randomSeed, count) { photo, calendar ->
                    photoShuffleKey(photo.mediaStoreId, photo.dateTaken, photo.folderPath, photo.folderName, calendar)
                }.map { it.id }
                val photosById = ids.chunked(SQLITE_BIND_BATCH_SIZE)
                    .flatMap { photoDao.byIds(it) }
                    .associateBy { it.id }
                ids.mapNotNull(photosById::get)
            }
        }

        val photos = loadFolderFilteredCandidates(queryLimit, settings.excludedFolderPaths, PhotoEntity::folderPath) { limit, offset ->
            photoDao.nextFilteredBatch(
                folderPath = folderPath,
                startMillis = range?.first,
                endMillis = range?.second,
                multiMonthEnabled = monthTokens.isNotEmpty(),
                monthTokens = months,
                mediaType = scope.mediaType,
                randomOrder = randomMode,
                randomSeed = scope.randomSeed,
                todayOnly = todayOnly,
                now = queryNow,
                limit = limit,
                offset = offset,
            )
        }
        if (randomMode) {
            spreadRandomPhotosForCleaning(photos, scope.randomSeed, count) { photo, calendar ->
                photoShuffleKey(photo.mediaStoreId, photo.dateTaken, photo.folderPath, photo.folderName, calendar)
            }
        } else {
            photos
        }
    }

    override suspend fun loadVideoDeck(scope: CleaningScope): List<VideoEntity> = withContext(Dispatchers.IO) {
        val settings = settingsRepository.settings.first()
        val range = rangeFor(scope.dateMode)
        val monthTokens = monthTokensForDateMode(scope.dateMode)
        val loadLimit = (
            scope.deckLoadWindow.takeIf { it > 0 }
                ?: scope.sessionTarget.takeIf { it > 0 }
                ?: settings.videoBatchSize
            ).coerceAtLeast(1)
        val randomMode = scope.sortOrder == "random"
        val queryLimit = if (randomMode) (loadLimit * 6).coerceAtLeast(120) else loadLimit
        val queryNow = System.currentTimeMillis()
        val videos = loadFolderFilteredCandidates(queryLimit, settings.excludedFolderPaths, VideoEntity::folderPath) { limit, offset ->
            videoDao.nextFilteredBatch(
                folderPath = scope.folderPaths.firstOrNull(),
                startMillis = range?.first,
                endMillis = range?.second,
                multiMonthEnabled = monthTokens.isNotEmpty(),
                monthTokens = monthTokens.ifEmpty { listOf("") },
                randomOrder = randomMode,
                randomSeed = scope.randomSeed,
                limit = limit,
                offset = offset,
                todayOnly = scope.todayInHistory || scope.dateMode == "today_history",
                now = queryNow,
            )
        }
        if (scope.sortOrder == "random") {
            spreadRandomVideosByFolder(videos, scope.randomSeed, loadLimit)
        } else {
            videos.take(loadLimit)
        }
    }

    private suspend fun <T> loadFolderFilteredCandidates(
        target: Int,
        excludedRules: Set<String>,
        folderPath: (T) -> String,
        loadPage: suspend (limit: Int, offset: Int) -> List<T>,
    ): List<T> {
        if (excludedRules.isEmpty()) return loadPage(target, 0)
        // Read a consistent ordering while walking past excluded rows.
        return db.withTransaction {
            val candidates = ArrayList<T>(target)
            val pageSize = target.coerceIn(256, 2048)
            var offset = 0
            while (candidates.size < target) {
                val page = loadPage(pageSize, offset)
                for (item in page) {
                    if (!isExcludedFolder(folderPath(item), excludedRules)) candidates += item
                    if (candidates.size == target) break
                }
                if (page.size < pageSize) break
                offset += page.size
            }
            candidates
        }
    }

    private data class ShufflePhotoBucket<T>(
        val dayKey: String,
        val monthKey: String,
        val folderKey: String,
        val photos: MutableList<T>,
    )

    private data class ShufflePhotoKey(
        val dayKey: String,
        val monthKey: String,
        val folderKey: String,
    )

    private data class ShuffleVideoFolderBucket(
        val folderKey: String,
        val videos: MutableList<VideoEntity>,
    )

    private fun <T> spreadRandomPhotosForCleaning(
        photos: List<T>,
        randomSeed: Long,
        limit: Int,
        shuffleKey: (T, Calendar) -> ShufflePhotoKey,
    ): List<T> {
        if (photos.size <= 2 || limit <= 0) return photos.take(limit.coerceAtLeast(0))
        val random = Random(randomSeed xor (photos.size.toLong() * 1_103_515_245L))
        val calendar = Calendar.getInstance()
        val buckets = photos
            .groupBy { shuffleKey(it, calendar) }
            .map { (key, bucketPhotos) ->
                val shuffled = bucketPhotos.toMutableList()
                java.util.Collections.shuffle(shuffled, random)
                ShufflePhotoBucket(
                    dayKey = key.dayKey,
                    monthKey = key.monthKey,
                    folderKey = key.folderKey,
                    photos = shuffled,
                )
            }
            .toMutableList()
        java.util.Collections.shuffle(buckets, random)

        val result = ArrayList<T>(limit.coerceAtMost(photos.size))
        val recentDays = ArrayDeque<String>()
        val recentMonths = ArrayDeque<String>()
        val recentFolders = ArrayDeque<String>()
        while (result.size < limit && buckets.any { it.photos.isNotEmpty() }) {
            val available = buckets.filter { it.photos.isNotEmpty() }
            val differentDay = available.filter { it.dayKey !in recentDays }
            val differentMonth = differentDay.filter { it.monthKey !in recentMonths }
            val differentFolder = differentMonth.filter { it.folderKey !in recentFolders }
            val candidateBuckets = when {
                differentFolder.isNotEmpty() -> differentFolder
                differentMonth.isNotEmpty() -> differentMonth
                differentDay.isNotEmpty() -> differentDay
                else -> available
            }
            val selectedBucket = candidateBuckets.maxByOrNull { bucket ->
                bucket.photos.size.coerceAtMost(5) * 8 + random.nextInt(1024)
            } ?: break
            val next = selectedBucket.photos.removeAt(0)
            result += next
            recentDays.addLast(selectedBucket.dayKey)
            recentMonths.addLast(selectedBucket.monthKey)
            recentFolders.addLast(selectedBucket.folderKey)
            while (recentDays.size > 6) recentDays.removeFirst()
            while (recentMonths.size > 3) recentMonths.removeFirst()
            while (recentFolders.size > 4) recentFolders.removeFirst()
        }
        return result
    }

    private fun photoShuffleKey(
        mediaStoreId: Long,
        dateTaken: Long,
        folderPath: String,
        folderName: String,
        calendar: Calendar,
    ): ShufflePhotoKey {
        val folderKey = folderPath.trim().trim('/').lowercase(Locale.ROOT).ifBlank {
            folderName.trim().lowercase(Locale.ROOT).ifBlank { "unknown-" + Math.floorMod(mediaStoreId, 17L) }
        }
        if (dateTaken <= 0L) {
            val group = Math.floorMod(mediaStoreId, 31L).toString().padStart(2, '0')
            return ShufflePhotoKey(dayKey = "unknown-" + group, monthKey = "unknown", folderKey = folderKey)
        }
        calendar.timeInMillis = dateTaken
        val year = calendar.get(Calendar.YEAR).toString()
        val month = (calendar.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val day = calendar.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val monthKey = year + "-" + month
        return ShufflePhotoKey(dayKey = monthKey + "-" + day, monthKey = monthKey, folderKey = folderKey)
    }

    private fun spreadRandomVideosByFolder(
        videos: List<VideoEntity>,
        randomSeed: Long,
        limit: Int,
    ): List<VideoEntity> {
        if (videos.size <= 2 || limit <= 0) return videos.take(limit.coerceAtLeast(0))
        val random = Random(randomSeed xor (videos.size.toLong() * 2_654_435_761L))
        val buckets = videos
            .groupBy { videoShuffleFolderKey(it) }
            .map { (folderKey, folderVideos) ->
                val shuffled = folderVideos.toMutableList()
                java.util.Collections.shuffle(shuffled, random)
                ShuffleVideoFolderBucket(folderKey = folderKey, videos = shuffled)
            }
            .toMutableList()
        java.util.Collections.shuffle(buckets, random)

        val result = ArrayList<VideoEntity>(limit.coerceAtMost(videos.size))
        val recentFolders = ArrayDeque<String>()
        while (result.size < limit && buckets.any { it.videos.isNotEmpty() }) {
            val available = buckets.filter { it.videos.isNotEmpty() }
            val lessRecent = available.filter { it.folderKey !in recentFolders }
            val candidateBuckets = lessRecent.ifEmpty { available }
            val selectedBucket = candidateBuckets.maxByOrNull { bucket ->
                bucket.videos.size * 10 + random.nextInt(512)
            } ?: break
            result += selectedBucket.videos.removeAt(0)
            recentFolders.addLast(selectedBucket.folderKey)
            while (recentFolders.size > 3) recentFolders.removeFirst()
        }
        return result
    }

    private fun videoShuffleFolderKey(video: VideoEntity): String {
        val normalized = video.folderPath.trim().trim('/').lowercase(Locale.ROOT)
        return normalized.ifBlank {
            video.folderName.trim().lowercase(Locale.ROOT).ifBlank {
                "unknown-" + Math.floorMod(video.mediaStoreId, 17L)
            }
        }
    }

    override suspend fun loadPhotoMemoryWindow(
        currentPhoto: PhotoEntity,
        dayCount: Int,
        limit: Int,
    ): List<PhotoEntity> = withContext(Dispatchers.IO) {
        val safeDayCount = dayCount.coerceIn(1, 14)
        val anchorMillis = photoMemoryMillis(currentPhoto)
        val (anchorStart, anchorEnd) = dayRangeForMillis(anchorMillis)
        val anchorDayKey = memoryDayKey(anchorMillis)
        val sideBudget = safeDayCount - 1
        val preferredBefore = sideBudget / 2
        val preferredAfter = sideBudget - preferredBefore
        val beforeKeys = photoDao
            .memoryDayKeysBefore(anchorStart, sideBudget)
            .filter { it.isNotBlank() && it != anchorDayKey }
            .distinct()
            .sorted()
        val afterKeys = photoDao
            .memoryDayKeysAfter(anchorEnd, sideBudget)
            .filter { it.isNotBlank() && it != anchorDayKey }
            .distinct()
            .sorted()
        var beforeTake = preferredBefore.coerceAtMost(beforeKeys.size)
        var afterTake = preferredAfter.coerceAtMost(afterKeys.size)
        if (beforeTake < preferredBefore) {
            afterTake = (afterTake + (preferredBefore - beforeTake)).coerceAtMost(afterKeys.size)
        }
        if (afterTake < preferredAfter) {
            beforeTake = (beforeTake + (preferredAfter - afterTake)).coerceAtMost(beforeKeys.size)
        }
        val selectedDayKeys = (beforeKeys.takeLast(beforeTake) + anchorDayKey + afterKeys.take(afterTake)).distinct()
        if (selectedDayKeys.isEmpty()) return@withContext listOf(currentPhoto)
        val photos = photoDao.photosForMemoryDayKeys(selectedDayKeys, limit.coerceAtLeast(32))
            .distinctBy { it.mediaStoreId }
        photos.ifEmpty { listOf(currentPhoto) }
    }

    override suspend fun handlePhotoAction(
        photo: PhotoEntity,
        action: SwipeAction,
        systemTrashAuthorized: Boolean,
        appTrashOnly: Boolean,
    ): Long = withContext(Dispatchers.IO) {
        val settings = if (action == SwipeAction.Delete && !appTrashOnly) settingsRepository.settings.first() else null
        val systemTrashRequested = action == SwipeAction.Delete &&
            !appTrashOnly && (settings?.deleteMode == DeleteMode.SYSTEM_TRASH || systemTrashAuthorized)
        if (systemTrashRequested && !systemTrashAuthorized) {
            throw IllegalStateException("系统回收站操作需要先完成用户确认")
        }
        val systemExpiresAt = if (systemTrashRequested) {
            inspectMedia(photo.mediaIdentity, photo.displayName, photo.size)?.also {
                check(it.trashed) { "系统媒体尚未移入回收站" }
            }?.expiresAt
        } else null
        db.withTransaction {
            val current = photoDao.byId(photo.id) ?: return@withTransaction 0L
            if (current.mediaStoreId <= 0L || !current.mediaIdentity.matchesCatalogRow(photo.mediaIdentity) ||
                (!systemTrashAuthorized && (!current.accessVisible || current.missingSince != null))
            ) return@withTransaction 0L
            val existingOperation = operationDao.lastByMediaAndAction(current.id, "photo", action.name)
            if (
                isCleanupActionAlreadyApplied(action, current.processingStatus, current.deletionStatus) ||
                current.deletionStatus != DeletionStatus.NONE
            ) {
                return@withTransaction existingOperation?.id ?: 0L
            }
            val targetProcessing = when (action) {
                SwipeAction.Keep -> ProcessingStatus.KEPT
                SwipeAction.Favorite -> ProcessingStatus.FAVORITED
                SwipeAction.Delete -> current.processingStatus
            }
            val newProcessing = targetProcessing
            val newDeletion = if (action == SwipeAction.Delete) {
                if (systemTrashRequested) DeletionStatus.TRASHED else DeletionStatus.PENDING
            } else {
                current.deletionStatus
            }
            val operationId = recordOperation(
                current.id,
                "photo",
                current.processingStatus,
                current.deletionStatus,
                newProcessing,
                newDeletion,
                action.name,
            )
            val adjustment = when (action) {
                SwipeAction.Keep -> {
                    photoDao.updateProcessingStatus(current.id, ProcessingStatus.KEPT)
                    StatsAdjustment(
                        photoDelta = if (current.processingStatus == ProcessingStatus.UNPROCESSED) 1 else 0,
                    )
                }
                SwipeAction.Favorite -> {
                    photoDao.updateProcessingStatus(current.id, ProcessingStatus.FAVORITED)
                    StatsAdjustment(
                        photoDelta = if (current.processingStatus == ProcessingStatus.UNPROCESSED) 1 else 0,
                        favoriteDelta = 1,
                    )
                }
                SwipeAction.Delete -> {
                    photoDao.updateDeletionStatus(
                        listOf(current.id),
                        if (systemTrashRequested) DeletionStatus.TRASHED else DeletionStatus.PENDING,
                    )
                    if (systemTrashRequested) {
                        photoDao.clearMissingForMediaStoreIds(listOf(current.mediaStoreId))
                        photoDao.showReadableSystemTrash(listOf(current.mediaStoreId))
                    }
                    trashDao.deleteByMedia(current.id, "photo")
                    trashDao.insert(current.toTrashItem(systemTrashRequested, systemExpiresAt))
                    StatsAdjustment(
                        photoDelta = if (current.processingStatus == ProcessingStatus.UNPROCESSED) 1 else 0,
                        storageDelta = current.size.coerceAtLeast(0L),
                    )
                }
            }
            adjustStatsInTransaction(
                photoDelta = adjustment.photoDelta,
                videoDelta = adjustment.videoDelta,
                favoriteDelta = adjustment.favoriteDelta,
                deletedSize = adjustment.storageDelta,
                undoDelta = 0,
                event = cleanupEvent(
                    eventType = cleanupEventTypeForAction(action.name),
                    operationId = operationId,
                    mediaType = "photo",
                    metrics = adjustment.toCleanupEventMetrics(current.size),
                    sourceType = CleanupEventSourceType.ORGANIZER,
                    sourceRef = operationSourceRef(operationId),
                    folderPath = current.folderPath,
                ),
            )
            operationId
        }
    }

    override suspend fun handleVideoAction(
        video: VideoEntity,
        action: SwipeAction,
        systemTrashAuthorized: Boolean,
        appTrashOnly: Boolean,
    ): Long = withContext(Dispatchers.IO) {
        val settings = if (action == SwipeAction.Delete && !appTrashOnly) settingsRepository.settings.first() else null
        val systemTrashRequested = action == SwipeAction.Delete && !appTrashOnly &&
            (settings?.deleteMode == DeleteMode.SYSTEM_TRASH || systemTrashAuthorized)
        if (systemTrashRequested && !systemTrashAuthorized) {
            throw IllegalStateException("系统回收站操作需要先完成用户确认")
        }
        val systemExpiresAt = if (systemTrashRequested) {
            inspectMedia(video.mediaIdentity, video.displayName, video.size)?.also {
                check(it.trashed) { "系统媒体尚未移入回收站" }
            }?.expiresAt
        } else null
        db.withTransaction {
            val current = videoDao.byId(video.id) ?: return@withTransaction 0L
            if (current.mediaStoreId <= 0L || !current.mediaIdentity.matchesCatalogRow(video.mediaIdentity) ||
                (!systemTrashAuthorized && (!current.accessVisible || current.missingSince != null))
            ) return@withTransaction 0L
            val existingOperation = operationDao.lastByMediaAndAction(current.id, "video", action.name)
            if (
                isCleanupActionAlreadyApplied(action, current.processingStatus, current.deletionStatus) ||
                current.deletionStatus != DeletionStatus.NONE
            ) {
                return@withTransaction existingOperation?.id ?: 0L
            }
            val targetProcessing = when (action) {
                SwipeAction.Keep -> ProcessingStatus.KEPT
                SwipeAction.Favorite -> ProcessingStatus.FAVORITED
                SwipeAction.Delete -> current.processingStatus
            }
            val newProcessing = targetProcessing
            val newDeletion = if (action == SwipeAction.Delete) {
                if (systemTrashRequested) DeletionStatus.TRASHED else DeletionStatus.PENDING
            } else {
                current.deletionStatus
            }
            val operationId = recordOperation(
                current.id,
                "video",
                current.processingStatus,
                current.deletionStatus,
                newProcessing,
                newDeletion,
                action.name,
            )
            val adjustment = when (action) {
                SwipeAction.Keep -> {
                    videoDao.updateProcessingStatus(current.id, ProcessingStatus.KEPT)
                    StatsAdjustment(
                        videoDelta = if (current.processingStatus == ProcessingStatus.UNPROCESSED) 1 else 0,
                    )
                }
                SwipeAction.Favorite -> {
                    videoDao.updateProcessingStatus(current.id, ProcessingStatus.FAVORITED)
                    StatsAdjustment(
                        videoDelta = if (current.processingStatus == ProcessingStatus.UNPROCESSED) 1 else 0,
                        favoriteDelta = 1,
                    )
                }
                SwipeAction.Delete -> {
                    videoDao.updateDeletionStatus(
                        listOf(current.id),
                        if (systemTrashRequested) DeletionStatus.TRASHED else DeletionStatus.PENDING,
                    )
                    if (systemTrashRequested) {
                        videoDao.clearMissingForMediaStoreIds(listOf(current.mediaStoreId))
                        videoDao.showReadableSystemTrash(listOf(current.mediaStoreId))
                    }
                    trashDao.deleteByMedia(current.id, "video")
                    trashDao.insert(current.toTrashItem(systemTrashRequested, systemExpiresAt))
                    StatsAdjustment(
                        videoDelta = if (current.processingStatus == ProcessingStatus.UNPROCESSED) 1 else 0,
                        storageDelta = current.size.coerceAtLeast(0L),
                    )
                }
            }
            adjustStatsInTransaction(
                photoDelta = adjustment.photoDelta,
                videoDelta = adjustment.videoDelta,
                favoriteDelta = adjustment.favoriteDelta,
                deletedSize = adjustment.storageDelta,
                undoDelta = 0,
                event = cleanupEvent(
                    eventType = cleanupEventTypeForAction(action.name),
                    operationId = operationId,
                    mediaType = "video",
                    metrics = adjustment.toCleanupEventMetrics(current.size),
                    sourceType = CleanupEventSourceType.ORGANIZER,
                    sourceRef = operationSourceRef(operationId),
                    folderPath = current.folderPath,
                ),
            )
            operationId
        }
    }

    override suspend fun commitVideoKeeps(videos: Collection<VideoEntity>): Set<Long> = withContext(Dispatchers.IO) {
        db.withTransaction {
            buildSet {
                for (video in videos.distinctBy { it.id }) {
                    val current = videoDao.byId(video.id) ?: continue
                    if (current.processingStatus == ProcessingStatus.UNPROCESSED &&
                        current.deletionStatus == DeletionStatus.NONE && handleVideoAction(video, SwipeAction.Keep) > 0L
                    ) add(video.id)
                }
            }
        }
    }

    override suspend fun createMediaAuthorizationRequest(
        kind: MediaOperationKind,
        mediaUris: Collection<String>,
        isTrashed: Boolean,
    ): MediaAuthorizationResult = withContext(Dispatchers.IO) {
        when (kind) {
            MediaOperationKind.WRITE -> mediaStoreActions.createWriteAuthorizationRequest(mediaUris)
            MediaOperationKind.TRASH,
            MediaOperationKind.RESTORE,
            -> mediaStoreActions.createTrashAuthorizationRequest(
                mediaUris = mediaUris,
                isTrashed = kind == MediaOperationKind.TRASH || isTrashed,
            )
            MediaOperationKind.PERMANENT_DELETE -> error("永久删除必须从回收站发起")
        }
    }

    override suspend fun photoForMediaOperation(id: Long): PhotoEntity? =
        photoDao.byId(id)?.takeIf { it.mediaStoreId > 0L }

    override suspend fun videoForMediaOperation(id: Long): VideoEntity? =
        videoDao.byId(id)?.takeIf { it.mediaStoreId > 0L }

    override suspend fun trashForMediaOperation(ids: Collection<Long>): List<TrashItemEntity> =
        ids.distinct().mapNotNull { trashDao.byId(it) }

    override suspend fun visibleQueueIds(photoIds: List<Long>, videoIds: List<Long>): Pair<Set<Long>, Set<Long>> =
        db.withTransaction {
            photoIds.distinct().chunked(SQLITE_BIND_BATCH_SIZE).flatMap { photoDao.visibleQueueIds(it) }.toSet() to
                videoIds.distinct().chunked(SQLITE_BIND_BATCH_SIZE).flatMap { videoDao.visibleQueueIds(it) }.toSet()
        }

    override suspend fun readableMediaUris(uris: Collection<String>): Set<String> = withContext(Dispatchers.IO) {
        val epochs = scanner.currentIdentityEpochs()
        uris.distinct().filterTo(mutableSetOf()) { uri ->
            currentCoroutineContext().ensureActive()
            runCatching { scanner.readLiveMedia(uri, epochs)?.trashed == false }.getOrDefault(false)
        }
    }

    override suspend fun inspectMedia(identity: MediaIdentity, displayName: String, size: Long): LiveMediaState? =
        withContext(Dispatchers.IO) { inspectMedia(identity, displayName, size, scanner.currentIdentityEpochs()) }

    private fun inspectMedia(
        identity: MediaIdentity,
        displayName: String,
        size: Long,
        epochs: Map<String, String?>,
    ): LiveMediaState? {
        val live = scanner.readLiveMedia(identity.uri, epochs) ?: return null
        check(identity.verifies(live.identity, live.displayName == displayName && live.sizeBytes == size)) {
            "媒体身份已变化，请刷新媒体库后重试"
        }
        return live
    }

    private suspend fun trashIdentity(item: TrashItemEntity): MediaIdentity {
        val identity = when (item.mediaType) {
            "photo" -> photoForMediaOperation(item.mediaId)?.takeIf {
                it.mediaStoreId == item.mediaStoreId && it.deletionStatus in TRASH_STATUSES
            }?.mediaIdentity
            "video" -> videoForMediaOperation(item.mediaId)?.takeIf {
                it.mediaStoreId == item.mediaStoreId && it.deletionStatus in TRASH_STATUSES
            }?.mediaIdentity
            else -> null
        }
        val address = identity?.let { MediaAddress.parse(it.uri) }
        check(address != null && MediaAddress.parse(item.uri)?.isAliasOf(address) == true) {
            "回收站中的媒体身份已失效"
        }
        return requireNotNull(identity)
    }

    private fun canVerifyAbsence(identity: MediaIdentity, epochs: Map<String, String?>): Boolean {
        val address = MediaAddress.parse(identity.uri) ?: return false
        val access = scanner.currentAccess()
        val fullForType = if (address.collection == "images") access.canReadImages else access.canReadVideos
        val volume = if (address.volume == "external") epochs.keys.singleOrNull() else address.volume
        return fullForType && volume in epochs &&
            (identity.epoch == null || identity.epoch == epochs[volume])
    }

    override suspend fun prepareTrashRestore(trashIds: Collection<Long>): TrashRestoreAuthorizationPlan =
        withContext(Dispatchers.IO) {
            val localIds = mutableListOf<Long>()
            val systemUris = linkedMapOf<Long, String>()
            val epochs = scanner.currentIdentityEpochs()
            for (item in trashForMediaOperation(trashIds)) {
                val identity = trashIdentity(item)
                val live = inspectMedia(identity, item.displayName, item.size, epochs)
                    ?: error("回收站中的文件已移除或当前权限无法访问")
                if (live.trashed) systemUris[item.id] = live.identity.uri else localIds += item.id
            }
            val result = if (systemUris.isEmpty()) MediaAuthorizationResult.Completed else
                mediaStoreActions.createTrashAuthorizationRequest(systemUris.values, isTrashed = false)
            TrashRestoreAuthorizationPlan(localIds, systemUris.keys.toList(), result)
        }

    override suspend fun preparePermanentDelete(trashIds: Collection<Long>): MediaAuthorizationResult = withContext(Dispatchers.IO) {
        val epochs = scanner.currentIdentityEpochs()
        val uris = mutableListOf<String>()
        for (item in trashForMediaOperation(trashIds)) {
            val identity = trashIdentity(item)
            val live = inspectMedia(identity, item.displayName, item.size, epochs)
            if (live != null) uris += live.identity.uri
            else if (!canVerifyAbsence(identity, epochs)) {
                return@withContext MediaAuthorizationResult.Failed("当前权限无法确认回收站文件的身份")
            }
        }
        if (uris.isEmpty()) MediaAuthorizationResult.Completed
        else mediaStoreActions.createDeleteAuthorizationRequest(uris)
    }

    override suspend fun movePhotoToFolder(
        photo: PhotoEntity,
        targetRelativePath: String,
        writeAuthorized: Boolean,
    ): MovePhotoResult = withContext(Dispatchers.IO) {
        if (!writeAuthorized) return@withContext MovePhotoResult(false, "移动媒体需要先完成系统写入授权")
        val normalizedPath = MediaStoreActions.normalizeRelativePath(targetRelativePath)
        val before = photoDao.byId(photo.id)?.takeIf {
            it.mediaStoreId > 0L && it.mediaIdentity.matchesCatalogRow(photo.mediaIdentity)
        } ?: return@withContext MovePhotoResult(false, "媒体状态已改变，请重新选择")
        val live = inspectMedia(before.mediaIdentity, before.displayName, before.size)
            ?: return@withContext MovePhotoResult(false, "媒体文件已移除或当前权限无法访问")
        if (live.trashed) return@withContext MovePhotoResult(false, "请先将媒体从回收站恢复")
        val move = if (live.relativePath == normalizedPath) MediaOperationResult.Success else
            mediaStoreActions.moveMediaToFolder(live.identity.uri, normalizedPath)
        when (move) {
            MediaOperationResult.Success -> {
                db.withTransaction {
                    val current = photoDao.byId(photo.id) ?: return@withTransaction
                    if (current.mediaStoreId <= 0L || !current.mediaIdentity.matchesCatalogRow(live.identity)) return@withTransaction
                    if (current.relativePath != normalizedPath) {
                        photoDao.updateFolder(
                            id = photo.id,
                            relativePath = normalizedPath,
                            folderName = MediaStoreActions.folderNameOf(normalizedPath),
                        )
                        val operationId = recordOperation(
                            mediaId = current.id,
                            mediaType = "photo",
                            previousProcessing = current.processingStatus,
                            previousDeletion = current.deletionStatus,
                            newProcessing = current.processingStatus,
                            newDeletion = current.deletionStatus,
                            action = CleanupEventType.ARCHIVED_MOVED,
                        )
                        adjustStatsInTransaction(
                            photoDelta = 0,
                            videoDelta = 0,
                            favoriteDelta = 0,
                            deletedSize = 0L,
                            undoDelta = 0,
                            event = cleanupEvent(
                                eventType = CleanupEventType.ARCHIVED_MOVED,
                                operationId = operationId,
                                mediaType = "photo",
                                metrics = CleanupEventMetrics(),
                                sourceType = CleanupEventSourceType.ARCHIVE,
                                sourceRef = operationSourceRef(operationId),
                                folderPath = normalizedPath,
                            ),
                        )
                    }
                }
                MovePhotoResult(true, "已移动到 " + MediaStoreActions.folderNameOf(normalizedPath))
            }
            is MediaOperationResult.Failed -> MovePhotoResult(false, move.reason)
        }
    }

    override suspend fun moveVideoToFolder(
        video: VideoEntity,
        targetRelativePath: String,
        writeAuthorized: Boolean,
    ): MovePhotoResult = withContext(Dispatchers.IO) {
        if (!writeAuthorized) return@withContext MovePhotoResult(false, "移动媒体需要先完成系统写入授权")
        val normalizedPath = MediaStoreActions.normalizeRelativePath(targetRelativePath)
        val before = videoDao.byId(video.id)?.takeIf {
            it.mediaStoreId > 0L && it.mediaIdentity.matchesCatalogRow(video.mediaIdentity)
        } ?: return@withContext MovePhotoResult(false, "媒体状态已改变，请重新选择")
        val live = inspectMedia(before.mediaIdentity, before.displayName, before.size)
            ?: return@withContext MovePhotoResult(false, "媒体文件已移除或当前权限无法访问")
        if (live.trashed) return@withContext MovePhotoResult(false, "请先将媒体从回收站恢复")
        val move = if (live.relativePath == normalizedPath) MediaOperationResult.Success else
            mediaStoreActions.moveMediaToFolder(live.identity.uri, normalizedPath)
        when (move) {
            MediaOperationResult.Success -> {
                db.withTransaction {
                    val current = videoDao.byId(video.id) ?: return@withTransaction
                    if (current.mediaStoreId <= 0L || !current.mediaIdentity.matchesCatalogRow(live.identity)) return@withTransaction
                    if (current.folderPath != normalizedPath) {
                        videoDao.updateFolder(
                            id = video.id,
                            relativePath = normalizedPath,
                            folderName = MediaStoreActions.folderNameOf(normalizedPath),
                        )
                        val operationId = recordOperation(
                            mediaId = current.id,
                            mediaType = "video",
                            previousProcessing = current.processingStatus,
                            previousDeletion = current.deletionStatus,
                            newProcessing = current.processingStatus,
                            newDeletion = current.deletionStatus,
                            action = CleanupEventType.ARCHIVED_MOVED,
                        )
                        adjustStatsInTransaction(
                            photoDelta = 0,
                            videoDelta = 0,
                            favoriteDelta = 0,
                            deletedSize = 0L,
                            undoDelta = 0,
                            event = cleanupEvent(
                                eventType = CleanupEventType.ARCHIVED_MOVED,
                                operationId = operationId,
                                mediaType = "video",
                                metrics = CleanupEventMetrics(),
                                sourceType = CleanupEventSourceType.ARCHIVE,
                                sourceRef = operationSourceRef(operationId),
                                folderPath = normalizedPath,
                            ),
                        )
                    }
                }
                MovePhotoResult(true, "已移动到 " + MediaStoreActions.folderNameOf(normalizedPath))
            }
            is MediaOperationResult.Failed -> MovePhotoResult(false, move.reason)
        }
    }

    override suspend fun runSimilarAnalysis(
        task: SimilarAnalysisTaskEntity,
        onProgress: (processed: Int, total: Int, stage: String) -> Unit,
    ): SimilarAnalysisRunResult = withContext(Dispatchers.IO) {
        try {
            var restartNeeded = false
            val running = db.withTransaction {
                val active = runningSimilarTask(task.runToken, canStart = true) ?: return@withTransaction null
                if (!validateSimilarInputsInTransaction(active)) {
                    restartNeeded = true
                    return@withTransaction null
                }
                similarDao.deleteStaleFingerprints()
                val total = photoDao.countSimilarAnalysisCandidates().coerceAtMost(active.requestedLimit)
                val cursor = active.cursor.coerceIn(0, total)
                active.copy(
                    status = SimilarAnalysisTaskStatus.RUNNING,
                    totalPhotos = total,
                    cursor = cursor,
                    lastError = null,
                    stage = if (cursor > 0) "继续计算缩略指纹" else "读取照片索引",
                    updatedAt = System.currentTimeMillis(),
                ).also { similarDao.upsertAnalysisTask(it) }
            }
            if (restartNeeded) throw SimilarAnalysisInputChangedException()
            if (running == null) return@withContext currentSimilarRunResult()

            val total = running.totalPhotos
            var cursor = running.cursor
            onProgress(cursor, total, running.stage)

            var result = SimilarPhotoAnalyzer.Result(emptyList(), emptyList(), emptyList())
            if (total >= 2) {
                val cachedIds = similarDao.fingerprintedIds().toMutableSet()
                while (cursor < total) {
                    currentCoroutineContext().ensureActive()
                    val page = photoDao.similarAnalysisCandidates(
                        limit = minOf(SimilarAnalysisContract.PAGE_SIZE, total - cursor),
                        offset = cursor,
                    )
                    if (page.isEmpty()) break
                    val fingerprints = page.mapNotNull { photo ->
                        if (photo.id in cachedIds) null else similarPhotoAnalyzer.fingerprintOrNull(photo)
                    }
                    cursor += page.size
                    val progress = db.withTransaction {
                        val active = runningSimilarTask(task.runToken) ?: return@withTransaction null
                        if (cursor % (SimilarAnalysisContract.PAGE_SIZE * 8) == 0 || cursor >= total) {
                            if (!validateSimilarInputsInTransaction(active)) {
                                restartNeeded = true
                                return@withTransaction null
                            }
                        }
                        if (fingerprints.isNotEmpty()) similarDao.upsertFingerprints(fingerprints)
                        active.copy(
                            cursor = cursor,
                            stage = "正在计算缩略指纹",
                            updatedAt = System.currentTimeMillis(),
                        ).also { similarDao.upsertAnalysisTask(it) }
                    }
                    if (restartNeeded) throw SimilarAnalysisInputChangedException()
                    if (progress == null) return@withContext currentSimilarRunResult()
                    cachedIds.addAll(fingerprints.map { it.photoId })
                    onProgress(cursor, total, progress.stage)
                    yield()
                }

                val clustering = db.withTransaction {
                    val active = runningSimilarTask(task.runToken) ?: return@withTransaction null
                    if (!validateSimilarInputsInTransaction(active)) {
                        restartNeeded = true
                        return@withTransaction null
                    }
                    active.copy(
                        cursor = total,
                        stage = "正在聚类相似照片",
                        updatedAt = System.currentTimeMillis(),
                    ).also { similarDao.upsertAnalysisTask(it) }
                }
                if (restartNeeded) throw SimilarAnalysisInputChangedException()
                if (clustering == null) return@withContext currentSimilarRunResult()
                onProgress(total, total, clustering.stage)
                val photos = photoDao.similarAnalysisCandidates(limit = total, offset = 0)
                val fingerprints = photos.map { it.id }.chunked(SimilarAnalysisContract.SQLITE_ID_QUERY_CHUNK)
                    .flatMap { similarDao.fingerprintsByPhotoIds(it) }
                    .filter { it.colorHistogram.contains("rgb=") }
                result = similarPhotoAnalyzer.buildGroups(photos, fingerprints)
            }

            currentCoroutineContext().ensureActive()
            val published = db.withTransaction {
                val active = runningSimilarTask(task.runToken) ?: return@withTransaction null
                if (!validateSimilarInputsInTransaction(active)) {
                    restartNeeded = true
                    return@withTransaction null
                }
                val previousKeepers = similarDao.groupsWithManualKeepers()
                val retainedKeepers = mutableMapOf<String, Long>()
                if (previousKeepers.isNotEmpty()) {
                    val newGroupByPhoto = result.members.associate { it.photoId to it.groupId }
                    for (previous in previousKeepers) {
                        val groupId = newGroupByPhoto[previous.bestPhotoId] ?: continue
                        if (previous.id == groupId || groupId !in retainedKeepers) {
                            retainedKeepers[groupId] = previous.bestPhotoId
                        }
                    }
                }
                similarDao.clearGroupPhotos()
                similarDao.clearGroups()
                result.groups.map { group ->
                    retainedKeepers[group.id]?.let { group.copy(bestPhotoId = it) } ?: group
                }.chunked(80).forEach { similarDao.upsertGroups(it) }
                result.members.map { member ->
                    // Keep an explicit choice identifiable even if the new automatic ranking agrees with it.
                    if (member.isBest && retainedKeepers[member.groupId] == member.photoId) member.copy(isBest = false)
                    else member
                }.chunked(240).forEach { similarDao.upsertGroupPhotos(it) }
                active.copy(
                    status = SimilarAnalysisTaskStatus.COMPLETED,
                    cursor = total,
                    totalPhotos = total,
                    stage = if (result.groups.isEmpty()) "检测完成，未发现明显相似照片" else "检测完成，已生成候选分组",
                    cancelRequested = false,
                    lastResultCount = result.groups.size,
                    lastError = null,
                    updatedAt = System.currentTimeMillis(),
                ).also { similarDao.upsertAnalysisTask(it) }
            }
            if (restartNeeded) throw SimilarAnalysisInputChangedException()
            if (published == null) return@withContext currentSimilarRunResult()
            onProgress(total, total, published.stage)
            SimilarAnalysisRunResult(published.status, published.lastResultCount)
        } catch (changed: SimilarAnalysisInputChangedException) {
            throw changed
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                updateSimilarTask { current ->
                    when {
                        current.runToken != task.runToken || !SimilarAnalysisTaskStatus.isRunning(current.status) -> null
                        current.cancelRequested -> cancelledSimilarTask(current)
                        else -> current.copy(
                            status = SimilarAnalysisTaskStatus.PAUSED, stage = "检测已暂停，可继续检测",
                            updatedAt = System.currentTimeMillis(),
                        )
                    }
                }
            }
            throw cancelled
        } catch (error: Exception) {
            updateSimilarTask { current ->
                when {
                    current.runToken != task.runToken || !SimilarAnalysisTaskStatus.isRunning(current.status) -> null
                    current.cancelRequested -> cancelledSimilarTask(current)
                    else -> current.copy(
                        status = SimilarAnalysisTaskStatus.FAILED,
                        stage = "相似照片检测失败，可继续检测重试",
                        lastError = error.message,
                        updatedAt = System.currentTimeMillis(),
                    )
                }
            }
            throw error
        }
    }

    private suspend fun runningSimilarTask(runToken: String, canStart: Boolean = false): SimilarAnalysisTaskEntity? {
        val current = similarDao.analysisTask()?.takeIf { it.runToken == runToken } ?: return null
        if (current.cancelRequested || current.status == SimilarAnalysisTaskStatus.CANCEL_REQUESTED) {
            similarDao.upsertAnalysisTask(cancelledSimilarTask(current))
            return null
        }
        return current.takeIf {
            it.status == SimilarAnalysisTaskStatus.RUNNING ||
                canStart && it.status in setOf(SimilarAnalysisTaskStatus.QUEUED, SimilarAnalysisTaskStatus.FAILED, SimilarAnalysisTaskStatus.PAUSED)
        }
    }

    private suspend fun validateSimilarInputsInTransaction(task: SimilarAnalysisTaskEntity): Boolean {
        if (scanner.currentAccess().key != task.accessKey) {
            similarDao.upsertAnalysisTask(task.copy(
                status = SimilarAnalysisTaskStatus.PAUSED, stage = "等待照片访问权限",
                updatedAt = System.currentTimeMillis(),
            ))
            return false
        }
        val mediaVersion = similarMediaVersion()
        if (mediaVersion == task.mediaVersion) return true
        prepareSimilarAnalysisInTransaction(task.accessKey, task.requestedLimit, false, mediaVersion)
        return false
    }

    private suspend fun currentSimilarRunResult(): SimilarAnalysisRunResult {
        val current = similarDao.analysisTask()
        return SimilarAnalysisRunResult(
            current?.status ?: SimilarAnalysisTaskStatus.CANCELLED,
            current?.lastResultCount ?: 0,
        )
    }

    private suspend fun similarMediaVersion(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        photoDao.similarAnalysisInputs().forEach { input ->
            digest.update(
                (
                    input.id.toString() + "|" +
                        input.mediaStoreId + "|" +
                        input.stableMediaKey + "|" +
                        input.uri + "|" +
                        input.size + "|" +
                        input.dateTaken + "|" +
                        input.dateModified + "|" +
                        input.width + "|" +
                        input.height + "\n"
                    ).toByteArray(Charsets.UTF_8)
            )
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    override suspend fun similarGroupDetail(groupId: String): SimilarGroupDetail? = withContext(Dispatchers.IO) {
        val group = similarDao.observeGroups().first().firstOrNull { it.id == groupId } ?: return@withContext null
        SimilarGroupDetail(group, similarDao.groupPhotoEntities(groupId))
    }

    override suspend fun setSimilarGroupKeeper(groupId: String, photoId: Long): Boolean =
        similarDao.setKeeper(groupId, photoId, System.currentTimeMillis()) > 0

    override suspend fun trashSimilarGroupPhotos(
        groupId: String,
        keeperId: Long,
        photoIds: Set<Long>,
    ): Set<Long>? = withContext(Dispatchers.IO) {
        if (photoIds.isEmpty() || keeperId in photoIds) return@withContext null
        db.withTransaction {
            val photos = similarDao.groupPhotoEntities(groupId)
            val selected = photos.filter { it.id in photoIds }
            if (photos.firstOrNull()?.id != keeperId || selected.size != photoIds.size) return@withTransaction null
            selected.forEach { photo ->
                check(handlePhotoAction(photo, SwipeAction.Delete, appTrashOnly = true) > 0L)
            }
            photoIds
        }
    }

    override suspend fun restoreTrashItem(trashId: Long) = withContext(Dispatchers.IO) {
        val item = trashDao.byId(trashId) ?: return@withContext
        val live = inspectMedia(trashIdentity(item), item.displayName, item.size)
            ?: error("回收站中的文件已移除或当前权限无法访问")
        check(!live.trashed) { "系统媒体恢复需要先完成用户确认" }
        check(restoreTrashItemLocally(item) || trashDao.byId(trashId) == null) {
            "媒体状态已改变，请刷新后重试"
        }
    }

    override suspend fun restoreTrashItemsAfterSystemAuthorization(trashIds: Collection<Long>): Set<Long> =
        withContext(Dispatchers.IO) {
            val epochs = scanner.currentIdentityEpochs()
            val items = trashForMediaOperation(trashIds)
            val verified = items.filter { item ->
                currentCoroutineContext().ensureActive()
                runCatching {
                    inspectMedia(trashIdentity(item), item.displayName, item.size, epochs)?.trashed == false
                }.onFailure { if (it is CancellationException) throw it }.getOrDefault(false)
            }
            db.withTransaction {
                verified.mapNotNull { item ->
                    item.id.takeIf { restoreTrashItemLocally(item) }
                }.toSet()
            }
        }

    override suspend fun restoreAllTrash() = withContext(Dispatchers.IO) {
        observeTrash().first().forEach { restoreTrashItem(it.id) }
    }

    override suspend fun finalizePermanentDelete(
        trashIds: Collection<Long>,
        approvedUris: Collection<String>,
    ): PermanentDeleteFinalization = withContext(Dispatchers.IO) {
        val epochs = scanner.currentIdentityEpochs()
        val approved = approvedUris.mapNotNull(MediaAddress::parse)
        val (absent, unconfirmed) = trashForMediaOperation(trashIds).partition { item ->
            runCatching {
                val identity = trashIdentity(item)
                val address = requireNotNull(MediaAddress.parse(identity.uri))
                // Consent is bound to the verified URI list. On recovery without a result,
                // an empty cursor is evidence only with full read permission for that volume.
                val hadSystemApproval = approved.any(address::isAliasOf) &&
                    (address.volume in epochs || address.volume == "external" && epochs.size == 1)
                scanner.readLiveMedia(identity.uri, epochs) == null &&
                    (hadSystemApproval || canVerifyAbsence(identity, epochs))
            }.onFailure { if (it is CancellationException) throw it }.getOrDefault(false)
        }
        db.withTransaction { absent.forEach { markTrashItemDeletedLocally(it) } }
        val result = if (unconfirmed.isEmpty()) MediaAuthorizationResult.Completed else MediaAuthorizationResult.PartialFailure(
            operationId = UUID.randomUUID().toString(),
            succeededUris = absent.map { Uri.parse(it.uri) },
            failedUris = unconfirmed.map { Uri.parse(it.uri) },
        )
        PermanentDeleteFinalization(absent.map { it.id }, unconfirmed.map { it.id }, result)
    }

    override suspend fun prepareUndoOperation(operationId: Long?, mediaType: String?): CleanupUndoPlan =
        withContext(Dispatchers.IO) {
            val operation = if (operationId == null) operationDao.lastUndoable(mediaType)
                else operationDao.undoableById(operationId)
            if (operation == null) return@withContext CleanupUndoPlan(null, MediaAuthorizationResult.Completed)
            val authorization = if (operation.newDeletionStatus == DeletionStatus.TRASHED) {
                val live = inspectUndoTarget(operation)
                if (live.trashed) {
                    mediaStoreActions.createTrashAuthorizationRequest(listOf(live.identity.uri), isTrashed = false)
                } else MediaAuthorizationResult.Completed
            } else MediaAuthorizationResult.Completed
            CleanupUndoPlan(operation.id, authorization)
        }

    private suspend fun inspectUndoTarget(operation: OperationHistoryEntity): LiveMediaState {
        val item = if (operation.mediaType == "photo") {
            val photo = requireNotNull(photoForMediaOperation(operation.mediaId))
            inspectMedia(photo.mediaIdentity, photo.displayName, photo.size)
        } else {
            val video = requireNotNull(videoForMediaOperation(operation.mediaId))
            inspectMedia(video.mediaIdentity, video.displayName, video.size)
        }
        return checkNotNull(item) { "回收站中的文件已移除或当前权限无法访问" }
    }

    override suspend fun undoOperationAfterSystemAuthorization(operationId: Long): Boolean =
        withContext(Dispatchers.IO) {
            val operation = operationDao.undoableById(operationId) ?: return@withContext false
            if (operation.newDeletionStatus == DeletionStatus.TRASHED && inspectUndoTarget(operation).trashed) {
                return@withContext false
            }
            db.withTransaction { undoOperationInTransaction(operationId, systemRestoreConfirmed = true) }
        }

    private suspend fun restoreTrashItemLocally(item: TrashItemEntity): Boolean =
        db.withTransaction {
            val latest = trashDao.byId(item.id) ?: return@withTransaction false
            val deleteOperation = operationDao.lastByMediaAndAction(latest.mediaId, latest.mediaType, SwipeAction.Delete.name)
            if (deleteOperation != null) {
                return@withTransaction undoOperationInTransaction(deleteOperation.id, systemRestoreConfirmed = true, undoDelta = 0)
            }
            val restored = if (latest.mediaType == "photo") {
                photoDao.byId(latest.mediaId)?.takeIf { it.mediaStoreId > 0L &&
                    it.deletionStatus in setOf(DeletionStatus.PENDING, DeletionStatus.TRASHED) }?.also {
                    photoDao.restoreStatus(latest.mediaId, ProcessingStatus.UNPROCESSED, DeletionStatus.NONE)
                } != null
            } else {
                videoDao.byId(latest.mediaId)?.takeIf { it.mediaStoreId > 0L &&
                    it.deletionStatus in setOf(DeletionStatus.PENDING, DeletionStatus.TRASHED) }?.also {
                    videoDao.restoreStatus(latest.mediaId, ProcessingStatus.UNPROCESSED, DeletionStatus.NONE)
                } != null
            }
            if (!restored) return@withTransaction false
            trashDao.deleteById(latest.id)
            adjustStatsInTransaction(
                photoDelta = 0, videoDelta = 0, favoriteDelta = 0, deletedSize = 0L, undoDelta = 0,
                event = cleanupEvent(
                    eventType = CleanupEventType.RESTORED,
                    operationId = null,
                    mediaType = latest.mediaType,
                    metrics = CleanupEventMetrics(mediaSizeBytes = latest.size.coerceAtLeast(0L)),
                    sourceType = CleanupEventSourceType.UNDO,
                    sourceRef = "trash:" + latest.id + ":restore",
                    folderPath = latest.folderPath,
                ),
            )
            true
        }

    private suspend fun markTrashItemDeletedLocally(item: TrashItemEntity): Boolean =
        db.withTransaction {
            val latest = trashDao.byId(item.id) ?: return@withTransaction false
            if (latest.mediaType == "photo") {
                photoDao.updateDeletionStatus(listOf(latest.mediaId), DeletionStatus.DELETED)
            } else {
                videoDao.updateDeletionStatus(listOf(latest.mediaId), DeletionStatus.DELETED)
            }
            trashDao.deleteById(latest.id)
            val operationId = operationDao.lastByMediaAndAction(latest.mediaId, latest.mediaType, SwipeAction.Delete.name)?.id
            adjustStatsInTransaction(
                photoDelta = 0, videoDelta = 0, favoriteDelta = 0, deletedSize = 0L, undoDelta = 0,
                event = cleanupEvent(
                    eventType = CleanupEventType.PERMANENTLY_DELETED,
                    operationId = operationId,
                    mediaType = latest.mediaType,
                    metrics = CleanupEventMetrics(mediaSizeBytes = latest.size.coerceAtLeast(0L)),
                    sourceType = CleanupEventSourceType.TRASH,
                    sourceRef = operationId?.let(::operationSourceRef)?.plus(":permanent") ?: ("trash:" + latest.id + ":permanent"),
                    folderPath = latest.folderPath,
                ),
            )
            true
        }

    override suspend fun undoLastAction(mediaType: String?): Boolean = withContext(Dispatchers.IO) {
        db.withTransaction {
            val operation = operationDao.lastUndoable(mediaType) ?: return@withTransaction false
            undoOperationInTransaction(operation.id)
        }
    }

    override suspend fun undoOperation(operationId: Long): Boolean = withContext(Dispatchers.IO) {
        db.withTransaction { undoOperationInTransaction(operationId) }
    }

    override suspend fun buildAnnualReport(year: Int): AnnualReport = withContext(Dispatchers.IO) {
        val window = localYearWindow(year)
        val totals = statsDao.aggregateEvents(window.startMillis, window.endMillis)
        val deletionTotals = statsDao.aggregateDeletionEvents(window.startMillis, window.endMillis)
        val monthlyTotals = statsDao.monthlyEventCounts(window.startMillis, window.endMillis)
        val topFolder = statsDao.topFolderForPeriod(window.startMillis, window.endMillis)
        val photoCount = totals.photoDelta.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val videoCount = totals.videoDelta.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val clearedCount = (photoCount.toLong() + videoCount).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val favoriteCount = totals.favoriteDelta.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val deletedCount = (deletionTotals.movedToTrashCount - deletionTotals.restoredCount)
            .coerceAtLeast(0L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        val restoredCount = deletionTotals.restoredCount.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val actionCount = totals.actionCount.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val monthlyClearedCounts = MutableList(12) { 0 }
        monthlyTotals.forEach { month ->
            val index = month.month.toIntOrNull()?.minus(1)
            if (index != null && index in monthlyClearedCounts.indices) {
                monthlyClearedCounts[index] = month.clearedCount.coerceAtLeast(0L)
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt()
            }
        }
        val hasData = actionCount > 0 || favoriteCount > 0 || clearedCount > 0 || deletedCount > 0 || restoredCount > 0
        val folder = topFolder?.folderPath?.takeIf { it.isNotBlank() } ?: "暂无数据"
        AnnualReport(
            year = year,
            photoCount = photoCount,
            videoCount = videoCount,
            clearedCount = clearedCount,
            favoriteCount = favoriteCount,
            deletedCount = deletedCount,
            freedBytes = totals.sizeDeltaBytes.coerceAtLeast(0L),
            topFolder = folder,
            styleTitle = when {
                !hasData -> "这一年还没有整理记录"
                favoriteCount > deletedCount -> "珍藏型整理者"
                deletedCount > favoriteCount * 2 -> "果断型整理者"
                else -> "稳健型整理者"
            },
            styleDescription = if (hasData) {
                "这一年记录了 " + actionCount + " 次本地整理动作，处理 " + clearedCount + " 个媒体文件，最常涉及 " + folder + "。"
            } else {
                "这一年还没有可核对的本地整理事件，已有数据不会被当前媒体库状态冒充。"
            },
            actionCount = actionCount,
            restoredCount = restoredCount,
            monthlyClearedCounts = monthlyClearedCounts,
            hasData = hasData,
        )
    }

    override suspend fun buildAchievements(): List<AchievementUi> = withContext(Dispatchers.IO) {
        val totals = statsDao.aggregateEvents(0L, Long.MAX_VALUE)
        val deletionTotals = statsDao.aggregateDeletionEvents(0L, Long.MAX_VALUE)
        val streak = calculateCleaningStreak(
            localDates = statsDao.qualifyingCleanupDates(),
            today = todayLocalDate(),
        )
        val now = System.currentTimeMillis()
        achievementSpecs().map { spec ->
            val current = when (spec.metric) {
                "clear" -> totals.cleanedMediaCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                "favorite" -> totals.favoriteActionCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                "delete" -> deletionTotals.movedToTrashCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                "storage" -> (totals.markedSizeBytes / (1024 * 1024)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                "streak" -> streak.currentStreak
                "undo" -> totals.undoCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                else -> totals.cleanedMediaCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
            val persisted = statsDao.achievementProgress(spec.id)
            val persistedUnlocked = persisted?.unlocked == true
            val isUnlocked = persistedUnlocked || current >= spec.target
            val nextProgress = AchievementProgressEntity(
                achievementId = spec.id,
                currentValue = current,
                unlocked = isUnlocked,
                unlockedAt = persisted?.unlockedAt ?: if (isUnlocked) now else null,
                updatedAt = now,
            )
            if (persisted != nextProgress) statsDao.upsertAchievementProgress(nextProgress)
            AchievementUi(
                id = spec.id,
                title = spec.title,
                description = spec.description,
                difficulty = spec.difficulty,
                target = spec.target,
                current = current,
                category = spec.category,
                rarity = spec.rarity,
                xp = spec.xp,
                iconKey = spec.iconKey,
                unlockedOverride = isUnlocked,
            )
        }
    }

    private suspend fun undoOperationInTransaction(
        operationId: Long,
        systemRestoreConfirmed: Boolean = false,
        undoDelta: Int = 1,
    ): Boolean {
        val op = operationDao.undoableById(operationId) ?: return false
        if (op.newDeletionStatus == DeletionStatus.TRASHED && !systemRestoreConfirmed) {
            throw IllegalStateException("系统媒体恢复需要先完成用户确认")
        }
        if (operationDao.markUndone(op.id) != 1) return false
        val mediaSize = if (op.mediaType == "photo") photoDao.byId(op.mediaId)?.size else videoDao.byId(op.mediaId)?.size
        val originalEvent = statsDao.eventBySourceRef(operationSourceRef(op.id))
        val adjustment = originalEvent?.let {
            StatsAdjustment(
                photoDelta = -it.photoDelta,
                videoDelta = -it.videoDelta,
                favoriteDelta = -it.favoriteDelta,
                storageDelta = -it.sizeDeltaBytes,
            )
        } ?: statsAdjustmentForUndo(op, mediaSize ?: 0L)
        if (op.mediaType == "photo") {
            photoDao.restoreStatus(op.mediaId, op.previousProcessingStatus, op.previousDeletionStatus)
        } else {
            videoDao.restoreStatus(op.mediaId, op.previousProcessingStatus, op.previousDeletionStatus)
        }
        val isDelete = op.action == SwipeAction.Delete.name
        if (isDelete) trashDao.deleteByMedia(op.mediaId, op.mediaType)
        adjustStatsInTransaction(
            photoDelta = adjustment.photoDelta,
            videoDelta = adjustment.videoDelta,
            favoriteDelta = adjustment.favoriteDelta,
            deletedSize = adjustment.storageDelta,
            undoDelta = undoDelta,
            event = cleanupEvent(
                eventType = if (isDelete) CleanupEventType.RESTORED else CleanupEventType.COMPENSATED,
                operationId = op.id,
                mediaType = op.mediaType,
                metrics = adjustment.toCleanupEventMetrics(mediaSizeBytes = originalEvent?.mediaSizeBytes ?: mediaSize ?: 0L),
                sourceType = CleanupEventSourceType.UNDO,
                sourceRef = operationSourceRef(op.id) + ":restore",
                reversalOfEventId = originalEvent?.eventId,
                folderPath = originalEvent?.folderPath,
            ),
        )
        return true
    }

    private suspend fun recordOperation(
        mediaId: Long,
        mediaType: String,
        previousProcessing: String,
        previousDeletion: String,
        newProcessing: String,
        newDeletion: String,
        action: String,
    ): Long {
        val operationId = operationDao.insert(
            OperationHistoryEntity(
                mediaId = mediaId,
                mediaType = mediaType,
                previousProcessingStatus = previousProcessing,
                previousDeletionStatus = previousDeletion,
                newProcessingStatus = newProcessing,
                newDeletionStatus = newDeletion,
                action = action,
            )
        )
        operationDao.deleteUndoneBefore(OperationHistoryRetention.undoneCutoff(System.currentTimeMillis()))
        return operationId
    }

    private suspend fun adjustStatsInTransaction(
        photoDelta: Int,
        videoDelta: Int,
        favoriteDelta: Int,
        deletedSize: Long,
        undoDelta: Int,
        event: CleanupEventEntity,
    ) {
        val now = event.occurredAt
        statsDao.insertUserStatsIfAbsent(UserStatsEntity())
        statsDao.adjustUserStats(
            photoDelta = photoDelta,
            videoDelta = videoDelta,
            storageDelta = deletedSize,
            favoriteDelta = favoriteDelta,
            undoDelta = undoDelta,
            now = now,
        )
        statsDao.insertCleanupEvent(event)
        val streak = calculateCleaningStreak(
            localDates = statsDao.qualifyingCleanupDates(),
            today = todayLocalDate(now),
        )
        val currentStats = statsDao.userStats() ?: UserStatsEntity()
        statsDao.upsertUserStats(
            currentStats.copy(
                currentStreak = streak.currentStreak,
                longestStreak = maxOf(currentStats.longestStreak, streak.longestStreak),
                cleaningDaysCount = streak.activeDays,
                updatedAt = now,
            )
        )
    }

    private fun cleanupEvent(
        eventType: String,
        operationId: Long?,
        mediaType: String,
        metrics: CleanupEventMetrics,
        sourceType: String,
        sourceRef: String?,
        reversalOfEventId: String? = null,
        folderPath: String? = null,
        occurredAt: Long = System.currentTimeMillis(),
    ): CleanupEventEntity = CleanupEventEntity(
        eventId = UUID.randomUUID().toString(),
        eventType = eventType,
        operationId = operationId,
        mediaType = mediaType,
        photoDelta = metrics.photoDelta,
        videoDelta = metrics.videoDelta,
        affectedMediaCount = metrics.affectedMediaCount,
        mediaSizeBytes = metrics.mediaSizeBytes.coerceAtLeast(0L),
        sizeDeltaBytes = metrics.sizeDeltaBytes,
        favoriteDelta = metrics.favoriteDelta,
        actionCount = metrics.actionCount,
        localDate = todayLocalDate(occurredAt),
        occurredAt = occurredAt,
        sourceType = sourceType,
        sourceRef = sourceRef,
        reversalOfEventId = reversalOfEventId,
        folderPath = folderPath,
        createdAt = occurredAt,
    )

    private fun operationSourceRef(operationId: Long): String = "operation:" + operationId

    private fun isExcludedFolder(folderPath: String?, excludedRules: Set<String>): Boolean {
        if (excludedRules.isEmpty()) return false
        val normalizedPath = normalizeFolderPath(folderPath.orEmpty())
        if (normalizedPath.isBlank()) return false
        val folderName = normalizedPath.trim('/').substringAfterLast('/')
        return excludedRules.any { rule ->
            val normalizedRule = normalizeFolderPath(rule)
            if (normalizedRule.isBlank()) {
                false
            } else {
                val ruleBody = normalizedRule.trim('/')
                val ruleName = ruleBody.substringAfterLast('/')
                normalizedPath == normalizedRule ||
                    normalizedPath.startsWith(normalizedRule) ||
                    normalizedPath.endsWith("/" + ruleBody + "/") ||
                    folderName.equals(ruleBody, ignoreCase = true) ||
                    folderName.equals(ruleName, ignoreCase = true)
            }
        }
    }

    private fun normalizeFolderPath(path: String): String {
        val cleaned = path.trim().replace('\\', '/').trim('/')
        return if (cleaned.isBlank()) "" else cleaned + "/"
    }

    private fun todayLocalDate(now: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(java.util.Date(now))

    private fun photoMemoryMillis(photo: PhotoEntity): Long {
        return listOf(photo.dateTaken, photo.dateModified, photo.dateAdded)
            .firstOrNull { it > 0L }
            ?.let(::normalizeMediaTimeMillis)
            ?: System.currentTimeMillis()
    }

    private fun normalizeMediaTimeMillis(value: Long): Long {
        return if (value in 1L..10_000_000_000L) value * 1000L else value
    }

    private fun memoryDayKey(timeMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(timeMillis))

    private fun dayRangeForMillis(timeMillis: Long): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = start.clone() as Calendar
        end.add(Calendar.DAY_OF_MONTH, 1)
        return start.timeInMillis to end.timeInMillis
    }

    private fun rangeFor(mode: String): Pair<Long, Long>? {
        val cal = Calendar.getInstance()
        val end = cal.timeInMillis
        fun yearRange(year: Int): Pair<Long, Long> {
            val startCal = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.DAY_OF_YEAR, 1)
            }
            val endCal = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year + 1)
                set(Calendar.DAY_OF_YEAR, 1)
            }
            return startCal.timeInMillis to endCal.timeInMillis
        }
        fun monthRange(year: Int, month: Int): Pair<Long, Long> {
            val startCal = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val endCal = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
            }
            return startCal.timeInMillis to endCal.timeInMillis
        }
        fun dayRange(year: Int, month: Int, day: Int): Pair<Long, Long> {
            val startCal = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
            }
            val endCal = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
                add(Calendar.DAY_OF_MONTH, 1)
            }
            return startCal.timeInMillis to endCal.timeInMillis
        }
        return when (mode) {
            "seven_days" -> end - 7L * 24L * 60L * 60L * 1000L to end
            "month" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1); cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis to end
            }
            "year" -> {
                cal.set(Calendar.DAY_OF_YEAR, 1); cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis to end
            }
            else -> {
                when {
                    mode.startsWith("y:") -> mode.removePrefix("y:").toIntOrNull()?.let(::yearRange)
                    mode.startsWith("ym:") -> {
                        val parts = mode.removePrefix("ym:").split("-")
                        val year = parts.getOrNull(0)?.toIntOrNull()
                        val month = parts.getOrNull(1)?.toIntOrNull()
                        if (year != null && month != null && month in 1..12) monthRange(year, month) else null
                    }
                    mode.startsWith("d:") -> {
                        val parts = mode.removePrefix("d:").split("-")
                        val year = parts.getOrNull(0)?.toIntOrNull()
                        val month = parts.getOrNull(1)?.toIntOrNull()
                        val day = parts.getOrNull(2)?.toIntOrNull()
                        if (year != null && month != null && day != null && month in 1..12 && day in 1..31) dayRange(year, month, day) else null
                    }
                    mode.startsWith("multiym:") -> null
                    else -> null
                }
            }
        }
    }

    private fun monthTokensForDateMode(mode: String): List<String> =
        if (mode.startsWith("multiym:")) {
            mode.removePrefix("multiym:")
                .split(",")
                .filter { Regex("""\d{4}-\d{2}""").matches(it) }
                .distinct()
        } else {
            emptyList()
        }

    private fun PhotoEntity.toTrashItem(systemTrash: Boolean, systemExpiresAt: Long?): TrashItemEntity = TrashItemEntity(
        systemTrash = systemTrash,
        systemExpiresAt = systemExpiresAt,
        mediaId = id,
        mediaType = "photo",
        mediaStoreId = mediaStoreId,
        uri = uri,
        displayName = displayName,
        size = size,
        dateTaken = dateTaken,
        folderPath = folderPath,
        folderName = folderName,
        mimeType = mimeType,
        width = width,
        height = height,
        trashedAt = System.currentTimeMillis(),
        autoDeleteAt = TrashRetentionPolicy.reviewDueAt(System.currentTimeMillis()),
    )

    private fun VideoEntity.toTrashItem(systemTrash: Boolean, systemExpiresAt: Long?): TrashItemEntity = TrashItemEntity(
        systemTrash = systemTrash,
        systemExpiresAt = systemExpiresAt,
        mediaId = id,
        mediaType = "video",
        mediaStoreId = mediaStoreId,
        uri = uri,
        displayName = displayName,
        size = size,
        dateTaken = dateTaken,
        folderPath = folderPath,
        folderName = folderName,
        mimeType = mimeType,
        width = width,
        height = height,
        duration = duration,
        trashedAt = System.currentTimeMillis(),
        autoDeleteAt = TrashRetentionPolicy.reviewDueAt(System.currentTimeMillis()),
    )

    private data class AchievementSpec(
        val id: String,
        val title: String,
        val description: String,
        val difficulty: String,
        val target: Int,
        val metric: String,
        val category: String,
        val rarity: String,
        val xp: Int,
        val iconKey: String,
    )

    private data class AchievementMetricSpec(
        val metric: String,
        val label: String,
        val category: String,
        val iconKey: String,
        val descriptionBuilder: (Int) -> String,
    )

    private data class AchievementTierSpec(
        val key: String,
        val label: String,
        val target: Int,
        val rarity: String,
        val difficulty: String,
        val xp: Int,
    )

    private fun achievementSpecs(): List<AchievementSpec> {
        val metrics = listOf(
            AchievementMetricSpec("clear", "整理家", "整理", "clean", { "累计整理 $it 个媒体文件" }),
            AchievementMetricSpec("favorite", "收藏家", "珍藏", "favorite", { "累计收藏 $it 张值得留下的照片或视频" }),
            AchievementMetricSpec("delete", "空间清道夫", "断舍离", "delete", { "累计放入回收站 $it 个不再需要的媒体" }),
            AchievementMetricSpec("storage", "腾挪大师", "空间", "storage", { "累计释放或标记释放 $it MB 空间" }),
            AchievementMetricSpec("streak", "连续打卡", "习惯", "streak", { "连续 $it 天打开 Keepix 整理媒体" }),
            AchievementMetricSpec("undo", "谨慎大师", "修正", "undo", { "累计撤销 $it 次操作，保住重要回忆" }),
        )
        val tiers = listOf(
            AchievementTierSpec("starter", "初见", 5, "普通", "普通", 10),
            AchievementTierSpec("bronze", "青铜", 30, "普通", "普通", 20),
            AchievementTierSpec("silver", "白银", 100, "稀有", "稀有", 35),
            AchievementTierSpec("gold", "黄金", 500, "稀有", "稀有", 50),
            AchievementTierSpec("platinum", "白金", 1500, "史诗", "史诗", 75),
            AchievementTierSpec("diamond", "钻石", 5000, "史诗", "史诗", 100),
            AchievementTierSpec("master", "大师", 12000, "传奇", "传奇", 150),
            AchievementTierSpec("apex", "极境", 30000, "传奇", "传奇", 220),
            AchievementTierSpec("eternal", "永恒", 60000, "神话", "传奇", 320),
            AchievementTierSpec("immortal", "不朽", 100000, "神话", "传奇", 500),
        )
        return metrics.flatMap { metric ->
            tiers.map { tier ->
                AchievementSpec(
                    id = "${metric.metric}-${tier.key}",
                    title = "${metric.label} · ${tier.label}",
                    description = metric.descriptionBuilder(tier.target),
                    difficulty = tier.difficulty,
                    target = tier.target,
                    metric = metric.metric,
                    category = metric.category,
                    rarity = tier.rarity,
                    xp = tier.xp,
                    iconKey = metric.iconKey,
                )
            }
        }
    }
}

internal fun isCleanupActionAlreadyApplied(
    action: SwipeAction,
    processingStatus: String,
    deletionStatus: String,
): Boolean = when (action) {
    SwipeAction.Keep -> processingStatus == ProcessingStatus.KEPT
    SwipeAction.Favorite -> processingStatus == ProcessingStatus.FAVORITED
    SwipeAction.Delete -> deletionStatus != DeletionStatus.NONE
}

internal data class StatsAdjustment(
    val photoDelta: Int = 0,
    val videoDelta: Int = 0,
    val favoriteDelta: Int = 0,
    val storageDelta: Long = 0L,
) {
    fun hasDelta(): Boolean =
        photoDelta != 0 || videoDelta != 0 || favoriteDelta != 0 || storageDelta != 0L
}

internal fun StatsAdjustment.toCleanupEventMetrics(mediaSizeBytes: Long = 0L): CleanupEventMetrics =
    CleanupEventMetrics(
        photoDelta = photoDelta,
        videoDelta = videoDelta,
        mediaSizeBytes = mediaSizeBytes.coerceAtLeast(0L),
        sizeDeltaBytes = storageDelta,
        favoriteDelta = favoriteDelta,
    )

internal fun statsAdjustmentForUndo(
    operation: OperationHistoryEntity,
    mediaSize: Long,
): StatsAdjustment {
    val mediaWasFirstProcessed = operation.previousProcessingStatus == ProcessingStatus.UNPROCESSED &&
        operation.newProcessingStatus != ProcessingStatus.UNPROCESSED
    val mediaDelta = if (mediaWasFirstProcessed) -1 else 0
    val isPhoto = operation.mediaType == "photo"
    val isVideo = operation.mediaType == "video"
    return when (operation.action) {
        SwipeAction.Keep.name -> StatsAdjustment(
            photoDelta = if (isPhoto) mediaDelta else 0,
            videoDelta = if (isVideo) mediaDelta else 0,
        )
        SwipeAction.Favorite.name -> StatsAdjustment(
            photoDelta = if (isPhoto) mediaDelta else 0,
            videoDelta = if (isVideo) mediaDelta else 0,
            favoriteDelta = if (
                operation.previousProcessingStatus != ProcessingStatus.FAVORITED &&
                operation.newProcessingStatus == ProcessingStatus.FAVORITED
            ) -1 else 0,
        )
        SwipeAction.Delete.name -> {
            val deletionWasAdded = operation.previousDeletionStatus == DeletionStatus.NONE &&
                operation.newDeletionStatus != DeletionStatus.NONE
            val deletedMediaDelta = if (deletionWasAdded && operation.previousProcessingStatus == ProcessingStatus.UNPROCESSED) -1 else 0
            StatsAdjustment(
                photoDelta = if (isPhoto) deletedMediaDelta else 0,
                videoDelta = if (isVideo) deletedMediaDelta else 0,
                storageDelta = if (deletionWasAdded && (isPhoto || isVideo)) -mediaSize.coerceAtLeast(0L) else 0L,
            )
        }
        else -> StatsAdjustment()
    }
}
