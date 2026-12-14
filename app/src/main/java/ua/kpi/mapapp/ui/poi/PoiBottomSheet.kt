package ua.kpi.mapapp.ui.poi

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.os.bundleOf
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import ua.kpi.mapapp.R
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.local.AppDatabase
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.repository.PoiRepository
import ua.kpi.mapapp.data.repository.SavedPlacesRepository
import ua.kpi.mapapp.databinding.BottomSheetPlaceBinding
import java.util.Locale

interface PoiSheetHost {
    fun onBuildRouteToPoi(poi: POI)
    fun onEditPoi(poi: POI) {}
    fun onDeletePoi(poi: POI) {}
}

class PoiBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetPlaceBinding? = null
    private val binding get() = _binding!!
    private var authorRowContainer: LinearLayout? = null

    private val poiViewModel: PoiViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = {
            val db = AppDatabase.getInstance(requireContext())
            PoiViewModelFactory(
                PoiRepository(db.poiCacheDao()),
                SavedPlacesRepository(requireContext())
            )
        }
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetPlaceBinding.inflate(inflater, container, false)
        val wrapper = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        wrapper.addView(binding.root)
        authorRowContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(40, 0, 40, 32)
            visibility = View.GONE
        }
        wrapper.addView(authorRowContainer)
        return wrapper
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val poi = readPoiFromArgs() ?: run {
            dismiss()
            return
        }

        val userId = AuthRepository.getInstance(requireContext()).currentUserId

        binding.tvPlaceName.text = poi.name
        val subtitle = poi.address.ifBlank { poi.description }
        binding.tvPlaceAddress.text = subtitle
        binding.tvPlaceAddress.visibility = if (subtitle.isBlank()) View.GONE else View.VISIBLE
        binding.tvPlaceCoordinates.text =
            String.format(Locale.US, "%.5f, %.5f", poi.latitude, poi.longitude)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                poiViewModel.observeIsPoiSaved(poi, userId).collect { saved ->
                    binding.btnSave.setText(if (saved) R.string.place_saved else R.string.place_save)
                    binding.btnSave.setIconResource(
                        if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
                    )
                }
            }
        }

        binding.btnSave.setOnClickListener {
            poiViewModel.toggleSavePoi(poi, userId)
        }

        binding.btnRoute.setOnClickListener {
            (parentFragment as? PoiSheetHost)?.onBuildRouteToPoi(poi)
            dismiss()
        }

        if (poi.authorId.isNotBlank() && userId != null && poi.authorId == userId.toString()) {
            setupAuthorActions(poi)
        }
    }

    private fun setupAuthorActions(poi: POI) {
        val row = authorRowContainer ?: return
        row.removeAllViews()
        row.visibility = View.VISIBLE

        val editBtn = MaterialButton(
            requireContext(),
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = "Редагувати"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 16
            }
            setOnClickListener {
                (parentFragment as? PoiSheetHost)?.onEditPoi(poi)
                dismiss()
            }
        }

        val deleteBtn = MaterialButton(
            requireContext(),
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = "Видалити"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                (parentFragment as? PoiSheetHost)?.onDeletePoi(poi)
                dismiss()
            }
        }

        row.addView(editBtn)
        row.addView(deleteBtn)
    }

    private fun readPoiFromArgs(): POI? {
        val args = arguments ?: return null
        val id = args.getString(ARG_ID) ?: return null
        return POI(
            id = id,
            name = args.getString(ARG_NAME).orEmpty(),
            type = runCatching { PoiType.valueOf(args.getString(ARG_TYPE).orEmpty()) }
                .getOrDefault(PoiType.OTHER),
            latitude = args.getDouble(ARG_LAT),
            longitude = args.getDouble(ARG_LON),
            address = args.getString(ARG_ADDRESS).orEmpty(),
            description = args.getString(ARG_DESCRIPTION).orEmpty(),
            authorId = args.getString(ARG_AUTHOR_ID).orEmpty()
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        authorRowContainer = null
        _binding = null
    }

    companion object {
        const val TAG = "PoiBottomSheet"
        private const val ARG_ID = "id"
        private const val ARG_NAME = "name"
        private const val ARG_TYPE = "type"
        private const val ARG_LAT = "lat"
        private const val ARG_LON = "lon"
        private const val ARG_ADDRESS = "address"
        private const val ARG_DESCRIPTION = "description"
        private const val ARG_AUTHOR_ID = "author_id"

        fun newInstance(poi: POI): PoiBottomSheet = PoiBottomSheet().apply {
            arguments = bundleOf(
                ARG_ID to poi.id,
                ARG_NAME to poi.name,
                ARG_TYPE to poi.type.name,
                ARG_LAT to poi.latitude,
                ARG_LON to poi.longitude,
                ARG_ADDRESS to poi.address,
                ARG_DESCRIPTION to poi.description,
                ARG_AUTHOR_ID to poi.authorId
            )
        }
    }
}