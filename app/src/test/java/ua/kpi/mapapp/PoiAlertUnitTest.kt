package ua.kpi.mapapp

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.mapapp.data.local.converter.PoiAlertConverters
import ua.kpi.mapapp.data.local.dao.InMemoryPoiCacheDao
import ua.kpi.mapapp.data.local.entity.PoiCacheEntity
import ua.kpi.mapapp.data.models.AlertType
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.PoiType

class PoiAlertUnitTest {

    private val alertConverters = PoiAlertConverters()

    @Test
    fun alertTypeConverterHandlesValidAndUnknownValues() {
        for (type in AlertType.entries) {
            val raw = alertConverters.fromAlertType(type)
            assertEquals(type, alertConverters.toAlertType(raw))
        }
        assertNull(alertConverters.toAlertType("UNKNOWN_ALERT"))
        assertNull(alertConverters.toAlertType(null))
    }

    @Test
    fun poiCacheEntityPreservesAuthorAndCoordinates() {
        val poi = POI(
            id = "user_1",
            name = "Кав'ярня КПІ",
            type = PoiType.CAFE,
            latitude = 50.449,
            longitude = 30.457,
            address = "просп. Берестейський, 37",
            description = "08:00-21:00",
            authorId = "12"
        )
        val restored = PoiCacheEntity.fromDomain(poi).toDomain()
        assertEquals(poi, restored)
    }

    @Test
    fun inMemoryPoiCacheFiltersByBoundsAndDeletesById() = runBlocking {
        val dao = InMemoryPoiCacheDao()
        val kpi = PoiCacheEntity("p1", "КПІ", PoiType.PARK, 50.449, 30.457, updatedAt = 2000L)
        val lviv = PoiCacheEntity("p2", "Львів", PoiType.CAFE, 49.84, 24.03, updatedAt = 500L)

        dao.upsertAll(listOf(kpi, lviv))

        val inKyiv = dao.getInBounds(50.40, 50.50, 30.40, 30.60)
        assertEquals(1, inKyiv.size)
        assertEquals("p1", inKyiv.first().id)

        dao.deleteOlderThan(1000L)
        assertTrue(dao.getInBounds(49.0, 50.0, 23.0, 25.0).isEmpty())

        dao.deleteById("p1")
        assertTrue(dao.getInBounds(50.40, 50.50, 30.40, 30.60).isEmpty())
    }
}