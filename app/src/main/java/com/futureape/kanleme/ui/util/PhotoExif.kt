package com.futureape.kanleme.ui.util

import android.content.Context
import androidx.exifinterface.media.ExifInterface
import com.futureape.kanleme.data.local.PhotoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

internal data class PhotoExif(
    val readable: Boolean,
    val camera: String? = null,
    val lens: String? = null,
    val focalLength: String? = null,
    val aperture: String? = null,
    val iso: String? = null,
    val shutter: String? = null,
    val takenAt: String? = null,
)

internal suspend fun readPhotoExif(context: Context, photo: PhotoEntity): PhotoExif = withContext(Dispatchers.IO) {
    val unavailable = PhotoExif(readable = false)
    val uri = resolveOriginalPhotoUri(context, photo) ?: return@withContext unavailable
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val exif = ExifInterface(input)
            val decimals = DecimalFormat("0.######", DecimalFormatSymbols.getInstance(Locale.ROOT))
            PhotoExif(
                readable = true,
                camera = joinedExifText(exif.text(ExifInterface.TAG_MAKE), exif.text(ExifInterface.TAG_MODEL)),
                lens = joinedExifText(exif.text(ExifInterface.TAG_LENS_MAKE), exif.text(ExifInterface.TAG_LENS_MODEL)),
                focalLength = exif.positiveNumber(ExifInterface.TAG_FOCAL_LENGTH)?.let { decimals.format(it) + " mm" },
                aperture = exif.positiveNumber(ExifInterface.TAG_F_NUMBER)?.let { "f/" + decimals.format(it) },
                iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0)
                    .takeIf { it > 0 }?.toString(),
                shutter = exif.positiveNumber(ExifInterface.TAG_EXPOSURE_TIME)?.let { seconds ->
                    val reciprocal = 1.0 / seconds
                    val fraction = reciprocal.roundToLong()
                    if (fraction in 2L..1_000_000L && abs(reciprocal - fraction) / fraction < 0.02) {
                        "1/" + fraction + " s"
                    } else decimals.format(seconds) + " s"
                },
                takenAt = exif.text(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { time ->
                    val day = time.substringBefore(' ')
                    day.replace(':', '-') + time.substring(day.length)
                },
            )
        } ?: unavailable
    } catch (_: IOException) {
        unavailable
    } catch (_: SecurityException) {
        unavailable
    } catch (_: IllegalArgumentException) {
        unavailable
    }
}

private fun ExifInterface.text(tag: String): String? = getAttribute(tag)?.trim()?.takeIf { it.isNotEmpty() }

private fun ExifInterface.positiveNumber(tag: String): Double? = getAttributeDouble(tag, 0.0).takeIf { it.isFinite() && it > 0 }

private fun joinedExifText(make: String?, model: String?): String? = when {
    make == null -> model
    model == null -> make
    model.equals(make, ignoreCase = true) || model.startsWith(make + " ", ignoreCase = true) -> model
    else -> make + " " + model
}
