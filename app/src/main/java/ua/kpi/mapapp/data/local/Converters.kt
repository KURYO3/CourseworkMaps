package ua.kpi.mapapp.data.local

import androidx.room.TypeConverter
import ua.kpi.mapapp.data.models.PoiType

// Зберігаємо категорію в SQLite як рядок.
class Converters {
    @TypeConverter
    fun fromPoiType(type: PoiType?): String? = type?.name

    @TypeConverter
    fun toPoiType(value: String?): PoiType =
        value?.let { runCatching { PoiType.valueOf(it) }.getOrNull() } ?: PoiType.OTHER
}
