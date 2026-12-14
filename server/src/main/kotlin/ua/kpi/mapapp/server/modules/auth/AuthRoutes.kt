package ua.kpi.mapapp.server.modules.auth

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ua.kpi.mapapp.server.dto.MessageResponse
import ua.kpi.mapapp.server.plugins.AUTH_JWT
import ua.kpi.mapapp.server.plugins.ValidationException
import ua.kpi.mapapp.server.plugins.authenticatedUserId

fun Route.authModuleRoutes(authService: AuthService) {
    route("/auth") {
        post("/register") {
            val request = call.receive<RegisterRequest>()
            call.respond(HttpStatusCode.Created, authService.register(request))
        }

        post("/login") {
            val request = call.receive<LoginRequest>()
            call.respond(HttpStatusCode.OK, authService.login(request))
        }
    }

    authenticate(AUTH_JWT) {
        get("/profile") {
            val userId = call.authenticatedUserId()
            call.respond(authService.getProfile(userId))
        }

        route("/saved-places") {
            get {
                val userId = call.authenticatedUserId()
                call.respond(authService.listSavedPlaces(userId))
            }

            post {
                val userId = call.authenticatedUserId()
                val request = call.receive<CreateSavedPlaceRequest>()
                call.respond(HttpStatusCode.Created, authService.savePlace(userId, request))
            }

            delete {
                val userId = call.authenticatedUserId()
                val lat = call.request.queryParameters["lat"]?.toDoubleOrNull()
                    ?: throw ValidationException("Укажіть числове значення параметра lat")
                val lon = call.request.queryParameters["lon"]?.toDoubleOrNull()
                    ?: throw ValidationException("Укажіть числове значення параметра lon")
                authService.deleteSavedPlaceByCoords(userId, lat, lon)
                call.respond(MessageResponse("Збережене місце видалено"))
            }

            delete("/{id}") {
                val userId = call.authenticatedUserId()
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw ValidationException("Неправильний ідентифікатор збереженого місця")
                authService.deleteSavedPlace(userId, id)
                call.respond(MessageResponse("Збережене місце видалено"))
            }
        }

        route("/search-history") {
            get {
                val userId = call.authenticatedUserId()
                val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 20
                call.respond(authService.listSearchHistory(userId, limit))
            }

            post {
                val userId = call.authenticatedUserId()
                val request = call.receive<CreateSearchHistoryRequest>()
                call.respond(HttpStatusCode.Created, authService.addSearchHistory(userId, request))
            }

            delete {
                val userId = call.authenticatedUserId()
                authService.clearSearchHistory(userId)
                call.respond(MessageResponse("Історію пошуку очищено"))
            }
        }
    }
}