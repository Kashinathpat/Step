package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot

class RouteGeometryTest {
    private fun track(vararg northEast: Pair<Double, Double>, lat0: Double = 12.0, lon0: Double = 77.0): List<TrackPoint> {
        var distance = 0.0
        var previous: Pair<Double, Double>? = null
        return northEast.mapIndexed { i, (north, east) ->
            previous?.let { distance += hypot(north - it.first, east - it.second) }
            previous = north to east
            TrackPoint(i * 1_000L, lat0 + north / 111_195.0, lon0 + east / (111_195.0 * cos(Math.toRadians(lat0))), distance)
        }
    }

    @Test
    fun emptyTrackHasNothingToDraw() {
        val layout = RouteGeometry.layout(emptyList(), 300f, 150f, 10f)
        assertTrue(layout.points.isEmpty() && layout.markers.isEmpty())
        assertEquals(null, layout.last)
    }

    @Test
    fun singlePointSitsInTheCenter() {
        val layout = RouteGeometry.layout(track(0.0 to 0.0), 300f, 150f, 10f)
        assertEquals(Pt(150f, 75f), layout.points.single())
    }

    @Test
    fun northIsUpOnTheScreen() {
        val layout = RouteGeometry.layout(track(0.0 to 0.0, 100.0 to 0.0), 300f, 150f, 10f)
        assertTrue(layout.last!!.y < layout.first!!.y)
        assertEquals(layout.first!!.x, layout.last!!.x, 0.01f)
    }

    @Test
    fun aTallRouteFitsTheHeightAndIsCenteredHorizontally() {
        val layout = RouteGeometry.layout(track(0.0 to 0.0, 200.0 to 0.0), 300f, 150f, 10f)
        assertEquals(10f, layout.last!!.y, 0.1f)
        assertEquals(140f, layout.first!!.y, 0.1f)
        assertEquals(150f, layout.first!!.x, 0.1f)
    }

    @Test
    fun aWideRouteFitsTheWidth() {
        val layout = RouteGeometry.layout(track(0.0 to 0.0, 0.0 to 400.0), 300f, 150f, 10f)
        assertEquals(10f, layout.first!!.x, 0.1f)
        assertEquals(290f, layout.last!!.x, 0.1f)
        assertEquals(75f, layout.first!!.y, 0.1f)
    }

    @Test
    fun shapeIsPreservedWithoutStretching() {
        val layout = RouteGeometry.layout(track(0.0 to 0.0, 100.0 to 0.0, 100.0 to 100.0), 400f, 200f, 0f)
        val vertical = layout.points[0].y - layout.points[1].y
        val horizontal = layout.points[2].x - layout.points[1].x
        assertEquals(vertical, horizontal, 0.5f)
    }

    @Test
    fun everyPointStaysInsideThePadding() {
        val points = (0..50).map { it * 7.0 to kotlin.math.sin(it / 5.0) * 60 }
        val layout = RouteGeometry.layout(track(*points.toTypedArray()), 320f, 160f, 14f)
        assertTrue(layout.points.all { it.x in 13.9f..306.1f && it.y in 13.9f..146.1f })
    }

    @Test
    fun kilometerMarkersSitAtTheRightDistanceAlongTheRoute() {
        val layout = RouteGeometry.layout(track(0.0 to 0.0, 500.0 to 0.0, 1_000.0 to 0.0, 1_500.0 to 0.0, 2_000.0 to 0.0, 2_300.0 to 0.0), 200f, 400f, 0f)
        assertEquals(listOf("1", "2"), layout.markers.map { it.label })
        val total = layout.first!!.y - layout.last!!.y
        assertEquals(total * 1_000 / 2_300, layout.first!!.y - layout.markers[0].at.y, 0.5f)
        assertEquals(total * 2_000 / 2_300, layout.first!!.y - layout.markers[1].at.y, 0.5f)
    }

    @Test
    fun markersInterpolateBetweenPoints() {
        val layout = RouteGeometry.layout(track(0.0 to 0.0, 1_500.0 to 0.0), 200f, 300f, 0f)
        assertEquals(1, layout.markers.size)
        assertEquals(layout.first!!.y - (layout.first!!.y - layout.last!!.y) * 1_000 / 1_500, layout.markers[0].at.y, 0.5f)
    }

    @Test
    fun shortRoutesHaveNoMarkers() {
        assertTrue(RouteGeometry.layout(track(0.0 to 0.0, 600.0 to 0.0), 200f, 300f, 0f).markers.isEmpty())
    }

    @Test
    fun longRoutesKeepAtMostTheMarkerLimit() {
        val points = (0..30).map { it * 500.0 to 0.0 }.toTypedArray()
        val layout = RouteGeometry.layout(track(*points), 200f, 400f, 0f, maxMarkers = 10)
        assertTrue(layout.markers.size <= 10)
        assertTrue(layout.markers.isNotEmpty())
    }

    @Test
    fun hugeTracksAreThinnedButKeepTheEnd() {
        val points = (0..2_000).map { it * 2.0 to kotlin.math.sin(it / 40.0) * 30 }.toTypedArray()
        val full = RouteGeometry.layout(track(*points), 300f, 150f, 8f, maxPoints = 5_000)
        val thin = RouteGeometry.layout(track(*points), 300f, 150f, 8f, maxPoints = 300)
        assertTrue(thin.points.size <= 301)
        assertTrue(thin.points.size < full.points.size)
        assertEquals(full.last, thin.last)
        assertEquals(full.first, thin.first)
    }

    @Test
    fun markersOnARouteWalkedTwiceDoNotPileUp() {
        val out = (0..200).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0001, 77.0, it * 11.1) }
        val back = (1..200).map { TrackPoint((200 + it) * 10_000L, 12.0 + (200 - it) * 0.0001, 77.0, (200 + it) * 11.1) }
        val all = RouteGeometry.layout(out + back, 400f, 240f, 20f).markers
        val spaced = RouteGeometry.layout(out + back, 400f, 240f, 20f, markerGap = 45f).markers
        assertEquals(4, all.size)
        assertTrue(spaced.size in 1 until all.size)
        val start = RouteGeometry.layout(out + back, 400f, 240f, 20f).first!!
        spaced.forEach { assertTrue("clear of the start", kotlin.math.hypot(it.at.x - start.x, it.at.y - start.y) >= 45f) }
        spaced.forEach { a -> spaced.filter { it != a }.forEach { b -> assertTrue(kotlin.math.hypot(a.at.x - b.at.x, a.at.y - b.at.y) >= 45f) } }
    }
}
