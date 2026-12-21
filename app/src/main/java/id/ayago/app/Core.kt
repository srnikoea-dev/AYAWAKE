package id.ayago.app

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.*
import android.os.*
import android.view.accessibility.AccessibilityEvent
import org.json.JSONArray

fun Context.prefs(): SharedPreferences = getSharedPreferences("cfg", Context.MODE_PRIVATE)

object Quran {
    private fun read(c: Context, f: String) = c.assets.open(f).bufferedReader().use { it.readText() }
    private val sizes = HashMap<String, JSONArray>()
    fun meta(c: Context) = sizes.getOrPut("meta") { JSONArray(read(c, "meta.json")) }
    fun names(c: Context) = meta(c).let { m -> List(m.length()) { "${it + 1}. ${m.getJSONArray(it).getString(0)}" } }
    fun surah(c: Context, s: Int) = JSONArray(read(c, "s/$s.json"))
    private fun size(c: Context, s: Int) = meta(c).getJSONArray(s).getInt(1)

    /** pick: 0 acak, 1 berkelanjutan, 2 surat pilihan. Ayat yang ditahan didahulukan. */
    fun next(c: Context): Pair<Int, Int> {
        val p = c.prefs()
        p.getString("pin", null)?.split(":")?.let { return it[0].toInt() to it[1].toInt() }
        val mode = p.getInt("pick", 0)
        var s = if (mode == 2) p.getInt("surah", 0) else p.getInt("s", 0)
        if (mode == 0) {
            var n = (0 until 6236).random()
            s = 0
            while (n >= size(c, s)) n -= size(c, s++)
            return s to n
        }
        var a = p.getInt(if (mode == 2) "sa" else "a", 0)
        if (a >= size(c, s)) a = 0
        val end = a + 1 >= size(c, s)
        val na = if (end) 0 else a + 1
        if (mode == 2) p.edit().putInt("sa", na).apply()
        else p.edit().putInt("s", if (end) (s + 1) % 114 else s).putInt("a", na).apply()
        return s to a
    }
}

// Diikat oleh sistem, sehingga boleh membuka layar dari latar belakang
class UnlockService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val show = Runnable {
        if (prefs().getBoolean("on", true)) {
            prefs().edit().putLong("seen", System.currentTimeMillis()).apply()
            startActivity(Intent(this, AyahActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            // Hanya SCREEN_OFF yang boleh membatalkan: urutan sinyal buka kunci bisa terbalik
            if (i.action == Intent.ACTION_SCREEN_OFF) handler.removeCallbacks(show)
            val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
            if (i.action == Intent.ACTION_USER_PRESENT || (i.action == Intent.ACTION_SCREEN_ON && !locked))
            {
                handler.removeCallbacks(show); handler.postDelayed(show, 600)
            }
        }
    }
    private var registered = false

    override fun onServiceConnected() {
        if (registered) return
        registerReceiver(receiver, IntentFilter(Intent.ACTION_USER_PRESENT).apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        })
        registered = true
    }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        handler.removeCallbacks(show)
        if (registered) unregisterReceiver(receiver)
        super.onDestroy()
    }
}
