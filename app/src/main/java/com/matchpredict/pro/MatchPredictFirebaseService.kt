package com.matchpredict.pro

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class MatchPredictFirebaseService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        AppLogger.d("MatchPredictFCM", "Message received: ${remoteMessage.data}")

        // Show notification if the FCM message contains a notification payload
        remoteMessage.notification?.let {
            showNotification(
                title = it.title ?: "New Prediction Update",
                message = it.body ?: "Check MatchPredict Pro for new predictions!",
                data = remoteMessage.data // ✅ Pass the data payload for deep linking
            )
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        AppLogger.d("MatchPredictFCM", "New FCM token: $token")
    }

    private fun showNotification(title: String, message: String, data: Map<String, String>) {
        val channelId = "matchpredict_channel"
        val notificationManager = ContextCompat.getSystemService(this, NotificationManager::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "MatchPredict Notifications",
                NotificationManager.IMPORTANCE_HIGH // ✅ Changed to HIGH so it pops up on screen
            ).apply {
                description = "Notifications for new predictions and match updates"
            }
            notificationManager?.createNotificationChannel(channel)
        }

        // ✅ Safe icon fallback if custom icon is missing
        val icon = try {
            R.drawable.ic_notification_matchpredict
        } catch (e: Exception) {
            R.drawable.ic_launcher_foreground
        }

        // ✅ 1. Create an Intent to open MainActivity and pass the data payload
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            // Pass the category (and any other data) to the Activity
            data.forEach { (key, value) -> putExtra(key, value) }
        }

        // ✅ 2. Wrap it in a PendingIntent
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH) // ✅ Changed to HIGH
            .setContentIntent(pendingIntent) // ✅ Attach the PendingIntent for deep linking!
            .build()

        notificationManager?.notify(System.currentTimeMillis().toInt(), notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}