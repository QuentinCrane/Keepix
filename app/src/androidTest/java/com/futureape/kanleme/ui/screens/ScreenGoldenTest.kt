package com.futureape.kanleme.ui.screens

import android.content.ContentResolver
import android.content.Context
import android.content.ContentValues
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.futureape.kanleme.MainActivity
import com.futureape.kanleme.R
import com.futureape.kanleme.data.local.AppDatabase
import com.futureape.kanleme.di.AppModule
import com.futureape.kanleme.data.settings.ThemeMode
import com.futureape.kanleme.ui.theme.KanlemeTheme
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@UninstallModules(AppModule::class)
class ScreenGoldenTest {
    @Module
    @InstallIn(SingletonComponent::class)
    object GoldenDataModule {
        @Provides
        @Singleton
        fun database(@ApplicationContext context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

        @Provides
        fun resolver(@ApplicationContext context: Context): ContentResolver = context.contentResolver
    }

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private var previousTouchMode: Boolean? = null

    @Before
    fun enterTouchMode() {
        composeRule.activityRule.scenario.onActivity { activity ->
            previousTouchMode = activity.window.decorView.isInTouchMode
        }
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    }

    @After
    fun restoreInputMode() {
        previousTouchMode?.let(InstrumentationRegistry.getInstrumentation()::setInTouchMode)
    }

    @Test
    fun mePhoneLightGolden() = assertMeGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun mePhoneDarkGolden() = assertMeGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun meTabletLightGolden() = assertMeGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun meTabletDarkGolden() = assertMeGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun homePhoneLightGolden() = assertHomeGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun homePhoneDarkGolden() = assertHomeGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun homeTabletLightGolden() = assertHomeGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun homeTabletDarkGolden() = assertHomeGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun timelinePhoneLightGolden() = assertTimelineGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun timelinePhoneDarkGolden() = assertTimelineGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun timelineTabletLightGolden() = assertTimelineGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun timelineTabletDarkGolden() = assertTimelineGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun todayHistoryPhoneLightGolden() = assertTodayHistoryGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun todayHistoryPhoneDarkGolden() = assertTodayHistoryGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun todayHistoryTabletLightGolden() = assertTodayHistoryGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun todayHistoryTabletDarkGolden() = assertTodayHistoryGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun favoritesPhoneLightGolden() = assertFavoritesGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun favoritesPhoneDarkGolden() = assertFavoritesGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun favoritesTabletLightGolden() = assertFavoritesGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun favoritesTabletDarkGolden() = assertFavoritesGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun trashPhoneLightGolden() = assertTrashGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun trashPhoneDarkGolden() = assertTrashGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun trashTabletLightGolden() = assertTrashGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun trashTabletDarkGolden() = assertTrashGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun settingsPhoneLightGolden() = assertSettingsGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun settingsPhoneDarkGolden() = assertSettingsGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun settingsTabletLightGolden() = assertSettingsGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun settingsTabletDarkGolden() = assertSettingsGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun similarPhotosPhoneLightGolden() = assertSimilarPhotosGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun similarPhotosPhoneDarkGolden() = assertSimilarPhotosGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun similarPhotosTabletLightGolden() = assertSimilarPhotosGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun similarPhotosTabletDarkGolden() = assertSimilarPhotosGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun achievementsPhoneLightGolden() = assertAchievementsGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun achievementsPhoneDarkGolden() = assertAchievementsGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun achievementsTabletLightGolden() = assertAchievementsGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun achievementsTabletDarkGolden() = assertAchievementsGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun annualReportPhoneLightGolden() = assertAnnualReportGolden(surface = "phone", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun annualReportPhoneDarkGolden() = assertAnnualReportGolden(surface = "phone", theme = "dark", themeMode = ThemeMode.DARK)

    @Test
    fun annualReportTabletLightGolden() = assertAnnualReportGolden(surface = "tablet", theme = "light", themeMode = ThemeMode.LIGHT)

    @Test
    fun annualReportTabletDarkGolden() = assertAnnualReportGolden(surface = "tablet", theme = "dark", themeMode = ThemeMode.DARK)

    private fun assertMeGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("me", surface, theme, themeMode, readyText = "我的") { viewModel ->
        MeScreen(
            viewModel = viewModel,
            contentPadding = PaddingValues(),
            onFavorites = {},
            onTrash = {},
            onHistory = {},
            onSettings = {},
            onSimilar = {},
            onAchievements = {},
            onAnnualReport = {},
            onHelp = {},
            onPrivacy = {},
            onChangelog = {},
            onDiagnosis = {},
        )
    }

    private fun assertHomeGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("home", surface, theme, themeMode) { viewModel ->
        CleanHomeScreen(
            viewModel = viewModel,
            isActive = true,
            contentPadding = PaddingValues(),
            onPhoto = {},
            onVideo = {},
            onTimeline = {},
            onTrash = {},
            onFavorites = {},
            onToday = {},
            onSettings = {},
        )
    }

    private fun assertTimelineGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("timeline", surface, theme, themeMode, readyText = "全相册时间轴") { viewModel ->
        TimelineScreen(viewModel = viewModel, onBack = {}, onOpenPhoto = {})
    }

    private fun assertTodayHistoryGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("today_history", surface, theme, themeMode, readyText = "那年今日") { viewModel ->
        TodayInHistoryScreen(viewModel = viewModel, onBack = {}, onOpenPhoto = {})
    }

    private fun assertFavoritesGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("favorites", surface, theme, themeMode, readyText = "我的收藏") { viewModel ->
        FavoritesScreen(viewModel = viewModel, onBack = {}, onToday = {})
    }

    private fun assertTrashGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("trash", surface, theme, themeMode, readyText = "照片回收站") { viewModel ->
        TrashScreen(viewModel = viewModel, onBack = {}, onToday = {})
    }

    private fun assertSettingsGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("settings", surface, theme, themeMode, readyText = "设置") { viewModel ->
        SettingsScreen(viewModel = viewModel, onBack = {})
    }

    private fun assertSimilarPhotosGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("similar_photos", surface, theme, themeMode, readyText = "相似照片整理") { viewModel ->
        SimilarPhotosScreen(viewModel = viewModel, onBack = {})
    }

    private fun assertAchievementsGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("achievements", surface, theme, themeMode, readyText = "成就库") { viewModel ->
        AchievementsScreen(viewModel = viewModel, onBack = {})
    }

    private fun assertAnnualReportGolden(surface: String, theme: String, themeMode: ThemeMode) = assertScreenGolden("annual_report", surface, theme, themeMode, readyText = chineseContext(InstrumentationRegistry.getInstrumentation().targetContext).getString(R.string.annual_report_title, 2026)) { viewModel ->
        AnnualReportScreen(viewModel = viewModel, currentYear = 2026, onBack = {})
    }

    private fun chineseContext(base: Context): Context =
        base.createConfigurationContext(Configuration(base.resources.configuration).apply {
            setLocale(Locale.SIMPLIFIED_CHINESE)
        })

    @OptIn(ExperimentalMaterial3Api::class)
    private fun assertScreenGolden(
        screen: String,
        surface: String,
        theme: String,
        themeMode: ThemeMode,
        readyText: String? = null,
        content: @Composable (KanlemeViewModel) -> Unit,
    ) {
        val assetName = "screen_${screen}_${surface}_${theme}_api${Build.VERSION.SDK_INT}.png"
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val testContext = InstrumentationRegistry.getInstrumentation().context
        composeRule.activityRule.scenario.onActivity { activity ->
            val localized = chineseContext(activity)
            val contentView = activity.findViewById<View>(android.R.id.content)
            // Keep the 1 px/dp capture canvas independent of the emulator's status bar height.
            val statusBars = WindowInsetsCompat.Type.statusBars()
            val referenceInset = Insets.of(0, 51, 0, 0)
            ViewCompat.setOnApplyWindowInsetsListener(contentView) { _, insets ->
                WindowInsetsCompat.Builder(insets)
                    .setInsets(statusBars, referenceInset)
                    .setInsetsIgnoringVisibility(statusBars, referenceInset)
                    .setVisible(statusBars, true)
                    .build()
            }
            activity.setContent {
                val viewModel: KanlemeViewModel = hiltViewModel()
                CompositionLocalProvider(
                    LocalContext provides localized,
                    LocalConfiguration provides localized.resources.configuration,
                    LocalDensity provides Density(1f, 1f),
                ) {
                    KanlemeTheme(themeMode = themeMode) {
                        Box(
                            modifier = Modifier
                                .width(if (surface == "phone") 390.dp else 840.dp)
                                .height(780.dp)
                                .background(androidx.compose.material3.MaterialTheme.colorScheme.background)
                                .testTag("screen-golden-root"),
                        ) {
                            // Capture the resting layout without input feedback carried over between tests.
                            CompositionLocalProvider(
                                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                                LocalRippleConfiguration provides null,
                            ) {
                                content(viewModel)
                            }
                        }
                    }
                }
            }
            ViewCompat.requestApplyInsets(contentView)
        }
        composeRule.waitForIdle()
        readyText?.let { text ->
            composeRule.waitUntil(10_000) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
            composeRule.waitForIdle()
        }
        if (screen == "achievements") {
            val loadingSummary = chineseContext(targetContext).getString(R.string.achievements_hero_summary, 0, 0, 0)
            composeRule.waitUntil(30_000) {
                composeRule.onAllNodesWithText(loadingSummary).fetchSemanticsNodes().isEmpty()
            }
            composeRule.waitForIdle()
        }
        val actual = composeRule.onNodeWithTag("screen-golden-root").captureToImage().asAndroidBitmap()
        val outputDir = File(targetContext.filesDir, "screenshot-golden")
        outputDir.mkdirs()
        val actualFile = File(outputDir, "$assetName.actual.png")
        actualFile.outputStream().use { actual.compress(Bitmap.CompressFormat.PNG, 100, it) }

        if (InstrumentationRegistry.getArguments().getString("kanleme.screenshotMode") == "capture") {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$assetName.actual.png")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/kanleme-goldens")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = requireNotNull(
                targetContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values),
            ) { "Unable to create capture asset $assetName" }
            targetContext.contentResolver.openOutputStream(uri).use { output ->
                requireNotNull(output) { "Unable to open capture asset $assetName" }
                actual.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            targetContext.contentResolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null,
            )
            return
        }

        val expected = testContext.assets.open("goldens/$assetName").use(BitmapFactory::decodeStream)
        assertEquals("Golden width mismatch for $assetName", expected.width, actual.width)
        assertEquals("Golden height mismatch for $assetName", expected.height, actual.height)

        val diff = Bitmap.createBitmap(actual.width, actual.height, Bitmap.Config.ARGB_8888)
        val pixelCount = actual.width * actual.height
        val expectedPixels = IntArray(pixelCount)
        val actualPixels = IntArray(pixelCount)
        val diffPixels = IntArray(pixelCount)
        expected.getPixels(expectedPixels, 0, actual.width, 0, 0, actual.width, actual.height)
        actual.getPixels(actualPixels, 0, actual.width, 0, 0, actual.width, actual.height)
        var mismatchedPixels = 0
        var maxChannelDelta = 0
        for (index in 0 until pixelCount) {
            val expectedPixel = expectedPixels[index]
            val actualPixel = actualPixels[index]
            val delta = max(
                max(abs(Color.red(expectedPixel) - Color.red(actualPixel)), abs(Color.green(expectedPixel) - Color.green(actualPixel))),
                max(abs(Color.blue(expectedPixel) - Color.blue(actualPixel)), abs(Color.alpha(expectedPixel) - Color.alpha(actualPixel))),
            )
            maxChannelDelta = max(maxChannelDelta, delta)
            if (delta > 12) {
                mismatchedPixels++
                diffPixels[index] = Color.RED
            } else {
                diffPixels[index] = Color.TRANSPARENT
            }
        }
        diff.setPixels(diffPixels, 0, actual.width, 0, 0, actual.width, actual.height)
        val mismatchRatio = mismatchedPixels.toDouble() / (actual.width * actual.height).toDouble()
        if (mismatchRatio > 0.002 || maxChannelDelta > 48) {
            val diffFile = File(outputDir, "$assetName.diff.png")
            diffFile.outputStream().use { diff.compress(Bitmap.CompressFormat.PNG, 100, it) }
            assertTrue(
                "Golden mismatch for $assetName: ratio=$mismatchRatio maxChannelDelta=$maxChannelDelta actual=$actualFile",
                false,
            )
        }
    }
}
