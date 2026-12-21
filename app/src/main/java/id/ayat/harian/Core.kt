package id.ayat.harian

import android.app.*
import android.content.*
import android.os.*
import org.json.JSONArray
import java.util.Calendar

fun Context.prefs(): SharedPreferences = getSharedPreferences("cfg", Context.MODE_PRIVATE)

object Quran {
    private var cache: JSONArray? = null
    fun data(c: Context): JSONArray = cache ?: JSONArray(
        c.assets.open("quran.json").bufferedReader().use { it.readText() }
    ).also { cache = it }

    fun names(c: Context) = data(c).let { d -> List(d.length()) { "${it + 1}. ${d.getJSONObject(it).getString("n")}" } }
    private fun size(c: Context, s: Int) = data(c).getJSONObject(s).getJSONArray("a").length()

    /** Mengembalikan (indeks surat, indeks ayat). mode: 0 acak, 1 berurutan, 2 satu surat */
    fun next(c: Context): Pair<Int, Int> {
        val p = c.prefs()
        val mode = p.getInt("pick", 0)
        var s = if (mode == 2) p.getInt("surah", 0) else p.getInt("s", 0)
        if (mode == 0) {
            var n = (0 until (0..113).sumOf { size(c, it) }).random()
            s = 0
            while (n >= size(c, s)) n -= size(c, s++)
            return s to n
        }
        var a = p.getInt(if (mode == 2) "sa" else "a", 0)
        if (a >= size(c, s)) a = 0
        var ns = s
        var na = a + 1
        if (na >= size(c, s)) { na = 0; if (mode == 1) ns = (s + 1) % 114 }
        if (mode == 2) p.edit().putInt("sa", na).apply()
        else p.edit().putInt("s", ns).putInt("a", na).apply()
        return s to a
    }
}

class UnlockService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val timer = Runnable { onTimer() }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_USER_PRESENT) onUnlock() else handler.removeCallbacks(timer)
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("svc", "Layanan ayat", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, "svc").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Ayat Harian aktif").build())
        registerReceiver(receiver, IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_OFF) })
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
