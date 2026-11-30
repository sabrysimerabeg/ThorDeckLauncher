package com.thordeck

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("deck", MODE_PRIVATE) }
    private var focusable = false

    private val presets = listOf(
        "YouTube" to "https://m.youtube.com",
        "Google" to "https://www.google.com",
        "Twitch" to "https://m.twitch.tv",
        "Netflix" to "https://www.netflix.com",
        "Discord" to "https://discord.com/app"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La fenêtre ne prend pas le focus : les touches injectées vont à l'app du haut.
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        setContentView(buildUi())
        Shizuku.addBinderReceivedListenerSticky { runOnUiThread { refreshStatus() } }
        Shizuku.addBinderDeadListener { runOnUiThread { refreshStatus() } }
        Shizuku.addRequestPermissionResultListener { _, _ -> runOnUiThread { refreshStatus() } }
        web.loadUrl(prefs.getString("url", "https://m.youtube.com")!!)
    }

    override fun onResume() { super.onResume(); refreshStatus() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }

    // ---------- UI ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun <T : View> T.sized(w: Int, h: Int, m: Int = 2): T {
        layoutParams = LinearLayout.LayoutParams(dp(w), dp(h)).apply { setMargins(dp(m), dp(m), dp(m), dp(m)) }
        return this
    }

    private fun vbox(vararg v: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; v.forEach { addView(it) }
    }

    private fun hbox(vararg v: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; v.forEach { addView(it) }
    }

    private fun cross(top: View, left: View, right: View, bottom: View): View {
        fun gap() = Space(this).sized(34, 34, 0)
        return vbox(hbox(gap(), top, gap()), hbox(left, gap(), right), hbox(gap(), bottom, gap()))
    }

    private fun pad(label: String, key: Int) = GameButton(this, label, key).sized(34, 34, 0)
    private fun shoulder(label: String, key: Int) = GameButton(this, label, key, false).sized(46, 28)

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xFF121212.toInt()); setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val left = vbox(
            hbox(shoulder("L2", KeyEvent.KEYCODE_BUTTON_L2), shoulder("L1", KeyEvent.KEYCODE_BUTTON_L1)),
            cross(pad("▲", KeyEvent.KEYCODE_DPAD_UP), pad("◀", KeyEvent.KEYCODE_DPAD_LEFT),
                pad("▶", KeyEvent.KEYCODE_DPAD_RIGHT), pad("▼", KeyEvent.KEYCODE_DPAD_DOWN)),
            StickView(this, false).sized(84, 84, 4)
        )
        val right = vbox(
            hbox(shoulder("R1", KeyEvent.KEYCODE_BUTTON_R1), shoulder("R2", KeyEvent.KEYCODE_BUTTON_R2)),
            cross(pad("Y", KeyEvent.KEYCODE_BUTTON_Y), pad("X", KeyEvent.KEYCODE_BUTTON_X),
                pad("B", KeyEvent.KEYCODE_BUTTON_B), pad("A", KeyEvent.KEYCODE_BUTTON_A)),
            StickView(this, true).sized(84, 84, 4)
        )
        root.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f))
        root.addView(centerPanel(), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2f))
        root.addView(right, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f))
        return root
    }

    private fun toolbarButton(t: String, f: () -> Unit) = Button(this).apply {
        text = t; textSize = 11f; isAllCaps = false; minWidth = 0; minimumWidth = 0
        setPadding(dp(6), 0, dp(6), 0)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34))
        setOnClickListener { f() }
    }

    private fun centerPanel(): View {
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = WebViewClient()
        }
        status = TextView(this).apply {
            textSize = 10f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
            setOnClickListener { requestShizuku() }
        }
        val row1 = hbox(
            toolbarButton("Haut") { pickTopApp() },
            toolbarButton("Bas") { pickBottom() },
            toolbarButton("⌨") { toggleFocus() }
        )
        val row2 = hbox(
            GameButton(this, "Sel", KeyEvent.KEYCODE_BUTTON_SELECT, false).sized(44, 26),
            GameButton(this, "Home", KeyEvent.KEYCODE_BUTTON_MODE, false).sized(44, 26),
            GameButton(this, "Start", KeyEvent.KEYCODE_BUTTON_START, false).sized(44, 26)
        )
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(row1); addView(row2); addView(status)
            addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
    }

    // ---------- Actions ----------
    private fun pickTopApp() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0).sortedBy { it.loadLabel(pm).toString().lowercase() }
        AlertDialog.Builder(this).setTitle("App du haut")
            .setItems(apps.map { it.loadLabel(pm).toString() }.toTypedArray()) { _, i ->
                val pkg = apps[i].activityInfo.packageName
                pm.getLaunchIntentForPackage(pkg)?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                    startActivity(it)
                }
            }.show()
    }

    private fun pickBottom() {
        val names = presets.map { it.first } + "Autre URL…"
        AlertDialog.Builder(this).setTitle("Écran du bas")
            .setItems(names.toTypedArray()) { _, i ->
                if (i < presets.size) loadUrl(presets[i].second) else askUrl()
            }.show()
    }

    private fun askUrl() {
        val et = EditText(this).apply { hint = "https://…" }
        AlertDialog.Builder(this).setTitle("URL").setView(et)
            .setPositiveButton("OK") { _, _ ->
                var u = et.text.toString().trim()
                if (u.isNotEmpty()) { if (!u.startsWith("http")) u = "https://$u"; loadUrl(u) }
            }.setNegativeButton("Annuler", null).show()
    }

    private fun loadUrl(u: String) { prefs.edit().putString("url", u).apply(); web.loadUrl(u) }

    private fun toggleFocus() {
        focusable = !focusable
        if (focusable) window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        else window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        Toast.makeText(this, if (focusable) "Clavier actif (focus pris)" else "Focus laissé à l'app du haut",
            Toast.LENGTH_SHORT).show()
    }

    private fun refreshStatus() {
        status.text = when {
            !Shizuku.pingBinder() -> "Shizuku non lancé"
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> "Toucher : autoriser Shizuku"
            else -> "Manette active"
        }
    }

    private fun requestShizuku() {
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED)
            Shizuku.requestPermission(1) else refreshStatus()
    }
}
