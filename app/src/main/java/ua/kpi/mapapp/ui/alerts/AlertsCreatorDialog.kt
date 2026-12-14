package ua.kpi.mapapp.ui.alerts

import android.app.Dialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ua.kpi.mapapp.data.models.AlertType

internal val AlertType.displayName: String
    get() = when (this) {
        AlertType.ACCIDENT -> "ДТП"
        AlertType.TRAFFIC_JAM -> "Затор"
        AlertType.ROADWORK -> "Дорожні роботи"
        AlertType.ROAD_CLOSED -> "Дорогу перекрито"
        AlertType.HAZARD -> "Небезпека на дорозі"
    }

interface AlertCreatorHost {
    fun onAlertFormSubmitted(
        type: AlertType,
        latitude: Double,
        longitude: Double,
        description: String
    )
}

class AlertCreatorDialog : DialogFragment() {

    private var etDescription: EditText? = null
    private var spinner: Spinner? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context = requireContext()
        val types = AlertType.entries

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        spinner = Spinner(context).apply {
            adapter = ArrayAdapter(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                types.map { it.displayName }
            )
        }

        etDescription = EditText(context).apply {
            hint = "Опис події (від 3 до 250 символів)"
            minLines = 2
        }

        container.addView(spinner)
        container.addView(etDescription)

        return MaterialAlertDialogBuilder(context)
            .setTitle("Нове дорожнє попередження")
            .setView(container)
            .setPositiveButton("Додати", null)
            .setNegativeButton("Скасувати", null)
            .create()
    }

    override fun onStart() {
        super.onStart()
        val alertDialog = dialog as? AlertDialog ?: return
        alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val desc = etDescription?.text?.toString()?.trim().orEmpty()
            if (desc.length !in 3..250) {
                etDescription?.error = "Введіть від 3 до 250 символів"
                return@setOnClickListener
            }
            val types = AlertType.entries
            val pos = spinner?.selectedItemPosition ?: 0
            val selectedType = types.getOrElse(pos) { AlertType.HAZARD }
            val lat = arguments?.getDouble(ARG_LAT) ?: return@setOnClickListener
            val lon = arguments?.getDouble(ARG_LON) ?: return@setOnClickListener

            (parentFragment as? AlertCreatorHost)?.onAlertFormSubmitted(
                type = selectedType,
                latitude = lat,
                longitude = lon,
                description = desc
            )
            dismiss()
        }
    }

    companion object {
        const val TAG = "AlertCreatorDialog"
        private const val ARG_LAT = "lat"
        private const val ARG_LON = "lon"

        fun newInstance(latitude: Double, longitude: Double): AlertCreatorDialog =
            AlertCreatorDialog().apply {
                arguments = bundleOf(ARG_LAT to latitude, ARG_LON to longitude)
            }
    }
}