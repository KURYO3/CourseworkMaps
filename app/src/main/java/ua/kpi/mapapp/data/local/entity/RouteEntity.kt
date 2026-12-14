package ua.kpi.mapapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "routes")
data class RouteEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0)
