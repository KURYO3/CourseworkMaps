package ua.kpi.mapapp.ui.routing

import android.content.Context
import android.util.AttributeSet
import android.view.View
import com.google.android.material.card.MaterialCardView

class NavigationPanel @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : MaterialCardView(context, attrs, defStyleAttr) {
    var onStopClickListener: (() -> Unit)? = null

    init {
        visibility = View.GONE
    }

    fun render(state: NavigationState) {
        visibility = View.GONE
    }
}
