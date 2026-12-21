package id.ayago.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.Toast

class SetupActivity : Activity() {
    private val pkg by lazy { Uri.parse("package:$packageName") }
    override fun onResume() { super.onResume(); render() }

    private fun tryOpen(i: Intent) = try { startActivity(i); true } catch (e: Exception) { false }
    private fun details() { tryOpen(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)) }

    private fun autostart() {
        val opened = listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
        ).any { tryOpen(Intent().setComponent(ComponentName(it.first, it.second))) }
        if (!opened) details()
    }

    private fun render() {
        val v = column()
        v.addView(text("Siapkan AyaGo", 28f, GOLD, 800))
        v.addView(text("Lakukan sekali saja agar ayat tetap muncul saat HP dibuka.", 14f, MUTED))
        fun step(title: String, info: String, done: Boolean?, act: () -> Unit) {
            val c = card(v, if (done == true) "✓ $title" else title)
            c.addView(text(info, 13f, MUTED))
            if (done != true) c.addView(button("Atur") { act() })
        }
        val access = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("$packageName/") == true
        step("Layanan Aksesibilitas (wajib)", "Pilih AyaGo lalu aktifkan. AyaGo tidak membaca isi layar.", access) {
            tryOpen(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        if (!access && Build.VERSION.SDK_INT >= 33) step("Jika Aksesibilitas berwarna abu-abu",
            "Buka info aplikasi, ketuk titik tiga, pilih Izinkan setelan terbatas, lalu ulangi langkah di atas.", null) { details() }
        step("Tampil di atas aplikasi lain", "Cadangan agar ayat bisa muncul.", Settings.canDrawOverlays(this)) {
            tryOpen(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg))
        }
        step("Optimasi baterai", "Pilih Izinkan agar aplikasi tidak dimatikan sistem.",
            getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) {
            tryOpen(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        }
        step("Mulai otomatis", "Infinix: buka Phone Master (atau XManager) > Auto-start Management, lalu aktifkan AyaGo.", null) { autostart() }
        if (Build.MANUFACTURER.equals("Xiaomi", true)) step("Pop-up latar belakang",
            "Di Izin lainnya, aktifkan tampilan jendela pop-up saat berjalan di latar belakang.", null) {
            if (!tryOpen(Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", packageName))) details()
        }
        card(v, "Kunci di aplikasi terbaru").addView(text(
            "Buka daftar aplikasi terbaru, tahan atau ketuk ikon AyaGo, lalu pilih Kunci bila tersedia.", 13f, MUTED))
        v.addView(button("Selesai dan aktifkan", true) {
            if (!access) Toast.makeText(this, "Layanan Aksesibilitas belum aktif", Toast.LENGTH_LONG).show()
            else {
                val e = prefs().edit().putBoolean("setup", true)
                if (!prefs().getBoolean("setup", false)) e.putBoolean("on", true)
                e.apply()
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                finish()
            }
        })
        screen(v)
    }
}
