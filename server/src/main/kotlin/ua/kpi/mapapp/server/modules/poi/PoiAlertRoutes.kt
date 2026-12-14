package ua.kpi.mapapp.server.modules.poi

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ua.kpi.mapapp.server.dto.MessageResponse
import ua.kpi.mapapp.server.plugins.AUTH_JWT
import ua.kpi.mapapp.server.plugins.ValidationException
import ua.kpi.mapapp.server.plugins.authenticatedUserId

fun Route.poiAlertModuleRoutes(service: PoiAlertService) {
    route("/pois") {
        get {
            val qp = call.request.queryParameters
            val pois = service.listPois(
                minLat = qp["minLat"]?.toDoubleOrNull(),
                maxLat = qp["maxLat"]?.toDoubleOrNull(),
                minLon = qp["minLon"]?.toDoubleOrNull(),
                maxLon = qp["maxLon"]?.toDoubleOrNull(),
                type = qp["type"]
            )
            call.respond(pois)
        }

        authenticate(AUTH_JWT) {
            post {
                val userId = call.authenticatedUserId()
                val request = call.receive<CreatePoiRequest>()
                call.respond(HttpStatusCode.Created, service.createPoi(userId, request))
            }

            put("/{id}") {
                val userId = call.authenticatedUserId()
                val poiId = call.parameters["id"] ?: throw ValidationException("Не вказано ідентифікатор точки інтересу")
                val request = call.receive<UpdatePoiRequest>()
                call.respond(service.updatePoi(userId, poiId, request))
            }

            delete("/{id}") {
                val userId = call.authenticatedUserId()
                val poiId = call.parameters["id"] ?: throw ValidationException("Не вказано ідентифікатор точки інтересу")
                service.deletePoi(userId, poiId)
                call.respond(MessageResponse("Точку інтересу видалено"))
            }
        }
    }

    route("/alerts") {
        get {
            val qp = call.request.queryParameters
            val alerts = service.listAlerts(
                minLat = qp["minLat"]?.toDoubleOrNull(),
                maxLat = qp["maxLat"]?.toDoubleOrNull(),
                minLon = qp["minLon"]?.toDoubleOrNull(),
                maxLon = qp["maxLon"]?.toDoubleOrNull()
            )
            call.respond(alerts)
        }

        authenticate(AUTH_JWT) {
            post {
                val userId = call.authenticatedUserId()
                val request = call.receive<CreateAlertRequest>()
                call.respond(HttpStatusCode.Created, service.createAlert(userId, request))
            }

            delete("/{id}") {
                val userId = call.authenticatedUserId()
                val alertId = call.parameters["id"] ?: throw ValidationException("Не вказано ідентифікатор дорожнього попередження")
                service.deleteAlert(userId, alertId)
                call.respond(MessageResponse("Дорожнє попередження видалено"))
            }
        }
    }
}