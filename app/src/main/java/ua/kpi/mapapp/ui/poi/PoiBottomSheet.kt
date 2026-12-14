package ua.kpi.mapapp.ui.poi

import androidx.fragment.app.DialogFragment
import ua.kpi.mapapp.data.models.POI

interface PoiSheetHost {
    fun onBuildRouteToPoi(poi: POI)
}

class PoiBottomSheet : DialogFragment() {
    companion object {
        const val TAG = "PoiBottomSheet"
        fun newInstance(poi: POI) = PoiBottomSheet()
    }
}
