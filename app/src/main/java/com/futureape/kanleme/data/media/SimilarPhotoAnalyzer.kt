package com.futureape.kanleme.data.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.futureape.kanleme.data.local.PhotoEntity
import com.futureape.kanleme.data.local.PhotoFingerprintEntity
import com.futureape.kanleme.data.local.SimilarGroupEntity
import com.futureape.kanleme.data.local.SimilarGroupPhotoEntity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

@Singleton
class SimilarPhotoAnalyzer @Inject constructor(
    private val resolver: ContentResolver,
) {
    data class Result(
        val fingerprints: List<PhotoFingerprintEntity>,
        val groups: List<SimilarGroupEntity>,
        val members: List<SimilarGroupPhotoEntity>,
    )

    fun analyze(photos: List<PhotoEntity>): Result {
        val now = System.currentTimeMillis()
        val fps = photos.mapNotNull { photo -> fingerprintOrNull(photo, now) }
        return buildGroups(photos = photos, fingerprints = fps, now = now).copy(fingerprints = fps)
    }

    fun fingerprintOrNull(photo: PhotoEntity, now: Long = System.currentTimeMillis()): PhotoFingerprintEntity? {
        if (photo.isRaw || photo.isGif || photo.width <= 0 || photo.height <= 0) return null
        return runCatching { fingerprint(photo, now) }.getOrNull()
    }

    fun buildGroups(
        photos: List<PhotoEntity>,
        fingerprints: List<PhotoFingerprintEntity>,
        now: Long = System.currentTimeMillis(),
    ): Result {
        val byId = photos.associateBy { it.id }
        val ranked = fingerprints.distinctBy { it.photoId }.filter { it.photoId in byId }
            .sortedWith(compareByDescending<PhotoFingerprintEntity> { it.qualityScore }
                .thenByDescending {
                    val photo = byId.getValue(it.photoId)
                    photo.width.toLong() * photo.height
                }.thenBy { it.photoId })
        val fpById = ranked.associateBy { it.photoId }
        val colors = ranked.associate { it.photoId to parseRgb(it.colorHistogram) }
        val bucketIndex = buildCandidateBuckets(ranked)
        val groups = mutableListOf<SimilarGroupEntity>()
        val members = mutableListOf<SimilarGroupPhotoEntity>()
        val used = mutableSetOf<Long>()

        // Compare each member against the recommended image, so temporal adjacency or
        // a shared screenshot resolution never forms a group on its own.
        ranked.forEach { anchor ->
            if (anchor.photoId in used) return@forEach
            val first = byId.getValue(anchor.photoId)
            val matches = hashBucketKeys(anchor).asSequence()
                .flatMap { key -> bucketIndex[key].orEmpty().asSequence() }
                .filter { it != anchor.photoId && it !in used }
                .distinct()
                .take(360)
                .mapNotNull { id ->
                    val other = fpById.getValue(id)
                    val second = byId.getValue(id)
                    if (!similarAspectRatio(first, second)) return@mapNotNull null
                    val p = hamming(anchor.pHash, other.pHash)
                    val d = hamming(anchor.dHash, other.dHash)
                    val a = hamming(anchor.aHash, other.aHash)
                    val color = colorDistance(colors[anchor.photoId], colors[id])
                    val close = p <= 10 && d <= 12 && color <= 94
                    val comparable = p <= 16 && d <= 10 && a <= 14 && color <= 70
                    if (close || comparable) id to (1.0 - (p + d + a) / 192.0) else null
                }.toList()
            if (matches.isEmpty()) return@forEach

            val ids = listOf(anchor.photoId) + matches.map { it.first }
            val groupPhotos = ids.map(byId::getValue)
            val earliest = groupPhotos.minOf { it.dateTaken }
            val latest = groupPhotos.maxOf { it.dateTaken }
            val type = when {
                groupPhotos.all { it.isScreenshot } -> "similar_screenshot"
                earliest > 0L && latest - earliest <= 6_000L &&
                    groupPhotos.all { it.folderPath == first.folderPath } -> "similar_burst"
                else -> "similar"
            }
            val groupId = "$type-${UUID.nameUUIDFromBytes(ids.sorted().joinToString("|").toByteArray())}"
            groups += SimilarGroupEntity(
                id = groupId,
                bestPhotoId = anchor.photoId,
                type = type,
                averageSimilarity = matches.map { it.second }.average(),
                createdAt = now,
                updatedAt = now,
            )
            members += SimilarGroupPhotoEntity(groupId, anchor.photoId, similarity = 1.0, isBest = true)
            matches.forEach { (id, score) ->
                members += SimilarGroupPhotoEntity(groupId, id, similarity = score)
            }
            used += ids
        }

        return Result(emptyList(), groups, members)
    }

    private fun similarAspectRatio(first: PhotoEntity, second: PhotoEntity): Boolean {
        val left = first.width.toLong() * second.height
        val right = second.width.toLong() * first.height
        return left > 0L && right > 0L && abs(left - right) <= maxOf(left, right) * 0.12
    }

    private fun fingerprint(photo: PhotoEntity, now: Long): PhotoFingerprintEntity? {
        val bitmap = decodeSampledBitmap(Uri.parse(photo.uri)) ?: return null
        val small = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        val dctBitmap = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        if (bitmap != small && bitmap != dctBitmap) bitmap.recycle()
        val gray = IntArray(9 * 8)
        var sum = 0L
        var redSum = 0L
        var greenSum = 0L
        var blueSum = 0L
        for (y in 0 until 8) {
            for (x in 0 until 9) {
                val c = small.getPixel(x, y)
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val lum = (r * 299 + g * 587 + b * 114) / 1000
                gray[y * 9 + x] = lum
                if (x < 8) {
                    sum += lum.toLong()
                    redSum += r.toLong()
                    greenSum += g.toLong()
                    blueSum += b.toLong()
                }
            }
        }
        val avg = (sum / 64).toInt()
        val avgR = (redSum / 64).toInt()
        val avgG = (greenSum / 64).toInt()
        val avgB = (blueSum / 64).toInt()
        var aHash = 0L
        var dHash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                if (gray[y * 9 + x] >= avg) aHash = aHash or (1L shl bit)
                if (gray[y * 9 + x] > gray[y * 9 + x + 1]) dHash = dHash or (1L shl bit)
                bit++
            }
        }
        small.recycle()
        val pHash = computeDctPHash(dctBitmap)
        dctBitmap.recycle()
        val sharpness = estimateSharpness(gray)
        val exposure = (avg / 255.0).coerceIn(0.0, 1.0)
        val exposureScore = 1.0 - abs(exposure - 0.5) * 1.6
        val quality = (sharpness * 0.65 + exposureScore.coerceIn(0.0, 1.0) * 0.35).coerceIn(0.0, 1.0)
        return PhotoFingerprintEntity(
            photoId = photo.id,
            pHash = pHash,
            dHash = dHash,
            aHash = aHash,
            colorHistogram = "avg=$avg;rgb=$avgR,$avgG,$avgB",
            pHashPrefix = pHash ushr 48,
            qualityScore = quality,
            sharpness = sharpness,
            exposure = exposure,
            computedAt = now,
        )
    }

    private fun decodeSampledBitmap(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        while (maxSide / sample > 384) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample.coerceAtLeast(1)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
    }

    private fun estimateSharpness(gray: IntArray): Double {
        var total = 0.0
        var count = 0
        for (y in 1 until 7) {
            for (x in 1 until 8) {
                val center = gray[y * 9 + x]
                val lap = abs(center * 4 - gray[y * 9 + x - 1] - gray[y * 9 + x + 1] - gray[(y - 1) * 9 + x] - gray[(y + 1) * 9 + x])
                total += lap / 255.0
                count++
            }
        }
        return if (count == 0) 0.0 else (total / count).coerceIn(0.0, 1.0)
    }

    private fun buildCandidateBuckets(fingerprints: List<PhotoFingerprintEntity>): Map<String, List<Long>> {
        val buckets = mutableMapOf<String, MutableList<Long>>()
        fingerprints.forEach { fp ->
            hashBucketKeys(fp).forEach { key -> buckets.getOrPut(key) { mutableListOf() } += fp.photoId }
        }
        return buckets
    }

    private fun hashBucketKeys(fp: PhotoFingerprintEntity): List<String> = listOf(
        "p16a:${fp.pHash ushr 48}",
        "p16b:${(fp.pHash ushr 32) and 0xFFFF}",
        "p16c:${(fp.pHash ushr 16) and 0xFFFF}",
        "d16a:${fp.dHash ushr 48}",
        "d16b:${(fp.dHash ushr 32) and 0xFFFF}",
        "a16:${fp.aHash ushr 48}",
    )

    private fun computeDctPHash(bitmap: Bitmap): Long {
        val pixels = DoubleArray(32 * 32)
        for (y in 0 until 32) {
            for (x in 0 until 32) {
                val c = bitmap.getPixel(x, y)
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                pixels[y * 32 + x] = ((r * 299 + g * 587 + b * 114) / 1000).toDouble() - 128.0
            }
        }
        val coeffs = DoubleArray(64)
        var index = 0
        for (v in 0 until 8) {
            for (u in 0 until 8) {
                var sum = 0.0
                for (y in 0 until 32) {
                    val cy = cos(((2 * y + 1) * v * PI) / 64.0)
                    for (x in 0 until 32) {
                        val cx = cos(((2 * x + 1) * u * PI) / 64.0)
                        sum += pixels[y * 32 + x] * cx * cy
                    }
                }
                val au = if (u == 0) 1.0 / sqrt(2.0) else 1.0
                val av = if (v == 0) 1.0 / sqrt(2.0) else 1.0
                coeffs[index++] = 0.25 * au * av * sum
            }
        }
        val median = coeffs.drop(1).sorted()[31]
        var hash = 0L
        for (i in 1 until coeffs.size) {
            if (coeffs[i] > median) hash = hash or (1L shl i)
        }
        return hash
    }

    private fun colorDistance(first: IntArray?, second: IntArray?): Int {
        if (first == null || second == null) return Int.MAX_VALUE
        return abs(first[0] - second[0]) + abs(first[1] - second[1]) + abs(first[2] - second[2])
    }

    private fun parseRgb(value: String): IntArray? {
        val rgb = value.substringAfter("rgb=", "").substringBefore(';')
        if (rgb.isBlank()) return null
        val parts = rgb.split(',').mapNotNull { it.toIntOrNull() }
        return if (parts.size == 3) intArrayOf(parts[0], parts[1], parts[2]) else null
    }

    private fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)
}
