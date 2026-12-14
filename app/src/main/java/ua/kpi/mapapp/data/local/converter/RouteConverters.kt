package ua.kpi.mapapp.data.local.converter

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Maneuver

class RouteConverters {

    private val gson = Gson()

    @TypeConverter
    fun fromCoordinatesList(value: List<Coordinates>): String = gson.toJson(value)

    @TypeConverter
    fun toCoordinatesList(value: String): List<Coordinates> {
        val listType = object : TypeToken<List<Coordinates>>() {}.type
        return runCatching { gson.fromJson<List<Coordinates>>(value, listType) }
            .getOrNull() ?: emptyList()
    }

    @TypeConverter
    fun fromManeuverList(value: List<Maneuver>): String = gson.toJson(value)

    @TypeConverter
    fun toManeuverList(value: String): List<Maneuver> {
        val listType = object : TypeToken<List<Maneuver>>() {}.type
        return runCatching { gson.fromJson<List<Maneuver>>(value, listType) }
            .getOrNull() ?: emptyList()
    }
}