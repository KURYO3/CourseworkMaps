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

class AuthModuleApiTest {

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
    fun protectedAuthEndpointsRejectRequestsWithoutJwt() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/profile").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/saved-places").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/search-history").status)
    }

    @Test
    fun registerRejectsInvalidEmailAndWeakPassword() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val badEmail = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Олександр","email":"not-an-email","password":"Pass123"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, badEmail.status)
        assertTrue(badEmail.bodyAsText().contains("VALIDATION_ERROR"))

        val weakPass = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Олександр","email":"test@kpi.ua","password":"short"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, weakPass.status)
    }

    @Test
    fun savePlaceRejectsOutOfRangeCoordinates() = testApplication {
        environment { config = MapApplicationConfig() }
        application { module(config = testConfig, initDatabase = false) }

        val token = JwtService(testConfig).generateToken(1L, "user@kpi.ua")
        val response = client.post("/api/v1/saved-places") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"name":"КПІ","latitude":120.5,"longitude":30.45,"category":"OTHER"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }
}