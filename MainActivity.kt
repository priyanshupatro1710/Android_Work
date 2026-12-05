package com.example.leaf

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.leaf.data.db.AiModelHolderEntity
import com.example.leaf.data.db.AppDatabase
import com.example.leaf.data.db.ScanRecordEntity
import com.example.leaf.data.prefs.SessionManager
import com.example.leaf.databinding.ActivityMainBinding
import com.example.leaf.ml.ConfidenceLevel
import com.example.leaf.ml.DiagnosisResult
import com.example.leaf.ml.DiseaseScanInput
import com.example.leaf.ml.PlaceholderModelHolder
import com.example.leaf.ml.SupportedCropCatalog
import com.example.leaf.notifications.NotificationHelper
import com.example.leaf.ui.AdminActivity
import com.example.leaf.ui.LoginActivity
import com.example.leaf.ui.ProfileActivity
import com.example.leaf.ui.ScanHistoryActivity
import com.example.leaf.ui.adapters.InsightBulletAdapter
import com.example.leaf.ui.adapters.PredictionAdapter
import com.example.leaf.ui.adapters.SupportedCropAdapter
import com.example.leaf.utils.PermissionHelper
import com.example.leaf.utils.UiFormatters
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var db: AppDatabase
    private lateinit var session: SessionManager

    private val modelEngine = PlaceholderModelHolder()
    private val predictionAdapter = PredictionAdapter()
    private val insightBulletAdapter = InsightBulletAdapter()

    private var activeModelHolder: AiModelHolderEntity? = null
    private var selectedImageUri: Uri? = null
    private var selectedBitmap: Bitmap? = null
    private var pendingCameraUri: Uri? = null
    private var latestDiagnosis: DiagnosisResult? = null
    private var pendingRunAfterNotifPerm = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            Toast.makeText(this, "Camera permission is required to capture a leaf photo.", Toast.LENGTH_SHORT).show()
        }
    }

    private val galleryPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchGalleryPicker()
        } else {
            Toast.makeText(this, "Media permission is required to pick a leaf photo.", Toast.LENGTH_SHORT).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (pendingRunAfterNotifPerm) {
            pendingRunAfterNotifPerm = false
            executeDiseaseAnalysis()
        }
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            applySelectedImage(uri)
        }
    }

    private val pickGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            applySelectedImage(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left + 16, bars.top + 16, bars.right + 16, bars.bottom + 16)
            insets
        }

        db = AppDatabase.getInstance(this)
        NotificationHelper.ensureChannel(this)

        binding.tvBrandTitle.text = UiFormatters.styledBrandTitle(this)
        setupSpinners()
        setupSliders()
        setupRecyclerViews()
        setupInsightTabs()
        setupTopBarAndLanguage()
        setupImageHolderActions()
        setupAnalyseActions()
        observeActiveModelHolder()
    }

    override fun onResume() {
        super.onResume()
        if (!session.isLoggedIn()) return
        val firstName = session.getFullName().substringBefore(" ")
        val roleTag = if (session.isAdmin()) "ADMIN" else "USER"
        binding.btnProfileMenu.text = "$firstName ($roleTag) ▾"
    }

    private fun setupSpinners() {
        val stateAdapter = ArrayAdapter(this, R.layout.item_spinner_dark, SupportedCropCatalog.states)
        stateAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown_dark)
        binding.spinnerState.adapter = stateAdapter
        val prefStateIdx = SupportedCropCatalog.states.indexOf(session.getPreferredState())
        if (prefStateIdx >= 0) binding.spinnerState.setSelection(prefStateIdx)

        val seasonAdapter = ArrayAdapter(this, R.layout.item_spinner_dark, SupportedCropCatalog.seasons)
        seasonAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown_dark)
        binding.spinnerSeason.adapter = seasonAdapter
    }

    private fun setupSliders() {
        binding.sliderTemperature.addOnChangeListener { _, value, _ ->
            binding.tvTempValue.text = "${value.toInt()}°C"
        }
        binding.sliderHumidity.addOnChangeListener { _, value, _ ->
            binding.tvHumidityValue.text = "${value.toInt()}%"
        }
        binding.sliderRainfall.addOnChangeListener { _, value, _ ->
            binding.tvRainfallValue.text = "${value.toInt()}mm"
        }
    }

    private fun setupRecyclerViews() {
        binding.rvSupportedCrops.layoutManager = LinearLayoutManager(this)
        binding.rvSupportedCrops.adapter = SupportedCropAdapter(SupportedCropCatalog.crops)

        binding.rvTopPredictions.layoutManager = LinearLayoutManager(this)
        binding.rvTopPredictions.adapter = predictionAdapter

        binding.rvInsightBullets.layoutManager = LinearLayoutManager(this)
        binding.rvInsightBullets.adapter = insightBulletAdapter
    }

    private fun setupInsightTabs() {
        val tabs = listOf(
            "Symptoms",
            "Prevention",
            "Organic Cure",
            "Climate Risk",
            "Severity",
            "AI Explain",
            "Full Report"
        )
        tabs.forEach { title ->
            binding.tabInsights.addTab(binding.tabInsights.newTab().setText(title))
        }

        binding.tabInsights.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                renderSelectedInsightTab(tab.position)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun setupTopBarAndLanguage() {
        applyLanguage(session.getLanguage())

        binding.btnLangEn.setOnClickListener {
            session.setLanguage(SessionManager.LANG_EN)
            applyLanguage(SessionManager.LANG_EN)
        }
        binding.btnLangHi.setOnClickListener {
            session.setLanguage(SessionManager.LANG_HI)
            applyLanguage(SessionManager.LANG_HI)
        }

        binding.btnProfileMenu.setOnClickListener { anchor ->
            showProfilePopupMenu(anchor)
        }
    }

    private fun applyLanguage(lang: String) {
        val isHindi = lang == SessionManager.LANG_HI
        if (isHindi) {
            binding.btnLangHi.setBackgroundResource(R.drawable.bg_pill_emerald)
            binding.btnLangHi.setTextColor(ContextCompat.getColor(this, R.color.emerald_primary))
            binding.btnLangEn.background = null
            binding.btnLangEn.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))

            binding.tvHeroSubtitle.setText(R.string.hero_subtitle_hi)
            binding.btnAnalyseDisease.setText(R.string.action_analyse_hi)
        } else {
            binding.btnLangEn.setBackgroundResource(R.drawable.bg_pill_emerald)
            binding.btnLangEn.setTextColor(ContextCompat.getColor(this, R.color.emerald_primary))
            binding.btnLangHi.background = null
            binding.btnLangHi.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))

            binding.tvHeroSubtitle.setText(R.string.hero_subtitle)
            binding.btnAnalyseDisease.setText(R.string.action_analyse)
        }
    }

    private fun showProfilePopupMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        val role = session.getRole()
        popup.menu.add(0, 1, 0, "Signed in: ${session.getFullName()} [$role]").isEnabled = false
        popup.menu.add(0, 2, 1, "Profile & Account")
        popup.menu.add(0, 3, 2, "Scan History")
        if (session.isAdmin()) {
            popup.menu.add(0, 4, 3, "Admin Console (.pth / .keras)")
        }
        popup.menu.add(0, 5, 4, "Logout")

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                2 -> startActivity(Intent(this, ProfileActivity::class.java))
                3 -> startActivity(Intent(this, ScanHistoryActivity::class.java))
                4 -> startActivity(Intent(this, AdminActivity::class.java))
                5 -> {
                    session.clearSession()
                    val intent = Intent(this, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                }
            }
            true
        }
        popup.show()
    }

    private fun setupImageHolderActions() {
        resetImageToEmptySpace()

        binding.boxLeafDropzone.setOnClickListener {
            if (selectedImageUri == null) {
                AlertDialog.Builder(this)
                    .setTitle("Add Leaf Photo")
                    .setMessage("Choose how to fill the empty leaf photo space:")
                    .setPositiveButton("Camera") { _, _ -> requestCameraAndLaunch() }
                    .setNegativeButton("Gallery") { _, _ -> requestGalleryAndLaunch() }
                    .setNeutralButton("Cancel", null)
                    .show()
            }
        }

        binding.btnPickCamera.setOnClickListener { requestCameraAndLaunch() }
        binding.btnPickGallery.setOnClickListener { requestGalleryAndLaunch() }
        binding.btnClearImage.setOnClickListener { resetImageToEmptySpace() }
    }

    private fun resetImageToEmptySpace() {
        selectedImageUri = null
        selectedBitmap = null
        binding.ivLeafPreview.setImageDrawable(null)
        binding.ivLeafPreview.visibility = View.GONE
        binding.layoutEmptyLeafSpace.visibility = View.VISIBLE
        binding.btnClearImage.visibility = View.GONE
    }

    private fun requestCameraAndLaunch() {
        val perm = PermissionHelper.cameraPermission()
        when {
            PermissionHelper.isGranted(this, perm) -> launchCamera()
            shouldShowRequestPermissionRationale(perm) -> {
                AlertDialog.Builder(this)
                    .setTitle("Camera Permission Required")
                    .setMessage("CropGuardAI needs camera permission to capture a close-up leaf photo for disease detection.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Allow") { _, _ -> cameraPermissionLauncher.launch(perm) }
                    .show()
            }
            else -> cameraPermissionLauncher.launch(perm)
        }
    }

    private fun requestGalleryAndLaunch() {
        val perm = PermissionHelper.imageReadPermission()
        when {
            PermissionHelper.isGranted(this, perm) -> launchGalleryPicker()
            shouldShowRequestPermissionRationale(perm) -> {
                AlertDialog.Builder(this)
                    .setTitle("Gallery Permission Required")
                    .setMessage("CropGuardAI needs media read permission to pick a leaf photo from your gallery.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Allow") { _, _ -> galleryPermissionLauncher.launch(perm) }
                    .show()
            }
            else -> galleryPermissionLauncher.launch(perm)
        }
    }

    private fun launchCamera() {
        val dir = File(cacheDir, "camera").apply { mkdirs() }
        val photoFile = File(dir, "leaf_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    private fun launchGalleryPicker() {
        pickGalleryLauncher.launch("image/*")
    }

    private fun applySelectedImage(sourceUri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            val savedFileAndBitmap = copyAndDecodeImage(sourceUri)
            withContext(Dispatchers.Main) {
                if (savedFileAndBitmap == null) {
                    Toast.makeText(this@MainActivity, "Could not load selected leaf image.", Toast.LENGTH_SHORT).show()
                    return@withContext
                }
                val (savedUri, bitmap) = savedFileAndBitmap
                selectedImageUri = savedUri
                selectedBitmap = bitmap
                binding.ivLeafPreview.setImageBitmap(bitmap)
                binding.ivLeafPreview.visibility = View.VISIBLE
                binding.layoutEmptyLeafSpace.visibility = View.GONE
                binding.btnClearImage.visibility = View.VISIBLE
            }
        }
    }

    private fun copyAndDecodeImage(uri: Uri): Pair<Uri, Bitmap>? {
        return try {
            val scansDir = File(filesDir, "scans").apply { mkdirs() }
            val destFile = File(scansDir, "scan_${System.currentTimeMillis()}.jpg")
            contentResolver.openInputStream(uri)?.use { input ->
                val rawBitmap = BitmapFactory.decodeStream(input) ?: return null
                val maxDim = 900
                val scale = minOf(
                    maxDim.toFloat() / rawBitmap.width.coerceAtLeast(1),
                    maxDim.toFloat() / rawBitmap.height.coerceAtLeast(1),
                    1.0f
                )
                val finalBitmap = if (scale < 1.0f) {
                    Bitmap.createScaledBitmap(
                        rawBitmap,
                        (rawBitmap.width * scale).toInt().coerceAtLeast(1),
                        (rawBitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    ).also { if (it !== rawBitmap) rawBitmap.recycle() }
                } else {
                    rawBitmap
                }
                FileOutputStream(destFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                Uri.fromFile(destFile) to finalBitmap
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun setupAnalyseActions() {
        binding.btnShortcutHistory.setOnClickListener {
            startActivity(Intent(this, ScanHistoryActivity::class.java))
        }

        binding.btnAnalyseDisease.setOnClickListener {
            if (selectedImageUri == null) {
                AlertDialog.Builder(this)
                    .setTitle("Leaf Photo Space is Empty")
                    .setMessage("Add a leaf photo first for visual analysis, or run a weather condition scan.")
                    .setPositiveButton("Pick Photo") { _, _ -> requestGalleryAndLaunch() }
                    .setNegativeButton("Take Photo") { _, _ -> requestCameraAndLaunch() }
                    .setNeutralButton("Weather Only Scan") { _, _ -> checkNotificationPermAndRun() }
                    .show()
            } else {
                checkNotificationPermAndRun()
            }
        }

        binding.btnShareReport.setOnClickListener {
            val report = latestDiagnosis?.fullReportText ?: return@setOnClickListener
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "CropGuardAI Leaf Diagnosis Report")
                putExtra(Intent.EXTRA_TEXT, report)
            }
            startActivity(Intent.createChooser(shareIntent, "Share Diagnosis Report"))
        }
    }

    private fun checkNotificationPermAndRun() {
        val notifPerm = PermissionHelper.notificationPermissionOrNull()
        if (notifPerm != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionHelper.isGranted(this, notifPerm)
        ) {
            AlertDialog.Builder(this)
                .setTitle("Enable Scan Alert Notifications?")
                .setMessage("Allow notifications so CropGuardAI can alert you when leaf disease diagnosis completes.")
                .setNegativeButton("Skip") { _, _ -> executeDiseaseAnalysis() }
                .setPositiveButton("Allow") { _, _ ->
                    pendingRunAfterNotifPerm = true
                    notificationPermissionLauncher.launch(notifPerm)
                }
                .show()
        } else {
            executeDiseaseAnalysis()
        }
    }

    private fun observeActiveModelHolder() {
        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.ensureSeeded(db)
        }
        lifecycleScope.launch {
            db.aiModelHolderDao().observeActiveModel().collect { model ->
                activeModelHolder = model
            }
        }
    }

    private fun executeDiseaseAnalysis() {
        val stateName = binding.spinnerState.selectedItem?.toString() ?: "Maharashtra"
        val seasonName = binding.spinnerSeason.selectedItem?.toString() ?: "Kharif (Jun-Oct)"
        val tempC = binding.sliderTemperature.value.toInt()
        val humidityPct = binding.sliderHumidity.value.toInt()
        val rainfallMm = binding.sliderRainfall.value.toInt()

        binding.btnAnalyseDisease.isEnabled = false

        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.ensureSeeded(db)
            val holder = activeModelHolder ?: db.aiModelHolderDao().getActiveModel()

            if (holder == null || holder.isPlaceholder) {
                withContext(Dispatchers.Main) {
                    binding.btnAnalyseDisease.isEnabled = true
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("No Active AI Model")
                        .setMessage("No active AI model is currently attached. Please attach or select an active AI model (.pth or .keras) in the Admin Console to perform leaf disease analysis.")
                        .setPositiveButton("OK", null)
                        .show()
                }
                return@launch
            }

            val input = DiseaseScanInput(
                bitmap = selectedBitmap,
                stateName = stateName,
                seasonName = seasonName,
                temperatureC = tempC,
                humidityPercent = humidityPct,
                rainfallMm = rainfallMm,
                modelHolder = holder,
                language = session.getLanguage()
            )
            val result = modelEngine.predict(input)

            val serializedTop = result.topPredictions.joinToString(";") {
                "${it.label}|${it.probabilityPercent}"
            }

            db.scanHistoryDao().insert(
                ScanRecordEntity(
                    userId = session.getUserId(),
                    userName = session.getFullName(),
                    imageUri = selectedImageUri?.toString(),
                    stateName = stateName,
                    seasonName = seasonName,
                    temperatureC = tempC,
                    humidityPercent = humidityPct,
                    rainfallMm = rainfallMm,
                    cropName = result.cropName,
                    diseaseName = result.diseaseName,
                    severityStage = result.severityStage,
                    confidencePercent = result.confidencePercent,
                    uncertaintyPercent = result.uncertaintyPercent,
                    modelUsedName = result.modelUsedName,
                    modelFormat = result.modelFormat,
                    topPredictionsSummary = serializedTop,
                    notes = result.symptomsOverview
                )
            )

            withContext(Dispatchers.Main) {
                binding.btnAnalyseDisease.isEnabled = true
                latestDiagnosis = result
                renderDiagnosisResult(result, seasonName)

                NotificationHelper.showDiagnosisNotification(
                    context = this@MainActivity,
                    cropDisease = "${result.cropName} — ${result.diseaseName}",
                    confidencePercent = result.confidencePercent,
                    severityStage = result.severityStage,
                    modelFormat = result.modelFormat
                )

                binding.scrollMain.post {
                    binding.scrollMain.smoothScrollTo(0, binding.cardDiagnosisResult.top)
                }
            }
        }
    }

    private fun renderDiagnosisResult(result: DiagnosisResult, seasonName: String) {
        binding.cardDiagnosisResult.visibility = View.VISIBLE
        binding.tvDiagnosisTitle.text = "${result.cropName} — ${result.diseaseName}"
        binding.tvDiagnosisMeta.text =
            "Season: $seasonName · ${result.diseaseName} · ${result.severityStage}"

        when (result.confidenceLevel) {
            ConfidenceLevel.HIGH -> {
                binding.layoutConfidenceBox.setBackgroundResource(R.drawable.bg_confidence_green)
                binding.tvConfidenceTitle.text = "High Confidence"
                binding.tvConfidenceTitle.setTextColor(ContextCompat.getColor(this, R.color.emerald_primary))
                binding.tvConfidenceAdvice.text = "Strong visual & weather match. Follow organic cure steps."
                binding.progressConfidence.progressTintList =
                    ContextCompat.getColorStateList(this, R.color.emerald_primary)
            }
            ConfidenceLevel.MODERATE -> {
                binding.layoutConfidenceBox.setBackgroundResource(R.drawable.bg_confidence_amber)
                binding.tvConfidenceTitle.text = "Moderate Confidence"
                binding.tvConfidenceTitle.setTextColor(ContextCompat.getColor(this, R.color.amber_accent))
                binding.tvConfidenceAdvice.text = "Cross-check with an agronomist."
                binding.progressConfidence.progressTintList =
                    ContextCompat.getColorStateList(this, R.color.amber_accent)
            }
            ConfidenceLevel.LOW -> {
                binding.layoutConfidenceBox.setBackgroundResource(R.drawable.bg_confidence_red)
                binding.tvConfidenceTitle.text = "Low Confidence"
                binding.tvConfidenceTitle.setTextColor(ContextCompat.getColor(this, R.color.red_accent))
                binding.tvConfidenceAdvice.text = "Retake photo in natural daylight and verify manually."
                binding.progressConfidence.progressTintList =
                    ContextCompat.getColorStateList(this, R.color.red_accent)
            }
        }

        binding.tvConfidenceNumbers.text =
            "Confidence ${result.confidencePercent}%   Uncertainty ${result.uncertaintyPercent}%"
        binding.progressConfidence.progress = result.confidencePercent.toInt().coerceIn(0, 100)

        predictionAdapter.submitList(result.topPredictions)

        binding.tabInsights.getTabAt(0)?.select()
        renderSelectedInsightTab(0)
    }

    private fun renderSelectedInsightTab(tabIndex: Int) {
        val result = latestDiagnosis ?: return
        binding.cardQuickChecks.visibility = View.VISIBLE
        binding.cardProgression.visibility = View.GONE

        when (tabIndex) {
            0 -> {
                binding.tvInsightOverview.text = result.symptomsOverview
                binding.tvQuickChecksHeader.text = getString(R.string.label_quick_checks)
                insightBulletAdapter.submitList(result.quickSymptomChecks)
                binding.cardProgression.visibility = View.VISIBLE
                binding.tvProgressionFlow.text = result.progressionFlow
            }
            1 -> {
                binding.tvInsightOverview.text = "Recommended preventive field practices for ${result.cropName} — ${result.diseaseName}:"
                binding.tvQuickChecksHeader.text = "FIELD PREVENTION CHECKLIST"
                insightBulletAdapter.submitList(result.preventionList)
            }
            2 -> {
                binding.tvInsightOverview.text = "Low-residue organic and bio-control interventions:"
                binding.tvQuickChecksHeader.text = "ORGANIC CURE STEPS"
                insightBulletAdapter.submitList(result.organicCureList)
            }
            3 -> {
                binding.tvInsightOverview.text = "Real-time weather interaction analysis from your slider inputs:"
                binding.tvQuickChecksHeader.text = "CLIMATE RISK ASSESSMENT"
                insightBulletAdapter.submitList(result.climateRiskSummary)
            }
            4 -> {
                binding.tvInsightOverview.text = "Disease stage & confidence breakdown:"
                binding.tvQuickChecksHeader.text = "SEVERITY EVALUATION"
                insightBulletAdapter.submitList(result.severityExplanation)
            }
            5 -> {
                binding.tvInsightOverview.text = "How the active AI model holder evaluated this scan:"
                binding.tvQuickChecksHeader.text = "MODEL HOLDER EXPLANATION"
                insightBulletAdapter.submitList(result.aiExplainPoints)
            }
            6 -> {
                binding.tvInsightOverview.text = result.fullReportText
                binding.cardQuickChecks.visibility = View.GONE
            }
        }
    }
}
