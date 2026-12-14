package ua.kpi.mapapp.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.mapapp.server.config.AppConfig
import ua.kpi.mapapp.server.plugins.JwtService
import ua.kpi.mapapp.server.plugins.PasswordHasher

class SecurityUnitTest {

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
    fun passwordHashUsesUniqueSaltAndVerifiesCorrectPassword() {
        val salt1 = PasswordHasher.generateSalt()
        val salt2 = PasswordHasher.generateSalt()
        assertNotEquals(salt1, salt2)

        val hash1 = PasswordHasher.hash("Pass1234", salt1)
        val hash2 = PasswordHasher.hash("Pass1234", salt2)
        assertNotEquals(hash1, hash2)

        assertTrue(PasswordHasher.verify("Pass1234", salt1, hash1))
        assertFalse(PasswordHasher.verify("Wrong123", salt1, hash1))
    }

    @Test
    fun jwtTokenContainsUserClaimsAndRejectsTamperedToken() {
        val jwtService = JwtService(testConfig)
        val token = jwtService.generateToken(userId = 42L, email = "student@kpi.ua")

        val decoded = jwtService.verifier.verify(token)
        assertEquals(42L, decoded.getClaim("userId").asLong())
        assertEquals("student@kpi.ua", decoded.getClaim("email").asString())

        val otherService = JwtService(testConfig.copy(jwtSecret = "another_secret_key_that_does_not_match"))
        val verifiedByWrongKey = runCatching { otherService.verifier.verify(token) }.isSuccess
        assertFalse(verifiedByWrongKey)
    }
}