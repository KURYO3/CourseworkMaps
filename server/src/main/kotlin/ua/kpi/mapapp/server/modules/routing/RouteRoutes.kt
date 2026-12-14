package ua.kpi.mapapp.server.modules.routing

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ua.kpi.mapapp.server.dto.MessageResponse
import ua.kpi.mapapp.server.plugins.AUTH_JWT
import ua.kpi.mapapp.server.plugins.ValidationException
import ua.kpi.mapapp.server.plugins.authenticatedUserId

fun Route.routingModuleRoutes(
    routeService: RouteService,
    transitService: TransitService
) {
    // Гості також можуть будувати маршрути громадського транспорту.
    route("/transit") {
        post("/routes") {
            val request = call.receive<TransitRouteRequest>()
            call.respond(transitService.calculateTransitRoutes(request))
        }
    }

    authenticate(AUTH_JWT) {
        route("/routes") {
            get {
                val userId = call.authenticatedUserId()
                val favoriteOnly = call.request.queryParameters["favorite"]?.toBooleanStrictOrNull() ?: false
                call.respond(routeService.listRoutes(userId, favoriteOnly))
            }

            post {
                val userId = call.authenticatedUserId()
                val request = call.receive<SaveRouteRequest>()
                call.respond(HttpStatusCode.Created, routeService.saveRoute(userId, request))
            }

            patch("/{id}/favorite") {
                val userId = call.authenticatedUserId()
                val routeId = call.parameters["id"] ?: throw ValidationException("Не вказано ідентифікатор маршруту")
                val request = call.receive<UpdateFavoriteRequest>()
                routeService.updateFavorite(userId, routeId, request.isFavorite)
                call.respond(MessageResponse("Статус обраного маршруту оновлено"))
            }

            delete("/{id}") {
                val userId = call.authenticatedUserId()
                val routeId = call.parameters["id"] ?: throw ValidationException("Не вказано ідентифікатор маршруту")
                routeService.deleteRoute(userId, routeId)
                call.respond(MessageResponse("Маршрут видалено"))
            }
        }
    }
}