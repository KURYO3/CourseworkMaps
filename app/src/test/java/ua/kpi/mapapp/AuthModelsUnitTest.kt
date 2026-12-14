package ua.kpi.mapapp

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.kpi.mapapp.data.local.Converters
import ua.kpi.mapapp.data.local.entity.UserEntity
import ua.kpi.mapapp.data.models.PoiType

class AuthModelsUnitTest {

    private val converters = Converters()

    @Test
    fun poiTypeConvertersRoundTripAllValues() {
        for (type in PoiType.entries) {
            val serialized = converters.fromPoiType(type)
            val restored = converters.toPoiType(serialized)
            assertEquals(type, restored)
        }
    }

    @Test
    fun userEntityMapsToDomainUserWithPublicFieldsOnly() {
        val entity = UserEntity(
            id = 7L,
            name = "Христина",
            email = "khrystyna@kpi.ua",
            passwordHash = "secret_hash",
            salt = "random_salt",
            createdAt = 1_700_000_000_000L
        )

        val user = entity.toUser()
        assertEquals("7", user.id)
        assertEquals("Христина", user.name)
        assertEquals("khrystyna@kpi.ua", user.email)
    }
}