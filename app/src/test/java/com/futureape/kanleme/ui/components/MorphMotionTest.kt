package com.futureape.kanleme.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphMotionTest {
    private val source = Rect(24f, 80f, 160f, 200f)
    private val target = Rect(0f, 0f, 1080f, 1920f)

    @Test fun boundsKeepBothEndpointsAndClampOvershoot() {
        assertEquals(source, MorphMotion.bounds(source, target, -0.1f))
        assertEquals(target, MorphMotion.bounds(source, target, 1.1f))
        val half = MorphMotion.bounds(source, target, 0.5f)
        assertEquals(12f, half.left, 0f)
        assertEquals(1060f, half.bottom, 0f)
    }

    @Test fun reversingTheClockRetracesExactlyTheSameGeometry() {
        val outward = MorphMotion.bounds(source, target, 0.6f)
        val inward = MorphMotion.bounds(target, source, 0.4f)
        assertEquals(outward.left, inward.left, 0.0001f)
        assertEquals(outward.width, inward.width, 0.0001f)
        assertEquals(outward.height, inward.height, 0.0001f)
    }

    @Test fun sourceAndDestinationOverlapDuringHandoff() {
        assertEquals(0f, MorphMotion.contentAlpha(0f), 0f)
        assertTrue(MorphMotion.contentAlpha(0.45f) > 0f)
        assertTrue(MorphMotion.sourceAlpha(0.45f) > 0f)
        assertEquals(1f, MorphMotion.contentAlpha(1f), 0f)
        assertEquals(0f, MorphMotion.sourceAlpha(1f), 0f)
        assertEquals(0f, MorphMotion.imageHandoff(0.65f), 0f)
        assertEquals(1f, MorphMotion.imageHandoff(1f), 0.0001f)
        assertEquals(1f, MorphMotion.photoBackdropAlpha(0.72f), 0f)
    }

    @Test fun partialReturnsTakeLessTime() {
        assertTrue(MorphMotion.duration(0.2f, 0f) < MorphMotion.DurationMillis)
        assertEquals(0, MorphMotion.duration(0f, 0f))
    }

    @Test fun photoMorphMatchesTheCardCropAndTheViewerFitForEachAspectRatio() {
        val card = Rect(70f, 360f, 930f, 980f)
        val viewport = Rect(0f, 0f, 1000f, 1800f)
        val photos = listOf(
            Size(4000f, 1000f) to Rect(0f, 775f, 1000f, 1025f),
            Size(1000f, 3000f) to Rect(200f, 0f, 800f, 1800f),
            Size(1200f, 1200f) to Rect(0f, 400f, 1000f, 1400f),
        )

        photos.forEach { (decodedSize, viewerPhoto) ->
            val motion = PhotoMorphGeometry(card, viewport, decodedSize)
            assertEquals(card, motion.clipBounds(0f))
            for (end in listOf(motion.imageBounds(1f), motion.clipBounds(1f))) {
                assertEquals(viewerPhoto.left, end.left, 0.001f)
                assertEquals(viewerPhoto.top, end.top, 0.001f)
                assertEquals(viewerPhoto.right, end.right, 0.001f)
                assertEquals(viewerPhoto.bottom, end.bottom, 0.001f)
            }

            // The same frames are used in reverse when returning to the card.
            for (progress in listOf(1f, 0.9f, 0.5f, 0.1f, 0f)) {
                val image = motion.imageBounds(progress)
                val clip = motion.clipBounds(progress)
                assertEquals(decodedSize.width / decodedSize.height, image.width / image.height, 0.0001f)
                assertEquals(clip.center.x, image.center.x, 0.0001f)
                assertEquals(clip.center.y, image.center.y, 0.0001f)
                assertTrue(image.width >= clip.width - 0.001f && image.height >= clip.height - 0.001f)
            }
        }
    }

    @Test fun decodedOrientationDistinguishesAPanoramaFromARegionPreview() {
        fun preview(size: Size) = object : Painter() {
            override val intrinsicSize = size
            override fun DrawScope.onDraw() = Unit
        }

        val candidate = MorphPhoto(photoId = 1L, version = 0L, painter = null, regionViewerCandidate = true)
        assertNull(candidate.decodedSize)
        assertTrue(candidate.usesRegionViewer)
        assertFalse(candidate.copy(painter = preview(Size(4000f, 1000f))).usesRegionViewer)
        assertTrue(candidate.copy(painter = preview(Size(1000f, 4000f))).usesRegionViewer)
    }

    @Test fun nestedReturnUsesItsOwnSourceAndDisposedEntriesAreReleased() {
        val registry = MorphRegistry()
        registry.navigateTo("home")
        val first = MorphOrigin("home/card", "home", source)
        registry.pending = first
        registry.navigateTo("detail")
        assertTrue(registry.hasOrigin("home", "detail"))
        assertFalse(registry.hasOrigin("detail", "home"))
        registry.pending = MorphOrigin("detail/photo", "detail", source)
        registry.navigateTo("viewer")
        registry.navigateTo("detail")
        assertEquals("viewer", registry.movingEntryId)
        registry.releaseDisposed("viewer")
        assertNull(registry.originFor("viewer"))
        registry.navigateTo("home")
        assertEquals("detail", registry.movingEntryId)
        assertEquals(first, registry.originFor("detail"))
    }

    @Test fun inlineOverlaysConsumeTheirOwnAnchorOnce() {
        val registry = MorphRegistry()
        val anchor = MorphOrigin("home/card", "home", source)
        registry.pending = anchor
        assertEquals(anchor, registry.takePending("home"))
        assertNull(registry.takePending("home"))
        registry.pending = anchor
        assertNull(registry.takePending("detail"))
    }

    @Test fun reopeningDuringCollapseRetainsTheSameOrigin() {
        val registry = MorphRegistry()
        registry.navigateTo("home")
        val first = MorphOrigin("home/card", "home", source)
        registry.pending = first
        registry.navigateTo("detail")
        registry.navigateTo("home")
        registry.navigateTo("detail")
        assertEquals("detail", registry.movingEntryId)
        assertEquals(first, registry.originFor("detail"))
    }
}
