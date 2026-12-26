package ru.mikkikss.myschool.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.mikkikss.myschool.MainActivity
import ru.mikkikss.myschool.R
import ru.mikkikss.myschool.data.ApiClientFactory
import ru.mikkikss.myschool.data.AppSettings
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.LocalStore

object MarkNotifier {
    const val CHANNEL_ID = "myschool_new_marks"
    const val EXTRA_OPEN_TAB = "open_tab"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Новые оценки",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Уведомления о новых оценках в дневнике"
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            101,
            Intent(context, MarkCheckReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun reschedule(context: Context, settings: AppSettings) {
        cancel(context)
        if (!settings.notificationsEnabled) return
        ensureChannel(context)
        val intervalMs = settings.notifyIntervalMinutes.coerceIn(10, 120) * 60_000L
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            101,
            Intent(context, MarkCheckReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + intervalMs,
            intervalMs,
            pi,
        )
    }

    fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}

class MarkCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val store = LocalStore(context)
            val session = store.getSession()
            if (session != null && !session.isDemo) {
                MarkNotifier.reschedule(context, store.loadSettings())
            }
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = LocalStore(context)
                val settings = store.loadSettings()
                if (!settings.notificationsEnabled) return@launch
                if (settings.notifyWifiOnly && !MarkNotifier.isOnWifi(context)) return@launch

                val session = store.getSession() ?: return@launch
                if (session.isDemo) return@launch

                val snap = store.loadSnapshot(session.regionId)
                val child = snap?.profile?.children?.getOrNull(session.childIndex)
                    ?: snap?.profile?.children?.firstOrNull()
                    ?: return@launch

                val today = DateUtils.today()
                val marks = runCatching {
                    ApiClientFactory.regional(session.region).getMarksByDate(
                        token = session.token,
                        studentId = child.studentId,
                        fromDate = DateUtils.formatIso(today.minusDays(7)),
                        toDate = DateUtils.formatIso(today),
                    ).payload
                }.getOrNull() ?: return@launch

                val known = store.getKnownMarkIds(session.regionId, child.studentId)
                if (known.isEmpty()) {
                    store.saveKnownMarkIds(marks.map { it.id }.toSet(), session.regionId, child.studentId)
                    return@launch
                }

                val newMarks = marks.filter { it.id !in known }
                if (newMarks.isEmpty()) return@launch
                store.saveKnownMarkIds(known + marks.map { it.id }, session.regionId, child.studentId)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    return@launch
                }

                MarkNotifier.ensureChannel(context)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return@launch

                val tapIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MarkNotifier.EXTRA_OPEN_TAB, "MARKS")
                }
                val tapPi = PendingIntent.getActivity(
                    context,
                    202,
                    tapIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )

                newMarks.take(4).forEach { m ->
                    val weightSuffix = if (m.weight > 1) " (×${m.weight})" else ""
                    val title = "${m.subjectName}: ${m.value}$weightSuffix"
                    val body = listOfNotNull(
                        m.controlFormName.takeIf { it.isNotBlank() },
                        m.comment?.takeIf { it.isNotBlank() },
                    ).joinToString(" • ").ifBlank { "Новая оценка в дневнике" }

                    val notif = NotificationCompat.Builder(context, MarkNotifier.CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_launcher_monochrome)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setContentIntent(tapPi)
                        .setAutoCancel(true)
                        .build()
                    val notifId = (m.id xor (m.id ushr 32)).toInt()
                    nm.notify(notifId, notif)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
