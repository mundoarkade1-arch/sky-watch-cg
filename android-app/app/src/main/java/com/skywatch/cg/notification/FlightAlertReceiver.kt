package com.skywatch.cg.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.skywatch.cg.MainActivity
import com.skywatch.cg.R
import com.skywatch.cg.data.db.AlertSent
import com.skywatch.cg.data.db.AppDatabase
import com.skywatch.cg.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FlightAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!NotificationHelper.hasNotificationPermission(context)) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val alertId = intent.getStringExtra(EXTRA_ALERT_ID) ?: return@launch
                val flightId = intent.getStringExtra(EXTRA_FLIGHT_ID) ?: return@launch
                val database = AppDatabase.getDatabase(context.applicationContext)
                val flight = database.flightDao().getByFlightId(flightId)?.toNormalizedFlight() ?: return@launch
                val eventAt = FlightAlertScheduler.eventAtMillis(flight)
                val now = System.currentTimeMillis()
                // Alarme atrasado pelo Android: voo que já passou não notifica.
                if (now > eventAt + LATE_TOLERANCE_MILLIS) return@launch
                // Cada voo notifica uma vez só, mesmo que a sincronização reagende o alarme.
                val record = AlertSent(alertId, flightId, "SCHEDULED", "", 0, now)
                if (database.alertSentDao().insertIfAbsent(record) == -1L) return@launch

                NotificationHelper.createNotificationChannel(context)
                val sound = AppPreferences.getInstance(context).soundVibration
                val openApp = PendingIntent.getActivity(
                    context, alertId.hashCode(), Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                val notification = NotificationCompat.Builder(context, NotificationHelper.channelIdFor(sound))
                    .setSmallIcon(R.drawable.ic_notification_flight)
                    .setContentTitle(intent.getStringExtra(EXTRA_TITLE) ?: "Alerta de voo")
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setContentIntent(openApp)
                    .setSilent(!sound)
                    .setAutoCancel(true)
                    .setWhen(eventAt)
                    // Some sozinha 20 minutos depois do horário do voo.
                    .setTimeoutAfter(eventAt + VISIBLE_AFTER_EVENT_MILLIS - now)
                    .build()
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .notify(alertId.hashCode(), notification)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val LATE_TOLERANCE_MILLIS = 2 * 60_000L
        private const val VISIBLE_AFTER_EVENT_MILLIS = 20 * 60_000L
        const val EXTRA_ALERT_ID = "alert_id"
        const val EXTRA_FLIGHT_ID = "flight_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"

        internal fun shouldRecordAlert(hasPermission: Boolean, notificationDisplayed: Boolean): Boolean =
            hasPermission && notificationDisplayed
    }
}
