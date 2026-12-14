package ua.kpi.mapapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ua.kpi.mapapp.data.models.PoiType

// Після видалення акаунта Room видаляє його збережені місця.
@Entity(
    tableName = "saved_places",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["user_id"],
        onDelete = ForeignKey.CASCADE
    )],
    // Індекс пришвидшує пошук місць за user_id і не дає зберегти те саме місце двічі.
    indices = [Index(value = ["user_id", "latitude", "longitude"], unique = true)]
)
data class SavedPlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "user_id") val userId: Long,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: PoiType = PoiType.OTHER,
    val note: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
