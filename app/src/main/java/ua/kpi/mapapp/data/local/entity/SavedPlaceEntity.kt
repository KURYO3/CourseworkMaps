package ua.kpi.mapapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_places")
data class SavedPlaceEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0)
