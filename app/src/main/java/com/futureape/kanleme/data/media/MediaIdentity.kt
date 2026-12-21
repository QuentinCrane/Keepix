package com.futureape.kanleme.data.media

import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.VideoEntity

data class MediaIdentity(
    val uri: String,
    val dateAdded: Long,
    val generationAdded: Long?,
    val epoch: String?,
) {
    /** Catalog refresh can adopt newly available identity evidence for existing rows. */
    fun matchesCatalogRow(live: MediaIdentity): Boolean {
        val storedAddress = MediaAddress.parse(uri) ?: return false
        val liveAddress = MediaAddress.parse(live.uri) ?: return false
        if (!storedAddress.isAliasOf(liveAddress)) return false
        if (epoch != null && live.epoch != null && epoch != live.epoch) return false
        if (generationAdded != null && live.generationAdded != null && generationAdded != live.generationAdded) {
            return false
        }
        return dateAdded <= 0L || live.dateAdded <= 0L || dateAdded == live.dateAdded
    }

    /** Preflight requires positive evidence, including metadata for legacy catalog rows. */
    fun verifies(live: MediaIdentity, legacyMetadataMatches: Boolean): Boolean {
        if (!matchesCatalogRow(live)) return false
        if (epoch != null && epoch != live.epoch) return false
        if (generationAdded != null && generationAdded != live.generationAdded) return false
        if (epoch != null && generationAdded != null) return true
        return dateAdded > 0L && live.dateAdded == dateAdded && legacyMetadataMatches
    }
}

internal data class MediaAddress(val volume: String, val collection: String, val id: Long) {
    fun isAliasOf(other: MediaAddress): Boolean =
        id == other.id && collection == other.collection &&
            (volume == other.volume || volume != "internal" && other.volume != "internal" &&
                (volume == "external" || other.volume == "external"))

    companion object {
        fun parse(uri: String): MediaAddress? {
            val prefix = "content://media/"
            if (!uri.startsWith(prefix)) return null
            val path = uri.removePrefix(prefix).split('/')
            if (path.size != 4 || path[0].isBlank() || path[1] !in setOf("images", "video") || path[2] != "media") {
                return null
            }
            val id = path[3].toLongOrNull()?.takeIf { it > 0L } ?: return null
            return MediaAddress(path[0], path[1], id)
        }
    }
}

val PhotoEntity.mediaIdentity: MediaIdentity
    get() = MediaIdentity(uri, dateAdded, generationAdded, identityEpoch)

val VideoEntity.mediaIdentity: MediaIdentity
    get() = MediaIdentity(uri, dateAdded, generationAdded, identityEpoch)

data class LiveMediaState(
    val identity: MediaIdentity,
    val displayName: String,
    val sizeBytes: Long,
    val relativePath: String,
    val trashed: Boolean,
    val expiresAt: Long?,
)
