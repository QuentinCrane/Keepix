package com.futureape.kanleme.ui.navigation

import android.net.Uri

object Destinations {
    const val HOME = "home"
    const val PHOTO = "photo_clean"
    const val VIDEO = "video"
    const val TIMELINE = "timeline"
    const val VIEWER_ARG_PHOTO_ID = "photoId"
    const val VIEWER_ARG_SOURCE = "source"
    const val VIEWER_ARG_GROUP = "group"
    const val VIEWER = "viewer/{$VIEWER_ARG_PHOTO_ID}?$VIEWER_ARG_SOURCE={$VIEWER_ARG_SOURCE}&$VIEWER_ARG_GROUP={$VIEWER_ARG_GROUP}"
    const val SIMILAR = "similar"
    const val ME = "me"
    const val ADVANCED = "advanced"
    const val ADVANCED_PHOTO = "advanced/photo"
    const val ADVANCED_VIDEO = "advanced/video"
    const val ADVANCED_RANDOM_VIDEO = "advanced/random_video"
    const val OPEN_SOURCE = "advanced/open_source"
    const val FAVORITES = "favorites"
    const val TRASH = "trash"
    const val PHOTO_HISTORY = "photo_history"
    const val SETTINGS = "settings"
    const val SETTINGS_PAGE_ARG = "settingsPage"
    const val SETTINGS_WITH_PAGE = "settings/{$SETTINGS_PAGE_ARG}"
    const val TODAY = "today"
    const val ACHIEVEMENTS = "achievements"
    const val ANNUAL = "annual"

    fun photoViewer(photoId: Long, source: String, groupId: String? = null): String = buildString {
        append("viewer/$photoId?$VIEWER_ARG_SOURCE=" + Uri.encode(source))
        if (groupId != null) append("&$VIEWER_ARG_GROUP=" + Uri.encode(groupId))
    }
    fun settingsPage(page: String): String = "settings/$page"
}
