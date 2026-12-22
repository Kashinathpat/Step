package com.step.domain

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class Pt(val x: Float, val y: Float)

data class KmMarker(val label: String, val at: Pt)

data class RouteLayout(val points: List<Pt>, val markers: List<KmMarker>) {
    val last: Pt? get() = points.lastOrNull()
    val first: Pt? get() = points.firstOrNull()
}

object RouteGeometry {
    private const val MIN_SPAN = 1e-9

    fun layout(
        track: List<TrackPoint>,
        width: Float,
        height: Float,
        padding: Float,
        maxPoints: Int = 400,
        maxMarkers: Int = 10,
        markerGap: Float = 0f,
    ): RouteLayout {
        if (track.isEmpty()) return RouteLayout(emptyList(), emptyList())
        val lat0 = Math.toRadians(track.map { it.latitude }.average())
        val raw = track.map { Pair(it.longitude * cos(lat0), -it.latitude) }
        val minX = raw.minOf { it.first }
        val maxX = raw.maxOf { it.first }
        val minY = raw.minOf { it.second }
        val maxY = raw.maxOf { it.second }
        val spanX = maxX - minX
        val spanY = maxY - minY
        val availableW = max(width - 2 * padding, 1f)
        val availableH = max(height - 2 * padding, 1f)
        val scale = when {
            spanX < MIN_SPAN && spanY < MIN_SPAN -> 0.0
            else -> min(availableW / max(spanX, MIN_SPAN), availableH / max(spanY, MIN_SPAN))
        }
        val offsetX = padding + (availableW - spanX * scale) / 2
        val offsetY = padding + (availableH - spanY * scale) / 2
        val projected = raw.map { Pt((offsetX + (it.first - minX) * scale).toFloat(), (offsetY + (it.second - minY) * scale).toFloat()) }

        return RouteLayout(decimate(projected, maxPoints), spaced(markers(track, projected, maxMarkers), listOf(projected.first(), projected.last()), markerGap))
    }

    // A route walked twice puts its markers on top of each other; only the first of each cluster stays.
    private fun spaced(markers: List<KmMarker>, ends: List<Pt>, gap: Float): List<KmMarker> =
        markers.fold(emptyList()) { kept, marker ->
            val taken = ends + kept.map { it.at }
            if (taken.any { hypot(it.x - marker.at.x, it.y - marker.at.y) < gap }) kept else kept + marker
        }

    private fun decimate(points: List<Pt>, maxPoints: Int): List<Pt> {
        if (points.size <= maxPoints) return points
        val step = ceil(points.size.toDouble() / maxPoints).toInt()
        val kept = points.filterIndexed { i, _ -> i % step == 0 }
        return if (kept.last() == points.last()) kept else kept + points.last()
    }

    private fun markers(track: List<TrackPoint>, projected: List<Pt>, maxMarkers: Int): List<KmMarker> {
        val kilometers = (track.last().distanceMeters / 1000).toInt()
        if (kilometers < 1) return emptyList()
        val all = (1..kilometers).mapNotNull { km ->
            val target = km * 1000.0
            val i = track.indexOfFirst { it.distanceMeters >= target }
            if (i <= 0) return@mapNotNull null
            val before = track[i - 1]
            val gap = track[i].distanceMeters - before.distanceMeters
            val fraction = if (gap <= 0.0) 1f else ((target - before.distanceMeters) / gap).toFloat()
            val a = projected[i - 1]
            val b = projected[i]
            KmMarker("$km", Pt(a.x + (b.x - a.x) * fraction, a.y + (b.y - a.y) * fraction))
        }
        if (all.size <= maxMarkers) return all
        val step = ceil(all.size.toDouble() / maxMarkers).toInt()
        return all.filterIndexed { i, _ -> (i + 1) % step == 0 }
    }
}
