package ua.kpi.mapapp.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import ua.kpi.mapapp.R
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.databinding.ItemPlaceBinding

// DiffUtil оновлює лише рядки списку, які змінилися.
class PlaceAdapter(
    private val onClick: (Place) -> Unit,
    private val onDelete: ((Place) -> Unit)? = null
) : ListAdapter<Place, PlaceAdapter.ViewHolder>(Diff) {

    @DrawableRes
    var iconRes: Int = R.drawable.ic_place

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPlaceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemPlaceBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(place: Place) {
            binding.tvName.text = place.name
            binding.tvAddress.text = place.address
            binding.tvAddress.visibility = if (place.address.isBlank()) View.GONE else View.VISIBLE
            binding.ivIcon.setImageResource(iconRes)
            binding.root.setOnClickListener { onClick(place) }

            val deleteAction = onDelete
            binding.btnDelete.visibility = if (deleteAction != null) View.VISIBLE else View.GONE
            binding.btnDelete.setOnClickListener { deleteAction?.invoke(place) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Place>() {
        override fun areItemsTheSame(oldItem: Place, newItem: Place) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Place, newItem: Place) = oldItem == newItem
    }
}
