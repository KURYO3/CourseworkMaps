package ua.kpi.mapapp.server.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import ua.kpi.mapapp.server.config.DatabaseFactory
import ua.kpi.mapapp.server.dto.HealthResponse
import ua.kpi.mapapp.server.modules.auth.AuthService
import ua.kpi.mapapp.server.modules.auth.authModuleRoutes
import ua.kpi.mapapp.server.modules.poi.PoiAlertService
import ua.kpi.mapapp.server.modules.poi.poiAlertModuleRoutes
import ua.kpi.mapapp.server.modules.routing.RouteService
import ua.kpi.mapapp.server.modules.routing.TransitService
import ua.kpi.mapapp.server.modules.routing.routingModuleRoutes

fun Application.configureRouting(
    authService: AuthService,
    poiAlertService: PoiAlertService,
    routeService: RouteService,
    transitService: TransitService
) {
    routing {
        route("/api/v1") {
            get("/health") {
                val dbOk = DatabaseFactory.isHealthy()
                val status = if (dbOk) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable
                call.respond(
                    status,
                    HealthResponse(
                        status = if (dbOk) "ok" else "degraded",
                        database = if (dbOk) "connected" else "unavailable"
                    )
                )
            }

            authModuleRoutes(authService)
            poiAlertModuleRoutes(poiAlertService)
            routingModuleRoutes(routeService, transitService)
        }
    }
}