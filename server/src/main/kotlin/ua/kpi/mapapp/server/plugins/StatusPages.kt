package ua.kpi.mapapp.server.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import org.slf4j.LoggerFactory
import ua.kpi.mapapp.server.dto.ErrorResponse

open class ApiException(
    val status: HttpStatusCode,
    val code: String,
    override val message: String
) : RuntimeException(message)

class ValidationException(message: String) :
    ApiException(HttpStatusCode.BadRequest, "VALIDATION_ERROR", message)

class UnauthorizedException(message: String) :
    ApiException(HttpStatusCode.Unauthorized, "UNAUTHORIZED", message)

class ForbiddenException(message: String) :
    ApiException(HttpStatusCode.Forbidden, "FORBIDDEN", message)

class NotFoundException(message: String) :
    ApiException(HttpStatusCode.NotFound, "NOT_FOUND", message)

class ConflictException(message: String) :
    ApiException(HttpStatusCode.Conflict, "CONFLICT", message)

fun Application.configureStatusPages() {
    val logger = LoggerFactory.getLogger("StatusPages")

    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respond(
                cause.status,
                ErrorResponse(code = cause.code, message = cause.message)
            )
        }

        exception<BadRequestException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(
                    code = "BAD_REQUEST",
                    message = cause.message ?: "Неправильний формат запиту"
                )
            )
        }

        exception<Throwable> { call, cause ->
            logger.error("Необроблена помилка сервера", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse(
                    code = "INTERNAL_ERROR",
                    message = "Внутрішня помилка сервера"
                )
            )
        }
    }
}