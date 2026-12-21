package com.futureape.kanleme.ui.viewmodel

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futureape.kanleme.data.local.MediaAuthorizationJournal
import com.futureape.kanleme.data.local.MediaAuthorizationPayload
import com.futureape.kanleme.data.local.MediaAuthorizationTargetType
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.ProcessingStatus
import com.futureape.kanleme.data.local.SimilarAnalysisContract
import com.futureape.kanleme.data.local.SimilarAnalysisTaskEntity
import com.futureape.kanleme.data.local.SimilarAnalysisTaskStatus
import com.futureape.kanleme.data.local.TrashItemEntity
import com.futureape.kanleme.data.local.VideoEntity
import com.futureape.kanleme.data.media.MediaAccessSnapshot
import com.futureape.kanleme.data.media.MediaAccessState
import com.futureape.kanleme.data.media.observeMediaQueryTime
import com.futureape.kanleme.data.media.AdvancedVideo
import com.futureape.kanleme.data.media.VideoFolderKey
import com.futureape.kanleme.data.media.AdvancedPhoto
import com.futureape.kanleme.data.media.PhotoFolderKey
import com.futureape.kanleme.data.media.normalizeAdvancedPhotoMovePath
import com.futureape.kanleme.data.media.normalizeAdvancedVideoMovePath
import com.futureape.kanleme.data.media.MediaAuthorizationResult
import com.futureape.kanleme.data.media.MediaOperationKind
import com.futureape.kanleme.data.media.MediaOperationRequest
import com.futureape.kanleme.data.media.mediaIdentity
import com.futureape.kanleme.data.repository.AppRepository
import com.futureape.kanleme.data.repository.CleaningScope
import com.futureape.kanleme.data.repository.DashboardStats
import com.futureape.kanleme.data.repository.MediaLibrarySyncOptions
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.repository.PhotoTypeStats
import com.futureape.kanleme.data.repository.AnnualReport
import com.futureape.kanleme.data.repository.AchievementUi
import com.futureape.kanleme.data.settings.AppSettings
import com.futureape.kanleme.data.settings.AppSettingsRepository
import com.futureape.kanleme.data.settings.DeleteMode
import com.futureape.kanleme.data.settings.FolderDisplayMode
import com.futureape.kanleme.data.settings.GestureDirection
import com.futureape.kanleme.data.settings.HapticLevel
import com.futureape.kanleme.data.settings.PhotoCleanMode
import com.futureape.kanleme.data.settings.SwipeSensitivity
import com.futureape.kanleme.data.settings.SwipeSoundStyle
import com.futureape.kanleme.data.settings.ThemeMode
import com.futureape.kanleme.data.settings.TodayInHistoryEntryMode
import com.futureape.kanleme.data.settings.VideoDisplayMode
import com.futureape.kanleme.data.settings.nextAccentColor
import com.futureape.kanleme.data.settings.nextBatchSize
import com.futureape.kanleme.data.worker.SimilarAnalysisScheduler
import com.futureape.kanleme.data.worker.SimilarAnalysisWorkMode
import com.futureape.kanleme.R
import com.futureape.kanleme.performance.StartupTrace
import com.futureape.kanleme.ui.i18n.UiText
import com.futureape.kanleme.ui.i18n.dynamicUiText
import com.futureape.kanleme.ui.i18n.uiText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

private fun MediaAccessState?.toSyncOptions(): MediaLibrarySyncOptions =
    MediaLibrarySyncOptions(
        markMissingPhotos = this?.canReadImages ?: true,
        markMissingVideos = this?.canReadVideos ?: true,
        permissionScopeFingerprint = this?.key.orEmpty(),
        allowIncrementalSync = this?.isFullVisualAccess == true,
    )

data class SimilarDetectionUiState(
    val running: Boolean = false,
    val progress: Float = 0f,
    val stage: UiText = uiText(R.string.similar_stage_not_started),
    val processedHint: Int = 0,
    val totalHint: Int = 0,
    val lastResultCount: Int = 0,
)

private fun SimilarAnalysisTaskEntity.toSimilarDetectionUiState(): SimilarDetectionUiState {
    val safeTotal = totalPhotos.coerceAtLeast(0)
    val progress = when {
        status == SimilarAnalysisTaskStatus.COMPLETED -> 1f
        safeTotal == 0 -> 0f
        else -> (cursor.toFloat() / safeTotal.toFloat()).coerceIn(0f, 0.99f)
    }
    val stageText = when {
        status == SimilarAnalysisTaskStatus.IDLE -> uiText(R.string.similar_stage_not_started)
        status == SimilarAnalysisTaskStatus.FAILED && !lastError.isNullOrBlank() -> dynamicUiText(lastError)
        stage.isBlank() -> uiText(R.string.similar_stage_not_started)
        else -> dynamicUiText(stage)
    }
    return SimilarDetectionUiState(
        running = SimilarAnalysisTaskStatus.isRunning(status),
        progress = progress,
        stage = stageText,
        processedHint = cursor.coerceAtLeast(0),
        totalHint = safeTotal,
        lastResultCount = lastResultCount,
    )
}

data class PhotoUndoAnimation(
    val mediaStoreId: Long,
    val action: SwipeAction,
    val fromX: Float,
    val fromY: Float,
    val sequence: Long = System.nanoTime(),
)

data class PhotoBatchSummary(
    val total: Int = 0,
    val deleted: Int = 0,
    val deletedBytes: Long = 0,
)

private data class PhotoSessionAction(
    val photo: PhotoEntity,
    val action: SwipeAction,
    val operationId: Long,
    val exitTargetX: Float,
    val exitTargetY: Float,
    val scope: CleaningScope?,
    val originalRelativePath: String? = null,
)

sealed interface PendingMediaAuthorizationTarget {
    data class RestoreTrash(
        val ids: List<Long>,
        val items: List<TrashItemEntity>,
        val remainingItems: List<TrashItemEntity> = emptyList(),
    ) : PendingMediaAuthorizationTarget

    data class PhotoSystemTrash(
        val photo: PhotoEntity,
        val exitTargetX: Float,
        val exitTargetY: Float,
        val sessionGeneration: Long?,
    ) : PendingMediaAuthorizationTarget

    data class VideoSystemTrash(
        val video: VideoEntity,
    ) : PendingMediaAuthorizationTarget

    data class UndoOperation(
        val operationId: Long,
        val mediaType: String?,
    ) : PendingMediaAuthorizationTarget

    data class PermanentDelete(
        val ids: List<Long>,
        val remainingIds: List<Long> = emptyList(),
    ) : PendingMediaAuthorizationTarget

    data class PhotoMove(
        val photo: PhotoEntity,
        val targetRelativePath: String,
        val advancedPhoto: AdvancedPhoto? = null,
    ) : PendingMediaAuthorizationTarget

    data class VideoMove(
        val video: VideoEntity,
        val targetRelativePath: String,
        val advancedVideo: AdvancedVideo? = null,
    ) : PendingMediaAuthorizationTarget

    data class PhotoArchive(
        val photo: PhotoEntity,
        val targetRelativePath: String,
        val originalRelativePath: String,
        val sessionGeneration: Long?,
    ) : PendingMediaAuthorizationTarget

    data class UndoPhotoArchive(
        val photo: PhotoEntity,
        val operationId: Long,
        val originalRelativePath: String,
    ) : PendingMediaAuthorizationTarget

    data class VideoArchive(
        val video: VideoEntity,
        val targetRelativePath: String,
        val originalRelativePath: String,
    ) : PendingMediaAuthorizationTarget

}

data class PendingMediaAuthorization(
    val operationId: String,
    val request: MediaOperationRequest?,
    val target: PendingMediaAuthorizationTarget,
    val uris: List<String>,
    val approved: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class KanlemeViewModel @Inject constructor(
    private val repository: AppRepository,
    private val settingsRepository: AppSettingsRepository,
    private val similarAnalysisScheduler: SimilarAnalysisScheduler,
    private val authorizationJournal: MediaAuthorizationJournal,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val advancedVideos = AdvancedVideoLibrary(viewModelScope, repository)
    val advancedPhotos = AdvancedPhotoLibrary(viewModelScope, repository)
    val randomVideoFolder = RandomVideoFolderSession(viewModelScope)

    private companion object {
        const val PHOTO_DECK_LOAD_WINDOW = 420
        const val VIDEO_DECK_LOAD_WINDOW = 240
        const val PHOTO_DECK_REFILL_THRESHOLD = 120
        const val VIDEO_DECK_REFILL_THRESHOLD = 80
        const val HOME_PREVIEW_DECK_SIZE = 3
        const val MAX_MEDIA_AUTHORIZATION_BATCH = 100
    }
    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded = _settingsLoaded.asStateFlow()
    private val _organizerScopesReady = MutableStateFlow(false)
    val organizerScopesReady = _organizerScopesReady.asStateFlow()
    private val _startupMediaBootstrapPending = MutableStateFlow(false)
    val startupMediaBootstrapPending = _startupMediaBootstrapPending.asStateFlow()

    private val requestedPhotoFocusMode = MutableStateFlow<Boolean?>(null)
    private val requestedVideoChrome = MutableStateFlow<Boolean?>(null)
    private var photoFocusWrite: Job? = null
    private var videoChromeWrite: Job? = null

    val settings: StateFlow<AppSettings> = combine(
        settingsRepository.settings.onEach { _settingsLoaded.value = true },
        requestedPhotoFocusMode,
        requestedVideoChrome,
    ) { stored, focus, chrome ->
        stored.copy(
            photoFocusMode = focus ?: stored.photoFocusMode,
            videoChromeVisible = chrome ?: stored.videoChromeVisible,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val resumedQueryTime = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    private val mediaQueryTime = merge(observeMediaQueryTime(context), resumedQueryTime)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    val dashboard: StateFlow<DashboardStats> = mediaQueryTime.flatMapLatest { repository.observeDashboard(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardStats())

    val photoTypeStats: StateFlow<PhotoTypeStats> = repository.observePhotoTypeStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhotoTypeStats())

    val meScreenUiState: StateFlow<MeScreenUiState> = combine(dashboard, photoTypeStats) { dashboard, photoTypeStats ->
        MeScreenUiState(dashboard = dashboard, photoTypeStats = photoTypeStats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeScreenUiState())

    val recentPhotos = repository.observeRecentPhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun observeViewablePhoto(id: Long) = repository.observeViewablePhoto(id)

    val timelinePhotos = repository.observeTimelinePhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val timelineVideos = repository.observeTimelineVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val cleanedPhotoHistory = repository.observeCleanedPhotoHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todayInHistoryPhotos = mediaQueryTime.flatMapLatest { repository.observeTodayInHistory(now = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val todayInHistoryVideos = mediaQueryTime.flatMapLatest { repository.observeTodayInHistoryVideos(now = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentlyAddedPhotos = mediaQueryTime.flatMapLatest { repository.observeRecentlyAddedPhotos(now = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val photoFolders = repository.observePhotoFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val videoFolders = repository.observeVideoFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentVideos = repository.observeRecentVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favoritePhotos = repository.observeFavoritePhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favoriteVideos = repository.observeFavoriteVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val trashItems = repository.observeTrash()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val similarGroups = repository.observeSimilarGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val similarDetectionState: StateFlow<SimilarDetectionUiState> = repository.observeSimilarAnalysisTask()
        .map { it?.toSimilarDetectionUiState() ?: SimilarDetectionUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SimilarDetectionUiState())
    val similarPhotosUiState: StateFlow<SimilarPhotosUiState> = combine(similarGroups, similarDetectionState) { groups, detection ->
        SimilarPhotosUiState(groups = groups, detection = detection)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SimilarPhotosUiState())

    private val _editingSimilarGroup = MutableStateFlow(false)
    val editingSimilarGroup = _editingSimilarGroup.asStateFlow()

    private val _photoScope = MutableStateFlow(CleaningScope())
    val photoScope = _photoScope.asStateFlow()

    private val _videoScope = MutableStateFlow(CleaningScope())
    val videoScope = _videoScope.asStateFlow()

    private val _annualReport = MutableStateFlow<AnnualReport?>(null)
    val annualReport = _annualReport.asStateFlow()

    private val _achievements = MutableStateFlow<List<AchievementUi>>(emptyList())
    val achievements = _achievements.asStateFlow()

    private val _photoDeck = MutableStateFlow<List<PhotoEntity>>(emptyList())
    val photoDeck = _photoDeck.asStateFlow()

    private val _videoDeck = MutableStateFlow<List<VideoEntity>>(emptyList())
    val videoDeck = _videoDeck.asStateFlow()

    private val _photoDeckPreview = MutableStateFlow<List<PhotoEntity>>(emptyList())
    val photoDeckPreview = _photoDeckPreview.asStateFlow()

    private val _photoDayMemoryWindow = MutableStateFlow<List<PhotoEntity>>(emptyList())
    val photoDayMemoryWindow = _photoDayMemoryWindow.asStateFlow()

    private val _videoDeckPreview = MutableStateFlow<List<VideoEntity>>(emptyList())
    val videoDeckPreview = _videoDeckPreview.asStateFlow()

    private val _photoDeckPreparing = MutableStateFlow(false)
    val photoDeckPreparing = _photoDeckPreparing.asStateFlow()

    private val _photoDeckPreviewPreparing = MutableStateFlow(false)
    val photoDeckPreviewPreparing = _photoDeckPreviewPreparing.asStateFlow()

    private val _photoDeckPreviewReady = MutableStateFlow(false)
    val photoDeckPreviewReady = _photoDeckPreviewReady.asStateFlow()

    private val _photoUndoAnimation = MutableStateFlow<PhotoUndoAnimation?>(null)
    val photoUndoAnimation = _photoUndoAnimation.asStateFlow()

    private val _videoDeckPreparing = MutableStateFlow(false)
    val videoDeckPreparing = _videoDeckPreparing.asStateFlow()

    private val _videoDeckPreviewPreparing = MutableStateFlow(false)
    val videoDeckPreviewPreparing = _videoDeckPreviewPreparing.asStateFlow()

    private val _photoBatchSummary = MutableStateFlow(PhotoBatchSummary())
    val photoBatchSummary = _photoBatchSummary.asStateFlow()
    private val _photoActionsSaving = MutableStateFlow(0)
    val photoActionsSaving = _photoActionsSaving.asStateFlow()


    private val _videoSessionActionCount = MutableStateFlow(0)
    val videoSessionActionCount = _videoSessionActionCount.asStateFlow()

    private val _lastVideoAction = MutableStateFlow<SwipeAction?>(null)
    val lastVideoAction = _lastVideoAction.asStateFlow()

    private val _pendingVideoKeeps = MutableStateFlow<Map<Long, VideoEntity>>(emptyMap())
    val pendingVideoKeeps = _pendingVideoKeeps.asStateFlow()

    private val _message = MutableStateFlow<UiText?>(null)
    val message = _message.asStateFlow()
    private val _pendingMediaAuthorization = MutableStateFlow<PendingMediaAuthorization?>(null)
    val pendingMediaAuthorization = _pendingMediaAuthorization.asStateFlow()
    private val authorizationMutex = Mutex()
    private val authorizationReady = viewModelScope.async { recoverMediaAuthorization() }
    private val _mediaLibraryRefreshing = MutableStateFlow(false)
    val mediaLibraryRefreshing = _mediaLibraryRefreshing.asStateFlow()

    private val _validatedCatalogAccessKey = MutableStateFlow<String?>(null)
    val validatedCatalogAccessKey = _validatedCatalogAccessKey.asStateFlow()
    private var libraryRefreshJob: Job? = null
    private var libraryRefreshSequence = 0L
    private var videoCleaningSessionActive = false
    private var currentMediaAccessState: MediaAccessState? = null
    private var photoDeckRefilling = false
    private var videoDeckRefilling = false
    private var photoDeckLoadJob: Job? = null
    private var videoDeckLoadJob: Job? = null
    private var photoDeckPreviewLoadJob: Job? = null
    private var videoDeckPreviewLoadJob: Job? = null
    private val _photoDeckScope = MutableStateFlow<CleaningScope?>(null)
    private var photoDeckScope: CleaningScope?
        get() = _photoDeckScope.value
        set(value) { _photoDeckScope.value = value }
    private var photoDeckPreviewScope: CleaningScope? = null
    private var videoDeckPreviewScope: CleaningScope? = null
    private var photoDeckPreviewScopeLoaded = false
    private var videoDeckPreviewScopeLoaded = false
    private var photoCleaningSessionActive = false
    private var photoDateModeBeforeSession: String? = null
    private var photoDayMemoryWindowJob: Job? = null
    private var photoDeckGeneration = 0L
    private var videoDeckGeneration = 0L
    private var photoDeckPreviewGeneration = 0L
    private var videoDeckPreviewGeneration = 0L
    private var photoDayMemoryWindowGeneration = 0L
    private var lastGeneratedRandomSeed = 1L
    private val pendingPhotoActionIds = mutableSetOf<Long>()
    private val handledPhotoActionIds = mutableSetOf<Long>()
    private val photoSessionActions = ArrayDeque<PhotoSessionAction>()
    private val photoMutationMutex = Mutex()
    private var photoSessionGeneration = 0L
    private val handledVideoActionIds = mutableSetOf<Long>()
    private val videoKeepCommitIds = mutableSetOf<Long>()
    private val videoActionInFlightIds = mutableSetOf<Long>()
    private var viewedVideo: VideoEntity? = null
    private var videoSessionGeneration = 0L
    private var videoDateModeBeforeSession = "all"

    val photoDeckMatchesCurrentScope = combine(_photoScope, _photoDeckScope) { scope, deckScope ->
        samePhotoDeckScope(deckScope, scope)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        viewModelScope.launch {
            StartupTrace.asyncSection("kanleme.startup.viewmodelBootstrap") {
                val persisted = settingsRepository.loadStartupSettings()
                val photoScope = startupSeededScope(persisted.toPhotoCleaningScope())
                val videoScope = startupSeededScope(persisted.toVideoCleaningScope())
                settingsRepository.setStartupRandomSeeds(
                    photoSeed = photoScope.randomSeed.takeIf { photoScope.sortOrder == "random" },
                    videoSeed = videoScope.randomSeed.takeIf { videoScope.sortOrder == "random" },
                )
                _photoScope.value = photoScope
                _videoScope.value = videoScope
                _organizerScopesReady.value = true
                if (MediaAccessSnapshot.current(context).isFullVisualAccess) {
                    loadPhotoDeckPreview(photoScope)
                }
            }
        }
    }

    fun onMediaAccessReady(access: MediaAccessState) {
        resumedQueryTime.tryEmit(System.currentTimeMillis())
        val changed = currentMediaAccessState?.key != access.key
        currentMediaAccessState = access
        if (!access.isFullVisualAccess) {
            _validatedCatalogAccessKey.value = null
            invalidatePhotoDeckLoads()
            invalidateVideoDeckLoads()
            _photoDeck.value = emptyList()
            _photoDeckPreview.value = emptyList()
            _videoDeck.value = emptyList()
            _videoDeckPreview.value = emptyList()
            clearPhotoDayMemoryWindow()
        }
        if (!access.isGranted) {
            libraryRefreshSequence++
            libraryRefreshJob?.cancel()
            _mediaLibraryRefreshing.value = false
            _startupMediaBootstrapPending.value = false
            return
        }
        if (!changed && access.isFullVisualAccess && libraryRefreshJob?.isActive == true) return
        refreshLibrary(showMessage = false)
    }

    private fun resumeSimilarAnalysisIfEnabled(access: MediaAccessState) {
        viewModelScope.launch {
            if (!settingsRepository.settings.first().similarDetection) return@launch
            val task = runCatching {
                repository.prepareSimilarAnalysis(
                    accessKey = access.key,
                    limit = SimilarAnalysisContract.DEFAULT_LIMIT,
                    forceRestart = false,
                )
            }.getOrNull() ?: return@launch
            if (task.status != SimilarAnalysisTaskStatus.COMPLETED && task.status != SimilarAnalysisTaskStatus.CANCELLED) {
                similarAnalysisScheduler.enqueue(SimilarAnalysisWorkMode.AUTO)
            }
        }
    }

    fun refreshLibrary(showMessage: Boolean = true): Job {
        val access = MediaAccessSnapshot.current(context)
        currentMediaAccessState = access
        val sequence = ++libraryRefreshSequence
        libraryRefreshJob?.cancel()
        val bootstrap = _photoDeck.value.isEmpty() && _videoDeck.value.isEmpty() &&
            dashboard.value.photoCount == 0 && dashboard.value.videoCount == 0
        _startupMediaBootstrapPending.value = bootstrap
        _mediaLibraryRefreshing.value = true
        libraryRefreshJob = viewModelScope.launch {
            try {
                organizerScopesReady.first { it }
                val (photos, videos) = repository.refreshMediaLibrary(access.toSyncOptions())
                if (sequence != libraryRefreshSequence) return@launch
                val previewLostPhotos = dropUnavailableCachedMedia()
                if (sequence != libraryRefreshSequence) return@launch
                if (showMessage) _message.value = uiText(R.string.message_library_synced, photos, videos)
                if (photoCleaningSessionActive && _photoDeck.value.isEmpty()) {
                    invalidatePhotoDeckLoads()
                    _photoDeckPreview.value = emptyList()
                    requestPhotoDeckPreview(allowDuringSession = true)
                    loadPhotoDeck(_photoScope.value)
                } else if (!photoCleaningSessionActive && _photoDeck.value.isEmpty()) {
                    val reload = previewLostPhotos || (photos > 0 && _photoDeckPreview.value.isEmpty())
                    requestPhotoDeckPreview(reload = reload)
                }
                if (_videoDeck.value.isEmpty()) {
                    videoDeckPreviewScope = null
                    videoDeckPreviewScopeLoaded = false
                    if (videoCleaningSessionActive) loadVideoDeck(_videoScope.value)
                    else loadVideoDeckPreview(_videoScope.value)
                }
                _validatedCatalogAccessKey.value = access.key
                if (access.isGranted) resumeSimilarAnalysisIfEnabled(access)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _message.value = failure.message?.let(::dynamicUiText) ?: uiText(R.string.message_library_sync_failed)
            } finally {
                if (sequence == libraryRefreshSequence) {
                    _mediaLibraryRefreshing.value = false
                    _startupMediaBootstrapPending.value = false
                }
            }
        }
        return requireNotNull(libraryRefreshJob)
    }

    private suspend fun dropUnavailableCachedMedia(): Boolean {
        val cachedPhotos = (_photoDeck.value + _photoDeckPreview.value).map { it.id }.toSet()
        val cachedVideos = (_videoDeck.value + _videoDeckPreview.value).map { it.id }.toSet()
        if (cachedPhotos.isEmpty() && cachedVideos.isEmpty()) return false
        val (availablePhotos, availableVideos) = repository.visibleQueueIds(cachedPhotos.toList(), cachedVideos.toList())
        val unavailablePhotos = cachedPhotos - availablePhotos
        val unavailableVideos = cachedVideos - availableVideos
        _photoDeck.value = _photoDeck.value.filterNot { it.id in unavailablePhotos }
        val previousPreview = _photoDeckPreview.value
        _photoDeckPreview.value = previousPreview.filterNot { it.id in unavailablePhotos }
        _videoDeck.value = _videoDeck.value.filterNot { it.id in unavailableVideos }
        _videoDeckPreview.value = _videoDeckPreview.value.filterNot { it.id in unavailableVideos }
        return _photoDeckPreview.value.size < previousPreview.size
    }

    fun clearMessage() { _message.value = null }

    fun showMessage(message: UiText) {
        _message.value = message
    }

    fun showMessage(@StringRes messageId: Int, vararg args: Any) {
        showMessage(uiText(messageId, *args))
    }

    fun showMessage(message: String) {
        _message.value = dynamicUiText(message)
    }

    private suspend fun requestMediaAuthorization(
        kind: MediaOperationKind,
        isTrashed: Boolean,
        target: PendingMediaAuthorizationTarget,
    ) = submitMediaAuthorization {
        val uri = when (target) {
            is PendingMediaAuthorizationTarget.PhotoSystemTrash -> livePhoto(target.photo)?.identity?.uri
            is PendingMediaAuthorizationTarget.VideoSystemTrash -> liveVideo(target.video)?.identity?.uri
            is PendingMediaAuthorizationTarget.PhotoMove -> livePhoto(target.photo)?.identity?.uri
            is PendingMediaAuthorizationTarget.VideoMove -> liveVideo(target.video)?.identity?.uri
            is PendingMediaAuthorizationTarget.PhotoArchive -> livePhoto(target.photo)?.identity?.uri
            is PendingMediaAuthorizationTarget.VideoArchive -> liveVideo(target.video)?.identity?.uri
            is PendingMediaAuthorizationTarget.UndoPhotoArchive -> livePhoto(target.photo)?.identity?.uri
            else -> null
        }
        val result = if (uri == null) MediaAuthorizationResult.Failed("媒体文件已更改或当前权限无法访问")
            else repository.createMediaAuthorizationRequest(kind, listOf(uri), isTrashed)
        result to target
    }

    private suspend fun submitMediaAuthorization(
        prepare: suspend () -> Pair<MediaAuthorizationResult, PendingMediaAuthorizationTarget>?,
    ) {
        authorizationReady.await()
        if (!authorizationMutex.tryLock()) {
            _message.value = uiText(R.string.message_media_authorization_in_progress)
            return
        }
        var continuation: PendingMediaAuthorizationTarget? = null
        try {
            if (_pendingMediaAuthorization.value != null) {
                _message.value = uiText(R.string.message_media_authorization_in_progress)
                return
            }
            val (result, target) = prepare() ?: return
            when (result) {
                MediaAuthorizationResult.Completed -> {
                    if (completeMediaAuthorization(target, emptyList())) continuation = target
                }
                is MediaAuthorizationResult.NeedsUserConsent -> {
                    val request = result.request
                    val uris = request.uris.map { it.toString() }
                    check(authorizationJournal.reserve(request.operationId, target.toPayload(uris).encode())) {
                        "另一项媒体操作正在等待系统授权"
                    }
                    _pendingMediaAuthorization.value = PendingMediaAuthorization(request.operationId, request, target, uris)
                }
                is MediaAuthorizationResult.Cancelled -> _message.value = uiText(R.string.message_media_authorization_cancelled)
                is MediaAuthorizationResult.PartialFailure -> _message.value = uiText(R.string.message_media_authorization_partial)
                is MediaAuthorizationResult.Failed -> _message.value = dynamicUiText(result.reason)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            authorizationError(error)
        } finally {
            authorizationMutex.unlock()
        }
        continueMediaAuthorization(continuation)
    }

    suspend fun launchMediaAuthorization(
        operationId: String,
        isReady: () -> Boolean,
        launch: () -> Unit,
    ): Boolean = authorizationMutex.withLock {
        val pending = _pendingMediaAuthorization.value?.takeIf { it.operationId == operationId }
        pending?.request != null && authorizationJournal.launchWhenReady(operationId, isReady, launch)
    }

    fun onMediaAuthorizationResult(operationId: String, approved: Boolean) {
        viewModelScope.launch {
            var continuation: PendingMediaAuthorizationTarget? = null
            authorizationMutex.withLock {
                val pending = _pendingMediaAuthorization.value?.takeIf { it.operationId == operationId }
                    ?: return@withLock
                try {
                    if (approved) {
                        if (!pending.approved && !authorizationJournal.markApproved(operationId)) return@withLock
                        _pendingMediaAuthorization.value = pending.copy(approved = true)
                        if (completeMediaAuthorization(pending.target, pending.uris)) continuation = pending.target
                    } else {
                        if (pending.approved) return@withLock
                        resetAfterMediaAuthorizationCancelled(pending.target)
                        _message.value = uiText(R.string.message_media_authorization_cancelled)
                    }
                    clearMediaAuthorization(operationId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // The retained journal permits retry after a transient database or access failure.
                    _pendingMediaAuthorization.value = pending.copy(request = null, approved = approved)
                    authorizationError(error)
                }
            }
            continueMediaAuthorization(continuation)
        }
    }

    fun onMediaAuthorizationLaunchFailed(operationId: String) {
        viewModelScope.launch {
            authorizationMutex.withLock {
                val pending = _pendingMediaAuthorization.value?.takeIf { it.operationId == operationId }
                    ?: return@withLock
                resetAfterMediaAuthorizationCancelled(pending.target)
                clearMediaAuthorization(operationId)
                _message.value = uiText(R.string.message_media_authorization_failed)
            }
        }
    }

    private suspend fun clearMediaAuthorization(operationId: String) {
        authorizationJournal.clear(operationId)
        _pendingMediaAuthorization.value = null
    }

    private fun authorizationError(error: Exception) {
        _message.value = error.message?.let(::dynamicUiText) ?: uiText(R.string.message_media_authorization_failed)
    }

    private suspend fun livePhoto(photo: PhotoEntity) =
        repository.inspectMedia(photo.mediaIdentity, photo.displayName, photo.size)

    private suspend fun liveVideo(video: VideoEntity) =
        repository.inspectMedia(video.mediaIdentity, video.displayName, video.size)

    private suspend fun recoverMediaAuthorization() {
        try {
            val saved = authorizationJournal.current() ?: return
            val payload = runCatching { MediaAuthorizationPayload.decode(saved.payload) }.getOrElse {
                authorizationJournal.clear(saved.operationId)
                _message.value = uiText(R.string.message_media_authorization_failed)
                return
            }
            val target = if (saved.launched) restoreAuthorizationTarget(payload) else null
            if (target == null) {
                authorizationJournal.clear(saved.operationId)
                return
            }
            _pendingMediaAuthorization.value = PendingMediaAuthorization(
                operationId = saved.operationId, request = null, target = target, uris = payload.uris, approved = saved.approved,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            authorizationError(error)
        }
    }

    suspend fun reconcileMediaAuthorization(operationId: String) = authorizationMutex.withLock {
        val pending = _pendingMediaAuthorization.value?.takeIf { it.operationId == operationId && it.request == null }
            ?: return@withLock
        try {
            val applied = when (val target = pending.target) {
                is PendingMediaAuthorizationTarget.PhotoSystemTrash -> livePhoto(target.photo)?.trashed
                is PendingMediaAuthorizationTarget.VideoSystemTrash -> liveVideo(target.video)?.trashed
                is PendingMediaAuthorizationTarget.PhotoMove ->
                    livePhoto(target.photo)?.relativePath?.let { it == target.targetRelativePath }
                is PendingMediaAuthorizationTarget.VideoMove ->
                    liveVideo(target.video)?.relativePath?.let { it == target.targetRelativePath }
                is PendingMediaAuthorizationTarget.PhotoArchive ->
                    livePhoto(target.photo)?.relativePath?.let { it == target.targetRelativePath }
                is PendingMediaAuthorizationTarget.VideoArchive ->
                    liveVideo(target.video)?.relativePath?.let { it == target.targetRelativePath }
                is PendingMediaAuthorizationTarget.UndoPhotoArchive ->
                    livePhoto(target.photo)?.relativePath?.let { it == target.originalRelativePath }
                else -> true  // Repository revalidates restore, undo and deletion before committing.
            }
            if (applied == null) {
                if (MediaAccessSnapshot.current(context).isFullVisualAccess) clearMediaAuthorization(operationId)
                return@withLock
            }
            if (applied || pending.approved) {
                completeMediaAuthorization(pending.target, if (pending.approved) pending.uris else emptyList())
            }
            clearMediaAuthorization(operationId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            authorizationError(error)
            if (!pending.approved) clearMediaAuthorization(operationId)
        }
    }

    private fun PendingMediaAuthorizationTarget.toPayload(uris: List<String>): MediaAuthorizationPayload = when (this) {
        is PendingMediaAuthorizationTarget.RestoreTrash ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.Restore, ids, uris)
        is PendingMediaAuthorizationTarget.PermanentDelete ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.Delete, ids, uris)
        is PendingMediaAuthorizationTarget.PhotoSystemTrash ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.PhotoTrash, listOf(photo.id), uris)
        is PendingMediaAuthorizationTarget.VideoSystemTrash ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.VideoTrash, listOf(video.id), uris)
        is PendingMediaAuthorizationTarget.UndoOperation ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.Undo, listOf(operationId), uris, mediaType)
        is PendingMediaAuthorizationTarget.PhotoMove ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.PhotoMove, listOf(photo.id), uris, targetPath = targetRelativePath)
        is PendingMediaAuthorizationTarget.VideoMove ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.VideoMove, listOf(video.id), uris, targetPath = targetRelativePath)
        is PendingMediaAuthorizationTarget.PhotoArchive ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.PhotoArchive, listOf(photo.id), uris,
                targetPath = targetRelativePath, originalPath = originalRelativePath)
        is PendingMediaAuthorizationTarget.UndoPhotoArchive ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.UndoPhotoArchive, listOf(photo.id, operationId), uris,
                originalPath = originalRelativePath)
        is PendingMediaAuthorizationTarget.VideoArchive ->
            MediaAuthorizationPayload(MediaAuthorizationTargetType.VideoArchive, listOf(video.id), uris,
                targetPath = targetRelativePath, originalPath = originalRelativePath)
    }

    private suspend fun restoreAuthorizationTarget(payload: MediaAuthorizationPayload): PendingMediaAuthorizationTarget? =
        when (payload.type) {
            MediaAuthorizationTargetType.Restore -> PendingMediaAuthorizationTarget.RestoreTrash(
                payload.ids, repository.trashForMediaOperation(payload.ids),
            )
            MediaAuthorizationTargetType.Delete -> PendingMediaAuthorizationTarget.PermanentDelete(payload.ids)
            MediaAuthorizationTargetType.Undo ->
                PendingMediaAuthorizationTarget.UndoOperation(payload.ids.single(), payload.mediaType)
            MediaAuthorizationTargetType.PhotoTrash -> repository.photoForMediaOperation(payload.ids.single())?.let {
                PendingMediaAuthorizationTarget.PhotoSystemTrash(it, 0f, 0f, sessionGeneration = null)
            }
            MediaAuthorizationTargetType.VideoTrash -> repository.videoForMediaOperation(payload.ids.single())?.let {
                PendingMediaAuthorizationTarget.VideoSystemTrash(it)
            }
            MediaAuthorizationTargetType.PhotoMove -> repository.photoForMediaOperation(payload.ids.single())?.let {
                PendingMediaAuthorizationTarget.PhotoMove(it, requireNotNull(payload.targetPath))
            }
            MediaAuthorizationTargetType.VideoMove -> repository.videoForMediaOperation(payload.ids.single())?.let {
                PendingMediaAuthorizationTarget.VideoMove(it, requireNotNull(payload.targetPath))
            }
            MediaAuthorizationTargetType.PhotoArchive -> repository.photoForMediaOperation(payload.ids.single())?.let {
                PendingMediaAuthorizationTarget.PhotoArchive(it, requireNotNull(payload.targetPath), requireNotNull(payload.originalPath), null)
            }
            MediaAuthorizationTargetType.VideoArchive -> repository.videoForMediaOperation(payload.ids.single())?.let {
                PendingMediaAuthorizationTarget.VideoArchive(it, requireNotNull(payload.targetPath), requireNotNull(payload.originalPath))
            }
            MediaAuthorizationTargetType.UndoPhotoArchive -> repository.photoForMediaOperation(payload.ids.first())?.let {
                PendingMediaAuthorizationTarget.UndoPhotoArchive(it, payload.ids[1], requireNotNull(payload.originalPath))
            }
        }

    private fun continueMediaAuthorization(target: PendingMediaAuthorizationTarget?) {
        when (target) {
            is PendingMediaAuthorizationTarget.RestoreTrash ->
                if (target.remainingItems.isNotEmpty()) restoreTrashItems(target.remainingItems)
            is PendingMediaAuthorizationTarget.PermanentDelete ->
                if (target.remainingIds.isNotEmpty()) viewModelScope.launch { requestPermanentDeleteIds(target.remainingIds) }
            else -> Unit
        }
    }

    private suspend fun completeMediaAuthorization(
        target: PendingMediaAuthorizationTarget,
        approvedUris: List<String>,
    ): Boolean {
        when (target) {
            is PendingMediaAuthorizationTarget.RestoreTrash -> {
                val restored = repository.restoreTrashItemsAfterSystemAuthorization(target.ids)
                restoreTrashItemsToDeck(target.items.filter { it.id in restored })
                if (restored.size != target.ids.size) {
                    _message.value = uiText(R.string.message_media_authorization_partial)
                    return false
                }
                if (target.remainingItems.isEmpty()) {
                    _message.value = if (target.ids.size > 1) {
                        uiText(R.string.message_trash_all_restored)
                    } else {
                        uiText(R.string.message_restore_success)
                    }
                }
            }
            is PendingMediaAuthorizationTarget.PhotoSystemTrash -> {
                commitPhotoSystemTrash(target)
            }
            is PendingMediaAuthorizationTarget.VideoSystemTrash -> {
                persistVideoAction(target.video, SwipeAction.Delete) {
                    repository.handleVideoAction(target.video, SwipeAction.Delete, systemTrashAuthorized = true)
                }
            }
            is PendingMediaAuthorizationTarget.UndoOperation -> {
                photoMutationMutex.withLock {
                    val ok = repository.undoOperationAfterSystemAuthorization(target.operationId)
                    if (ok && restoreCommittedPhotoAction(target.operationId)) return@withLock
                    applyUndoLastActionResult(target.mediaType, ok)
                }
            }
            is PendingMediaAuthorizationTarget.PermanentDelete -> {
                val finalization = repository.finalizePermanentDelete(target.ids, approvedUris)
                when (finalization.result) {
                    MediaAuthorizationResult.Completed -> {
                        _message.value = if (finalization.deletedTrashIds.size > 1) {
                            uiText(R.string.message_trash_all_processed)
                        } else {
                            uiText(R.string.message_permanent_delete_success)
                        }
                    }
                    is MediaAuthorizationResult.PartialFailure -> {
                        _message.value = uiText(R.string.message_media_authorization_partial)
                        return false
                    }
                    is MediaAuthorizationResult.Failed -> {
                        _message.value = dynamicUiText(finalization.result.reason)
                    }
                    is MediaAuthorizationResult.NeedsUserConsent,
                    is MediaAuthorizationResult.Cancelled,
                    -> _message.value = uiText(R.string.message_media_authorization_failed)
                }
            }
            is PendingMediaAuthorizationTarget.PhotoMove -> {
                try {
                    val currentPhoto = target.advancedPhoto?.let { repository.prepareAdvancedPhotoAction(it) } ?: target.photo
                    val result = repository.movePhotoToFolder(currentPhoto, target.targetRelativePath, writeAuthorized = true)
                    if (!result.success) error(result.message)
                    target.advancedPhoto?.let { advanced ->
                        val fresh = repository.prepareAdvancedPhotoAction(advanced, requireUnchanged = false)
                        advancedPhotos.replacePhoto(advanced.uri, advanced.copy(
                            name = fresh.displayName,
                            folder = PhotoFolderKey(advanced.folder.volume, fresh.folderPath),
                            sizeBytes = fresh.size,
                            width = fresh.width,
                            height = fresh.height,
                            dateAddedMs = fresh.dateAdded * 1000L,
                            mimeType = fresh.mimeType,
                            dateModifiedMs = fresh.dateModified * 1000L,
                            isScreenshot = fresh.isScreenshot,
                            isSelfie = fresh.isSelfie,
                            isMotion = fresh.isMotionPhoto,
                            isGif = fresh.isGif,
                            isRaw = fresh.isRaw,
                            isLongImage = fresh.isLongImage,
                        ))
                    }
                    _message.value = dynamicUiText(result.message)
                } finally {
                    target.advancedPhoto?.let { advancedPhotos.finishAction(it.uri) }
                }
            }
            is PendingMediaAuthorizationTarget.VideoMove -> {
                try {
                    val currentVideo = target.advancedVideo?.let { repository.prepareAdvancedVideoAction(it) } ?: target.video
                    val result = repository.moveVideoToFolder(currentVideo, target.targetRelativePath, writeAuthorized = true)
                    if (!result.success) error(result.message)
                    target.advancedVideo?.let { advanced ->
                        val fresh = repository.prepareAdvancedVideoAction(advanced, requireUnchanged = false)
                        advancedVideos.replaceVideo(advanced.uri, advanced.copy(name = fresh.displayName,
                            folder = VideoFolderKey(advanced.folder.volume, fresh.folderPath),
                            sizeBytes = fresh.size, width = fresh.width, height = fresh.height,
                            durationMs = fresh.duration, mimeType = fresh.mimeType,
                            dateModifiedMs = fresh.dateModified * 1000L))
                    }
                    _message.value = dynamicUiText(result.message)
                } finally {
                    target.advancedVideo?.let { advancedVideos.finishAction(it.uri) }
                }
            }
            is PendingMediaAuthorizationTarget.PhotoArchive -> commitPhotoArchive(target)
            is PendingMediaAuthorizationTarget.VideoArchive -> commitVideoArchive(target)
            is PendingMediaAuthorizationTarget.UndoPhotoArchive -> photoMutationMutex.withLock {
                if (repository.prepareUndoOperation(operationId = target.operationId).operationId == null) return@withLock
                val result = repository.movePhotoToFolder(target.photo, target.originalRelativePath, writeAuthorized = true)
                check(result.success) { result.message }
                val ok = repository.undoOperation(target.operationId)
                if (ok && restoreCommittedPhotoAction(target.operationId)) return@withLock
                applyUndoLastActionResult("photo", ok)
            }
        }
        return true
    }

    private fun resetAfterMediaAuthorizationCancelled(target: PendingMediaAuthorizationTarget) {
        when (target) {
            is PendingMediaAuthorizationTarget.RestoreTrash -> Unit
            is PendingMediaAuthorizationTarget.PhotoSystemTrash -> {
                if (target.sessionGeneration != photoSessionGeneration) return
                _photoUndoAnimation.value = PhotoUndoAnimation(
                    mediaStoreId = target.photo.mediaStoreId,
                    action = SwipeAction.Delete,
                    fromX = target.exitTargetX,
                    fromY = target.exitTargetY,
                )
            }
            is PendingMediaAuthorizationTarget.VideoSystemTrash -> {
                invalidateVideoDeckLoads()
                loadVideoDeck()
            }
            is PendingMediaAuthorizationTarget.VideoMove -> {
                target.advancedVideo?.let { advancedVideos.finishAction(it.uri) }
            }
            is PendingMediaAuthorizationTarget.UndoOperation,
            is PendingMediaAuthorizationTarget.PermanentDelete -> Unit
            is PendingMediaAuthorizationTarget.PhotoMove -> target.advancedPhoto?.let { advancedPhotos.finishAction(it.uri) }
            is PendingMediaAuthorizationTarget.PhotoArchive,
            is PendingMediaAuthorizationTarget.UndoPhotoArchive,
            is PendingMediaAuthorizationTarget.VideoArchive,
            -> Unit
        }
    }

    private suspend fun commitPhotoSystemTrash(target: PendingMediaAuthorizationTarget.PhotoSystemTrash) {
        persistPhotoAction(
            target.photo, SwipeAction.Delete, target.exitTargetX, target.exitTargetY, target.sessionGeneration,
        ) {
            repository.handlePhotoAction(target.photo, SwipeAction.Delete, systemTrashAuthorized = true)
        }
        if (target.sessionGeneration == null) _message.value = dynamicUiText("已移入回收站")
    }

    private suspend fun commitPhotoArchive(target: PendingMediaAuthorizationTarget.PhotoArchive) {
        persistPhotoAction(
            target.photo, SwipeAction.Keep, 980f, 0f, target.sessionGeneration, target.originalRelativePath,
        ) {
            val result = repository.movePhotoToFolder(target.photo, target.targetRelativePath, writeAuthorized = true)
            check(result.success) { result.message }
            val operationId = try {
                repository.handlePhotoAction(target.photo, SwipeAction.Keep).also {
                    check(it > 0L) { "照片状态已改变，请重新选择" }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                runCatching {
                    repository.movePhotoToFolder(target.photo, target.originalRelativePath, writeAuthorized = true)
                }
                throw error
            }
            _message.value = dynamicUiText(result.message)
            operationId
        }
    }

    private suspend fun commitVideoArchive(target: PendingMediaAuthorizationTarget.VideoArchive) {
        persistVideoAction(target.video, SwipeAction.Keep) {
            val result = repository.moveVideoToFolder(target.video, target.targetRelativePath, writeAuthorized = true)
            check(result.success) { result.message }
            val operationId = try {
                repository.handleVideoAction(target.video, SwipeAction.Keep).also {
                    check(it > 0L) { "视频状态已改变，请重新选择" }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                runCatching {
                    repository.moveVideoToFolder(target.video, target.originalRelativePath, writeAuthorized = true)
                }
                throw error
            }
            _message.value = dynamicUiText(result.message)
            operationId
        }
    }

    private fun requestSystemTrashForPhoto(
        photo: PhotoEntity,
        exitTargetX: Float,
        exitTargetY: Float,
        generation: Long?,
    ) {
        viewModelScope.launch {
            requestMediaAuthorization(
                kind = MediaOperationKind.TRASH,
                isTrashed = true,
                target = PendingMediaAuthorizationTarget.PhotoSystemTrash(photo, exitTargetX, exitTargetY, generation),
            )
        }
    }

    private suspend fun requestSystemTrashForVideo(video: VideoEntity) {
        requestMediaAuthorization(
            kind = MediaOperationKind.TRASH,

            isTrashed = true,
            target = PendingMediaAuthorizationTarget.VideoSystemTrash(video),
        )
    }


    private fun nextRandomSeed(): Long {
        val mixed = (System.currentTimeMillis() * 1_000_003L) xor System.nanoTime() xor ((lastGeneratedRandomSeed + 0x6A09E667F3BCC909L) * 31L)
        val positive = (mixed and Long.MAX_VALUE).coerceAtLeast(2L)
        val next = if (positive == lastGeneratedRandomSeed) positive + 1L else positive
        lastGeneratedRandomSeed = next
        return next
    }

    private fun ensureRandomSeed(scope: CleaningScope): CleaningScope =
        if (scope.sortOrder == "random" && scope.randomSeed <= 1L) scope.copy(randomSeed = nextRandomSeed()) else scope

    private fun startupSeededScope(scope: CleaningScope): CleaningScope {
        val normalized = if (scope.sortOrder.isBlank()) scope.copy(sortOrder = "random") else scope
        return if (normalized.sortOrder == "random") {
            normalized.copy(randomSeed = nextRandomSeed())
        } else {
            normalized
        }
    }

    // Home preview must come from the same generated deck as the actual cleaning session,
    // otherwise random candidate-pool differences will make the preview jump on entry.
    private fun homePhotoPreviewLoadScope(scope: CleaningScope): CleaningScope =
        scope.copy(deckLoadWindow = PHOTO_DECK_LOAD_WINDOW)

    private fun homeVideoPreviewLoadScope(scope: CleaningScope): CleaningScope =
        scope.copy(deckLoadWindow = VIDEO_DECK_LOAD_WINDOW)

    private fun CleaningScope.deckScopeKey(): CleaningScope = copy(sessionTarget = 0, deckLoadWindow = 0)

    private fun samePhotoDeckScope(left: CleaningScope?, right: CleaningScope): Boolean =
        left?.deckScopeKey() == right.deckScopeKey()

    private fun nextPhotoDeckGeneration(): Long {
        photoDeckLoadJob?.cancel()
        photoDeckGeneration += 1L
        return photoDeckGeneration
    }

    private fun nextVideoDeckGeneration(): Long {
        videoDeckLoadJob?.cancel()
        videoDeckGeneration += 1L
        return videoDeckGeneration
    }

    private fun invalidatePhotoDeckLoads() {
        photoDeckLoadJob?.cancel()
        photoDeckGeneration += 1L
        photoDeckPreviewLoadJob?.cancel()
        photoDeckPreviewGeneration += 1L
        photoDeckScope = null
        photoDeckPreviewScope = null
        photoDeckPreviewScopeLoaded = false
        _photoDeckPreviewReady.value = false
        _photoDeckPreviewPreparing.value = false
    }

    private fun invalidateVideoDeckLoads() {
        videoDeckLoadJob?.cancel()
        videoDeckGeneration += 1L
        videoDeckPreviewLoadJob?.cancel()
        videoDeckPreviewGeneration += 1L
        videoDeckPreviewScope = null
        videoDeckPreviewScopeLoaded = false
        _videoDeckPreviewPreparing.value = false
    }

    private fun List<PhotoEntity>.withoutLocalPhotoExclusions(): List<PhotoEntity> =
        filterNot { it.id in pendingPhotoActionIds || it.id in handledPhotoActionIds }

    private fun List<VideoEntity>.withoutLocalVideoExclusions(): List<VideoEntity> =
        filterNot { it.id in handledVideoActionIds || it.id in videoKeepCommitIds }

    private fun mergeVisiblePhotoDeckWithLoaded(loaded: List<PhotoEntity>): List<PhotoEntity> {
        val currentVisible = _photoDeck.value.withoutLocalPhotoExclusions()
        return (currentVisible + loaded)
            .distinctBy { it.mediaStoreId }
            .take(PHOTO_DECK_LOAD_WINDOW)
    }

    private fun updatePhotoBatchSummary() {
        val committed = photoSessionActions.filter { it.scope != null }
        val deletions = committed.filter { it.action == SwipeAction.Delete }
        _photoBatchSummary.value = PhotoBatchSummary(
            total = committed.size,
            deleted = deletions.size,
            deletedBytes = deletions.sumOf { it.photo.size.coerceAtLeast(0L) },
        )
    }

    private fun clearPhotoActionHistory() {
        photoSessionGeneration += 1
        photoSessionActions.clear()
        updatePhotoBatchSummary()
        _photoUndoAnimation.value = null
    }

    private suspend fun restoreCommittedPhotoAction(operationId: Long): Boolean {
        val snapshot = photoSessionActions.firstOrNull { it.operationId == operationId } ?: return false
        photoSessionActions.remove(snapshot)
        updatePhotoBatchSummary()
        handledPhotoActionIds -= snapshot.photo.id
        val restored = repository.photoForMediaOperation(snapshot.photo.id)
        if (snapshot.scope != null && samePhotoDeckScope(snapshot.scope, _photoScope.value) &&
            restored != null && restored.accessVisible && restored.missingSince == null &&
            restored.processingStatus == ProcessingStatus.UNPROCESSED
        ) {
            invalidatePhotoDeckLoads()
            _photoDeck.value = (listOf(restored) + _photoDeck.value)
                .distinctBy { it.id }
                .take(PHOTO_DECK_LOAD_WINDOW)
            _photoUndoAnimation.value = PhotoUndoAnimation(
                mediaStoreId = snapshot.photo.mediaStoreId,
                action = snapshot.action,
                fromX = snapshot.exitTargetX,
                fromY = snapshot.exitTargetY,
            )
        }
        _message.value = uiText(R.string.message_photo_back_success)
        return true
    }

    private suspend fun persistPhotoAction(
        photo: PhotoEntity,
        action: SwipeAction,
        exitTargetX: Float,
        exitTargetY: Float,
        generation: Long?,
        originalRelativePath: String? = null,
        save: suspend () -> Long,
    ) {
        check(pendingPhotoActionIds.add(photo.id)) { "此照片正在处理中" }
        val savedScope = _photoScope.value.takeIf { generation != null && generation == photoSessionGeneration }
        if (savedScope != null) {
            _photoActionsSaving.value += 1
            _photoDeck.value = _photoDeck.value.filterNot { it.id == photo.id }
            if (_photoDeck.value.isEmpty()) _photoDeckPreparing.value = true
        }
        try {
            photoMutationMutex.withLock {
                val operationId = save()
                check(operationId > 0L) { "照片状态已改变，请刷新后重试" }
                handledPhotoActionIds += photo.id
                if (savedScope != null && generation == photoSessionGeneration || generation == null && photoCleaningSessionActive) {
                    photoSessionActions.addLast(PhotoSessionAction(
                        photo, action, operationId, exitTargetX, exitTargetY, savedScope, originalRelativePath,
                    ))
                    updatePhotoBatchSummary()
                }
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            invalidatePhotoDeckLoads()
            loadPhotoDeck(replaceWithEmpty = true)
            throw error
        } finally {
            pendingPhotoActionIds -= photo.id
            if (savedScope != null) _photoActionsSaving.value -= 1
        }
        _photoDeck.value = _photoDeck.value.withoutLocalPhotoExclusions()
        refillPhotoDeckIfNeeded()
    }

    fun finishPhotoCleaningSession() {
        photoCleaningSessionActive = false
        clearPhotoActionHistory()
        clearPhotoDayMemoryWindow()
        _photoDeck.value = _photoDeck.value.withoutLocalPhotoExclusions()

        val scope = _photoScope.value
        val homePreview = _photoDeck.value
            .distinctBy { it.mediaStoreId }
            .take(HOME_PREVIEW_DECK_SIZE)
        if (homePreview.isNotEmpty() && samePhotoDeckScope(photoDeckScope, scope)) {
            _photoDeckPreview.value = homePreview
            photoDeckPreviewScope = scope
            photoDeckPreviewScopeLoaded = true
            _photoDeckPreviewReady.value = true
        } else {
            if (!_photoDeckPreviewPreparing.value) reloadPhotoDeckPreview(scope)
        }
    }

    fun clearPhotoUndoAnimation(sequence: Long) {
        if (_photoUndoAnimation.value?.sequence == sequence) {
            _photoUndoAnimation.value = null
        }
    }

    fun loadPhotoDeck(scope: CleaningScope = _photoScope.value, replaceWithEmpty: Boolean = false) {
        val requestedScope = ensureRandomSeed(scope)
        _photoScope.value = requestedScope
        if (replaceWithEmpty && !samePhotoDeckScope(photoDeckScope, requestedScope)) {
            invalidatePhotoDeckLoads()
            _photoDeck.value = emptyList()
            _photoDeckPreview.value = emptyList()
        }
        val showPreparing = _photoDeck.value.isEmpty()
        if (showPreparing) _photoDeckPreparing.value = true
        val generation = nextPhotoDeckGeneration()
        photoDeckLoadJob = viewModelScope.launch {
            try {
                val loaded = StartupTrace.asyncSection("kanleme.photoDeck.query") {
                    repository.loadPhotoDeck(requestedScope.copy(deckLoadWindow = PHOTO_DECK_LOAD_WINDOW))
                }
                    .withoutLocalPhotoExclusions()
                    .distinctBy { it.mediaStoreId }
                if (generation == photoDeckGeneration) {
                    if (loaded.isNotEmpty() || _photoDeck.value.isEmpty() || replaceWithEmpty) {
                        _photoDeck.value = loaded
                        _photoDeckPreview.value = loaded.take(HOME_PREVIEW_DECK_SIZE)
                        photoDeckScope = requestedScope
                        photoDeckPreviewScope = requestedScope
                        photoDeckPreviewScopeLoaded = true
                        _photoDeckPreviewReady.value = true
                    }
                }
            } finally {
                if (showPreparing && generation == photoDeckGeneration) _photoDeckPreparing.value = false
            }
        }
    }

    fun loadPhotoDeckPreview(scope: CleaningScope = _photoScope.value) {
        requestPhotoDeckPreview(scope = scope)
    }

    fun reloadPhotoDeckPreview(scope: CleaningScope = _photoScope.value) {
        requestPhotoDeckPreview(scope, reload = true)
    }

    private fun requestPhotoDeckPreview(
        scope: CleaningScope = _photoScope.value,
        allowDuringSession: Boolean = false,
        reload: Boolean = false,
    ) {
        if (photoCleaningSessionActive && !allowDuringSession) return
        val requestedScope = ensureRandomSeed(scope.copy(sortOrder = if (scope.sortOrder.isBlank()) "random" else scope.sortOrder))
        if (_photoDeck.value.isNotEmpty() && samePhotoDeckScope(photoDeckScope, requestedScope)) {
            _photoDeckPreview.value = _photoDeck.value.take(HOME_PREVIEW_DECK_SIZE)
            photoDeckPreviewScope = requestedScope
            photoDeckPreviewScopeLoaded = true
            _photoDeckPreviewReady.value = true
            return
        }
        if (!samePhotoDeckScope(photoDeckPreviewScope, requestedScope)) {
            _photoDeckPreview.value = emptyList()
            photoDeckPreviewScopeLoaded = false
            _photoDeckPreviewReady.value = false
        }
        if (!reload && samePhotoDeckScope(photoDeckPreviewScope, requestedScope) &&
            (photoDeckPreviewScopeLoaded || _photoDeckPreviewPreparing.value)
        ) return
        _photoScope.value = requestedScope
        photoDeckPreviewScope = requestedScope
        photoDeckPreviewScopeLoaded = false
        _photoDeckPreviewReady.value = false
        _photoDeckPreviewPreparing.value = true
        photoDeckPreviewLoadJob?.cancel()
        val generation = ++photoDeckPreviewGeneration
        photoDeckPreviewLoadJob = viewModelScope.launch {
            try {
                val preview = StartupTrace.asyncSection("kanleme.photoPreview.query") {
                    val loadScope = homePhotoPreviewLoadScope(requestedScope)
                    val prefix = repository.loadPhotoDeck(loadScope, resultLimit = HOME_PREVIEW_DECK_SIZE)
                    val eligible = prefix.withoutLocalPhotoExclusions().distinctBy { it.mediaStoreId }
                    if (eligible.size == prefix.size) eligible else {
                        repository.loadPhotoDeck(loadScope).withoutLocalPhotoExclusions()
                            .distinctBy { it.mediaStoreId }.take(HOME_PREVIEW_DECK_SIZE)
                    }
                }
                if (generation == photoDeckPreviewGeneration) {
                    _photoDeckPreview.value = preview
                    photoDeckPreviewScopeLoaded = true
                    _photoDeckPreviewReady.value = true
                    if (
                        photoCleaningSessionActive &&
                        preview.isNotEmpty() &&
                        _photoDeck.value.isEmpty() &&
                        samePhotoDeckScope(_photoScope.value, requestedScope)
                    ) {
                        _photoDeck.value = preview
                        photoDeckScope = requestedScope
                        _photoDeckPreparing.value = false
                    }
                }
            } finally {
                if (generation == photoDeckPreviewGeneration) _photoDeckPreviewPreparing.value = false
            }
        }
    }

    fun ensurePhotoCleaningQueuePrepared(scope: CleaningScope = _photoScope.value) {
        val requestedScope = ensureRandomSeed(scope.copy(sortOrder = if (scope.sortOrder.isBlank()) "random" else scope.sortOrder))
        if (photoDeckLoadJob?.isActive == true) return
        if (_photoDeckPreparing.value) _photoDeckPreparing.value = false
        if (_photoDeck.value.isNotEmpty() && samePhotoDeckScope(photoDeckScope, requestedScope)) return
        loadPhotoDeck(requestedScope, replaceWithEmpty = !samePhotoDeckScope(photoDeckScope, requestedScope))
    }

    fun loadPhotoDayMemoryWindow(currentPhoto: PhotoEntity) {
        photoDayMemoryWindowJob?.cancel()
        _photoDayMemoryWindow.value = listOf(currentPhoto)
        val generation = ++photoDayMemoryWindowGeneration
        photoDayMemoryWindowJob = viewModelScope.launch {
            val photos = repository
                .loadPhotoMemoryWindow(currentPhoto = currentPhoto)
                .distinctBy { it.mediaStoreId }
            if (generation == photoDayMemoryWindowGeneration) {
                _photoDayMemoryWindow.value = photos.ifEmpty { listOf(currentPhoto) }
            }
        }
    }

    fun clearPhotoDayMemoryWindow() {
        photoDayMemoryWindowJob?.cancel()
        photoDayMemoryWindowGeneration += 1L
        _photoDayMemoryWindow.value = emptyList()
    }

    fun loadVideoDeck(scope: CleaningScope = _videoScope.value) {
        val requestedScope = ensureRandomSeed(scope)
        _videoScope.value = requestedScope
        val showPreparing = _videoDeck.value.isEmpty()
        if (showPreparing) _videoDeckPreparing.value = true
        val generation = nextVideoDeckGeneration()
        videoDeckLoadJob = viewModelScope.launch {
            try {
                val loaded = StartupTrace.asyncSection("kanleme.videoDeck.query") {
                    repository.loadVideoDeck(requestedScope.copy(deckLoadWindow = VIDEO_DECK_LOAD_WINDOW))
                }
                    .withoutLocalVideoExclusions()
                    .distinctBy { it.mediaStoreId }
                if (generation == videoDeckGeneration) {
                    _videoDeck.value = loaded
                    _videoDeckPreview.value = loaded.take(HOME_PREVIEW_DECK_SIZE)
                }
            } finally {
                if (showPreparing && generation == videoDeckGeneration) _videoDeckPreparing.value = false
            }
        }
    }

    fun loadVideoDeckPreview(scope: CleaningScope = _videoScope.value) {
        if (_videoDeck.value.isNotEmpty()) {
            _videoDeckPreview.value = _videoDeck.value.take(HOME_PREVIEW_DECK_SIZE)
            return
        }
        val requestedScope = ensureRandomSeed(scope.copy(sortOrder = if (scope.sortOrder.isBlank()) "random" else scope.sortOrder))
        if (videoDeckPreviewScope == requestedScope && (_videoDeckPreviewPreparing.value || videoDeckPreviewScopeLoaded)) {
            return
        }
        _videoScope.value = requestedScope
        videoDeckPreviewScope = requestedScope
        videoDeckPreviewScopeLoaded = false
        _videoDeckPreviewPreparing.value = true
        videoDeckPreviewLoadJob?.cancel()
        val generation = ++videoDeckPreviewGeneration
        videoDeckPreviewLoadJob = viewModelScope.launch {
            try {
                val preview = StartupTrace.asyncSection("kanleme.videoPreview.query") {
                    repository.loadVideoDeck(homeVideoPreviewLoadScope(requestedScope))
                }
                    .withoutLocalVideoExclusions()
                    .distinctBy { it.mediaStoreId }
                    .take(HOME_PREVIEW_DECK_SIZE)
                if (generation == videoDeckPreviewGeneration && _videoDeck.value.isEmpty()) {
                    _videoDeckPreview.value = preview
                    videoDeckPreviewScopeLoaded = true
                }
            } finally {
                if (generation == videoDeckPreviewGeneration) _videoDeckPreviewPreparing.value = false
            }
        }
    }

    fun ensurePhotoCleaningSession() {
        if (!photoCleaningSessionActive) startPhotoCleaningSession()
    }

    fun startPhotoCleaningSession() {
        if (!_organizerScopesReady.value) return
        val base = _photoScope.value
        if (!photoCleaningSessionActive) photoDateModeBeforeSession = base.dateMode
        photoCleaningSessionActive = true
        val session = ensureRandomSeed(base.copy(sortOrder = if (base.sortOrder.isBlank()) "random" else base.sortOrder))
        _photoScope.value = session
        clearPhotoActionHistory()
        _photoDeck.value = _photoDeck.value.withoutLocalPhotoExclusions()
        if (_photoDeck.value.isNotEmpty() && !samePhotoDeckScope(photoDeckScope, session)) {
            _photoDeck.value = emptyList()
            photoDeckScope = null
        }
        val previewForSession = _photoDeckPreview.value
            .withoutLocalPhotoExclusions()
            .distinctBy { it.mediaStoreId }
            .take(HOME_PREVIEW_DECK_SIZE)
        val promotedPreview = _photoDeck.value.isEmpty() &&
            previewForSession.isNotEmpty() &&
            samePhotoDeckScope(photoDeckPreviewScope, session) &&
            photoDeckPreviewScopeLoaded
        if (promotedPreview) {
            _photoDeck.value = previewForSession
            photoDeckScope = session
            _photoDeckPreparing.value = false
        }
        if (_photoDeck.value.isNotEmpty() && !promotedPreview) {
            _photoDeckPreparing.value = false
            return
        }
        val showPreparing = _photoDeck.value.isEmpty()
        if (showPreparing) _photoDeckPreparing.value = true
        requestPhotoDeckPreview(
            scope = session,
            allowDuringSession = true,
        )
        val generation = nextPhotoDeckGeneration()
        photoDeckLoadJob = viewModelScope.launch {
            try {
                val loaded = repository
                    .loadPhotoDeck(session.copy(deckLoadWindow = PHOTO_DECK_LOAD_WINDOW))
                    .withoutLocalPhotoExclusions()
                    .distinctBy { it.mediaStoreId }
                if (generation == photoDeckGeneration) {
                    val nextDeck = if (_photoDeck.value.isNotEmpty() && samePhotoDeckScope(photoDeckScope, session)) {
                        mergeVisiblePhotoDeckWithLoaded(loaded)
                    } else {
                        loaded
                    }
                    _photoDeck.value = nextDeck
                    _photoDeckPreview.value = nextDeck.take(HOME_PREVIEW_DECK_SIZE)
                    photoDeckScope = session
                    photoDeckPreviewScope = session
                    photoDeckPreviewScopeLoaded = true
                    _photoDeckPreviewReady.value = true
                }
            } finally {
                if (generation == photoDeckGeneration) _photoDeckPreparing.value = false
            }
        }
    }

    fun startVideoCleaningSession() {
        if (!_organizerScopesReady.value || videoCleaningSessionActive) return
        videoCleaningSessionActive = true
        videoSessionGeneration += 1
        viewedVideo = null
        val base = _videoScope.value
        videoDateModeBeforeSession = base.dateMode
        val session = ensureRandomSeed(base.copy(sortOrder = if (base.sortOrder.isBlank()) "random" else base.sortOrder))
        _videoScope.value = session
        _videoSessionActionCount.value = 0
        _lastVideoAction.value = null
        _pendingVideoKeeps.value = emptyMap()
        _videoDeck.value = _videoDeck.value.withoutLocalVideoExclusions()
        if (_videoDeck.value.isNotEmpty()) {
            _videoDeckPreparing.value = false
            return
        }
        _videoDeckPreparing.value = true
        val generation = nextVideoDeckGeneration()
        videoDeckLoadJob = viewModelScope.launch {
            try {
                val loaded = repository
                    .loadVideoDeck(session.copy(deckLoadWindow = VIDEO_DECK_LOAD_WINDOW))
                    .withoutLocalVideoExclusions()
                    .distinctBy { it.mediaStoreId }
                if (generation == videoDeckGeneration) {
                    _videoDeck.value = loaded
                    _videoDeckPreview.value = loaded.take(HOME_PREVIEW_DECK_SIZE)
                }
            } finally {
                if (generation == videoDeckGeneration) _videoDeckPreparing.value = false
            }
        }
    }


    fun reshufflePhotoCleaningSession() {
        val session = _photoScope.value.copy(sortOrder = "random", randomSeed = nextRandomSeed())
        _photoScope.value = session
        _photoDeckPreparing.value = true
        _photoDeck.value = emptyList()
        photoDeckScope = null
        val generation = nextPhotoDeckGeneration()
        photoDeckLoadJob = viewModelScope.launch {
            settingsRepository.setPhotoSortOrderWithSeed("random", session.randomSeed)
            try {
                val loaded = repository
                    .loadPhotoDeck(session.copy(deckLoadWindow = PHOTO_DECK_LOAD_WINDOW))
                    .withoutLocalPhotoExclusions()
                    .distinctBy { it.mediaStoreId }
                if (generation == photoDeckGeneration) {
                    _photoDeck.value = loaded
                    _photoDeckPreview.value = loaded.take(HOME_PREVIEW_DECK_SIZE)
                    photoDeckScope = session
                    photoDeckPreviewScope = session
                    photoDeckPreviewScopeLoaded = true
                    _photoDeckPreviewReady.value = true
                }
            } finally {
                if (generation == photoDeckGeneration) _photoDeckPreparing.value = false
            }
        }
    }

    fun reshuffleVideoCleaningSession() {
        val session = _videoScope.value.copy(sortOrder = "random", randomSeed = nextRandomSeed())
        _videoScope.value = session
        _videoDeckPreparing.value = true
        viewedVideo = null
        _videoDeck.value = emptyList()
        val generation = nextVideoDeckGeneration()
        videoDeckLoadJob = viewModelScope.launch {
            settingsRepository.setVideoSortOrderWithSeed("random", session.randomSeed)
            try {
                val loaded = repository
                    .loadVideoDeck(session.copy(deckLoadWindow = VIDEO_DECK_LOAD_WINDOW))
                    .withoutLocalVideoExclusions()
                    .distinctBy { it.mediaStoreId }
                if (generation == videoDeckGeneration) _videoDeck.value = loaded
            } finally {
                if (generation == videoDeckGeneration) _videoDeckPreparing.value = false
            }
        }
    }

    private suspend fun refillPhotoDeckIfNeeded(force: Boolean = false) {
        if (!force && _photoDeck.value.size > PHOTO_DECK_REFILL_THRESHOLD) return
        if (photoDeckRefilling) return
        val generation = photoDeckGeneration
        val showPreparing = _photoDeck.value.isEmpty()
        if (showPreparing) _photoDeckPreparing.value = true
        photoDeckRefilling = true
        try {
            val fresh = repository.loadPhotoDeck(_photoScope.value.copy(deckLoadWindow = PHOTO_DECK_LOAD_WINDOW))
            if (generation != photoDeckGeneration) return
            val merged = (_photoDeck.value + fresh)
                .withoutLocalPhotoExclusions()
                .distinctBy { it.mediaStoreId }
                .take(PHOTO_DECK_LOAD_WINDOW)
            if (generation == photoDeckGeneration) {
                _photoDeck.value = merged
                photoDeckScope = _photoScope.value
            }
        } finally {
            photoDeckRefilling = false
            if (showPreparing && generation == photoDeckGeneration) _photoDeckPreparing.value = false
        }
    }

    private suspend fun refillVideoDeckIfNeeded(force: Boolean = false) {
        if (!force && _videoDeck.value.size > VIDEO_DECK_REFILL_THRESHOLD) return
        if (videoDeckRefilling) return
        val generation = videoDeckGeneration
        videoDeckRefilling = true
        try {
            val fresh = repository.loadVideoDeck(_videoScope.value.copy(deckLoadWindow = VIDEO_DECK_LOAD_WINDOW))
            if (generation != videoDeckGeneration) return
            val merged = (_videoDeck.value + fresh)
                .withoutLocalVideoExclusions()
                .distinctBy { it.mediaStoreId }
                .take(VIDEO_DECK_LOAD_WINDOW)
            if (generation == videoDeckGeneration) _videoDeck.value = merged
        } finally {
            videoDeckRefilling = false
        }
    }

    private fun preparePhotoPreview(scope: CleaningScope) {
        invalidatePhotoDeckLoads()
        _photoDeck.value = emptyList()
        _photoDeckPreview.value = emptyList()
        _photoDeckPreparing.value = false
        _photoScope.value = scope
        loadPhotoDeckPreview(scope)
    }

    private fun prepareVideoPreview(scope: CleaningScope) {
        invalidateVideoDeckLoads()
        _videoDeck.value = emptyList()
        _videoDeckPreview.value = emptyList()
        _videoDeckPreparing.value = false
        _videoScope.value = scope
        loadVideoDeckPreview(scope)
    }

    fun setHomeMediaTab(tab: String) = viewModelScope.launch {
        settingsRepository.setHomeMediaTab(tab)
    }

    fun setPhotoTypeFilter(type: String) = viewModelScope.launch {
        settingsRepository.setPhotoMediaType(type)
        loadPhotoDeck(_photoScope.value.copy(mediaType = type), replaceWithEmpty = true)
    }

    fun setPhotoTypePreview(type: String) = viewModelScope.launch {
        settingsRepository.setPhotoMediaType(type)
        preparePhotoPreview(_photoScope.value.copy(mediaType = type))
    }

    fun setPhotoDateMode(mode: String) = viewModelScope.launch {
        settingsRepository.setPhotoDateMode(mode)
        loadPhotoDeck(_photoScope.value.copy(dateMode = mode, todayInHistory = mode == "today_history"), replaceWithEmpty = true)
    }

    fun setPhotoDateModePreview(mode: String) = viewModelScope.launch {
        preparePhotoPreview(_photoScope.value.copy(dateMode = mode, todayInHistory = mode == "today_history"))
    }

    fun setPhotoSessionDateMode(mode: String) {
        loadPhotoDeck(_photoScope.value.copy(dateMode = mode, todayInHistory = mode == "today_history"), replaceWithEmpty = true)
    }

    fun resetPhotoSessionDateMode() {
        val currentScope = _photoScope.value
        val dateMode = photoDateModeBeforeSession ?: settings.value.photoDateMode
        val nextScope = currentScope.copy(dateMode = dateMode, todayInHistory = dateMode == "today_history")
        if (currentScope != nextScope) {
            invalidatePhotoDeckLoads()
            _photoDeck.value = emptyList()
            _photoDeckPreview.value = emptyList()
            _photoDeckPreparing.value = false
            _photoScope.value = nextScope
        }
    }

    fun setVideoDateMode(mode: String) = viewModelScope.launch {
        settingsRepository.setVideoDateMode(mode)
        loadVideoDeck(_videoScope.value.copy(dateMode = mode, todayInHistory = mode == "today_history"))
    }

    fun setVideoDateModePreview(mode: String) = viewModelScope.launch {
        prepareVideoPreview(_videoScope.value.copy(dateMode = mode, todayInHistory = mode == "today_history"))
    }

    fun setVideoSessionDateMode(mode: String) {
        loadVideoDeck(_videoScope.value.copy(dateMode = mode, todayInHistory = mode == "today_history"))
    }

    fun setPhotoFolder(path: String?) = viewModelScope.launch {
        settingsRepository.setPhotoFolderPath(path)
        loadPhotoDeck(_photoScope.value.copy(folderPaths = path?.let { setOf(it) } ?: emptySet()), replaceWithEmpty = true)
    }

    fun setPhotoFolderPreview(path: String?) = viewModelScope.launch {
        settingsRepository.setPhotoFolderPath(path)
        preparePhotoPreview(_photoScope.value.copy(folderPaths = path?.let { setOf(it) } ?: emptySet()))
    }

    fun togglePhotoRandom() = viewModelScope.launch {
        val next = if (_photoScope.value.sortOrder == "random") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _photoScope.value.randomSeed
        settingsRepository.setPhotoSortOrderWithSeed(next, seed)
        loadPhotoDeck(_photoScope.value.copy(sortOrder = next, randomSeed = seed), replaceWithEmpty = true)
    }

    fun togglePhotoRandomPreview() = viewModelScope.launch {
        val next = if (_photoScope.value.sortOrder == "random") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _photoScope.value.randomSeed
        settingsRepository.setPhotoSortOrderWithSeed(next, seed)
        preparePhotoPreview(_photoScope.value.copy(sortOrder = next, randomSeed = seed))
    }

    fun setPhotoSortOrder(order: String) = viewModelScope.launch {
        val next = if (order == "newest") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _photoScope.value.randomSeed
        settingsRepository.setPhotoSortOrderWithSeed(next, seed)
        loadPhotoDeck(_photoScope.value.copy(sortOrder = next, randomSeed = seed), replaceWithEmpty = true)
    }

    fun setPhotoSortOrderPreview(order: String) = viewModelScope.launch {
        val next = if (order == "newest") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _photoScope.value.randomSeed
        settingsRepository.setPhotoSortOrderWithSeed(next, seed)
        preparePhotoPreview(_photoScope.value.copy(sortOrder = next, randomSeed = seed))
    }

    fun cyclePhotoBatchSize() = viewModelScope.launch {
        val next = nextBatchSize(settings.value.photoBatchSize)
        settingsRepository.setPhotoBatchSize(next)
        _photoScope.value = _photoScope.value.copy(sessionTarget = next)
    }

    fun setPhotoBatchSize(size: Int) = viewModelScope.launch {
        val next = size.coerceIn(1, 100)
        settingsRepository.setPhotoBatchSize(next)
        _photoScope.value = _photoScope.value.copy(sessionTarget = next)
    }

    fun setVideoFolder(path: String?) = viewModelScope.launch {
        settingsRepository.setVideoFolderPath(path)
        loadVideoDeck(_videoScope.value.copy(folderPaths = path?.let { setOf(it) } ?: emptySet()))
    }

    fun setVideoFolderPreview(path: String?) = viewModelScope.launch {
        settingsRepository.setVideoFolderPath(path)
        prepareVideoPreview(_videoScope.value.copy(folderPaths = path?.let { setOf(it) } ?: emptySet()))
    }

    fun toggleVideoRandom() = viewModelScope.launch {
        val next = if (_videoScope.value.sortOrder == "random") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _videoScope.value.randomSeed
        settingsRepository.setVideoSortOrderWithSeed(next, seed)
        loadVideoDeck(_videoScope.value.copy(sortOrder = next, randomSeed = seed))
    }

    fun toggleVideoRandomPreview() = viewModelScope.launch {
        val next = if (_videoScope.value.sortOrder == "random") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _videoScope.value.randomSeed
        settingsRepository.setVideoSortOrderWithSeed(next, seed)
        prepareVideoPreview(_videoScope.value.copy(sortOrder = next, randomSeed = seed))
    }

    fun setVideoSortOrder(order: String) = viewModelScope.launch {
        val next = if (order == "newest") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _videoScope.value.randomSeed
        settingsRepository.setVideoSortOrderWithSeed(next, seed)
        loadVideoDeck(_videoScope.value.copy(sortOrder = next, randomSeed = seed))
    }

    fun setVideoSortOrderPreview(order: String) = viewModelScope.launch {
        val next = if (order == "newest") "newest" else "random"
        val seed = if (next == "random") nextRandomSeed() else _videoScope.value.randomSeed
        settingsRepository.setVideoSortOrderWithSeed(next, seed)
        prepareVideoPreview(_videoScope.value.copy(sortOrder = next, randomSeed = seed))
    }

    fun cycleVideoBatchSize() = viewModelScope.launch {
        val next = nextBatchSize(settings.value.videoBatchSize)
        settingsRepository.setVideoBatchSize(next)
        _videoScope.value = _videoScope.value.copy(sessionTarget = next)
    }

    fun setVideoBatchSize(size: Int) = viewModelScope.launch {
        val next = size.coerceIn(1, 100)
        settingsRepository.setVideoBatchSize(next)
        _videoScope.value = _videoScope.value.copy(sessionTarget = next)
    }

    fun onPhotoAction(photo: PhotoEntity, action: SwipeAction) {
        val exitTargetX = when (action) {
            SwipeAction.Keep -> 980f
            else -> 0f
        }
        val exitTargetY = when (action) {
            SwipeAction.Delete -> -1260f
            SwipeAction.Favorite -> 1260f
            SwipeAction.Keep -> 0f
        }
        onPhotoAction(photo, action, exitTargetX, exitTargetY)
    }

    fun onPhotoAction(photo: PhotoEntity, action: SwipeAction, exitTargetX: Float, exitTargetY: Float) {
        val generation = photoSessionGeneration.takeIf { photoCleaningSessionActive && _photoDeck.value.any { it.id == photo.id } }
        if (photo.id in pendingPhotoActionIds || generation != null && photo.id in handledPhotoActionIds) return
        if (action == SwipeAction.Delete && settings.value.deleteMode == DeleteMode.SYSTEM_TRASH) {
            requestSystemTrashForPhoto(photo, exitTargetX, exitTargetY, generation)
            return
        }
        viewModelScope.launch {
            try {
                persistPhotoAction(photo, action, exitTargetX, exitTargetY, generation) {
                    repository.handlePhotoAction(photo, action, appTrashOnly = true)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                authorizationError(error)
            }
        }
    }

    fun markPhotoForTrashOutsideCleaning(photo: PhotoEntity) {
        if (settings.value.deleteMode == DeleteMode.SYSTEM_TRASH) {
            requestSystemTrashForPhoto(photo, 0f, -920f, generation = null)
            return
        }
        viewModelScope.launch {
            try {
                persistPhotoAction(photo, SwipeAction.Delete, 0f, -920f, generation = null) {
                    repository.handlePhotoAction(photo, SwipeAction.Delete, appTrashOnly = true)
                }
                _message.value = dynamicUiText("已加入待删区")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                authorizationError(error)
            }
        }
    }

    fun onVideoAction(video: VideoEntity, action: SwipeAction) = viewModelScope.launch {
        if (video.id in videoActionInFlightIds || video.id in handledVideoActionIds) return@launch
        if (action == SwipeAction.Delete && settings.value.deleteMode == DeleteMode.SYSTEM_TRASH) {
            requestSystemTrashForVideo(video)
            return@launch
        }
        try {
            persistVideoAction(video, action) {
                repository.handleVideoAction(video, action, appTrashOnly = true)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _message.value = error.message?.let(::dynamicUiText) ?: uiText(R.string.message_video_action_failed)
        }
    }

    private suspend fun persistVideoAction(video: VideoEntity, action: SwipeAction, save: suspend () -> Long) {
        check(videoActionInFlightIds.add(video.id)) { "此视频正在处理中" }
        val generation = videoSessionGeneration
        invalidateVideoDeckLoads()
        try {
            check(save() > 0L) { "视频状态已改变，请刷新后重试" }
            handledVideoActionIds += video.id
            val wasPending = video.id in _pendingVideoKeeps.value
            _pendingVideoKeeps.value = _pendingVideoKeeps.value - video.id
            _videoDeck.value = _videoDeck.value.filterNot { it.id == video.id }
            _videoDeckPreview.value = _videoDeckPreview.value.filterNot { it.id == video.id }
            if (videoCleaningSessionActive && videoSessionGeneration == generation) {
                if (!wasPending) _videoSessionActionCount.value += 1
                _lastVideoAction.value = action
            }
        } finally {
            videoActionInFlightIds -= video.id
        }
        refillVideoDeckIfNeeded()
    }

    fun setViewedVideo(video: VideoEntity?) {
        if (videoCleaningSessionActive) viewedVideo = video
    }

    fun markVideoPendingKeep(video: VideoEntity) {
        if (!videoCleaningSessionActive || video.processingStatus != ProcessingStatus.UNPROCESSED ||
            video.id in _pendingVideoKeeps.value || video.id in videoActionInFlightIds ||
            video.id in handledVideoActionIds || _videoDeck.value.none { it.id == video.id }
        ) return
        _pendingVideoKeeps.value = _pendingVideoKeeps.value + (video.id to video)
        _videoSessionActionCount.value += 1
        _lastVideoAction.value = SwipeAction.Keep
    }

    fun undoPendingVideoKeep(videoId: Long) {
        if (videoId !in _pendingVideoKeeps.value) return
        _pendingVideoKeeps.value = _pendingVideoKeeps.value - videoId
        _videoSessionActionCount.value = (_videoSessionActionCount.value - 1).coerceAtLeast(0)
    }

    fun finishVideoCleaningSession() {
        if (!videoCleaningSessionActive) return
        viewedVideo?.let(::markVideoPendingKeep)
        viewedVideo = null
        videoCleaningSessionActive = false
        val pending = _pendingVideoKeeps.value
        _pendingVideoKeeps.value = emptyMap()
        videoKeepCommitIds += pending.keys
        invalidateVideoDeckLoads()
        _videoDeck.value = emptyList()
        _videoDeckPreview.value = emptyList()
        val previousDate = videoDateModeBeforeSession
        _videoScope.value = _videoScope.value.copy(dateMode = previousDate, todayInHistory = previousDate == "today_history")
        viewModelScope.launch {
            try {
                if (pending.isNotEmpty()) handledVideoActionIds += repository.commitVideoKeeps(pending.values)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _message.value = error.message?.let(::dynamicUiText) ?: uiText(R.string.message_video_action_failed)
            } finally {
                videoKeepCommitIds.removeAll(pending.keys)
            }
            if (videoCleaningSessionActive) loadVideoDeck() else loadVideoDeckPreview()
        }
    }

    fun undoVideoCleaningAction(): Long? {
        _pendingVideoKeeps.value.keys.lastOrNull()?.let { videoId ->
            undoPendingVideoKeep(videoId)
            _message.value = uiText(R.string.message_back_to_previous_video)
            return videoId
        }
        undoLastAction("video")
        return null
    }

    fun movePhotoToFolder(photo: PhotoEntity, relativePath: String) = viewModelScope.launch {
        requestMediaAuthorization(
            kind = MediaOperationKind.WRITE,

            isTrashed = false,
            target = PendingMediaAuthorizationTarget.PhotoMove(photo, relativePath),
        )
    }

    fun moveVideoToFolder(video: VideoEntity, relativePath: String) = viewModelScope.launch {
        requestMediaAuthorization(
            kind = MediaOperationKind.WRITE,

            isTrashed = false,
            target = PendingMediaAuthorizationTarget.VideoMove(video, relativePath),
        )
    }

    fun deleteAdvancedVideo(video: AdvancedVideo) = viewModelScope.launch {
        if (!advancedVideos.beginAction(video.uri)) return@launch
        try {
            val entity = repository.prepareAdvancedVideoAction(video)
            check(repository.handleVideoAction(entity, SwipeAction.Delete, appTrashOnly = true) > 0L) {
                "视频未能移入回收站，请重新扫描后重试"
            }
            handledVideoActionIds += entity.id
            invalidateVideoDeckLoads()
            _videoDeck.value = _videoDeck.value.filterNot { it.mediaStoreId == entity.mediaStoreId }
            _videoDeckPreview.value = _videoDeckPreview.value.filterNot { it.mediaStoreId == entity.mediaStoreId }
            advancedVideos.removeVideo(video.uri)
            _message.value = uiText(R.string.advanced_delete_success)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _message.value = error.message?.let(::dynamicUiText) ?: uiText(R.string.advanced_action_error)
        } finally { advancedVideos.finishAction(video.uri) }
    }

    fun moveAdvancedVideo(video: AdvancedVideo, relativePath: String) = viewModelScope.launch {
        val path = normalizeAdvancedVideoMovePath(relativePath)
        if (path == null || path == video.folder.relativePath) {
            _message.value = uiText(R.string.advanced_move_invalid)
            return@launch
        }
        if (_pendingMediaAuthorization.value != null) {
            _message.value = uiText(R.string.message_media_authorization_in_progress)
            return@launch
        }
        if (!advancedVideos.beginAction(video.uri)) return@launch
        try {
            val entity = repository.prepareAdvancedVideoAction(video)
            val target = PendingMediaAuthorizationTarget.VideoMove(entity, path, video)
            requestMediaAuthorization(MediaOperationKind.WRITE, false, target)
            if (_pendingMediaAuthorization.value?.target != target) advancedVideos.finishAction(video.uri)
        } catch (cancelled: CancellationException) {
            advancedVideos.finishAction(video.uri)
            throw cancelled
        } catch (error: Exception) {
            advancedVideos.finishAction(video.uri)
            _message.value = error.message?.let(::dynamicUiText) ?: uiText(R.string.advanced_action_error)
        }
    }

    fun archivePhotoToFolder(photo: PhotoEntity, relativePath: String) = viewModelScope.launch {
        if (!settings.value.autoMoveOnKeepFavorite) return@launch
        requestMediaAuthorization(
            kind = MediaOperationKind.WRITE,

            isTrashed = false,
            target = PendingMediaAuthorizationTarget.PhotoArchive(
                photo = photo,
                targetRelativePath = relativePath,
                originalRelativePath = photo.relativePath ?: photo.folderPath,
                sessionGeneration = photoSessionGeneration,
            ),
        )
    }

    fun archiveVideoToFolder(video: VideoEntity, relativePath: String) = viewModelScope.launch {
        if (!settings.value.autoMoveOnKeepFavorite) return@launch
        requestMediaAuthorization(
            kind = MediaOperationKind.WRITE,

            isTrashed = false,
            target = PendingMediaAuthorizationTarget.VideoArchive(
                video = video,
                targetRelativePath = relativePath,
                originalRelativePath = video.folderPath,
            ),
        )
    }

    fun similarGroupPhotos(groupId: String, limit: Int = -1) = repository.observeSimilarGroupPhotos(groupId, limit)

    fun chooseSimilarGroupKeeper(groupId: String, photoId: Long) = editSimilarGroup {
        if (!repository.setSimilarGroupKeeper(groupId, photoId)) {
            _message.value = uiText(R.string.similar_group_changed)
        }
    }

    fun trashSimilarGroupPhotos(groupId: String, keeperId: Long, photoIds: Set<Long>) = editSimilarGroup {
        val moved = repository.trashSimilarGroupPhotos(groupId, keeperId, photoIds)
        if (moved == null) {
            _message.value = uiText(R.string.similar_group_changed)
        } else {
            handledPhotoActionIds += moved
            _photoDeck.value = _photoDeck.value.filterNot { it.id in moved }
            val previousPreview = _photoDeckPreview.value
            _photoDeckPreview.value = previousPreview.filterNot { it.id in moved }
            if (previousPreview.size != _photoDeckPreview.value.size) reloadPhotoDeckPreview()
            _message.value = uiText(R.string.similar_trash_done, moved.size)
        }
    }

    private fun editSimilarGroup(action: suspend () -> Unit) {
        if (_editingSimilarGroup.value) return
        _editingSimilarGroup.value = true
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _message.value = uiText(R.string.similar_edit_failed)
            } finally {
                _editingSimilarGroup.value = false
            }
        }
    }

    fun seedSimilarGroups(limit: Int = 3600) {
        if (similarDetectionState.value.running) {
            _message.value = uiText(R.string.message_similar_detection_background)
            return
        }
        viewModelScope.launch {
            val accessKey = currentMediaAccessState?.key
            if (accessKey == null) {
                _message.value = uiText(R.string.message_media_permission_required)
                return@launch
            }
            if (dashboard.value.photoCount == 0) {
                runCatching { repository.refreshMediaLibrary(currentMediaAccessState.toSyncOptions()) }
            }
            val task = prepareSimilarAnalysis(accessKey, limit, forceRestart = true) ?: return@launch
            similarAnalysisScheduler.enqueue(SimilarAnalysisWorkMode.MANUAL)
            if (task.status == SimilarAnalysisTaskStatus.COMPLETED) {
                _message.value = uiText(R.string.message_similar_detection_background)
            }
        }
    }

    fun continueSimilarDetection() {
        val nextLimit = when {
            dashboard.value.photoCount > 0 -> dashboard.value.photoCount.coerceAtMost(8000)
            else -> 4800
        }
        if (similarDetectionState.value.running) {
            _message.value = uiText(R.string.message_similar_detection_background)
            return
        }
        viewModelScope.launch {
            val accessKey = currentMediaAccessState?.key
            if (accessKey == null) {
                _message.value = uiText(R.string.message_media_permission_required)
                return@launch
            }
            prepareSimilarAnalysis(
                accessKey = accessKey,
                limit = nextLimit,
                forceRestart = similarDetectionState.value.progress >= 1f,
            ) ?: return@launch
            similarAnalysisScheduler.enqueue(SimilarAnalysisWorkMode.MANUAL)
        }
    }

    private suspend fun prepareSimilarAnalysis(
        accessKey: String,
        limit: Int,
        forceRestart: Boolean,
    ): SimilarAnalysisTaskEntity? {
        return runCatching {
            repository.prepareSimilarAnalysis(
                accessKey = accessKey,
                limit = limit.coerceIn(2, SimilarAnalysisContract.DEFAULT_LIMIT * 3),
                forceRestart = forceRestart,
            )
        }.getOrElse { throwable ->
            _message.value = throwable.message?.let(::dynamicUiText) ?: uiText(R.string.message_similar_detection_failed)
            null
        }
    }

    fun restoreTrash(id: Long) {
        trashItems.value.firstOrNull { it.id == id }?.let { restoreTrashItems(listOf(it)) }
    }

    fun restoreTrashItems(items: List<TrashItemEntity>): Job = viewModelScope.launch {
        val distinctItems = items.distinctBy { it.id }
        val currentBatch = distinctItems.take(MAX_MEDIA_AUTHORIZATION_BATCH)
        val remainingItems = distinctItems.drop(MAX_MEDIA_AUTHORIZATION_BATCH)
        if (currentBatch.isEmpty()) return@launch
        submitMediaAuthorization {
            val plan = repository.prepareTrashRestore(currentBatch.map { it.id })
            val localItems = currentBatch.filter { it.id in plan.localOnlyTrashIds }
            localItems.forEach { repository.restoreTrashItem(it.id) }
            restoreTrashItemsToDeck(localItems)
            plan.authorization to PendingMediaAuthorizationTarget.RestoreTrash(
                ids = plan.systemTrashIds,
                items = currentBatch.filter { it.id in plan.systemTrashIds },
                remainingItems = remainingItems,
            )
        }
    }

    fun requestPermanentDelete(items: List<TrashItemEntity>) = viewModelScope.launch {
        requestPermanentDeleteIds(items.map { it.id }.distinct())
    }

    private suspend fun requestPermanentDeleteIds(ids: List<Long>) {
        val batch = ids.take(MAX_MEDIA_AUTHORIZATION_BATCH)
        if (batch.isEmpty()) return
        submitMediaAuthorization {
            repository.preparePermanentDelete(batch) to PendingMediaAuthorizationTarget.PermanentDelete(
                batch, ids.drop(MAX_MEDIA_AUTHORIZATION_BATCH),
            )
        }
    }

    fun restoreAllTrash() {
        restoreTrashItems(trashItems.value)
    }

    private fun restoreTrashItemsToDeck(items: List<TrashItemEntity>) {
        val photoIds = items.filter { it.mediaType != "video" }.map { it.mediaId }.toSet()
        if (photoIds.isNotEmpty()) {
            handledPhotoActionIds.removeAll(photoIds)
            photoSessionActions.removeAll { it.photo.id in photoIds && it.action == SwipeAction.Delete }
            updatePhotoBatchSummary()
            invalidatePhotoDeckLoads()
            loadPhotoDeck()
        }

        val videoIds = items.filter { it.mediaType == "video" }.map { it.mediaId }.toSet()
        if (videoIds.isNotEmpty()) {
            handledVideoActionIds.removeAll(videoIds)
            invalidateVideoDeckLoads()
            loadVideoDeck()
        }
    }

    fun undoLastAction(mediaType: String? = null) = viewModelScope.launch {
        submitMediaAuthorization {
            val plan = repository.prepareUndoOperation(mediaType = mediaType)
            val id = plan.operationId ?: run {
                applyUndoLastActionResult(mediaType, false)
                return@submitMediaAuthorization null
            }
            plan.authorization to PendingMediaAuthorizationTarget.UndoOperation(id, mediaType)
        }
    }

    private fun applyUndoLastActionResult(mediaType: String?, ok: Boolean) {
        if (ok) {
            if (mediaType == null || mediaType == "photo") {
                handledPhotoActionIds.clear()
                clearPhotoActionHistory()
                invalidatePhotoDeckLoads()
                loadPhotoDeck()
            }
            if (mediaType == null || mediaType == "video") {
                handledVideoActionIds.clear()
                invalidateVideoDeckLoads()
                loadVideoDeck()
            }
        }
        _message.value = if (ok) uiText(R.string.message_undo_success) else uiText(R.string.message_undo_empty)
    }

    fun undoPhotoCleaningAction(batchOnly: Boolean = false) = viewModelScope.launch {
        submitMediaAuthorization {
            val snapshot = photoMutationMutex.withLock { photoSessionActions.lastOrNull { !batchOnly || it.scope != null } } ?: run {
                _message.value = uiText(R.string.message_photo_undo_empty)
                return@submitMediaAuthorization null
            }
            val plan = repository.prepareUndoOperation(operationId = snapshot.operationId)
            if (plan.operationId == null) {
                _message.value = uiText(R.string.message_undo_empty)
                return@submitMediaAuthorization null
            }
            val path = snapshot.originalRelativePath
            if (path != null) {
                val live = livePhoto(snapshot.photo) ?: error("照片已更改或当前权限无法访问")
                val result = if (live.relativePath == path) MediaAuthorizationResult.Completed else
                    repository.createMediaAuthorizationRequest(MediaOperationKind.WRITE, listOf(live.identity.uri))
                result to PendingMediaAuthorizationTarget.UndoPhotoArchive(snapshot.photo, snapshot.operationId, path)
            } else {
                plan.authorization to PendingMediaAuthorizationTarget.UndoOperation(snapshot.operationId, "photo")
            }
        }
    }

    fun buildAnnualReport(year: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) = viewModelScope.launch {
        _annualReport.value = repository.buildAnnualReport(year)
    }

    fun loadAchievements() = viewModelScope.launch {
        _achievements.value = repository.buildAchievements()
    }

    fun cycleDeleteMode() = viewModelScope.launch {
        val next = if (settings.value.deleteMode == DeleteMode.PENDING_CONFIRM) DeleteMode.SYSTEM_TRASH else DeleteMode.PENDING_CONFIRM
        settingsRepository.setDeleteMode(next)
    }

    fun setDeleteMode(value: DeleteMode) = viewModelScope.launch { settingsRepository.setDeleteMode(value) }

    fun cycleBatchSize() = viewModelScope.launch {
        // Kept for old settings compatibility. The setting is a session target;
        // continuous Deck loading uses its own internal window.
        loadPhotoDeck()
        loadVideoDeck()
    }

    fun setAutoMoveOnKeepFavorite(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoMoveOnKeepFavorite(value) }

    fun setSimilarDetection(value: Boolean) = viewModelScope.launch {
        settingsRepository.setSimilarDetection(value)
        if (value) {
            val accessKey = currentMediaAccessState?.key
            if (accessKey != null) {
                val task = repository.prepareSimilarAnalysis(
                    accessKey = accessKey,
                    limit = SimilarAnalysisContract.DEFAULT_LIMIT,
                    forceRestart = false,
                )
                if (task.status != SimilarAnalysisTaskStatus.COMPLETED && task.status != SimilarAnalysisTaskStatus.CANCELLED) {
                    similarAnalysisScheduler.enqueue(SimilarAnalysisWorkMode.AUTO)
                }
            }
        } else {
            repository.cancelSimilarAnalysis()
            similarAnalysisScheduler.cancel()
            repository.markSimilarAnalysisCancelled()
        }
    }

    fun cycleSwipeSensitivity() = viewModelScope.launch {
        val values = SwipeSensitivity.entries
        settingsRepository.setSwipeSensitivity(values[(values.indexOf(settings.value.swipeSensitivity) + 1) % values.size])
    }

    fun setSwipeSensitivity(value: SwipeSensitivity) = viewModelScope.launch { settingsRepository.setSwipeSensitivity(value) }

    fun cycleGestureDirection() = viewModelScope.launch {
        val next = if (settings.value.gestureDirection == GestureDirection.DEFAULT) GestureDirection.REVERSE_VERTICAL else GestureDirection.DEFAULT
        settingsRepository.setGestureDirection(next)
    }

    fun setGestureDirection(value: GestureDirection) = viewModelScope.launch { settingsRepository.setGestureDirection(value) }

    fun setQuickActionButtons(value: Boolean) = viewModelScope.launch { settingsRepository.setQuickActionButtons(value) }
    fun setSwapShareAndUndo(value: Boolean) = viewModelScope.launch { settingsRepository.setSwapShareAndUndo(value) }
    fun setSwipeSound(value: Boolean) = viewModelScope.launch { settingsRepository.setSwipeSound(value) }
    fun setSwipeSoundStyle(value: SwipeSoundStyle) = viewModelScope.launch { settingsRepository.setSwipeSoundStyle(value) }
    fun setVideoDefaultMuted(value: Boolean) = viewModelScope.launch { settingsRepository.setVideoDefaultMuted(value) }

    fun cycleVideoDisplayMode() = viewModelScope.launch {
        val values = VideoDisplayMode.entries
        settingsRepository.setVideoDisplayMode(values[(values.indexOf(settings.value.videoDisplayMode) + 1) % values.size])
    }

    fun setVideoDisplayMode(value: VideoDisplayMode) = viewModelScope.launch { settingsRepository.setVideoDisplayMode(value) }

    fun toggleVideoDisplayModeQuick() = viewModelScope.launch {
        val modes = VideoDisplayMode.entries
        val currentIndex = modes.indexOf(settings.value.videoDisplayMode).coerceAtLeast(-1)
        val next = modes[(currentIndex + 1) % modes.size]
        settingsRepository.setVideoDisplayMode(next)
    }

    fun deleteAdvancedPhoto(photo: AdvancedPhoto) = viewModelScope.launch {
        if (!advancedPhotos.beginAction(photo.uri)) return@launch
        try {
            val entity = repository.prepareAdvancedPhotoAction(photo)
            check(repository.handlePhotoAction(entity, SwipeAction.Delete, appTrashOnly = true) > 0L) {
                "照片未能移入回收站，请重新扫描后重试"
            }
            handledPhotoActionIds += entity.id
            invalidatePhotoDeckLoads()
            _photoDeck.value = _photoDeck.value.filterNot { it.mediaStoreId == entity.mediaStoreId }
            _photoDeckPreview.value = _photoDeckPreview.value.filterNot { it.mediaStoreId == entity.mediaStoreId }
            advancedPhotos.removePhoto(photo.uri)
            _message.value = uiText(R.string.advanced_delete_success)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _message.value = error.message?.let(::dynamicUiText) ?: uiText(R.string.advanced_action_error)
        } finally { advancedPhotos.finishAction(photo.uri) }
    }

    fun moveAdvancedPhoto(photo: AdvancedPhoto, relativePath: String) = viewModelScope.launch {
        val path = normalizeAdvancedPhotoMovePath(relativePath)
        if (path == null || path == photo.folder.relativePath) {
            _message.value = uiText(R.string.advanced_move_invalid)
            return@launch
        }
        if (_pendingMediaAuthorization.value != null) {
            _message.value = uiText(R.string.message_media_authorization_in_progress)
            return@launch
        }
        if (!advancedPhotos.beginAction(photo.uri)) return@launch
        try {
            val entity = repository.prepareAdvancedPhotoAction(photo)
            val target = PendingMediaAuthorizationTarget.PhotoMove(entity, path, photo)
            requestMediaAuthorization(MediaOperationKind.WRITE, false, target)
            if (_pendingMediaAuthorization.value?.target != target) advancedPhotos.finishAction(photo.uri)
        } catch (cancelled: CancellationException) {
            advancedPhotos.finishAction(photo.uri)
            throw cancelled
        } catch (error: Exception) {
            advancedPhotos.finishAction(photo.uri)
            _message.value = error.message?.let(::dynamicUiText) ?: uiText(R.string.advanced_action_error)
        }
    }

    fun cycleHapticLevel() = viewModelScope.launch {
        val values = HapticLevel.entries
        settingsRepository.setHapticLevel(values[(values.indexOf(settings.value.hapticLevel) + 1) % values.size])
    }

    fun setHapticLevel(value: HapticLevel) = viewModelScope.launch {
        settingsRepository.setHapticLevel(value)
    }

    fun setKeepHapticLevel(value: HapticLevel) = viewModelScope.launch {
        settingsRepository.setKeepHapticLevel(value)
    }

    fun setDeleteHapticLevel(value: HapticLevel) = viewModelScope.launch {
        settingsRepository.setDeleteHapticLevel(value)
    }

    fun setFavoriteHapticLevel(value: HapticLevel) = viewModelScope.launch {
        settingsRepository.setFavoriteHapticLevel(value)
    }

    fun setUndoHapticLevel(value: HapticLevel) = viewModelScope.launch {
        settingsRepository.setUndoHapticLevel(value)
    }

    fun cycleThemeMode() = viewModelScope.launch {
        val values = ThemeMode.entries
        settingsRepository.setThemeMode(values[(values.indexOf(settings.value.themeMode) + 1) % values.size])
    }

    fun setThemeMode(value: ThemeMode) = viewModelScope.launch {
        settingsRepository.setThemeMode(value)
    }

    fun setTodayInHistoryEntryMode(value: TodayInHistoryEntryMode) = viewModelScope.launch {
        settingsRepository.setTodayInHistoryEntryMode(value)
    }

    fun cycleAccentColor() = viewModelScope.launch { settingsRepository.setAccentColor(nextAccentColor(settings.value.accentColor)) }

    fun setAccentColor(value: Long) = viewModelScope.launch {
        settingsRepository.setAccentColor(value)
    }

    fun cycleFolderDisplay() = viewModelScope.launch {
        val next = if (settings.value.folderDisplay == FolderDisplayMode.SINGLE_LINE) FolderDisplayMode.MULTI_LINE else FolderDisplayMode.SINGLE_LINE
        settingsRepository.setFolderDisplay(next)
    }

    fun setFolderDisplay(value: FolderDisplayMode) = viewModelScope.launch {
        settingsRepository.setFolderDisplay(value)
    }

    fun setImmersiveBackground(value: Boolean) = viewModelScope.launch { settingsRepository.setImmersiveBackground(value) }

    fun togglePhotoFocusMode() {
        val value = !(requestedPhotoFocusMode.value ?: settings.value.photoFocusMode)
        requestedPhotoFocusMode.value = value
        photoFocusWrite?.cancel()
        photoFocusWrite = viewModelScope.launch {
            try {
                settingsRepository.setPhotoFocusMode(value)
            } catch (_: java.io.IOException) {
                requestedPhotoFocusMode.value = null
            }
        }
    }
    fun setPhotoShowTopBar(value: Boolean) = viewModelScope.launch { settingsRepository.setPhotoShowTopBar(value) }
    fun setPhotoShowFilterChips(value: Boolean) = viewModelScope.launch { settingsRepository.setPhotoShowFilterChips(value) }
    fun setPhotoShowFolderChips(value: Boolean) = viewModelScope.launch { settingsRepository.setPhotoShowFolderChips(value) }
    fun setPhotoShowActionRail(value: Boolean) = viewModelScope.launch { settingsRepository.setPhotoShowActionRail(value) }
    fun setPhotoShowInfoBar(value: Boolean) = viewModelScope.launch { settingsRepository.setPhotoShowInfoBar(value) }
    fun setPhotoShowGestureHint(value: Boolean) = viewModelScope.launch { settingsRepository.setPhotoShowGestureHint(value) }
    fun setPhotoShowShuffleButton(value: Boolean) = viewModelScope.launch { settingsRepository.setPhotoShowShuffleButton(value) }
    fun setVideoShowTopBar(value: Boolean) = viewModelScope.launch { settingsRepository.setVideoShowTopBar(value) }
    fun setVideoShowActionRail(value: Boolean) = viewModelScope.launch { settingsRepository.setVideoShowActionRail(value) }
    fun setVideoShowInfoPanel(value: Boolean) = viewModelScope.launch { settingsRepository.setVideoShowInfoPanel(value) }
    fun setVideoShowFolderChips(value: Boolean) = viewModelScope.launch { settingsRepository.setVideoShowFolderChips(value) }
    fun setVideoShowProgressBar(value: Boolean) = viewModelScope.launch { settingsRepository.setVideoShowProgressBar(value) }
    fun setVideoShowShuffleButton(value: Boolean) = viewModelScope.launch { settingsRepository.setVideoShowShuffleButton(value) }
    fun setVideoChromeVisible(value: Boolean) {
        requestedVideoChrome.value = value
        videoChromeWrite?.cancel()
        videoChromeWrite = viewModelScope.launch {
            try {
                settingsRepository.setVideoChromeVisible(value)
            } catch (_: java.io.IOException) {
                requestedVideoChrome.value = null
            }
        }
    }

    fun markPhotoGuideShown() = viewModelScope.launch { settingsRepository.setPhotoGuideShown(true) }
    fun markVideoGuideShown() = viewModelScope.launch { settingsRepository.setVideoGuideShown(true) }
    fun markOnboardingShown() = viewModelScope.launch { settingsRepository.setOnboardingShown(true) }

    fun replayPositionGuides() = viewModelScope.launch {
        settingsRepository.setPhotoGuideShown(false)
        settingsRepository.setVideoGuideShown(false)
        _message.value = uiText(R.string.message_position_guides_reset)
    }

    fun addExcludedFolder(path: String) = viewModelScope.launch {
        try {
            settingsRepository.addExcludedFolder(path)
        } catch (_: java.io.IOException) {
            _message.value = uiText(R.string.photo_exclude_error)
            return@launch
        }
        reloadFolderFilteredDecks()
        _message.value = uiText(R.string.photo_exclude_done)
    }

    fun toggleExcludedFolder(path: String) = viewModelScope.launch {
        settingsRepository.toggleExcludedFolder(path)
        reloadFolderFilteredDecks()
    }

    fun clearExcludedFolders() = viewModelScope.launch {
        settingsRepository.clearExcludedFolders()
        reloadFolderFilteredDecks()
    }

    private fun reloadFolderFilteredDecks() {
        // A previous preview must not overwrite the new result, even if the last
        // visible folder was excluded and the new result is empty.
        invalidatePhotoDeckLoads()
        invalidateVideoDeckLoads()
        loadPhotoDeck(replaceWithEmpty = true)
        loadVideoDeck()
    }

    fun cyclePhotoCleanMode() = viewModelScope.launch {
        val values = PhotoCleanMode.entries
        val next = values[(values.indexOf(settings.value.photoCleanMode) + 1) % values.size]
        settingsRepository.setPhotoCleanMode(next)
    }

    fun setPhotoCleanMode(value: PhotoCleanMode) = viewModelScope.launch {
        settingsRepository.setPhotoCleanMode(value)
    }

    private fun AppSettings.toPhotoCleaningScope(): CleaningScope = CleaningScope(
        dateMode = photoDateMode,
        folderPaths = photoFolderPath.takeIf { it.isNotBlank() }?.let { setOf(it) } ?: emptySet(),
        mediaType = photoMediaType,
        sortOrder = photoSortOrder,
        todayInHistory = photoDateMode == "today_history",
        sessionTarget = photoBatchSize.coerceIn(1, 100),
        randomSeed = photoRandomSeed,
    )

    private fun AppSettings.toVideoCleaningScope(): CleaningScope = CleaningScope(
        dateMode = videoDateMode,
        folderPaths = videoFolderPath.takeIf { it.isNotBlank() }?.let { setOf(it) } ?: emptySet(),
        sortOrder = videoSortOrder,
        todayInHistory = videoDateMode == "today_history",
        sessionTarget = videoBatchSize.coerceIn(1, 100),
        randomSeed = videoRandomSeed,
    )
}
