package ua.kpi.mapapp.ui.poi

import android.app.Dialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.models.displayName

interface PoiEditorHost {
    fun onPoiFormSubmitted(
        existingId: String?,
        name: String,
        type: PoiType,
        latitude: Double,
        longitude: Double,
        address: String,
        description: String
    )
}

class PoiEditorDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        val existingId = args.getString(ARG_ID)
        val isEdit = !existingId.isNullOrBlank()
        val lat = args.getDouble(ARG_LAT)
        val lon = args.getDouble(ARG_LON)
        val initialType = runCatching {
            PoiType.valueOf(args.getString(ARG_TYPE).orEmpty())
        }.getOrDefault(PoiType.OTHER)

        val types = PoiType.entries.toTypedArray()

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 28, 48, 12)
        }

        val nameInput = EditText(requireContext()).apply {
            hint = "Назва точки інтересу"
            setText(args.getString(ARG_NAME).orEmpty())
        }

        val categoryLabel = TextView(requireContext()).apply {
            text = "Категорія"
            setPadding(0, 16, 0, 4)
        }

        val categorySpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                types.map { it.displayName }
            )
            setSelection(types.indexOf(initialType).coerceAtLeast(0))
        }

        val addressInput = EditText(requireContext()).apply {
            hint = "Адреса (необов'язково)"
            setText(args.getString(ARG_ADDRESS).orEmpty())
        }

        val descriptionInput = EditText(requireContext()).apply {
            hint = "Опис або години роботи (необов'язково)"
            minLines = 2
            setText(args.getString(ARG_DESCRIPTION).orEmpty())
        }

        container.addView(nameInput)
        container.addView(categoryLabel)
        container.addView(categorySpinner)
        container.addView(addressInput)
        container.addView(descriptionInput)

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (isEdit) "Редагувати точку інтересу" else "Додати точку інтересу")
            .setView(container)
            .setPositiveButton(if (isEdit) "Зберегти" else "Додати", null)
            .setNegativeButton("Скасувати", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = nameInput.text?.toString().orEmpty().trim()
                if (name.length !in 2..120) {
                    nameInput.error = "Введіть назву завдовжки від 2 до 120 символів"
                    return@setOnClickListener
                }
                val selectedType = types[categorySpinner.selectedItemPosition]
                (parentFragment as? PoiEditorHost)?.onPoiFormSubmitted(
                    existingId = existingId,
                    name = name,
                    type = selectedType,
                    latitude = lat,
                    longitude = lon,
                    address = addressInput.text?.toString().orEmpty().trim(),
                    description = descriptionInput.text?.toString().orEmpty().trim()
                )
                dismiss()
            }
        }

        return dialog
    }

    companion object {
        const val TAG = "PoiEditorDialog"
        private const val ARG_ID = "id"
        private const val ARG_NAME = "name"
        private const val ARG_TYPE = "type"
        private const val ARG_LAT = "lat"
        private const val ARG_LON = "lon"
        private const val ARG_ADDRESS = "address"
        private const val ARG_DESCRIPTION = "description"

        fun newInstanceForCreate(latitude: Double, longitude: Double): PoiEditorDialog =
            PoiEditorDialog().apply {
                arguments = bundleOf(
                    ARG_LAT to latitude,
                    ARG_LON to longitude,
                    ARG_TYPE to PoiType.CAFE.name
                )
            }

        fun newInstanceForEdit(poi: POI): PoiEditorDialog =
            PoiEditorDialog().apply {
                arguments = bundleOf(
                    ARG_ID to poi.id,
                    ARG_NAME to poi.name,
                    ARG_TYPE to poi.type.name,
                    ARG_LAT to poi.latitude,
                    ARG_LON to poi.longitude,
                    ARG_ADDRESS to poi.address,
                    ARG_DESCRIPTION to poi.description
                )
            }
    }
}