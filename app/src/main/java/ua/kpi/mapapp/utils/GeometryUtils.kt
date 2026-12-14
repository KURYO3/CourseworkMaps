package ua.kpi.mapapp.utils

import ua.kpi.mapapp.data.models.Coordinates
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeometryUtils {

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineDistanceMeters(a: Coordinates, b: Coordinates): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)

        val h = sin(dLat / 2).pow(2) +
                cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt(1 - h))
    }

    fun distanceToSegmentMeters(
        point: Coordinates,
        segStart: Coordinates,
        segEnd: Coordinates
    ): Double {
        val refLatRad = Math.toRadians(point.latitude)
        val metersPerDegLat = 111_132.92
        val metersPerDegLon = 111_319.49 * cos(refLatRad)

        val px = (point.longitude - segStart.longitude) * metersPerDegLon
        val py = (point.latitude - segStart.latitude) * metersPerDegLat
        val sx = (segEnd.longitude - segStart.longitude) * metersPerDegLon
        val sy = (segEnd.latitude - segStart.latitude) * metersPerDegLat

        val segLenSquared = sx * sx + sy * sy
        if (segLenSquared == 0.0) return hypot(px, py)

        val t = ((px * sx + py * sy) / segLenSquared).coerceIn(0.0, 1.0)
        return hypot(px - t * sx, py - t * sy)
    }

    // Обмежуємо пошук сегмента, щоб позиція не перескакувала на перетинах і розворотах.
    fun distanceToPolylineInRange(
        point: Coordinates,
        polyline: List<Coordinates>,
        startIndex: Int = 0,
        endIndex: Int = polyline.lastIndex - 1
    ): Pair<Double, Int> {
        if (polyline.isEmpty()) return Double.MAX_VALUE to 0
        if (polyline.size == 1) return haversineDistanceMeters(point, polyline[0]) to 0

        val safeStart = startIndex.coerceIn(0, polyline.lastIndex - 1)
        val safeEnd = endIndex.coerceIn(safeStart, polyline.lastIndex - 1)

        var minDistance = Double.MAX_VALUE
        var closestSegmentIndex = safeStart

        for (i in safeStart..safeEnd) {
            val dist = distanceToSegmentMeters(point, polyline[i], polyline[i + 1])
            if (dist < minDistance) {
                minDistance = dist
                closestSegmentIndex = i
            }
        }
        return minDistance to closestSegmentIndex
    }

    /** Відстань уздовж полілінії від позиції на [fromSegmentIndex] до точки [toPointIndex]. */
    fun distanceAlongPolylineMeters(
        currentLocation: Coordinates,
        polyline: List<Coordinates>,
        fromSegmentIndex: Int,
        toPointIndex: Int
    ): Int {
        if (polyline.size < 2) return 0
        val clampedTarget = toPointIndex.coerceIn(0, polyline.lastIndex)
        if (clampedTarget <= fromSegmentIndex) return 0

        val nextVertexIdx = (fromSegmentIndex + 1).coerceAtMost(polyline.lastIndex)
        var total = haversineDistanceMeters(currentLocation, polyline[nextVertexIdx])
        for (i in nextVertexIdx until clampedTarget) {
            total += haversineDistanceMeters(polyline[i], polyline[i + 1])
        }
        return total.toInt()
    }
}