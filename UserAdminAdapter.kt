package com.example.leaf.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.leaf.R
import com.example.leaf.data.db.UserEntity
import com.example.leaf.data.prefs.SessionManager
import com.example.leaf.databinding.ItemUserAdminBinding

class UserAdminAdapter(
    private val currentAdminId: Long,
    private val onToggleRole: (UserEntity) -> Unit
) : RecyclerView.Adapter<UserAdminAdapter.ViewHolder>() {

    private var items: List<UserEntity> = emptyList()

    fun submitList(newItems: List<UserEntity>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class ViewHolder(val binding: ItemUserAdminBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemUserAdminBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val user = items[position]
        val b = holder.binding
        val ctx = b.root.context

        b.tvUserAvatar.text = user.fullName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        b.tvUserName.text = user.fullName
        b.tvUserEmail.text = user.email
        b.tvUserState.text = "State: ${user.preferredState}"
        b.tvUserRoleBadge.text = user.role

        if (user.role == SessionManager.ROLE_ADMIN) {
            b.tvUserRoleBadge.setBackgroundResource(R.drawable.bg_pill_admin)
            b.tvUserRoleBadge.setTextColor(ContextCompat.getColor(ctx, R.color.admin_accent))
        } else {
            b.tvUserRoleBadge.setBackgroundResource(R.drawable.bg_pill_emerald)
            b.tvUserRoleBadge.setTextColor(ContextCompat.getColor(ctx, R.color.emerald_primary))
        }

        b.btnToggleRole.isEnabled = user.id != currentAdminId
        b.btnToggleRole.alpha = if (user.id == currentAdminId) 0.4f else 1.0f
        b.btnToggleRole.setOnClickListener { onToggleRole(user) }
    }

    override fun getItemCount(): Int = items.size
}
