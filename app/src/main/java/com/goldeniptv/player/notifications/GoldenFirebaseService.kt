package com.goldeniptv.player.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.goldeniptv.player.MainActivity
import com.goldeniptv.player.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class GoldenFirebaseService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // FCM may rotate tokens at any time. Persist and re-register against
        // the currently selected activated GOLDEN profile when available.
        GoldenDeviceRegistrar.registerForActiveProfile(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.notification?.title
            ?: message.data["title"]
            ?: "WAJED PLAY"

        val body = message.notification?.body
            ?: message.data["body"]
            ?: "لديك إشعار جديد"

        ensureChannel(this)

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            message.data["notification_id"]?.toIntOrNull()?.takeIf { it > 0 }?.let {
                putExtra("notification_id", it.toString())
            }
        }

        val notificationId = message.data["notification_id"]?.toIntOrNull()?.takeIf { it > 0 } ?: System.currentTimeMillis().toInt()
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(this)
                .notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.e("GOLDEN_FCM", "Notification permission missing", e)
        }

        Log.d("GOLDEN_FCM", "Notification received")
    }

    companion object {
        const val CHANNEL_ID = "golden_notifications"
        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(CHANNEL_ID, "WAJED PLAY", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "إشعارات طلبات المحتوى والتحديثات"
                    enableVibration(true)
                }
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            }
        }
    }
}
