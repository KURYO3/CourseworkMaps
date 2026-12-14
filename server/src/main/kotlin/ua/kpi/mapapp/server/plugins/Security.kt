package ua.kpi.mapapp.server.plugins

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import ua.kpi.mapapp.server.config.AppConfig
import ua.kpi.mapapp.server.dto.ErrorResponse
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Date
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val AUTH_JWT = "auth-jwt"

class JwtService(private val config: AppConfig) {

    private val algorithm = Algorithm.HMAC256(config.jwtSecret)

    val verifier = JWT.require(algorithm)
        .withAudience(config.jwtAudience)
        .withIssuer(config.jwtIssuer)
        .build()

    fun generateToken(userId: Long, email: String): String =
        JWT.create()
            .withAudience(config.jwtAudience)
            .withIssuer(config.jwtIssuer)
            .withClaim("userId", userId)
            .withClaim("email", email)
            .withExpiresAt(Date(System.currentTimeMillis() + config.jwtExpiresMs))
            .sign(algorithm)
}

// Як і в застосунку, використовуємо PBKDF2WithHmacSHA256 із 16-байтовою сіллю.
object PasswordHasher {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH = 256

    fun generateSalt(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hash(password: String, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.getEncoder().encodeToString(encoded)
    }

    fun verify(password: String, saltBase64: String, expectedHash: String): Boolean {
        val actual = hash(password, saltBase64)
        return MessageDigest.isEqual(actual.toByteArray(), expectedHash.toByteArray())
    }
}

fun Application.configureSecurity(config: AppConfig, jwtService: JwtService) {
    install(Authentication) {
        jwt(AUTH_JWT) {
            realm = "MapApp API"
            verifier(jwtService.verifier)
            validate { credential ->
                val userId = credential.payload.getClaim("userId").asLong()
                if (userId != null) JWTPrincipal(credential.payload) else null
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ErrorResponse(
                        code = "UNAUTHORIZED",
                        message = "Увійдіть в акаунт, щоб продовжити"
                    )
                )
            }
        }
    }
}

fun ApplicationCall.authenticatedUserId(): Long =
    principal<JWTPrincipal>()
        ?.payload
        ?.getClaim("userId")
        ?.asLong()
        ?: throw UnauthorizedException("Токен авторизації недійсний або відсутній")