package ua.kpi.mapapp.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.mapapp.server.config.AppConfig
import ua.kpi.mapapp.server.plugins.JwtService

class RoutingModuleApiTest {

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
    fun healthReturnsServiceUnavailableWhenDatabaseNotInitialized() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val response = client.get("/api/v1/health")
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        assertTrue(response.bodyAsText().contains("unavailable"))
    }

    @Test
    fun routesEndpointRequiresAuthentication() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/routes").status)
    }

    @Test
    fun transitRejectsIdenticalStartAndEndPoints() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val response = client.post("/api/v1/transit/routes") {
            contentType(ContentType.Application.Json)
            setBody("""{"startLat":50.45,"startLon":30.45,"endLat":50.45,"endLon":30.45}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun saveRouteRejectsNegativeDistance() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val token = JwtService(testConfig).generateToken(1L, "user@kpi.ua")
        val body = """
            {
              "startName":"КПІ",
              "endName":"Майдан",
              "startCoordinates":{"latitude":50.449,"longitude":30.457},
              "endCoordinates":{"latitude":50.450,"longitude":30.524},
              "transportMode":"AUTO",
              "distanceMetres":-100,
              "durationSeconds":300,
              "polyline":[]
            }
        """.trimIndent()

        val response = client.post("/api/v1/routes") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }
}