package ua.kpi.mapapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Зберігаємо дані місця, щоб відкрити його з історії без повторного запиту до API.
@Entity(
    tableName = "search_history",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["user_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["user_id", "searched_at"])]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "user_id") val userId: Long,
    val query: String,
    @ColumnInfo(name = "place_name") val placeName: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "searched_at") val searchedAt: Long = System.currentTimeMillis()
)
