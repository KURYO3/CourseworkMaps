package ua.kpi.mapapp.ui.routing

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

class NavigationPanel @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : MaterialCardView(context, attrs, defStyleAttr) {

    private val distanceToTurnText: TextView
    private val instructionText: TextView
    private val statusText: TextView
    private val summaryText: TextView
    private val stopButton: MaterialButton

    var onStopClickListener: (() -> Unit)? = null

    init {
        radius = 24f
        cardElevation = 10f
        visibility = View.GONE

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 28, 36, 28)
        }

        distanceToTurnText = TextView(context).apply {
            textSize = 20f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        instructionText = TextView(context).apply {
            textSize = 16f
            setPadding(0, 8, 0, 8)
        }

        statusText = TextView(context).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#B45309"))
            setPadding(0, 0, 0, 10)
            visibility = View.GONE
        }

        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        summaryText = TextView(context).apply {
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }

        stopButton = MaterialButton(context).apply {
            text = "Завершити"
            setOnClickListener { onStopClickListener?.invoke() }
        }

        bottomRow.addView(summaryText)
        bottomRow.addView(stopButton)

        container.addView(distanceToTurnText)
        container.addView(instructionText)
        container.addView(statusText)
        container.addView(bottomRow)
        addView(container)
    }

    fun render(state: NavigationState) {
        if (!state.isNavigating && !state.hasArrived) {
            visibility = View.GONE
            return
        }

        visibility = View.VISIBLE

        if (state.hasArrived) {
            distanceToTurnText.text = "Прибуття"
            instructionText.text = state.statusMessage ?: "Ви прибули"
            statusText.visibility = View.GONE
            summaryText.text = ""
            return
        }

        distanceToTurnText.text = if (state.isRerouting) {
            "Перерахунок маршруту..."
        } else {
            formatDistance(state.distanceToNextManeuverMetres)
        }

        instructionText.text = state.currentManeuver?.instruction ?: "Рухайтеся за маршрутом"

        if (!state.statusMessage.isNullOrBlank()) {
            statusText.text = state.statusMessage
            statusText.visibility = View.VISIBLE
        } else {
            statusText.visibility = View.GONE
        }

        val mins = (state.remainingDurationSeconds / 60).coerceAtLeast(1)
        summaryText.text = "$mins хв • ${formatDistance(state.remainingDistanceMetres)}"
    }

    private fun formatDistance(metres: Int): String =
        if (metres >= 1000) String.format("%.1f км", metres / 1000.0) else "$metres м"
}