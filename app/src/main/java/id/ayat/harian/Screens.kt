package id.ayat.harian

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*

val GOLD = Color.parseColor("#D9B86C")
val IVORY = Color.parseColor("#F6F1DF")
val DEEP = Color.parseColor("#06261F")
val TEAL = Color.parseColor("#0F4A3C")

fun Activity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Activity.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
fun Activity.text(s: String, sp: Float, color: Int = IVORY) = TextView(this).apply {
    text = s; textSize = sp; setTextColor(color); setPadding(0, dp(8), 0, dp(8))
}
fun Activity.screen(content: View) {
    val scroll = ScrollView(this).apply {
        isFillViewport = true
        fitsSystemWindows = true
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(TEAL, DEEP))
        setPadding(dp(16), dp(16), dp(16), dp(16))
        addView(content)
    }
    setContentView(scroll)
}

class AyahActivity : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); render() }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); render() }

    private fun render() {
        val p = prefs()
        val (s, a) = Quran.next(this)
        val surah = Quran.data(this).getJSONObject(s)
        val ayah = surah.getJSONArray("a").getJSONArray(a)
        val card = column().apply {
            setPadding(dp(22), dp(20), dp(22), dp(20))
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(120f, 120f, 120f, 120f, 24f, 24f, 24f, 24f)
                setColor(Color.parseColor("#33000000"))
                setStroke(dp(2), GOLD)
            }
        }
        card.addView(text("${surah.getString("n")}, ayat ${a + 1}", 16f, GOLD).apply { gravity = Gravity.CENTER })
        card.addView(text(ayah.getString(0), p.getInt("arSize", 32).toFloat()).apply {
            typeface = Typeface.createFromAsset(assets, "uthmani.ttf")
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            setLineSpacing(0f, 1.35f)
        })
        val size = p.getInt("idSize", 17).toFloat()
        card.addView(text(ayah.getString(1), size).apply { gravity = Gravity.CENTER })
        if (p.getBoolean("tafsir", false)) {
            card.addView(text("Tafsir Jalalain", size, GOLD))
            card.addView(text(ayah.getString(2), size - 1))
        }
        val root = column().apply { gravity = Gravity.CENTER_VERTICAL }
        root.addView(card)
        root.addView(Button(this).apply { text = "Tutup"; setOnClickListener { finish() } })
        screen(root)
    }
}

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = prefs()
        val v = column()
        fun put(k: String, n: Int) = p.edit().putInt(k, n).apply()
        fun choice(label: String, key: String, items: List<String>) {
            v.addView(text(label, 15f, GOLD))
            v.addView(Spinner(this).apply {
                adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, items)
                setSelection(p.getInt(key, 0))
                setPopupBackgroundDrawable(GradientDrawable().apply { setColor(TEAL) })
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(a: AdapterView<*>?, w: View?, i: Int, id: Long) {
                        if (i != p.getInt(key, 0) && key == "surah") put("sa", 0)
                        put(key, i)
                    }
                    override fun onNothingSelected(a: AdapterView<*>?) {}
                }
            })
        }
        fun slider(label: String, key: String, def: Int, min: Int, max: Int) {
            val t = text("$label: ${p.getInt(key, def)}", 15f, GOLD)
            v.addView(t)
            v.addView(SeekBar(this).apply {
                this.max = max - min
                progress = p.getInt(key, def) - min
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, n: Int, user: Boolean) {
                        if (user) { put(key, n + min); t.text = "$label: ${n + min}" }
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            })
        }
        v.addView(text("Ayat Harian", 28f))
        v.addView(Switch(this).apply {
            text = "Tampilkan ayat saat layar dibuka"; setTextColor(IVORY)
            isChecked = p.getBoolean("on", false)
            setOnCheckedChangeListener { sw, on ->
                if (on && !Settings.canDrawOverlays(context)) {
                    sw.isChecked = false
                    Toast.makeText(context, "Izinkan \"Tampil di atas aplikasi lain\", lalu aktifkan lagi", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    p.edit().putBoolean("on", on).apply()
                    val svc = Intent(context, UnlockService::class.java)
                    if (on) startForegroundService(svc) else stopService(svc)
                }
            }
        })
        choice("Pilihan ayat", "pick", listOf("Acak", "Berkelanjutan", "Surat pilihan"))
        choice("Surat (untuk surat pilihan)", "surah", Quran.names(this))
        choice("Waktu tampil", "when", listOf("Setiap layar dibuka", "Setelah beberapa kali buka", "Setiap beberapa menit"))
        slider("Jumlah buka HP tanpa ayat", "skip", 5, 1, 30)
        slider("Jeda menit", "minutes", 30, 1, 240)
        v.addView(text("Hari tampil", 15f, GOLD))
        listOf("Ahad", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu").forEachIndexed { i, d ->
            v.addView(CheckBox(this).apply {
                text = d; setTextColor(IVORY)
                isChecked = p.getInt("days", 127) and (1 shl i) != 0
                setOnCheckedChangeListener { _, c ->
                    val m = p.getInt("days", 127)
                    put("days", if (c) m or (1 shl i) else m and (1 shl i).inv())
                }
            })
        }
        slider("Ukuran huruf Arab", "arSize", 32, 22, 60)
        slider("Ukuran terjemahan", "idSize", 17, 13, 30)
        v.addView(Switch(this).apply {
            text = "Tampilkan tafsir"; setTextColor(IVORY)
            isChecked = p.getBoolean("tafsir", false)
            setOnCheckedChangeListener { _, c -> p.edit().putBoolean("tafsir", c).apply() }
        })
        v.addView(Button(this).apply {
            text = "Lihat contoh ayat"
            setOnClickListener { startActivity(Intent(context, AyahActivity::class.java)) }
        })
        screen(v)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
    }
}
