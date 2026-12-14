package ua.kpi.mapapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.mapapp.data.local.converter.RouteConverters
import ua.kpi.mapapp.data.local.entity.RouteEntity
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Maneuver
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode
import ua.kpi.mapapp.utils.GeometryUtils
import ua.kpi.mapapp.utils.PolylineDecoder

class RoutingUnitTest {

    @Test
    fun polylineDecoderHandlesEmptyAndValidPrecision6() {
        assertTrue(PolylineDecoder.decode("", precision = 6).isEmpty())

        // Тестові координати Polyline5 з точністю до п'яти десяткових знаків.
        val decoded = PolylineDecoder.decode("_p~iF~ps|U_ulLnnqC", precision = 5)
        assertEquals(2, decoded.size)
        assertEquals(38.5, decoded[0].latitude, 0.0001)
        assertEquals(-120.2, decoded[0].longitude, 0.0001)
        assertEquals(40.7, decoded[1].latitude, 0.0001)
        assertEquals(-120.95, decoded[1].longitude, 0.0001)
    }

    @Test
    fun geometryUtilsComputesDistanceAndClosestSegment() {
        val kpi = Coordinates(50.4490, 30.4570)
        val maidan = Coordinates(50.4501, 30.5241)

        val dist = GeometryUtils.haversineDistanceMeters(kpi, maidan)
        assertTrue("Очікувана відстань 4.5-5.0 км, отримано $dist", dist in 4500.0..5000.0)

        val polyline = listOf(
            Coordinates(50.4490, 30.4570),
            Coordinates(50.4495, 30.4900),
            Coordinates(50.4501, 30.5241)
        )
        val (distToLine, segIdx) = GeometryUtils.distanceToPolylineInRange(
            point = Coordinates(50.4495, 30.4900),
            polyline = polyline
        )
        assertTrue(distToLine < 5.0)
        assertTrue(segIdx in 0..1)

        val remaining = GeometryUtils.distanceAlongPolylineMeters(
            currentLocation = kpi,
            polyline = polyline,
            fromSegmentIndex = 0,
            toPointIndex = 2
        )
        assertTrue(remaining in 4500..5100)
    }

    @Test
    fun routeConvertersAndEntityRoundTripSafely() {
        val converters = RouteConverters()
        assertTrue(converters.toCoordinatesList("broken_json").isEmpty())
        assertTrue(converters.toManeuverList("broken_json").isEmpty())

        val route = Route(
            id = "route-1",
            userId = 3L,
            startName = "КПІ",
            endName = "Контрактова площа",
            startCoordinates = Coordinates(50.4490, 30.4570),
            endCoordinates = Coordinates(50.4653, 30.5166),
            transportMode = TransportMode.PUBLIC_TRANSPORT,
            distanceMetres = 8290,
            durationSeconds = 1917,
            polyline = listOf(Coordinates(50.4490, 30.4570), Coordinates(50.4653, 30.5166)),
            maneuvers = listOf(Maneuver(1, "Пройдіть до зупинки", 500, 360, 0, 1)),
            isFavorite = true,
            timestamp = 1_700_000_000_000L
        )

        val restored = RouteEntity.fromDomain(route).toDomain()
        assertEquals(route, restored)
    }
}