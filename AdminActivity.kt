package com.example.leaf.ui

import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.leaf.data.db.AiModelHolderEntity
import com.example.leaf.data.db.AppDatabase
import com.example.leaf.data.db.ScanRecordEntity
import com.example.leaf.data.db.UserEntity
import com.example.leaf.data.prefs.SessionManager
import com.example.leaf.databinding.ActivityAdminBinding
import com.example.leaf.notifications.NotificationHelper
import com.example.leaf.ui.adapters.ModelHolderAdapter
import com.example.leaf.ui.adapters.ScanHistoryAdapter
import com.example.leaf.ui.adapters.UserAdminAdapter
import com.example.leaf.utils.PermissionHelper
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminBinding
    private lateinit var db: AppDatabase
    private lateinit var session: SessionManager

    private lateinit var modelAdapter: ModelHolderAdapter
    private lateinit var allScansAdapter: ScanHistoryAdapter
    private lateinit var usersAdapter: UserAdminAdapter

    private val requestStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchModelFilePicker()
        } else {
            Toast.makeText(this, "Storage permission needed to browse device model files", Toast.LENGTH_SHORT).show()
            launchModelFilePicker()
        }
    }

    private val pickModelDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            registerPickedModelUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isAdmin()) {
            Toast.makeText(this, "Admin privileges required", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        enableEdgeToEdge()
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left + 16, bars.top + 16, bars.right + 16, bars.bottom + 16)
            insets
        }

        db = AppDatabase.getInstance(this)
        binding.btnBack.setOnClickListener { finish() }

        setupAdminTabs()
        setupRecyclerViews()
        setupModelButtons()
        observeAdminData()
    }

    private fun setupAdminTabs() {
        binding.tabAdminSection.addTab(binding.tabAdminSection.newTab().setText("AI Models (.pth/.keras)"))
        binding.tabAdminSection.addTab(binding.tabAdminSection.newTab().setText("All Scans"))
        binding.tabAdminSection.addTab(binding.tabAdminSection.newTab().setText("Users"))

        binding.tabAdminSection.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                binding.panelModels.visibility = if (tab.position == 0) View.VISIBLE else View.GONE
                binding.panelAllScans.visibility = if (tab.position == 1) View.VISIBLE else View.GONE
                binding.panelUsers.visibility = if (tab.position == 2) View.VISIBLE else View.GONE
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun setupRecyclerViews() {
        modelAdapter = ModelHolderAdapter(
            onActivate = { model -> activateModel(model) },
            onDelete = { model -> deleteModel(model) }
        )
        binding.rvModels.layoutManager = LinearLayoutManager(this)
        binding.rvModels.adapter = modelAdapter

        allScansAdapter = ScanHistoryAdapter(
            showOwnerName = true,
            onItemClick = { scan -> showScanDialog(scan) },
            onDeleteClick = { scan -> deleteScan(scan) }
        )
        binding.rvAllScans.layoutManager = LinearLayoutManager(this)
        binding.rvAllScans.adapter = allScansAdapter

        usersAdapter = UserAdminAdapter(
            currentAdminId = session.getUserId(),
            onToggleRole = { user -> toggleUserRole(user) }
        )
        binding.rvUsers.layoutManager = LinearLayoutManager(this)
        binding.rvUsers.adapter = usersAdapter
    }

    private fun setupModelButtons() {
        binding.btnPickModelFile.setOnClickListener { requestPermissionAndPickModel() }
    }

    private fun requestPermissionAndPickModel() {
        val perm = PermissionHelper.imageReadPermission()
        if (PermissionHelper.isGranted(this, perm)) {
            launchModelFilePicker()
        } else {
            AlertDialog.Builder(this)
                .setTitle("File Access Permission")
                .setMessage("Grant storage/media access permission to attach a .pth or .keras model file holder?")
                .setNegativeButton("Use Picker") { _, _ -> launchModelFilePicker() }
                .setPositiveButton("Allow") { _, _ -> requestStoragePermissionLauncher.launch(perm) }
                .show()
        }
    }

    private fun launchModelFilePicker() {
        pickModelDocumentLauncher.launch(arrayOf("*/*"))
    }

    private fun registerPickedModelUri(uri: Uri) {
        val fileName = resolveFileName(uri).orEmpty()
        val lower = fileName.lowercase()
        val isPth = lower.endsWith(".pth") || lower.endsWith(".pt")
        val isKeras = lower.endsWith(".keras")

        if (!isPth && !isKeras) {
            Toast.makeText(
                this,
                "Invalid file type. Only .pth or .keras model files are allowed.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val format = if (isKeras) ".keras" else ".pth"
        val framework = if (isKeras) "TensorFlow / Keras (.keras) Holder" else "PyTorch (.pth) Holder"

        lifecycleScope.launch(Dispatchers.IO) {
            val newId = db.aiModelHolderDao().insert(
                AiModelHolderEntity(
                    modelName = fileName,
                    format = format,
                    framework = framework,
                    fileUri = uri.toString(),
                    inputSpec = "224x224 RGB + Weather Features",
                    reportedAccuracy = 96.4f,
                    isActive = false,
                    isPlaceholder = false,
                    addedBy = session.getFullName()
                )
            )
            db.aiModelHolderDao().activateModel(newId)
            withContext(Dispatchers.Main) {
                NotificationHelper.showModelUpdatedNotification(this@AdminActivity, fileName, format)
                Toast.makeText(this@AdminActivity, "Attached & activated $fileName", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = contentResolver.query(uri, null, null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else uri.lastPathSegment
            } else {
                uri.lastPathSegment
            }
        } finally {
            cursor?.close()
        }
    }



    private fun activateModel(model: AiModelHolderEntity) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.aiModelHolderDao().activateModel(model.id)
            withContext(Dispatchers.Main) {
                NotificationHelper.showModelUpdatedNotification(this@AdminActivity, model.modelName, model.format)
                Toast.makeText(this@AdminActivity, "Activated ${model.modelName}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deleteModel(model: AiModelHolderEntity) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.aiModelHolderDao().delete(model)
        }
    }

    private fun deleteScan(scan: ScanRecordEntity) {
        lifecycleScope.launch(Dispatchers.IO) {
            db.scanHistoryDao().deleteById(scan.id)
        }
    }

    private fun showScanDialog(scan: ScanRecordEntity) {
        AlertDialog.Builder(this)
            .setTitle("${scan.cropName} — ${scan.diseaseName}")
            .setMessage(
                "Owner: ${scan.userName}\nState: ${scan.stateName} (${scan.seasonName})\n" +
                    "Weather: ${scan.temperatureC}°C · ${scan.humidityPercent}% RH · ${scan.rainfallMm}mm\n" +
                    "Confidence: ${scan.confidencePercent}% · ${scan.severityStage}\n" +
                    "Model Holder: ${scan.modelUsedName}\n\n${scan.notes}"
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun toggleUserRole(user: UserEntity) {
        val nextRole = if (user.role == SessionManager.ROLE_ADMIN) {
            SessionManager.ROLE_USER
        } else {
            SessionManager.ROLE_ADMIN
        }
        lifecycleScope.launch(Dispatchers.IO) {
            db.userDao().updateRole(user.id, nextRole)
        }
    }

    private fun observeAdminData() {
        lifecycleScope.launch {
            db.aiModelHolderDao().observeAllModels().collect { models ->
                modelAdapter.submitList(models)
            }
        }
        lifecycleScope.launch {
            db.scanHistoryDao().observeAllScans().collect { scans ->
                allScansAdapter.submitList(scans)
            }
        }
        lifecycleScope.launch {
            db.userDao().observeAllUsers().collect { users ->
                usersAdapter.submitList(users)
            }
        }
    }
}
