package ua.kpi.mapapp.data.local.converter

import androidx.room.TypeConverter
import ua.kpi.mapapp.data.models.AlertType

class PoiAlertConverters {

    @TypeConverter
    fun fromAlertType(type: AlertType?): String? = type?.name

    @TypeConverter
    fun toAlertType(value: String?): AlertType? =
        value?.let { runCatching { AlertType.valueOf(it) }.getOrNull() }
}