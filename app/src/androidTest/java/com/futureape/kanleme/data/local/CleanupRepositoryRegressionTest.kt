package com.futureape.kanleme.data.local

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.futureape.kanleme.data.media.AdvancedPhotoScanner
import com.futureape.kanleme.data.media.AdvancedVideoScanner
import com.futureape.kanleme.data.media.MediaAccessSnapshot
import com.futureape.kanleme.data.media.MediaStoreActions
import com.futureape.kanleme.data.media.MediaStoreScanner
import com.futureape.kanleme.data.media.SimilarPhotoAnalyzer
import com.futureape.kanleme.data.repository.AppRepositoryImpl
import com.futureape.kanleme.data.repository.CleaningScope
import com.futureape.kanleme.data.repository.SwipeAction
import com.futureape.kanleme.data.settings.AppSettingsRepository
import com.futureape.kanleme.data.settings.DeleteMode
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class CleanupRepositoryRegressionTest {
    @get:Rule val hiltRule = HiltAndroidRule(this)
    @Inject lateinit var scanner: MediaStoreScanner
    @Inject lateinit var actions: MediaStoreActions
    @Inject lateinit var settings: AppSettingsRepository
    @Inject lateinit var analyzer: SimilarPhotoAnalyzer
    @Inject lateinit var advancedVideos: AdvancedVideoScanner
    @Inject lateinit var advancedPhotos: AdvancedPhotoScanner

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: AppDatabase
    private lateinit var repository: AppRepositoryImpl

    @Before
    fun createRepository() {
        hiltRule.inject()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = AppRepositoryImpl(database, scanner, actions, settings, analyzer, advancedVideos, advancedPhotos)
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun simultaneousUndoReversesOneCommittedActionExactlyOnce() = runBlocking {
        val photo = photo(91L)
        database.photoDao().insertCatalogRows(listOf(photo))
        val operation = repository.handlePhotoAction(photo, SwipeAction.Keep)
        val results = List(8) { async { repository.undoOperation(operation) } }.awaitAll()
        assertEquals(1, results.count { it })
        assertEquals(ProcessingStatus.UNPROCESSED, database.photoDao().byId(photo.id)?.processingStatus)
        val totals = database.statsDao().aggregateEvents(0, Long.MAX_VALUE)
        assertEquals(0L, totals.photoDelta)
        assertEquals(1L, totals.undoCount)
    }

    @Test
    fun excludedPrefixLongerThanAQueryPageDoesNotStarveThePhotoDeck() = runBlocking {
        val oldRules = settings.settings.first().excludedFolderPaths
        try {
            settings.setExcludedFolderPaths(setOf("Pictures/Excluded/"))
            val allowed = photo(1L)
            val blocked = (2L..270L).map { photo(it).copy(folderPath = "Pictures/Excluded/Child/") }
            database.photoDao().insertCatalogRows(listOf(allowed) + blocked)
            val deck = repository.loadPhotoDeck(CleaningScope(sortOrder = "newest", deckLoadWindow = 2))
            assertEquals(listOf(allowed.id), deck.map { it.id })
        } finally {
            settings.setExcludedFolderPaths(oldRules)
        }
    }

    @Test
    fun homePreviewIsThePrefixOfTheSameFilteredDeck() = runBlocking {
        val oldRules = settings.settings.first().excludedFolderPaths
        try {
            settings.setExcludedFolderPaths(setOf("Pictures/Excluded/"))
            val rows = (1L..900L).map { id ->
                photo(id).copy(
                    dateTaken = 1_700_000_000_000L - id * 86_400_000L,
                    folderPath = if (id % 6L == 0L) "Pictures/Excluded/Child/" else "Pictures/Folder-" + (id % 4L),
                    isScreenshot = id % 7L != 0L,
                    processingStatus = if (id % 9L == 0L) ProcessingStatus.KEPT else ProcessingStatus.UNPROCESSED,
                    accessVisible = id % 11L != 0L,
                )
            }
            database.photoDao().insertCatalogRows(rows)
            for (sortOrder in listOf("random", "newest")) {
                val scope = CleaningScope(
                    sortOrder = sortOrder, mediaType = "screenshot", randomSeed = 31_417L, deckLoadWindow = 1_200,
                )
                val deck = repository.loadPhotoDeck(scope)
                assertTrue(deck.size > 360)
                assertEquals(deck.take(3), repository.loadPhotoDeck(scope, resultLimit = 3))
            }
        } finally {
            settings.setExcludedFolderPaths(oldRules)
        }
    }

    @Test
    fun cancellingJustBeforePublicationKeepsThePreviousSimilarGroups() = runBlocking {
        val first = photo(901L)
        val second = photo(902L)
        database.photoDao().insertCatalogRows(listOf(first, second))
        val similar = database.similarDao()
        similar.upsertGroups(listOf(SimilarGroupEntity("previous", first.id, "similar", 0.95, 123L, 123L)))
        similar.upsertGroupPhotos(listOf(
            SimilarGroupPhotoEntity("previous", first.id, 1.0),
            SimilarGroupPhotoEntity("previous", second.id, 0.95),
        ))
        val task = repository.prepareSimilarAnalysis(MediaAccessSnapshot.current(context).key, limit = 10)

        val result = repository.runSimilarAnalysis(task) { _, _, stage ->
            if (stage == "正在聚类相似照片") runBlocking { repository.cancelSimilarAnalysis() }
        }

        assertEquals(SimilarAnalysisTaskStatus.CANCELLED, result.status)
        assertTrue(similar.groupPhotos("previous").size >= 2)
        assertEquals(listOf("previous"), similar.observeGroups().first().map { it.id })
    }

    @Test
    fun sameSizeScreenshotsStillNeedVisualSimilarityAndTheSharperCopyLeads() {
        val soft = photo(1L).copy(isScreenshot = true)
        val sharp = photo(2L).copy(isScreenshot = true)
        val unrelated = photo(3L).copy(isScreenshot = true)
        val fingerprint = PhotoFingerprintEntity(
            photoId = soft.id, pHash = 0L, dHash = 0L, aHash = 0L,
            pHashPrefix = 0L, colorHistogram = "avg=104;rgb=100,110,94",
            qualityScore = 0.55, sharpness = 0.42, exposure = 0.41, computedAt = 1L,
        )
        val result = analyzer.buildGroups(
            photos = listOf(soft, sharp, unrelated),
            fingerprints = listOf(
                fingerprint,
                fingerprint.copy(photoId = sharp.id, pHash = 3L, dHash = 1L, qualityScore = 0.84, sharpness = 0.79),
                fingerprint.copy(photoId = unrelated.id, pHash = -1L, dHash = -1L, qualityScore = 0.96),
            ),
        )

        val group = result.groups.single()
        assertEquals("similar_screenshot", group.type)
        assertEquals(sharp.id, group.bestPhotoId)
        assertEquals(sharp.id, result.members.single { it.isBest }.photoId)
        assertEquals(setOf(soft.id, sharp.id), result.members.map { it.photoId }.toSet())
    }

    @Test
    fun similarReviewProtectsTheChosenKeeperAndOnlyMovesConfirmedMembersToAppTrash() = runBlocking {
        val recommended = photo(101L)
        val chosen = photo(102L)
        val extra = photo(103L)
        val outside = photo(104L)
        database.photoDao().insertCatalogRows(listOf(recommended, chosen, extra, outside))
        val similar = database.similarDao()
        val groupId = "review"
        similar.upsertGroups(listOf(SimilarGroupEntity(groupId, recommended.id, "similar", 0.95, 1L, 1L)))
        similar.upsertGroupPhotos(listOf(
            SimilarGroupPhotoEntity(groupId, recommended.id, 1.0, isBest = true),
            SimilarGroupPhotoEntity(groupId, chosen.id, 0.95),
            SimilarGroupPhotoEntity(groupId, extra.id, 0.94),
        ))

        assertEquals(recommended.id, repository.observeSimilarGroupPhotos(groupId, limit = 1).first().single().id)
        assertFalse(repository.setSimilarGroupKeeper(groupId, outside.id))
        assertTrue(repository.setSimilarGroupKeeper(groupId, chosen.id))
        assertEquals(chosen.id, repository.observeSimilarGroupPhotos(groupId, limit = 1).first().single().id)
        assertEquals(chosen.id, similar.groupsWithManualKeepers().single().bestPhotoId)
        assertNull(repository.trashSimilarGroupPhotos(groupId, recommended.id, setOf(extra.id)))
        assertNull(repository.trashSimilarGroupPhotos(groupId, chosen.id, setOf(chosen.id, extra.id)))
        assertNull(repository.trashSimilarGroupPhotos(groupId, chosen.id, setOf(extra.id, outside.id)))
        assertTrue(repository.observeTrash().first().isEmpty())

        val previousMode = settings.settings.first().deleteMode
        try {
            settings.setDeleteMode(DeleteMode.SYSTEM_TRASH)
            val confirmed = setOf(recommended.id, extra.id)
            assertEquals(confirmed, repository.trashSimilarGroupPhotos(groupId, chosen.id, confirmed))
            val trash = repository.observeTrash().first()
            assertEquals(confirmed, trash.map { it.mediaId }.toSet())
            assertTrue(trash.none { it.systemTrash })
            assertEquals(DeletionStatus.PENDING, database.photoDao().byId(extra.id)?.deletionStatus)
            assertEquals(DeletionStatus.NONE, database.photoDao().byId(chosen.id)?.deletionStatus)
            assertEquals(DeletionStatus.NONE, database.photoDao().byId(outside.id)?.deletionStatus)
            assertTrue(similar.observeGroups().first().isEmpty())
        } finally {
            settings.setDeleteMode(previousMode)
        }
    }

    private fun photo(id: Long) = PhotoEntity(
        id = id, mediaStoreId = id, uri = "content://media/external_primary/images/media/" + id,
        displayName = "sample-" + id + ".jpg", size = 1024L, dateTaken = 1_700_000_000_000L + id,
        dateAdded = 1_700_000_000L, dateModified = 1_700_000_000L, folderPath = "Pictures/Allowed/",
        folderName = "Allowed", mimeType = "image/jpeg", width = 1200, height = 900,
    )

    @Test
    fun viewerLooksUpTheCatalogIdAndRejectsUnavailablePhotos() = runBlocking {
        val exact = photo(23L).copy(mediaStoreId = 951L, uri = "content://media/external_primary/images/media/951")
        val hidden = photo(24L).copy(accessVisible = false)
        val missing = photo(25L).copy(missingSince = 1000L)
        val pending = photo(26L).copy(deletionStatus = DeletionStatus.PENDING)
        database.photoDao().insertCatalogRows(listOf(exact, hidden, missing, pending))

        assertEquals(exact, repository.observeViewablePhoto(exact.id).first())
        listOf(exact.mediaStoreId, hidden.id, missing.id, pending.id).forEach { id ->
            assertNull(repository.observeViewablePhoto(id).first())
        }
    }

    @Test
    fun hostPausingDuringAConsentClaimDoesNotBlockTheNextLaunch() = runBlocking {
        val journal = MediaAuthorizationJournal(database)
        assertTrue(journal.reserve("operation", "{}"))
        var checks = 0
        var launches = 0

        assertFalse(journal.launchWhenReady("operation", isReady = { ++checks == 1 }) { launches++ })
        assertEquals(0, launches)
        assertFalse(requireNotNull(journal.current()).launched)

        assertTrue(journal.launchWhenReady("operation", isReady = { true }) { launches++ })
        assertFalse(journal.launchWhenReady("operation", isReady = { true }) { launches++ })
        assertEquals(1, launches)
        assertTrue(requireNotNull(journal.current()).launched)
    }

    @Test
    fun mixedRestoreRetainsTheFailedItemAndCommitsTheVerifiedOne() = runBlocking {
        val images = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = requireNotNull(context.contentResolver.insert(images, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "keepix-restore-regression-" + System.nanoTime() + ".jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/KeepixReviewTests/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        try {
            val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
            try {
                context.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            } finally {
                bitmap.recycle()
            }
            context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            val live = requireNotNull(scanner.readLiveMedia(uri.toString()))
            val ready = photo(401L).copy(
                mediaStoreId = ContentUris.parseId(uri), uri = live.identity.uri,
                displayName = live.displayName, size = live.sizeBytes, dateAdded = live.identity.dateAdded,
                identityEpoch = live.identity.epoch, generationAdded = live.identity.generationAdded,
            )
            val missing = photo(402L).copy(
                mediaStoreId = Int.MAX_VALUE.toLong(),
                uri = ContentUris.withAppendedId(images, Int.MAX_VALUE.toLong()).toString(),
            )
            database.photoDao().insertCatalogRows(listOf(ready, missing))
            for (photo in listOf(ready, missing)) repository.handlePhotoAction(photo, SwipeAction.Delete, appTrashOnly = true)
            val trash = repository.observeTrash().first().associateBy { it.mediaId }

            val restored = repository.restoreTrashItemsAfterSystemAuthorization(trash.values.map { it.id })

            assertEquals(setOf(trash.getValue(ready.id).id), restored)
            assertEquals(DeletionStatus.NONE, database.photoDao().byId(ready.id)?.deletionStatus)
            assertEquals(DeletionStatus.PENDING, database.photoDao().byId(missing.id)?.deletionStatus)
            assertEquals(listOf(missing.id), repository.observeTrash().first().map { it.mediaId })
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }
}
