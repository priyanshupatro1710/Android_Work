package com.example.leaf.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.leaf.R
import com.example.leaf.data.db.AppDatabase
import com.example.leaf.data.prefs.SessionManager
import com.example.leaf.databinding.ActivityProfileBinding
import com.example.leaf.ml.SupportedCropCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private lateinit var db: AppDatabase
    private lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left + 16, bars.top + 16, bars.right + 16, bars.bottom + 16)
            insets
        }

        db = AppDatabase.getInstance(this)
        session = SessionManager(this)

        binding.btnBack.setOnClickListener { finish() }
        setupStateSpinner()
        bindSessionInfo()
        loadRoomProfileStats()

        binding.btnSaveProfile.setOnClickListener { saveProfileUpdates() }
        binding.btnOpenHistory.setOnClickListener {
            startActivity(Intent(this, ScanHistoryActivity::class.java))
        }
        binding.btnOpenAdmin.setOnClickListener {
            startActivity(Intent(this, AdminActivity::class.java))
        }
        binding.btnLogout.setOnClickListener {
            session.clearSession()
            val intent = Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
        }
    }

    private fun setupStateSpinner() {
        val adapter = ArrayAdapter(this, R.layout.item_spinner_dark, SupportedCropCatalog.states)
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown_dark)
        binding.spinnerProfileState.adapter = adapter
        val idx = SupportedCropCatalog.states.indexOf(session.getPreferredState())
        if (idx >= 0) binding.spinnerProfileState.setSelection(idx)
    }

    private fun bindSessionInfo() {
        val name = session.getFullName()
        binding.tvProfileAvatar.text = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        binding.tvProfileEmail.text = session.getEmail()
        binding.etProfileName.setText(name)

        val role = session.getRole()
        binding.tvProfileRoleBadge.text = role
        if (role == SessionManager.ROLE_ADMIN) {
            binding.tvProfileRoleBadge.setBackgroundResource(R.drawable.bg_pill_admin)
            binding.tvProfileRoleBadge.setTextColor(ContextCompat.getColor(this, R.color.admin_accent))
            binding.btnOpenAdmin.visibility = View.VISIBLE
        } else {
            binding.tvProfileRoleBadge.setBackgroundResource(R.drawable.bg_pill_emerald)
            binding.tvProfileRoleBadge.setTextColor(ContextCompat.getColor(this, R.color.emerald_primary))
            binding.btnOpenAdmin.visibility = View.GONE
        }
    }

    private fun loadRoomProfileStats() {
        val userId = session.getUserId()
        lifecycleScope.launch(Dispatchers.IO) {
            val scanCount = db.scanHistoryDao().countUserScans(userId)
            val latest = db.scanHistoryDao().getLatestUserScan(userId)
            val activeModel = db.aiModelHolderDao().getActiveModel()
            withContext(Dispatchers.Main) {
                val latestStr = if (latest != null) "${latest.cropName} — ${latest.diseaseName} (${latest.confidencePercent}%)" else "None yet"
                val modelStr = if (activeModel != null && !activeModel.isPlaceholder) activeModel.modelName else "None"
                binding.tvScanStats.text =
                    "Saved Scans: $scanCount\nLatest Scan: $latestStr\nActive Model: $modelStr"
            }
        }
    }

    private fun saveProfileUpdates() {
        val updatedName = binding.etProfileName.text?.toString()?.trim().orEmpty()
        if (updatedName.isEmpty()) {
            Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show()
            return
        }
        val selectedState = binding.spinnerProfileState.selectedItem?.toString() ?: "Maharashtra"
        val userId = session.getUserId()

        lifecycleScope.launch(Dispatchers.IO) {
            val existing = db.userDao().findById(userId)
            if (existing != null) {
                db.userDao().update(
                    existing.copy(
                        fullName = updatedName,
                        preferredState = selectedState
                    )
                )
            }
            withContext(Dispatchers.Main) {
                session.updateProfile(updatedName, selectedState, session.getLanguage())
                bindSessionInfo()
                Toast.makeText(this@ProfileActivity, "Profile saved to Room", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
