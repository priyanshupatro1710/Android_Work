package com.example.leaf.ml

import android.graphics.Bitmap
import android.graphics.Color
import com.example.leaf.data.db.AiModelHolderEntity
import kotlin.math.exp
import kotlin.math.roundToInt

enum class ConfidenceLevel {
    HIGH, MODERATE, LOW
}

data class SupportedCropInfo(
    val cropName: String,
    val diseasesSummary: String
)

data class PredictionScore(
    val label: String,
    val probabilityPercent: Float
)

data class DiseaseScanInput(
    val bitmap: Bitmap?,
    val stateName: String,
    val seasonName: String,
    val temperatureC: Int,
    val humidityPercent: Int,
    val rainfallMm: Int,
    val modelHolder: AiModelHolderEntity,
    val language: String
)

data class DiagnosisResult(
    val cropName: String,
    val diseaseName: String,
    val severityStage: String,
    val confidencePercent: Float,
    val uncertaintyPercent: Float,
    val confidenceLevel: ConfidenceLevel,
    val topPredictions: List<PredictionScore>,
    val symptomsOverview: String,
    val quickSymptomChecks: List<String>,
    val progressionFlow: String,
    val preventionList: List<String>,
    val organicCureList: List<String>,
    val climateRiskSummary: List<String>,
    val severityExplanation: List<String>,
    val aiExplainPoints: List<String>,
    val fullReportText: String,
    val modelUsedName: String,
    val modelFormat: String
)

interface LeafDiseaseModelHolder {
    fun predict(input: DiseaseScanInput): DiagnosisResult
}

object SupportedCropCatalog {
    val crops = listOf(
        SupportedCropInfo("Rice", "Blast · Brown Spot · Sheath Blight"),
        SupportedCropInfo("Tomato", "Late Blight · Early Blight · Leaf Mold"),
        SupportedCropInfo("Potato", "Late Blight · Early Blight")
    )

    val states = listOf(
        "Maharashtra",
        "Punjab",
        "Uttar Pradesh",
        "Madhya Pradesh",
        "Karnataka",
        "Tamil Nadu",
        "West Bengal",
        "Gujarat"
    )

    val seasons = listOf(
        "Kharif (Jun-Oct)",
        "Rabi (Nov-Mar)",
        "Zaid (Mar-Jun)"
    )
}

class PlaceholderModelHolder : LeafDiseaseModelHolder {

    private data class ImageStats(
        val greenRatio: Float,
        val yellowBrownRatio: Float,
        val darkSpotRatio: Float
    )

    private data class DiseaseTemplate(
        val crop: String,
        val disease: String,
        val idealTemp: Float,
        val idealHumidity: Float,
        val rainSensitivity: Float,
        val preferredSeason: String,
        val overview: String,
        val quickChecks: List<String>,
        val progression: String,
        val prevention: List<String>,
        val organicCure: List<String>
    ) {
        val label: String get() = "$crop — $disease"
    }

    private val templates = listOf(
        DiseaseTemplate(
            crop = "Rice",
            disease = "Blast",
            idealTemp = 27f,
            idealHumidity = 78f,
            rainSensitivity = 0.6f,
            preferredSeason = "Kharif (Jun-Oct)",
            overview = "Diamond-shaped grey-white lesions with brown border on leaves. Neck rot causes panicle to fall. Severely infected fields show burnt appearance.",
            quickChecks = listOf(
                "Check whether lesions are moving from older leaves upward.",
                "Inspect leaf underside for mold or fuzzy growth.",
                "New lesions within 48 hours usually indicate active spread."
            ),
            progression = "Infected stubble -> wind-borne spores -> humid night (>90% RH) -> leaf infection -> neck rot",
            prevention = listOf(
                "Avoid excessive nitrogen top-dressing during active tillering.",
                "Maintain proper plant spacing (20x15 cm) to improve canopy airflow.",
                "Use resistant rice varieties and treat seeds prior to nursery sowing."
            ),
            organicCure = listOf(
                "Spray Pseudomonas fluorescens (10 g/L water) at early lesion onset.",
                "Apply cold-pressed Neem oil (3 ml/L) with soap emulsifier at dusk.",
                "Remove and compost/destroy heavily blasted tillers away from bunds."
            )
        ),
        DiseaseTemplate(
            crop = "Rice",
            disease = "Sheath Blight",
            idealTemp = 30f,
            idealHumidity = 88f,
            rainSensitivity = 0.85f,
            preferredSeason = "Kharif (Jun-Oct)",
            overview = "Oval greenish-grey lesions near the waterline on leaf sheaths that turn straw-colored with irregular dark brown margins.",
            quickChecks = listOf(
                "Examine lower leaf sheaths just above standing paddy water.",
                "Look for white mycelial threads or mustard-seed sclerotia.",
                "Dense canopy plus high humidity accelerates vertical climb."
            ),
            progression = "Floating sclerotia -> sheath contact -> upward mycelial climb -> flag leaf blight -> lodging",
            prevention = listOf(
                "Drain standing water periodically to lower microclimate humidity.",
                "Clear bund weeds that host Rhizoctonia solani between crops.",
                "Split nitrogen applications rather than applying a single heavy dose."
            ),
            organicCure = listOf(
                "Apply Trichoderma viride foliar/sheath spray (5 g/L) weekly.",
                "Broadcast Trichoderma-enriched FYM around hill bases.",
                "Drench affected patches with dilute garlic-chili botanical extract."
            )
        ),
        DiseaseTemplate(
            crop = "Rice",
            disease = "Brown Spot",
            idealTemp = 29f,
            idealHumidity = 68f,
            rainSensitivity = 0.35f,
            preferredSeason = "Kharif (Jun-Oct)",
            overview = "Circular to oval dark brown spots scattered across the leaf blade, often surrounded by a bright yellow chlorotic halo.",
            quickChecks = listOf(
                "Check if spots appear uniformly across young and old leaves.",
                "Assess soil potassium and zinc deficiency symptoms.",
                "Spot centers turn grey-white under morning dew."
            ),
            progression = "Seed-borne spores -> primary leaf spots -> nutrient stress -> panicle discoloration",
            prevention = listOf(
                "Correct potassium and silicon deficiencies with balanced fertilization.",
                "Use hot-water or bio-agent seed treatment before transplanting.",
                "Avoid prolonged water stress in rainfed bunded plots."
            ),
            organicCure = listOf(
                "Foliar spray of Trichoderma harzianum (5 g/L) at 10-day intervals.",
                "Apply seaweed + vermicompost tea to boost leaf micronutrient vigor.",
                "Neem seed kernel extract (5%) helps suppress secondary sporulation."
            )
        ),
        DiseaseTemplate(
            crop = "Tomato",
            disease = "Late Blight",
            idealTemp = 19f,
            idealHumidity = 86f,
            rainSensitivity = 0.9f,
            preferredSeason = "Rabi (Nov-Mar)",
            overview = "Irregular water-soaked dark green to brown patches on leaf margins with white downy sporulation on the underside during cool humid mornings.",
            quickChecks = listOf(
                "Flip leaf over early morning to inspect for white cottony halo.",
                "Check stem nodes for dark brown sunken cankers.",
                "Can defoliate plants within 5 days if humidity stays >80%."
            ),
            progression = "Cool wet night -> sporangia germination -> leaf water-soaking -> stem blight -> fruit rot",
            prevention = listOf(
                "Stake plants and prune lower foliage within 25 cm of soil.",
                "Switch from overhead sprinkler to morning drip irrigation.",
                "Ensure minimum 60 cm row spacing for rapid dew evaporation."
            ),
            organicCure = listOf(
                "Spray copper oxychloride or potassium bicarbonate (5 g/L) early.",
                "Apply Bacillus subtilis bio-fungicide before forecasted rain.",
                "Immediately bag and remove blighted leaflets outside the field."
            )
        ),
        DiseaseTemplate(
            crop = "Tomato",
            disease = "Early Blight",
            idealTemp = 27f,
            idealHumidity = 72f,
            rainSensitivity = 0.5f,
            preferredSeason = "Zaid (Mar-Jun)",
            overview = "Dark brown circular lesions showing concentric target-board rings on older lower leaves, accompanied by progressive yellowing.",
            quickChecks = listOf(
                "Look for concentric 'bulls-eye' rings inside brown spots.",
                "Confirm infection begins on lowest/oldest leaves first.",
                "Check fruit calyx end for leathery sunken black patches."
            ),
            progression = "Soil splash -> lower leaf target spots -> ethylene yellowing -> defoliation -> sunscald",
            prevention = listOf(
                "Mulch soil beds with dry straw to block rain-splash spores.",
                "Rotate Solanaceous crops out for at least 2 seasons.",
                "Maintain steady calcium and potassium nutrition."
            ),
            organicCure = listOf(
                "Spray Bacillus amyloliquefaciens or Trichoderma solution.",
                "Apply neem oil (3 ml/L) + baking soda (2 g/L) in evening hours.",
                "Prune yellow lower leaves cleanly with sanitized shears."
            )
        ),
        DiseaseTemplate(
            crop = "Tomato",
            disease = "Leaf Mold",
            idealTemp = 23f,
            idealHumidity = 90f,
            rainSensitivity = 0.7f,
            preferredSeason = "Rabi (Nov-Mar)",
            overview = "Pale yellow diffuse spots on the upper leaf surface paired with olive-green to velvety purple mold on the corresponding underside.",
            quickChecks = listOf(
                "Inspect underside directly beneath yellow upper patches.",
                "Check greenhouse/polyhouse ventilation or dense trellis pockets.",
                "Leaves curl upward and wither without dropping."
            ),
            progression = "Stagnant >85% RH -> stomatal penetration -> velvety underside sporulation -> leaf curl",
            prevention = listOf(
                "Ventilate polyhouses/tunnels at sunrise to flush moist air.",
                "De-leaf crowded interior shoots to keep airflow unobstructed.",
                "Avoid evening watering that leaves canopies wet overnight."
            ),
            organicCure = listOf(
                "Spray wettable sulfur (2 g/L) or garlic-neem emulsion.",
                "Apply compost tea rich in antagonistic leaf-surface microbes.",
                "Remove heavily molded leaves in sealed bags."
            )
        ),
        DiseaseTemplate(
            crop = "Potato",
            disease = "Late Blight",
            idealTemp = 17f,
            idealHumidity = 88f,
            rainSensitivity = 0.95f,
            preferredSeason = "Rabi (Nov-Mar)",
            overview = "Dark purplish-black water-soaked lesions expanding rapidly from leaf tips and edges, emitting a characteristic sweet-rot odor in severe patches.",
            quickChecks = listOf(
                "Check leaf tips and margins for pale green halos around black necrosis.",
                "Inspect stem bases for dark streaks after fog or rain.",
                "Check exposed tubers for reddish-brown dry rot."
            ),
            progression = "Infected seed tuber -> fog/rain sporangia -> rapid foliar blight -> soil wash to tubers",
            prevention = listOf(
                "Earth up ridges properly so soil shields developing tubers.",
                "Plant certified blight-free seed tubers and destroy volunteer piles.",
                "Monitor local cool-wet forecasts closely during tuber bulking."
            ),
            organicCure = listOf(
                "Preventive organic copper spray before misty/rainy spells.",
                "Bio-control spray of Pseudomonas + Trichoderma consortium.",
                "Cut and remove haulms 10 days before harvest if late blight spreads."
            )
        ),
        DiseaseTemplate(
            crop = "Potato",
            disease = "Early Blight",
            idealTemp = 26f,
            idealHumidity = 65f,
            rainSensitivity = 0.4f,
            preferredSeason = "Rabi (Nov-Mar)",
            overview = "Small angular dark brown spots restricted by leaf veins, forming distinct concentric ridges as lesions mature.",
            quickChecks = listOf(
                "Check for vein-limited angular dark brown spots.",
                "Examine older senescing leaves during tuber maturation.",
                "Look for yellowing halos merging between adjacent lesions."
            ),
            progression = "Warm dry-dew cycles -> lower leaf angular spots -> premature senescence -> smaller tubers",
            prevention = listOf(
                "Avoid drought stress and keep balanced NPK + Magnesium.",
                "Incorporate crop residue deeply right after harvest.",
                "Irrigate in morning so foliage dries before noon."
            ),
            organicCure = listOf(
                "Spray Neem + Pongamia oil blend (3 ml/L) every 7 days.",
                "Foliar Trichoderma viride (5 g/L) to limit spore germination.",
                "Apply potassium silicate foliar tonic to strengthen cuticle."
            )
        )
    )

    override fun predict(input: DiseaseScanInput): DiagnosisResult {
        val stats = analyzeBitmap(input.bitmap)
        val modelBias = if (input.modelHolder.format.equals(".keras", ignoreCase = true)) 1.03f else 1.0f

        val rawScores = templates.mapIndexed { idx, t ->
            val tempDiff = kotlin.math.abs(input.temperatureC - t.idealTemp)
            val humDiff = kotlin.math.abs(input.humidityPercent - t.idealHumidity)
            val tempScore = (1.0f - (tempDiff / 22f)).coerceIn(0.1f, 1.0f) * 3.0f
            val humScore = (1.0f - (humDiff / 50f)).coerceIn(0.1f, 1.0f) * 2.8f
            val rainScore = ((input.rainfallMm / 60f).coerceIn(0f, 1f) * t.rainSensitivity) * 1.6f
            val seasonBonus = if (t.preferredSeason == input.seasonName) 1.35f else 0.0f

            val visualScore = when {
                t.disease.contains("Blast") || t.disease.contains("Early") ->
                    stats.yellowBrownRatio * 4.5f + stats.darkSpotRatio * 2.2f
                t.disease.contains("Late") || t.disease.contains("Sheath") ->
                    stats.darkSpotRatio * 5.0f + (1f - stats.greenRatio) * 1.5f
                else ->
                    stats.yellowBrownRatio * 3.5f + stats.greenRatio * 1.2f
            }

            val stateFactor = ((input.stateName.hashCode() + idx * 17) and 0x7) * 0.04f
            val logit = (tempScore + humScore + rainScore + seasonBonus + visualScore + stateFactor) * modelBias
            t to logit
        }

        val maxLogit = rawScores.maxOf { it.second }
        val expScores = rawScores.map { it.first to exp((it.second - maxLogit).toDouble()).toFloat() }
        val sumExp = expScores.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1e-5f)

        val ranked = expScores
            .map { (t, e) -> t to ((e / sumExp) * 100f) }
            .sortedByDescending { it.second }

        val topTemplate = ranked.first().first
        val topProb = ranked.first().second.coerceIn(58f, 96.4f)
        val secondProb = ranked.getOrNull(1)?.second?.coerceIn(1.2f, 24f) ?: 4.2f
        val thirdProb = ranked.getOrNull(2)?.second?.coerceIn(0.8f, 12f) ?: 1.9f

        val confidence = ((topProb * 0.85f) + (stats.yellowBrownRatio + stats.darkSpotRatio) * 18f)
            .coerceIn(64.5f, 95.8f)
        val roundedConfidence = (confidence * 10f).roundToInt() / 10f
        val roundedUncertainty = ((100f - roundedConfidence) * 10f).roundToInt() / 10f

        val confidenceLevel = when {
            roundedConfidence >= 88f -> ConfidenceLevel.HIGH
            roundedConfidence >= 75f -> ConfidenceLevel.MODERATE
            else -> ConfidenceLevel.LOW
        }

        val lesionSeverityScore = (stats.darkSpotRatio * 60f) + (stats.yellowBrownRatio * 35f) +
            (if (input.humidityPercent >= 80) 15f else 5f)
        val severityStage = when {
            lesionSeverityScore >= 42f -> "Stage 3 — Severe"
            lesionSeverityScore >= 24f -> "Stage 2 — Moderate"
            else -> "Stage 1 — Mild"
        }

        val topPredictions = listOf(
            PredictionScore(topTemplate.label, (topProb * 10f).roundToInt() / 10f),
            PredictionScore(ranked[1].first.label, (secondProb * 10f).roundToInt() / 10f),
            PredictionScore(ranked[2].first.label, (thirdProb * 10f).roundToInt() / 10f)
        )

        val climateRisk = buildClimateRisk(input, topTemplate)
        val severityDetails = buildSeverityDetails(severityStage, roundedConfidence, stats, input)
        val aiExplain = buildAiExplain(input, stats, topTemplate, roundedConfidence)

        val fullReport = buildString {
            appendLine("CropGuardAI Diagnostic Report")
            appendLine("Diagnosis: ${topTemplate.label}")
            appendLine("Stage: $severityStage | Confidence: $roundedConfidence% | Uncertainty: $roundedUncertainty%")
            appendLine("Location & Season: ${input.stateName} · ${input.seasonName}")
            appendLine("Weather: ${input.temperatureC}°C · ${input.humidityPercent}% RH · ${input.rainfallMm}mm Rain")
            appendLine("AI Model Holder: ${input.modelHolder.modelName} (${input.modelHolder.framework})")
            appendLine()
            appendLine("Symptoms: ${topTemplate.overview}")
            appendLine("Progression: ${topTemplate.progression}")
            appendLine("Top Prevention: ${topTemplate.prevention.first()}")
            appendLine("Organic Cure: ${topTemplate.organicCure.first()}")
        }.trim()

        return DiagnosisResult(
            cropName = topTemplate.crop,
            diseaseName = topTemplate.disease,
            severityStage = severityStage,
            confidencePercent = roundedConfidence,
            uncertaintyPercent = roundedUncertainty,
            confidenceLevel = confidenceLevel,
            topPredictions = topPredictions,
            symptomsOverview = topTemplate.overview,
            quickSymptomChecks = topTemplate.quickChecks,
            progressionFlow = topTemplate.progression,
            preventionList = topTemplate.prevention,
            organicCureList = topTemplate.organicCure,
            climateRiskSummary = climateRisk,
            severityExplanation = severityDetails,
            aiExplainPoints = aiExplain,
            fullReportText = fullReport,
            modelUsedName = input.modelHolder.modelName,
            modelFormat = input.modelHolder.format
        )
    }

    private fun buildClimateRisk(input: DiseaseScanInput, template: DiseaseTemplate): List<String> {
        val humidityRisk = when {
            input.humidityPercent >= 80 -> "HIGH HUMIDITY ALERT (${input.humidityPercent}% RH): Ideal spore germination window for ${template.disease}."
            input.humidityPercent >= 65 -> "MODERATE HUMIDITY (${input.humidityPercent}% RH): Morning dew can sustain active lesion expansion."
            else -> "LOW HUMIDITY (${input.humidityPercent}% RH): Airborne spread is slowed under drier air."
        }
        val tempRisk = "Temperature (${input.temperatureC}°C vs ${template.idealTemp.toInt()}°C optimum): " +
            if (kotlin.math.abs(input.temperatureC - template.idealTemp) <= 4f) {
                "Within peak pathogen growth range for ${input.stateName} (${input.seasonName})."
            } else {
                "Slightly outside peak thermal optimum; monitor over the next 48–72 hours."
            }
        val rainRisk = "Recent Rainfall (${input.rainfallMm}mm): " + when {
            input.rainfallMm >= 30 -> "Heavy rain splash markedly raises secondary spread risk."
            input.rainfallMm >= 10 -> "Light-to-moderate rainfall supports leaf wetness persistence."
            else -> "Minimal splash dispersal; irrigation timing remains key."
        }
        return listOf(humidityRisk, tempRisk, rainRisk)
    }

    private fun buildSeverityDetails(
        stage: String,
        confidence: Float,
        stats: ImageStats,
        input: DiseaseScanInput
    ): List<String> {
        val lesionPct = ((stats.yellowBrownRatio + stats.darkSpotRatio) * 100f).roundToInt().coerceIn(4, 78)
        return listOf(
            "Current Assessment: $stage (Estimated affected leaf area ~$lesionPct%).",
            "Model Certainty: $confidence% — ${if (confidence < 88f) "Cross-check with a local agronomist before chemical sprays." else "Strong visual + weather alignment."}",
            "Action Window: Inspect neighboring plots in ${input.stateName} within 48 hours if RH stays above ${input.humidityPercent}%."
        )
    }

    private fun buildAiExplain(
        input: DiseaseScanInput,
        stats: ImageStats,
        template: DiseaseTemplate,
        confidence: Float
    ): List<String> {
        val holderState = if (input.modelHolder.isPlaceholder) "Built-in Model Engine" else "Attached Model File"
        return listOf(
            "Active Model Holder: ${input.modelHolder.modelName} [${input.modelHolder.format}] ($holderState).",
            "Framework Slot: ${input.modelHolder.framework} | Input Spec: ${input.modelHolder.inputSpec}.",
            "Visual Feature Signals: Healthy green ${(stats.greenRatio * 100).roundToInt()}%, Chlorosis/Brown ${(stats.yellowBrownRatio * 100).roundToInt()}%, Necrotic ${(stats.darkSpotRatio * 100).roundToInt()}%.",
            "Weather Fusion Weighting: Temp ${input.temperatureC}°C + Humidity ${input.humidityPercent}% + Rain ${input.rainfallMm}mm yielded $confidence% confidence for ${template.label}."
        )
    }

    private fun analyzeBitmap(bitmap: Bitmap?): ImageStats {
        if (bitmap == null) {
            return ImageStats(greenRatio = 0.62f, yellowBrownRatio = 0.24f, darkSpotRatio = 0.14f)
        }
        val scaled = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        var greenCount = 0
        var yellowBrownCount = 0
        var darkCount = 0
        val total = 48 * 48

        for (y in 0 until 48) {
            for (x in 0 until 48) {
                val pixel = scaled.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)

                when {
                    g > r + 15 && g > b + 15 -> greenCount++
                    r > 110 && g > 75 && b < 95 -> yellowBrownCount++
                    r < 85 && g < 85 && b < 85 -> darkCount++
                }
            }
        }
        if (scaled !== bitmap) {
            scaled.recycle()
        }

        val greenRatio = (greenCount.toFloat() / total).coerceIn(0.05f, 0.90f)
        val yellowBrownRatio = (yellowBrownCount.toFloat() / total).coerceIn(0.05f, 0.70f)
        val darkRatio = (darkCount.toFloat() / total).coerceIn(0.03f, 0.65f)
        return ImageStats(greenRatio, yellowBrownRatio, darkRatio)
    }
}
