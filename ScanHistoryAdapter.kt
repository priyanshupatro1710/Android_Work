package com.example.leaf.ui.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.leaf.R
import com.example.leaf.data.db.ScanRecordEntity
import com.example.leaf.databinding.ItemScanHistoryBinding
import com.example.leaf.utils.UiFormatters

class ScanHistoryAdapter(
    private val showOwnerName: Boolean,
    private val onItemClick: (ScanRecordEntity) -> Unit,
    private val onDeleteClick: (ScanRecordEntity) -> Unit
) : RecyclerView.Adapter<ScanHistoryAdapter.ViewHolder>() {

    private var items: List<ScanRecordEntity> = emptyList()

    fun submitList(newItems: List<ScanRecordEntity>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class ViewHolder(val binding: ItemScanHistoryBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemScanHistoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        val b = holder.binding
        b.tvScanTitle.text = "${item.cropName} — ${item.diseaseName}"
        b.tvScanConfidenceBadge.text = "${item.confidencePercent}% · ${item.severityStage}"
        b.tvScanModelBadge.text = item.modelFormat
        b.tvScanWeatherMeta.text =
            "${item.stateName} · ${item.seasonName} · ${item.temperatureC}°C · ${item.humidityPercent}% RH · ${item.rainfallMm}mm"

        val timeText = UiFormatters.formatTimestamp(item.timestamp)
        b.tvScanFooter.text = if (showOwnerName) {
            "User: ${item.userName} · Model: ${item.modelUsedName} · $timeText"
        } else {
            "Model: ${item.modelUsedName} · $timeText"
        }

        if (!item.imageUri.isNullOrBlank()) {
            try {
                b.ivScanThumb.setPadding(0, 0, 0, 0)
                b.ivScanThumb.setImageURI(Uri.parse(item.imageUri))
            } catch (_: Exception) {
                setFallbackThumb(b)
            }
        } else {
            setFallbackThumb(b)
        }

        b.root.setOnClickListener { onItemClick(item) }
        b.btnDeleteScan.setOnClickListener { onDeleteClick(item) }
    }

    private fun setFallbackThumb(b: ItemScanHistoryBinding) {
        val pad = (12 * b.root.resources.displayMetrics.density).toInt()
        b.ivScanThumb.setPadding(pad, pad, pad, pad)
        b.ivScanThumb.setImageResource(R.drawable.ic_leaf_scan)
    }

    override fun getItemCount(): Int = items.size
}
