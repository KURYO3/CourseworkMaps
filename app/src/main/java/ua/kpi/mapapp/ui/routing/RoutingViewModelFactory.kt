package ua.kpi.mapapp.ui.routing

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import ua.kpi.mapapp.data.local.AppDatabase
import ua.kpi.mapapp.data.remote.ApiClient
import ua.kpi.mapapp.data.remote.ApiConfig
import ua.kpi.mapapp.data.remote.PublicTransitRoutingProvider
import ua.kpi.mapapp.data.remote.StadiaRoutingProvider
import ua.kpi.mapapp.data.repository.RoutingRepository
import ua.kpi.mapapp.services.LocationService
import ua.kpi.mapapp.services.NavigationEngine
import ua.kpi.mapapp.services.NotificationService

class RoutingViewModelFactory(context: Context) : ViewModelProvider.Factory {

    private val appContext = context.applicationContext

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val db = AppDatabase.getInstance(appContext)
        val providers = listOf(
            StadiaRoutingProvider(ApiClient.routingApi, ApiConfig.STADIA_API_KEY),
            PublicTransitRoutingProvider()
        )
        val repository = RoutingRepository(providers, db.routeDao())
        val locationService = LocationService(appContext)
        val notificationService = NotificationService(appContext)
        val navigationEngine = NavigationEngine(locationService, notificationService)

        return RoutingViewModel(
            routingRepository = repository,
            locationService = locationService,
            navigationEngine = navigationEngine
        ) as T
    }
}