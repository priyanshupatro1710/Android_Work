package com.example.leaf.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.leaf.data.db.AppDatabase
import com.example.leaf.data.db.ScanRecordEntity
import com.example.leaf.data.prefs.SessionManager
import com.example.leaf.databinding.ActivityScanHistoryBinding
import com.example.leaf.ui.adapters.ScanHistoryAdapter
import com.example.leaf.utils.UiFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScanHistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanHistoryBinding
    private lateinit var db: AppDatabase
    private lateinit var session: SessionManager
    private lateinit var adapter: ScanHistoryAdapter
    private var allLoadedScans: List<ScanRecordEntity> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityScanHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left + 16, bars.top + 16, bars.right + 16, bars.bottom + 16)
            insets
        }

        db = AppDatabase.getInstance(this)
        session = SessionManager(this)

        binding.btnBack.setOnClickListener { finish() }

        adapter = ScanHistoryAdapter(
            showOwnerName = false,
            onItemClick = { showScanDetailsDialog(it) },
            onDeleteClick = { confirmDeleteScan(it) }
        )

        binding.rvScanHistory.layoutManager = LinearLayoutManager(this)
        binding.rvScanHistory.adapter = adapter

        binding.etSearchHistory.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        observeScans()
    }

    private fun observeScans() {
        val userId = session.getUserId()
        lifecycleScope.launch {
            db.scanHistoryDao().observeUserScans(userId).collect { list ->
                allLoadedScans = list
                applyFilter(binding.etSearchHistory.text?.toString().orEmpty())
            }
        }
    }

    private fun applyFilter(query: String) {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            allLoadedScans
        } else {
            allLoadedScans.filter {
                it.cropName.lowercase().contains(q) ||
                    it.diseaseName.lowercase().contains(q) ||
                    it.stateName.lowercase().contains(q) ||
                    it.seasonName.lowercase().contains(q)
            }
        }
        adapter.submitList(filtered)
        binding.tvHistoryCount.text = "${filtered.size} scans"
        binding.tvEmptyHistory.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showScanDetailsDialog(scan: ScanRecordEntity) {
        val formattedTop = scan.topPredictionsSummary.split(";").joinToString("\n") { entry ->
            val parts = entry.split("|")
            if (parts.size == 2) "• ${parts[0]} — ${parts[1]}%" else "• $entry"
        }
        val msg = buildString {
            appendLine("Diagnosis: ${scan.cropName} — ${scan.diseaseName}")
            appendLine("Severity: ${scan.severityStage}")
            appendLine("Confidence: ${scan.confidencePercent}% (Uncertainty ${scan.uncertaintyPercent}%)")
            appendLine("Location: ${scan.stateName} · ${scan.seasonName}")
            appendLine("Weather: ${scan.temperatureC}°C · ${scan.humidityPercent}% RH · ${scan.rainfallMm}mm Rain")
            appendLine("AI Model: ${scan.modelUsedName} (${scan.modelFormat})")
            appendLine("Scanned: ${UiFormatters.formatTimestamp(scan.timestamp)}")
            appendLine()
            appendLine("Top Predictions:")
            appendLine(formattedTop)
            appendLine()
            appendLine("Clinical Note: ${scan.notes}")
        }
        AlertDialog.Builder(this)
            .setTitle("${scan.cropName} — ${scan.diseaseName}")
            .setMessage(msg.trim())
            .setPositiveButton("Close", null)
            .show()
    }

    private fun confirmDeleteScan(scan: ScanRecordEntity) {
        AlertDialog.Builder(this)
            .setTitle("Delete Scan Record?")
            .setMessage("Remove ${scan.cropName} — ${scan.diseaseName} from Room history?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                lifecycleScope.launch(Dispatchers.IO) {
                    db.scanHistoryDao().deleteById(scan.id)
                }
            }
            .show()
    }
}
