package id.ayago.app

import android.app.*
import android.content.*
import android.os.*
import org.json.JSONArray
import java.util.Calendar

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

class UnlockService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val timer = Runnable { onTimer() }
    private val unlock = Runnable { onUnlock() }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
            when {
                i.action == Intent.ACTION_SCREEN_OFF -> { handler.removeCallbacks(timer); handler.removeCallbacks(unlock) }
                // SCREEN_ON tanpa kunci tidak memicu USER_PRESENT
                i.action == Intent.ACTION_USER_PRESENT || !locked -> {
                    handler.removeCallbacks(unlock); handler.postDelayed(unlock, 500)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("svc", "Layanan ayat", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, "svc").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("AyaGo aktif").build())
        registerReceiver(receiver, IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON) })
    }

    private fun dayAllowed() = prefs().getInt("days", 127) and
        (1 shl (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1)) != 0

    private fun gap() = prefs().getInt("minutes", 30) * 60_000L

    private fun onUnlock() {
        val p = prefs()
        when (p.getInt("when", 0)) {
            0 -> show()
            1 -> {
                if (!dayAllowed()) return
                val n = p.getInt("count", 0) + 1
                if (n > p.getInt("skip", 5)) show() else p.edit().putInt("count", n).apply()
            }
            else -> {
                val wait = p.getLong("last", 0) + gap() - System.currentTimeMillis()
                if (wait <= 0) show()
                schedule(if (wait <= 0) gap() else wait)
            }
        }
    }

    private fun onTimer() {
        if (getSystemService(PowerManager::class.java).isInteractive &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            show()
            schedule(gap())
        }
    }

    private fun schedule(ms: Long) {
        handler.removeCallbacks(timer)
        if (prefs().getInt("when", 0) == 2) handler.postDelayed(timer, ms)
    }

    private fun show() {
        if (!dayAllowed()) return
        prefs().edit().putInt("count", 0).putLong("last", System.currentTimeMillis()).apply()
        startActivity(Intent(this, AyahActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int { schedule(gap()); return START_STICKY }
    override fun onBind(i: Intent?): IBinder? = null
    override fun onDestroy() { handler.removeCallbacks(timer); unregisterReceiver(receiver); super.onDestroy() }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (c.prefs().getBoolean("on", false)) c.startForegroundService(Intent(c, UnlockService::class.java))
    }
}
