package com.futureape.kanleme.ui.util

import android.app.ActivityManager
import android.content.Context
import androidx.compose.ui.unit.IntSize

private const val NORMAL_MEMORY_CACHE_PERCENT = 0.30
private const val LOW_RAM_MEMORY_CACHE_PERCENT = 0.15
const val NORMAL_IMAGE_MEMORY_MAX_BYTES = 96L * 1024L * 1024L
const val LOW_RAM_IMAGE_MEMORY_MAX_BYTES = 24L * 1024L * 1024L

fun imageMemoryCacheMaxBytes(heapBytes: Long, isLowRamDevice: Boolean): Long =
    (heapBytes * imageMemoryCachePercent(isLowRamDevice)).toLong().coerceAtLeast(1L)
        .coerceAtMost(if (isLowRamDevice) LOW_RAM_IMAGE_MEMORY_MAX_BYTES else NORMAL_IMAGE_MEMORY_MAX_BYTES)

/** Device-aware prefetch windows for media grids. */
data class ImagePrefetchPolicy(
    val initialGridCount: Int,
    val visibleBeforeCount: Int,
    val visibleAfterCount: Int,
)

fun imageMemoryCachePercent(isLowRamDevice: Boolean): Double =
    if (isLowRamDevice) LOW_RAM_MEMORY_CACHE_PERCENT else NORMAL_MEMORY_CACHE_PERCENT

fun imagePrefetchPolicy(isLowRamDevice: Boolean): ImagePrefetchPolicy = if (isLowRamDevice) {
    ImagePrefetchPolicy(
        initialGridCount = 18,
        visibleBeforeCount = 6,
        visibleAfterCount = 18,
    )
} else {
    ImagePrefetchPolicy(
        initialGridCount = 48,
        visibleBeforeCount = 12,
        visibleAfterCount = 54,
    )
}

private const val DECK_DECODE_SIZE_STEP = 128

/** Reuse requests during small layout changes while keeping the card sharp at its settled size. */
internal fun photoDeckDecodeSize(widthPx: Int, heightPx: Int): IntSize = IntSize(
    bucketDecodeDimension(widthPx, maxSize = 1080),
    bucketDecodeDimension(heightPx, maxSize = 1440),
)

private fun bucketDecodeDimension(pixels: Int, maxSize: Int): Int {
    val bounded = pixels.coerceIn(1, maxSize)
    return ((bounded + DECK_DECODE_SIZE_STEP - 1) / DECK_DECODE_SIZE_STEP * DECK_DECODE_SIZE_STEP)
        .coerceAtMost(maxSize)
}

fun Context.isLowRamDevice(): Boolean =
    (getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
