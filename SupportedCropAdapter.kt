package com.example.leaf.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.leaf.databinding.ItemSupportedCropBinding
import com.example.leaf.ml.SupportedCropInfo

class SupportedCropAdapter(
    private val items: List<SupportedCropInfo>
) : RecyclerView.Adapter<SupportedCropAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemSupportedCropBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSupportedCropBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.binding.tvCropName.text = item.cropName
        holder.binding.tvDiseasesList.text = item.diseasesSummary
        holder.binding.viewDivider.visibility =
            if (position == items.lastIndex) View.GONE else View.VISIBLE
    }

    override fun getItemCount(): Int = items.size
}
