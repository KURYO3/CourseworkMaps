package ua.kpi.mapapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Maneuver
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode

@Entity(
    tableName = "routes",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id", "timestamp"])
    ]
)
data class RouteEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: Long?,
    @ColumnInfo(name = "start_name")
    val startName: String,
    @ColumnInfo(name = "end_name")
    val endName: String,
    @ColumnInfo(name = "start_lat")
    val startLat: Double,
    @ColumnInfo(name = "start_lng")
    val startLng: Double,
    @ColumnInfo(name = "end_lat")
    val endLat: Double,
    @ColumnInfo(name = "end_lng")
    val endLng: Double,
    @ColumnInfo(name = "transport_mode")
    val transportMode: String,
    @ColumnInfo(name = "distance_metres")
    val distanceMetres: Int,
    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Int,
    @ColumnInfo(name = "polyline_json")
    val polyline: List<Coordinates>,
    @ColumnInfo(name = "maneuvers_json")
    val maneuvers: List<Maneuver>,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    val timestamp: Long
) {
    fun toDomain(): Route = Route(
        id = id,
        userId = userId,
        startName = startName,
        endName = endName,
        startCoordinates = Coordinates(startLat, startLng),
        endCoordinates = Coordinates(endLat, endLng),
        transportMode = runCatching { TransportMode.valueOf(transportMode) }
            .getOrDefault(TransportMode.AUTO),
        distanceMetres = distanceMetres,
        durationSeconds = durationSeconds,
        polyline = polyline,
        maneuvers = maneuvers,
        isFavorite = isFavorite,
        timestamp = timestamp
    )

    companion object {
        fun fromDomain(route: Route): RouteEntity = RouteEntity(
            id = route.id,
            userId = route.userId,
            startName = route.startName,
            endName = route.endName,
            startLat = route.startCoordinates.latitude,
            startLng = route.startCoordinates.longitude,
            endLat = route.endCoordinates.latitude,
            endLng = route.endCoordinates.longitude,
            transportMode = route.transportMode.name,
            distanceMetres = route.distanceMetres,
            durationSeconds = route.durationSeconds,
            polyline = route.polyline,
            maneuvers = route.maneuvers,
            isFavorite = route.isFavorite,
            timestamp = route.timestamp
        )
    }
}