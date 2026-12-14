package ua.kpi.mapapp.utils

import ua.kpi.mapapp.data.models.Coordinates
import kotlin.math.pow

object PolylineDecoder {

    // Перетворює закодовану полілінію на координати. Valhalla використовує точність 6.
    fun decode(encoded: String, precision: Int = 6): List<Coordinates> {
        if (encoded.isEmpty()) return emptyList()

        val coordinates = mutableListOf<Coordinates>()
        val factor = 10.0.pow(precision)
        var index = 0
        val length = encoded.length
        var lat = 0
        var lng = 0

        while (index < length) {
            var shift = 0
            var result = 0
            var byte: Int
            do {
                byte = encoded[index++].code - 63
                result = result or ((byte and 0x1F) shl shift)
                shift += 5
            } while (byte >= 0x20 && index < length)
            val deltaLat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += deltaLat

            if (index >= length) break

            shift = 0
            result = 0
            do {
                byte = encoded[index++].code - 63
                result = result or ((byte and 0x1F) shl shift)
                shift += 5
            } while (byte >= 0x20 && index < length)
            val deltaLng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += deltaLng

            coordinates.add(Coordinates(lat / factor, lng / factor))
        }
        return coordinates
    }
}