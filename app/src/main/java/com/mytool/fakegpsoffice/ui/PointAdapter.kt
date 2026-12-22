package com.mytool.fakegpsoffice.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mytool.fakegpsoffice.R
import com.mytool.fakegpsoffice.data.Point
import com.mytool.fakegpsoffice.databinding.ItemPointBinding

class PointAdapter(
    private val onSelect: (Point) -> Unit,
    private val onRename: (Point) -> Unit,
    private val onDelete: (Point) -> Unit
) : RecyclerView.Adapter<PointAdapter.PointViewHolder>() {

    private val items = mutableListOf<Point>()
    private var selectedId: String? = null

    fun submitList(points: List<Point>, selectedId: String?) {
        items.clear()
        items.addAll(points)
        this.selectedId = selectedId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PointViewHolder {
        val binding = ItemPointBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PointViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PointViewHolder, position: Int) {
        val point = items[position]
        holder.bind(point, point.id == selectedId)
    }

    override fun getItemCount(): Int = items.size

    inner class PointViewHolder(
        private val binding: ItemPointBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(point: Point, isSelected: Boolean) {
            binding.tvPointName.text = point.name
            binding.tvPointCoords.text = String.format("%.6f, %.6f", point.latitude, point.longitude)
            binding.cardPoint.strokeWidth = if (isSelected) 4 else 1
            binding.cardPoint.strokeColor = binding.root.context.getColor(
                if (isSelected) R.color.primary else R.color.card_stroke
            )
            binding.root.setOnClickListener { onSelect(point) }
            binding.btnRename.setOnClickListener { onRename(point) }
            binding.btnDelete.setOnClickListener { onDelete(point) }
        }
    }
}
