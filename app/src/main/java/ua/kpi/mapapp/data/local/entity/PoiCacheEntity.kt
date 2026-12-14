package ua.kpi.mapapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.PoiType

@Entity(
    tableName = "cached_pois",
    indices = [Index(value = ["latitude", "longitude"])]
)
data class PoiCacheEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: PoiType,
    val latitude: Double,
    val longitude: Double,
    val description: String = "",
    val address: String = "",
    @ColumnInfo(name = "author_id") val authorId: String = "",
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): POI = POI(
        id = id,
        name = name,
        type = type,
        latitude = latitude,
        longitude = longitude,
        description = description,
        address = address,
        authorId = authorId
    )

    companion object {
        fun fromDomain(poi: POI): PoiCacheEntity = PoiCacheEntity(
            id = poi.id,
            name = poi.name,
            type = poi.type,
            latitude = poi.latitude,
            longitude = poi.longitude,
            description = poi.description,
            address = poi.address,
            authorId = poi.authorId
        )
    }
}