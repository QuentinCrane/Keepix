package com.futureape.kanleme.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.annotation.UiThreadTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MorphRegistryLifecycleTest {
    @Test
    @UiThreadTest
    fun poppingUpToAnotherDestinationReleasesTheRemovedEntrysOrigin() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        val registry = MorphRegistry()
        registry.navigateTo("home")
        val origin = MorphOrigin(
            id = "home/cover", owner = "home", bounds = Rect(0f, 0f, 10f, 10f),
            cornerRadius = 0.dp, color = Color.Black, image = null, icon = null, tint = Color.White,
        )
        registry.pending = origin
        registry.navigateTo("viewer")
        registry.observeEntryLifecycle("viewer", owner.lifecycle)
        registry.setReturnOriginAvailable("viewer", false)
        registry.navigateTo("profile")
        registry.releaseDisposed("viewer")
        assertEquals(origin, registry.originFor("viewer"))

        owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)

        assertNull(registry.originFor("viewer"))
        assertTrue(registry.isReturnOriginAvailable("viewer"))
    }
}
