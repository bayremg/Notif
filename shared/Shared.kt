package com.intjic.shared
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

object Cfg {
    fun p(c: Context) = c.getSharedPreferences("cfg", 0)
    fun enabled(c: Context) = p(c).getBoolean("on", true)
    fun start(c: Context) = p(c).getInt("s", 9)
    fun end(c: Context) = p(c).getInt("e", 22)
    fun topic(c: Context) = p(c).getString("t", "") ?: ""
    fun inWindow(c: Context): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); val s = start(c); val e = end(c)
        return if (s <= e) h in s until e else (h >= s || h < e)
    }
    fun active(c: Context) = enabled(c) && topic(c).isNotBlank() && inWindow(c)
}

object Ntfy {
    fun post(topic: String, text: String): Boolean = try {
        val c = URL("https://ntfy.sh/$topic").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 10000
        c.outputStream.use { it.write(text.toByteArray()) }
        (c.responseCode in 200..299).also { c.disconnect() }
    } catch (e: Exception) { false }
}

fun settingsScreen(a: Activity, onSave: () -> Unit): View {
    val root = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48) }
    val sw = Switch(a).apply { text = "Enabled (turn off to mute)"; isChecked = Cfg.enabled(a) }
    root.addView(sw)
    fun field(label: String, v: String, num: Boolean): EditText {
        root.addView(TextView(a).apply { text = label; setPadding(0, 32, 0, 0) })
        val et = EditText(a).apply { setText(v); if (num) inputType = InputType.TYPE_CLASS_NUMBER }
        root.addView(et); return et
    }
    val st = field("Start hour (0-23)", Cfg.start(a).toString(), true)
    val en = field("End hour (0-23)", Cfg.end(a).toString(), true)
    val tp = field("Shared secret topic (same on both phones)", Cfg.topic(a), false)
    root.addView(Button(a).apply {
        text = "Save"
        setOnClickListener {
            Cfg.p(a).edit().putBoolean("on", sw.isChecked)
                .putInt("s", (st.text.toString().toIntOrNull() ?: 9).coerceIn(0, 23))
                .putInt("e", (en.text.toString().toIntOrNull() ?: 22).coerceIn(0, 23))
                .putString("t", tp.text.toString().trim()).apply()
            Toast.makeText(a, "Saved", Toast.LENGTH_SHORT).show(); onSave()
        }
    })
    root.addView(Button(a).apply {
        text = "Allow background running (battery)"
        setOnClickListener { a.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    })
    return ScrollView(a).apply { addView(root) }
}
