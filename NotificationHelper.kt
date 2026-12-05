package com.example.leaf.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.leaf.R
import com.example.leaf.ui.ScanHistoryActivity

object NotificationHelper {
    private const val CHANNEL_ID = "cropguard_diagnosis_alerts"
    private const val CHANNEL_NAME = "Leaf Disease Alerts"
    private const val CHANNEL_DESC = "Notifications for leaf disease scans and AI model updates"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showDiagnosisNotification(
        context: Context,
        cropDisease: String,
        confidencePercent: Float,
        severityStage: String,
        modelFormat: String
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, ScanHistoryActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_leaf_scan)
            .setContentTitle("Scan Complete: $cropDisease")
            .setContentText("Confidence $confidencePercent% · $severityStage ($modelFormat holder)")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "$cropDisease detected with $confidencePercent% confidence ($severityStage). " +
                        "Saved to Room Scan History using $modelFormat model holder. Tap to view full history."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify((System.currentTimeMillis() % 100000).toInt(), notification)
        } catch (_: SecurityException) {
        }
    }

    fun showModelUpdatedNotification(context: Context, modelName: String, format: String) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_model_chip)
            .setContentTitle("Active AI Model Holder Updated")
            .setContentText("$modelName ($format) is now active for leaf disease detection.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(2026, notification)
        } catch (_: SecurityException) {
        }
    }
}
