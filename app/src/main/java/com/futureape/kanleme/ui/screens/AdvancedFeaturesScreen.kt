package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.components.morphAnchor

@Composable
fun AdvancedFeaturesScreen(
    onBack: () -> Unit,
    onPhotos: () -> Unit,
    onSimilar: () -> Unit,
    onVideos: () -> Unit,
    onRandomVideos: () -> Unit,
    onLicenses: () -> Unit,
) {
    AdvancedProfileTheme {
        AdvancedPage(
            title = stringResource(R.string.advanced_title),
            subtitle = stringResource(R.string.advanced_subtitle),
            onBack = onBack,
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdvancedSectionHeading(stringResource(R.string.advanced_videos))
                        AdvancedFeatureRow(
                            key = "advanced-video",
                            icon = Icons.Rounded.Movie,
                            title = stringResource(R.string.advanced_video_title),
                            subtitle = stringResource(R.string.advanced_video_subtitle),
                            accent = ProfileVideoAccent,
                            onClick = onVideos,
                        )
                        AdvancedFeatureRow(
                            key = "advanced-random-video",
                            icon = Icons.Rounded.Shuffle,
                            title = stringResource(R.string.random_video_title),
                            subtitle = stringResource(R.string.random_video_subtitle),
                            accent = ProfileVideoAccent,
                            onClick = onRandomVideos,
                        )
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdvancedSectionHeading(stringResource(R.string.advanced_photos))
                        AdvancedFeatureRow(
                            key = "advanced-photo",
                            icon = Icons.Rounded.Image,
                            title = stringResource(R.string.advanced_photo_title),
                            subtitle = stringResource(R.string.advanced_photo_subtitle),
                            accent = ProfileScreenAccent,
                            onClick = onPhotos,
                        )
                        AdvancedFeatureRow(
                            key = "advanced-similar-photos",
                            icon = Icons.Rounded.Collections,
                            title = stringResource(R.string.similar_review_title),
                            subtitle = stringResource(R.string.similar_review_description),
                            accent = ProfileScreenAccent,
                            onClick = onSimilar,
                        )
                    }
                }
                item {
                    AdvancedFeatureRow(
                        key = "advanced-licenses",
                        icon = Icons.Rounded.Code,
                        title = stringResource(R.string.advanced_licenses),
                        subtitle = null,
                        accent = Color(0xFFACB5C4),
                        onClick = onLicenses,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdvancedFeatureRow(
    key: String,
    icon: ImageVector,
    title: String,
    subtitle: String?,
    accent: Color,
    onClick: () -> Unit,
) {
    ProfileNavigationRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        accent = accent,
        onClick = onClick,
        modifier = Modifier.morphAnchor(key, 26.dp, color = ProfileScreenSurface, icon = icon, tint = accent),
        maxSubtitleLines = 2,
    )
}
