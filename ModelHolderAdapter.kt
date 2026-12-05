package com.example.leaf.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.leaf.R
import com.example.leaf.data.db.AiModelHolderEntity
import com.example.leaf.databinding.ItemModelHolderBinding

class ModelHolderAdapter(
    private val onActivate: (AiModelHolderEntity) -> Unit,
    private val onDelete: (AiModelHolderEntity) -> Unit
) : RecyclerView.Adapter<ModelHolderAdapter.ViewHolder>() {

    private var items: List<AiModelHolderEntity> = emptyList()

    fun submitList(newItems: List<AiModelHolderEntity>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class ViewHolder(val binding: ItemModelHolderBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemModelHolderBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        val b = holder.binding
        val ctx = b.root.context

        b.tvModelName.text = item.modelName
        b.tvFormatBadge.text = item.format.uppercase()

        b.btnDeleteModel.visibility = View.VISIBLE
        if (item.isActive) {
            b.btnActivateModel.text = "ACTIVE MODEL HOLDER"
            b.btnActivateModel.isEnabled = false
            b.btnActivateModel.setTextColor(ContextCompat.getColor(ctx, R.color.emerald_primary))
        } else {
            b.btnActivateModel.text = "Set Active"
            b.btnActivateModel.isEnabled = true
            b.btnActivateModel.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
        }

        b.btnActivateModel.setOnClickListener { onActivate(item) }
        b.btnDeleteModel.setOnClickListener { onDelete(item) }
    }

    override fun getItemCount(): Int = items.size
}
