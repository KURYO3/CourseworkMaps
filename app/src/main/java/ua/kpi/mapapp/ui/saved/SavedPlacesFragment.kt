package ua.kpi.mapapp.ui.saved

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import ua.kpi.mapapp.MainActivity
import ua.kpi.mapapp.R
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.databinding.FragmentSavedPlacesBinding
import ua.kpi.mapapp.ui.common.PlaceAdapter
import ua.kpi.mapapp.ui.common.applySystemBarInsets

class SavedPlacesFragment : Fragment() {

    private var _binding: FragmentSavedPlacesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SavedPlacesViewModel by viewModels()

    private val adapter = PlaceAdapter(
        onClick = { place -> openOnMap(place) },
        onDelete = { place -> deleteWithUndo(place) }
    ).apply { iconRes = R.drawable.ic_bookmark_filled }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavedPlacesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.savedRoot.applySystemBarInsets(top = true, bottom = true)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }

        binding.rvSaved.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSaved.adapter = adapter

        if (!viewModel.isLoggedIn) {
            showEmptyState(R.string.saved_guest, showLogin = true)
            binding.tvCount.visibility = View.GONE
            binding.btnLogin.setOnClickListener {
                AuthRepository.getInstance(requireContext()).logout()
                (activity as? MainActivity)?.openLogin()
            }
            return
        }

        viewModel.places.observe(viewLifecycleOwner) { places ->
            adapter.submitList(places)
            binding.tvCount.text = getString(R.string.saved_places_count, places.size)
            if (places.isEmpty()) showEmptyState(R.string.saved_empty, showLogin = false)
            else binding.emptyState.visibility = View.GONE
        }
    }

    private fun showEmptyState(messageRes: Int, showLogin: Boolean) {
        binding.emptyState.visibility = View.VISIBLE
        binding.tvEmptyMessage.setText(messageRes)
        binding.btnLogin.visibility = if (showLogin) View.VISIBLE else View.GONE
    }

    private fun deleteWithUndo(place: Place) {
        viewModel.remove(place)
        Snackbar.make(binding.root, R.string.place_removed_toast, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) { viewModel.restore(place) }
            .show()
    }

    // Передаємо місце на карту через Fragment Result API.
    private fun openOnMap(place: Place) {
        setFragmentResult(
            RESULT_KEY,
            bundleOf(
                ARG_ID to place.id,
                ARG_NAME to place.name,
                ARG_ADDRESS to place.address,
                ARG_LAT to place.latitude,
                ARG_LON to place.longitude,
                ARG_CATEGORY to place.category.name
            )
        )
        parentFragmentManager.popBackStack()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.rvSaved.adapter = null
        _binding = null
    }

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
