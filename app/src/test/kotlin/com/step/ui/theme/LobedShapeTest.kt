package com.step.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LobedShapeTest {
    @Test
    fun cookieStartsOnALobeAndRepeatsNineTimes() {
        val turn = (2 * PI).toFloat()
        assertEquals(0.988f, LobedShape.COOKIE.radiusAt(0f), 0.001f)
        assertEquals(LobedShape.COOKIE.radiusAt(0f), LobedShape.COOKIE.radiusAt(turn / 9), 0.001f)
        assertEquals(0.852f, LobedShape.COOKIE.radiusAt(turn / 18), 0.001f)
    }

    @Test
    fun cloverStartsInADip() {
        assertTrue(LobedShape.CLOVER.radiusAt(0f) < LobedShape.CLOVER.radiusAt((PI / 4).toFloat()))
    }

    @Test
    fun everyShapeStaysInsideItsBounds() {
        LobedShape.entries.forEach { shape ->
            val outline = shape.createOutline(Size(200f, 200f), LayoutDirection.Ltr, Density(1f)) as Outline.Generic
            val bounds = outline.path.getBounds()
            assertTrue("$shape $bounds", bounds.left >= 0f && bounds.top >= 0f && bounds.right <= 200f && bounds.bottom <= 200f)
            assertTrue("$shape $bounds", bounds.width > 150f && bounds.height > 150f)
        }
    }
}
