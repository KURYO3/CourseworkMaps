package ua.kpi.mapapp.data.models

enum class PoiType {
    CAFE, GAS_STATION, PARKING, ATM, SHOP, TRANSPORT, PARK, OTHER
}

internal val PoiType.displayName: String
    get() = when (this) {
        PoiType.CAFE -> "Кав'ярня"
        PoiType.GAS_STATION -> "АЗС"
        PoiType.PARKING -> "Паркінг"
        PoiType.ATM -> "Банкомат"
        PoiType.SHOP -> "Магазин"
        PoiType.TRANSPORT -> "Транспорт"
        PoiType.PARK -> "Парк"
        PoiType.OTHER -> "Інше"
    }

data class POI(
    val id: String,
    val name: String,
    val type: PoiType,
    val latitude: Double,
    val longitude: Double,
    val description: String = "",
    val address: String = "",
    val authorId: String = ""
)

enum class AlertType {
    ACCIDENT, TRAFFIC_JAM, ROADWORK, ROAD_CLOSED, HAZARD
}

data class Alert(
    val id: String,
    val type: AlertType,
    val latitude: Double,
    val longitude: Double,
    val description: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val authorId: String = ""
)

data class User(
    val id: String,
    val name: String,
    val email: String
)

data class Place(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: PoiType = PoiType.OTHER
)