package com.goldeniptv.player.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit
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

        val noticeId = message.data["notification_id"]?.toIntOrNull()?.takeIf { it > 0 }
        val intent = Intent(this, MainActivity::class.java).apply {
            action = "com.goldeniptv.player.NOTICE_OPEN"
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

        val picture = loadPicture(message.data["image_url"] ?: message.notification?.imageUrl?.toString())
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_wajed_notification)
            .setColor(Color.rgb(186, 54, 214))
            .setLargeIcon(launcherBitmap())
            .setContentTitle(title)
            .setContentText(body)
             .setStyle(if (picture != null) NotificationCompat.BigPictureStyle()
                .bigPicture(picture).setSummaryText(body)
                else NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .apply {
                if (noticeId != null && message.data["watch_now"] == "1") {
                    val watch = Intent(intent).apply {
                        action = "com.goldeniptv.player.NOTICE_WATCH"
                        putExtra("watch_now", true)
                    }
                    addAction(R.drawable.ic_wajed_notification, "شاهد الآن", PendingIntent.getActivity(
                        this@GoldenFirebaseService, noticeId, watch,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                }
            }
            .build()

        try {
            NotificationManagerCompat.from(this)
                .notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.e("GOLDEN_FCM", "Notification permission missing", e)
        }

        Log.d("GOLDEN_FCM", "Notification received")
    }

    private fun launcherBitmap(): Bitmap? = runCatching {
        val icon = packageManager.getApplicationIcon(packageName)
        Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888).also {
            icon.setBounds(0, 0, it.width, it.height)
            icon.draw(Canvas(it))
        }
    }.getOrNull()

    private fun loadPicture(raw: String?): Bitmap? = runCatching {
        val url = raw?.toHttpUrlOrNull() ?: return null
        if (!url.isHttps || url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .callTimeout(4, TimeUnit.SECONDS).build()
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            if (body.contentLength() > 1_048_576L || body.contentType()?.type != "image") return null
            val source = body.source()
            source.request(1_048_577L)
            if (source.buffer.size > 1_048_576L) return null
            val bytes = source.readByteArray()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 12000 || bounds.outHeight > 12000) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1000) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()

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
