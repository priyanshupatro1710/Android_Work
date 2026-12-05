package com.example.leaf.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val role: String,
    val preferredState: String = "Maharashtra",
    val preferredLanguage: String = "EN",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "scan_history",
    indices = [Index(value = ["userId"]), Index(value = ["timestamp"])]
)
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val userId: Long,
    val userName: String,
    val imageUri: String?,
    val stateName: String,
    val seasonName: String,
    val temperatureC: Int,
    val humidityPercent: Int,
    val rainfallMm: Int,
    val cropName: String,
    val diseaseName: String,
    val severityStage: String,
    val confidencePercent: Float,
    val uncertaintyPercent: Float,
    val modelUsedName: String,
    val modelFormat: String,
    val topPredictionsSummary: String,
    val notes: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_models")
data class AiModelHolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val modelName: String,
    val format: String,
    val framework: String,
    val fileUri: String,
    val inputSpec: String,
    val reportedAccuracy: Float,
    val isActive: Boolean = false,
    val isPlaceholder: Boolean = true,
    val addedBy: String = "System",
    val createdAt: Long = System.currentTimeMillis()
)
