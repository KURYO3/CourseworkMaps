package ua.kpi.mapapp.ui.saved

import android.os.Bundle
import androidx.fragment.app.Fragment
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.models.PoiType

class SavedPlacesFragment : Fragment() {
    companion object {
        const val RESULT_KEY = "saved_place_selected"
        private const val ARG_ID = "id"
        private const val ARG_NAME = "name"
        private const val ARG_ADDRESS = "address"
        private const val ARG_LAT = "lat"
        private const val ARG_LON = "lon"
        private const val ARG_CATEGORY = "category"

        fun placeFromResult(bundle: Bundle): Place = Place(
            id = bundle.getString(ARG_ID).orEmpty(),
            name = bundle.getString(ARG_NAME).orEmpty(),
            address = bundle.getString(ARG_ADDRESS).orEmpty(),
            latitude = bundle.getDouble(ARG_LAT),
            longitude = bundle.getDouble(ARG_LON),
            category = runCatching { PoiType.valueOf(bundle.getString(ARG_CATEGORY).orEmpty()) }
                .getOrDefault(PoiType.OTHER)
        )
    }
}
