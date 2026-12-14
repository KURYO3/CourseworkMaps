package ua.kpi.mapapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_pois")
data class PoiCacheEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0)
