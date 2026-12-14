package ua.kpi.mapapp.server

import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Test
import ua.kpi.mapapp.server.config.AppConfig
import ua.kpi.mapapp.server.plugins.JwtService

class PoiAlertModuleApiTest {

    private val testConfig = AppConfig(
        serverPort = 8080,
        dbUrl = "jdbc:postgresql://localhost:5432/mapapp",
        dbUser = "test",
        dbPassword = "test",
        jwtSecret = "test_secret_key_for_unit_tests_32_chars",
        jwtIssuer = "ua.kpi.mapapp.test",
        jwtAudience = "mapapp-test",
        jwtExpiresMs = 60_000L,
        stadiaApiKey = ""
    )

    @Test
    fun createPoiAndAlertRequireAuthentication() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val poiResp = client.post("/api/v1/pois") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Кав'ярня","type":"CAFE","latitude":50.45,"longitude":30.45}""")
        }
        assertEquals(HttpStatusCode.Unauthorized, poiResp.status)

        val alertResp = client.post("/api/v1/alerts") {
            contentType(ContentType.Application.Json)
            setBody("""{"type":"ACCIDENT","latitude":50.45,"longitude":30.45,"description":"ДТП на перехресті"}""")
        }
        assertEquals(HttpStatusCode.Unauthorized, alertResp.status)
    }

    @Test
    fun createPoiValidatesNameAndCategory() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val token = JwtService(testConfig).generateToken(1L, "user@kpi.ua")

        val shortName = client.post("/api/v1/pois") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"name":"А","type":"CAFE","latitude":50.45,"longitude":30.45}""")
        }
        assertEquals(HttpStatusCode.BadRequest, shortName.status)

        val badCategory = client.post("/api/v1/pois") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Нова точка","type":"UNKNOWN_TYPE","latitude":50.45,"longitude":30.45}""")
        }
        assertEquals(HttpStatusCode.BadRequest, badCategory.status)
    }

    @Test
    fun createAlertValidatesDescriptionLengthAndType() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val token = JwtService(testConfig).generateToken(1L, "user@kpi.ua")

        val shortDesc = client.post("/api/v1/alerts") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"type":"TRAFFIC_JAM","latitude":50.45,"longitude":30.45,"description":"ок"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, shortDesc.status)

        val badType = client.post("/api/v1/alerts") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"type":"METEORITE","latitude":50.45,"longitude":30.45,"description":"Перешкода на дорозі"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, badType.status)
    }
}