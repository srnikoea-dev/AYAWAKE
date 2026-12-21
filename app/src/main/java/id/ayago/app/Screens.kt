package id.ayago.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*

val GOLD = Color.parseColor("#F4C542")
val IVORY = Color.parseColor("#FBF7E9")
val MUTED = Color.parseColor("#A9C9BD")
val CARD = Color.parseColor("#0E4A3D")

fun Activity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Activity.jakarta(w: Int = 400): Typeface =
    Typeface.Builder(assets, "jakarta.ttf").setFontVariationSettings("'wght' $w").build()!!
fun Activity.shape(color: Int, r: Int = 18) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
fun Activity.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
fun Activity.text(s: String, sp: Float = 15f, color: Int = IVORY, w: Int = 400) = TextView(this).apply {
    text = s; textSize = sp; setTextColor(color); typeface = jakarta(w); setPadding(0, dp(6), 0, dp(6))
}
fun Activity.button(s: String, main: Boolean = false, click: (Button) -> Unit) = Button(this).apply {
    text = s; isAllCaps = false; typeface = jakarta(600); stateListAnimator = null
    setTextColor(if (main) Color.parseColor("#06302A") else IVORY)
    background = shape(if (main) GOLD else CARD, 28)
    layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) }
    setOnClickListener { click(this) }
}
fun Activity.card(parent: LinearLayout, title: String? = null): LinearLayout {
    val c = column().apply { background = shape(CARD); setPadding(dp(18), dp(12), dp(18), dp(14)) }
    title?.let { c.addView(text(it, 16f, GOLD, 700)) }
    parent.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    return c
}
fun Activity.screen(content: View) = setContentView(ScrollView(this).apply {
    isFillViewport = true; fitsSystemWindows = true
    setPadding(dp(16), dp(12), dp(16), dp(16))
    addView(content)
})

class SplashActivity : Activity() {
    private val go = Runnable { startActivity(Intent(this, if (prefs().getBoolean("setup", false)) MainActivity::class.java else SetupActivity::class.java)); finish() }
    private val handler = Handler(Looper.getMainLooper())
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val v = column().apply { gravity = Gravity.CENTER }
        v.addView(ImageView(this).apply { setImageResource(R.drawable.logo) }, LinearLayout.LayoutParams(dp(220), dp(220)))
        listOf(text("Tadabbur Singkat di Tiap Genggaman", 17f, IVORY, 600),
            text("Dikembangkan oleh Niko EA, M.Pd", 13f, MUTED)).forEach { it.gravity = Gravity.CENTER; v.addView(it) }
        screen(v)
        handler.postDelayed(go, 1600)
    }
    override fun onDestroy() { handler.removeCallbacks(go); super.onDestroy() }
}

class AyahActivity : Activity() {
    private var s = 0
    private var a = 0
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (b == null) load() else { s = b.getInt("s"); a = b.getInt("a"); render() }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); load() }
    override fun onSaveInstanceState(b: Bundle) { b.putInt("s", s); b.putInt("a", a); super.onSaveInstanceState(b) }
    private fun load() { Quran.next(this).let { s = it.first; a = it.second }; render() }

    private fun long(box: LinearLayout, body: String, size: Float) {
        val t = text(body, size).apply { maxLines = 5; ellipsize = android.text.TextUtils.TruncateAt.END }
        box.addView(t)
        if (body.length > 220) box.addView(text("Lanjutkan membaca", 14f, GOLD, 700).apply {
            setOnClickListener {
                val open = t.maxLines == 5
                t.maxLines = if (open) Int.MAX_VALUE else 5
                text = if (open) "Ringkas kembali" else "Lanjutkan membaca"
            }
        })
    }

    private fun render() {
        val p = prefs()
        val row = Quran.surah(this, s).getJSONArray(a)
        val size = p.getInt("idSize", 16).toFloat()
        val v = column()
        v.addView(text("${Quran.meta(this).getJSONArray(s).getString(0)}, ayat ${a + 1}", 18f, GOLD, 700))
        val box = card(v)
        val number = (a + 1).toString().map { '\u0660' + (it - '0') }.joinToString("")
        box.addView(text("${row.getString(0)} \u06DD$number", p.getInt("arSize", 32).toFloat()).apply {
            typeface = Typeface.createFromAsset(assets, "uthmani.ttf")
            gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL; setLineSpacing(0f, 1.35f)
        })
        box.addView(text(row.getString(1), size))
        box.addView(text("Waqaf: م wajib berhenti, لا jangan berhenti, ج boleh, صلى lebih baik terus, قلى lebih baik berhenti, ∴ berhenti di salah satu", 11f, MUTED))
        if (p.getBoolean("tafsir", false)) {
            val i = p.getInt("tafsirKind", 0).coerceAtMost(2)
            long(card(v, TAFSIR[i]), row.getString(2 + i), size)
        }
        val key = "$s:$a"
        fun label() = if (p.getString("pin", null) == key) "Lepas ayat ini" else "Tetap di ayat ini"
        v.addView(button(label()) { btn ->
            p.edit().putString("pin", if (p.getString("pin", null) == key) null else key).apply()
            btn.text = label()
        })
        v.addView(button("Tutup", true) { finish() })
        screen(v)
    }
}

val TAFSIR = listOf("Tafsir Ringkas Kemenag", "Tafsir Lengkap Kemenag", "Tafsir Jalalain")

class MainActivity : Activity() {
    private fun startIfOn() {
        if (prefs().getBoolean("on", false) && Settings.canDrawOverlays(this))
            startForegroundService(Intent(this, UnlockService::class.java))
    }
    override fun onResume() { super.onResume(); startIfOn() }

    private fun toggle(box: LinearLayout, label: String, key: String, change: (Switch, Boolean) -> Unit) =
        box.addView(Switch(this).apply {
            text = label; textSize = 15f; setTextColor(IVORY); typeface = jakarta(600); minHeight = dp(48)
            isChecked = prefs().getBoolean(key, false)
            setOnCheckedChangeListener { sw, on -> change(sw as Switch, on) }
        })

    private fun choice(box: LinearLayout, label: String, key: String, items: List<String>) {
        box.addView(text(label, 13f, MUTED))
        val face = jakarta()
        box.addView(Spinner(this).apply {
            adapter = object : ArrayAdapter<String>(context, android.R.layout.simple_spinner_dropdown_item, items) {
                fun style(v: View) = v.also { (it as TextView).typeface = face; it.setTextColor(IVORY) }
                override fun getView(i: Int, v: View?, g: android.view.ViewGroup) = style(super.getView(i, v, g))
                override fun getDropDownView(i: Int, v: View?, g: android.view.ViewGroup) = style(super.getDropDownView(i, v, g))
            }
            setPopupBackgroundDrawable(shape(CARD, 12))
            setSelection(prefs().getInt(key, 0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(a: AdapterView<*>?, w: View?, i: Int, id: Long) {
                    if (i == prefs().getInt(key, 0)) return
                    val e = prefs().edit().putInt(key, i)
                    if (key == "pick" || key == "surah") e.remove("pin")
                    if (key == "surah") e.putInt("sa", 0)
                    e.apply()
                }
                override fun onNothingSelected(a: AdapterView<*>?) {}
            }
        })
    }

    private fun slider(box: LinearLayout, label: String, key: String, def: Int, min: Int, max: Int) {
        val t = text("$label: ${prefs().getInt(key, def)}", 13f, MUTED)
        box.addView(t)
        box.addView(SeekBar(this).apply {
            this.max = max - min
            progress = prefs().getInt(key, def) - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, n: Int, user: Boolean) {
                    if (!user) return
                    prefs().edit().putInt(key, n + min).apply(); t.text = "$label: ${n + min}"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = prefs()
        val v = column()
        v.addView(text("AyaGo", 30f, GOLD, 800))
        v.addView(text("Tadabbur Singkat di Tiap Genggaman", 14f, MUTED))
        val main = card(v)
        toggle(main, "Aktifkan AyaGo", "on") { sw, on ->
            if (on && !Settings.canDrawOverlays(this)) {
                sw.isChecked = false
                Toast.makeText(this, "Izinkan tampil di atas aplikasi lain, lalu aktifkan lagi", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                p.edit().putBoolean("on", on).apply()
                if (on) startIfOn() else stopService(Intent(this, UnlockService::class.java))
            }
        }
        val pick = card(v, "Ayat")
        choice(pick, "Urutan", "pick", listOf("Acak", "Berkelanjutan", "Surat pilihan"))
        choice(pick, "Surat", "surah", Quran.names(this))
        val time = card(v, "Waktu tampil")
        choice(time, "Muncul", "when", listOf("Setiap layar dibuka", "Setelah beberapa kali buka", "Setiap beberapa menit"))
        slider(time, "Buka HP tanpa ayat", "skip", 5, 1, 30)
        slider(time, "Jeda menit", "minutes", 30, 1, 240)
        listOf("Ahad", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu").forEachIndexed { i, d ->
            time.addView(CheckBox(this).apply {
                text = d; setTextColor(IVORY); typeface = jakarta()
                isChecked = p.getInt("days", 127) and (1 shl i) != 0
                setOnCheckedChangeListener { _, c ->
                    val m = p.getInt("days", 127)
                    p.edit().putInt("days", if (c) m or (1 shl i) else m and (1 shl i).inv()).apply()
                }
            })
        }
        val look = card(v, "Bacaan")
        slider(look, "Ukuran huruf Arab", "arSize", 32, 22, 60)
        slider(look, "Ukuran terjemahan", "idSize", 16, 13, 30)
        toggle(look, "Tampilkan tafsir", "tafsir") { _, on -> p.edit().putBoolean("tafsir", on).apply() }
        choice(look, "Sumber tafsir", "tafsirKind", TAFSIR)
        card(v, "Ayat tidak muncul?").addView(button("Periksa pengaturan HP") { startActivity(Intent(this, SetupActivity::class.java)) })
        v.addView(button("Lihat ayat sekarang", true) { startActivity(Intent(this, AyahActivity::class.java)) })
        v.addView(text("Dikembangkan oleh Niko EA, M.Pd", 12f, MUTED).apply { gravity = Gravity.CENTER })
        screen(v)
    }
}
