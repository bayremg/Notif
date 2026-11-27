package com.intjic.master
import android.app.*
import android.content.*
import android.graphics.drawable.Icon
import android.os.Bundle
import com.intjic.shared.*
import java.util.Calendar

object Alarm {
    private fun pi(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, AskReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun am(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    fun scheduleNext(c: Context) {
        val cal = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        am(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi(c))
    }
    fun cancel(c: Context) = am(c).cancel(pi(c))
}

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        setContentView(settingsScreen(this) {
            if (Cfg.enabled(this)) Alarm.scheduleNext(this) else Alarm.cancel(this)
        })
    }
}

class AskReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Cfg.enabled(c)) Alarm.scheduleNext(c)
        if (!Cfg.active(c)) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("ask", "Questions", NotificationManager.IMPORTANCE_HIGH))
        val ri = RemoteInput.Builder("txt").setLabel("What are you doing?").build()
        val rp = PendingIntent.getBroadcast(c, 1, Intent(c, ReplyReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        val act = Notification.Action.Builder(Icon.createWithResource(c, android.R.drawable.ic_menu_send), "Answer", rp)
            .addRemoteInput(ri).build()
        nm.notify(1, Notification.Builder(c, "ask").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("What are you doing?").setContentText("Tap Answer and type").addAction(act).build())
    }
}

class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val text = RemoteInput.getResultsFromIntent(i)?.getCharSequence("txt")?.toString()?.trim() ?: return
        val nm = c.getSystemService(NotificationManager::class.java)
        val pending = goAsync()
        Thread {
            val ok = Ntfy.post(Cfg.topic(c), "INTJic is doing: $text")
            if (ok) nm.cancel(1) else nm.notify(1, Notification.Builder(c, "ask")
                .setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("Not sent (no internet?)").build())
            pending.finish()
        }.start()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (Cfg.enabled(c)) Alarm.scheduleNext(c) }
}
