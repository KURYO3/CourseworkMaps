package ua.kpi.mapapp.ui.routing

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode

class SavedRoutesBottomSheet : BottomSheetDialogFragment() {

    private val routingViewModel: RoutingViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = { RoutingViewModelFactory(requireContext()) }
    )

    private val showFavoritesOnly = MutableStateFlow(true)
    private var listContainer: LinearLayout? = null
    private var emptyText: TextView? = null
    private var favoritesBtn: MaterialButton? = null
    private var recentBtn: MaterialButton? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 32, 40, 40)
        }

        val title = TextView(requireContext()).apply {
            text = "Збережені маршрути"
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 20)
        }

        val tabsRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 20)
        }

        favoritesBtn = MaterialButton(requireContext()).apply {
            text = "Обрані"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 12
            }
            setOnClickListener { showFavoritesOnly.value = true }
        }

        recentBtn = MaterialButton(
            requireContext(),
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = "Історія"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showFavoritesOnly.value = false }
        }

        tabsRow.addView(favoritesBtn)
        tabsRow.addView(recentBtn)

        emptyText = TextView(requireContext()).apply {
            text = "Список маршрутів порожній"
            textSize = 14f
            setPadding(0, 24, 0, 24)
            visibility = View.GONE
        }

        listContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scroll = ScrollView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(listContainer)
        }

        root.addView(title)
        root.addView(tabsRow)
        root.addView(emptyText)
        root.addView(scroll)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    showFavoritesOnly,
                    routingViewModel.favoriteRoutes,
                    routingViewModel.recentRoutes
                ) { favOnly, favorites, recent ->
                    Triple(favOnly, favorites, recent)
                }.collect { (favOnly, favorites, recent) ->
                    favoritesBtn?.alpha = if (favOnly) 1f else 0.55f
                    recentBtn?.alpha = if (favOnly) 0.55f else 1f
                    renderRoutes(if (favOnly) favorites else recent, favOnly)
                }
            }
        }
    }

    private fun renderRoutes(routes: List<Route>, favoritesTab: Boolean) {
        val container = listContainer ?: return
        container.removeAllViews()

        if (routes.isEmpty()) {
            emptyText?.text = if (favoritesTab) {
                "Немає обраних маршрутів"
            } else {
                "Історія маршрутів порожня"
            }
            emptyText?.visibility = View.VISIBLE
            return
        }

        emptyText?.visibility = View.GONE
        routes.forEach { route ->
            val card = MaterialCardView(requireContext()).apply {
                radius = 20f
                cardElevation = 3f
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
                setOnClickListener {
                    routingViewModel.openSavedRoute(route)
                    dismiss()
                }
            }

            val inner = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(28, 22, 28, 22)
            }

            val header = TextView(requireContext()).apply {
                text = "${route.startName} → ${route.endName}"
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }

            val mins = (route.durationSeconds / 60).coerceAtLeast(1)
            val dist = if (route.distanceMetres >= 1000) {
                String.format("%.1f км", route.distanceMetres / 1000.0)
            } else {
                "${route.distanceMetres} м"
            }
            val meta = TextView(requireContext()).apply {
                text = "${route.transportMode.label()} • $mins хв • $dist"
                textSize = 13f
                setPadding(0, 6, 0, 10)
            }

            val deleteBtn = MaterialButton(
                requireContext(),
                null,
                com.google.android.material.R.attr.borderlessButtonStyle
            ).apply {
                text = "Видалити"
                setOnClickListener { routingViewModel.deleteRoute(route.id) }
            }

            inner.addView(header)
            inner.addView(meta)
            inner.addView(deleteBtn)
            card.addView(inner)
            container.addView(card)
        }
    }

    private fun TransportMode.label(): String = when (this) {
        TransportMode.AUTO -> "Авто"
        TransportMode.PEDESTRIAN -> "Пішки"
        TransportMode.BICYCLE -> "Велосипед"
        TransportMode.PUBLIC_TRANSPORT -> "Громадський транспорт"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listContainer = null
        emptyText = null
        favoritesBtn = null
        recentBtn = null
    }

    companion object {
        const val TAG = "SavedRoutesBottomSheet"
        fun newInstance(): SavedRoutesBottomSheet = SavedRoutesBottomSheet()
    }
}