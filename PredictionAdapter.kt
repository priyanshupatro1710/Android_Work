package com.example.leaf.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.leaf.databinding.ItemPredictionBinding
import com.example.leaf.ml.PredictionScore
import kotlin.math.roundToInt

class PredictionAdapter : RecyclerView.Adapter<PredictionAdapter.ViewHolder>() {

    private var items: List<PredictionScore> = emptyList()

    fun submitList(newItems: List<PredictionScore>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class ViewHolder(val binding: ItemPredictionBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPredictionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.binding.tvRank.text = "${position + 1}"
        holder.binding.tvPredictionLabel.text = item.label
        holder.binding.tvProbability.text = "${item.probabilityPercent}%"
        holder.binding.progressPrediction.progress = item.probabilityPercent.roundToInt().coerceIn(0, 100)
    }

    override fun getItemCount(): Int = items.size
}
