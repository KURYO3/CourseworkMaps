package ua.kpi.mapapp.server

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.netty.EngineMain
import ua.kpi.mapapp.server.config.AppConfig
import ua.kpi.mapapp.server.config.DatabaseFactory
import ua.kpi.mapapp.server.modules.auth.AuthService
import ua.kpi.mapapp.server.modules.poi.PoiAlertService
import ua.kpi.mapapp.server.modules.routing.RouteService
import ua.kpi.mapapp.server.modules.routing.TransitService
import ua.kpi.mapapp.server.plugins.JwtService
import ua.kpi.mapapp.server.plugins.configureHTTP
import ua.kpi.mapapp.server.plugins.configureRouting
import ua.kpi.mapapp.server.plugins.configureSecurity
import ua.kpi.mapapp.server.plugins.configureStatusPages

fun main(args: Array<String>) {
    EngineMain.main(args)
}

fun Application.module(
    config: AppConfig = AppConfig.fromEnvironment(),
    initDatabase: Boolean = true
) {
    if (initDatabase) {
        DatabaseFactory.init(config)
        environment.monitor.subscribe(ApplicationStopping) {
            DatabaseFactory.close()
        }
    }

    val jwtService = JwtService(config)
    val authService = AuthService(jwtService)
    val poiAlertService = PoiAlertService()
    val routeService = RouteService()
    val transitService = TransitService()

    configureHTTP()
    configureStatusPages()
    configureSecurity(config, jwtService)
    configureRouting(
        authService = authService,
        poiAlertService = poiAlertService,
        routeService = routeService,
        transitService = transitService
    )
}