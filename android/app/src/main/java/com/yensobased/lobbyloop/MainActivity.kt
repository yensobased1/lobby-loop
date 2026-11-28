package com.yensobased.lobbyloop

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** One plain screen: setup steps, Start/Stop, settings and the log. No heavy UI libraries. */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var status: TextView
    private lateinit var steps: TextView
    private lateinit var logView: TextView
    private lateinit var startBtn: Button
    private val ui = Handler(Looper.getMainLooper())
    private val REQ_CAPTURE = 7

    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = Prefs(this)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(16), px(16), px(24))
        }
        fun title(t: String) = col.addView(TextView(this).apply {
            text = t; textSize = 17f; setTypeface(null, Typeface.BOLD); setPadding(0, px(18), 0, px(6))
        })
        fun note(t: String) = col.addView(TextView(this).apply { text = t; textSize = 13f; alpha = 0.75f })

        col.addView(TextView(this).apply {
            text = "🏴‍☠️ Lobby Loop"; textSize = 24f; setTypeface(null, Typeface.BOLD)
        })
        note("Squad-fill AFK helper for Fortnite mobile. Unofficial, not affiliated with Epic Games. Automation may break Epic's rules: use it at your own risk.")

        status = TextView(this).apply { textSize = 16f; setPadding(0, px(14), 0, px(6)) }
        col.addView(status)

        startBtn = Button(this).apply { textSize = 18f; setOnClickListener { toggle() } }
        col.addView(startBtn)

        title("Setup")
        steps = TextView(this).apply { textSize = 14f }
        col.addView(steps)
        col.addView(Button(this).apply {
            text = "1. Turn on taps (Accessibility)"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        col.addView(Button(this).apply {
            text = "2. Let it run in the background (battery)"
            setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        })
        note("3. In Fortnite: Settings > Video: lowest quality and 30 FPS (less heat, faster reading). Pick Squads + Fill.\n4. Tap Start, choose \"Entire screen\" (or Fortnite only), then open Fortnite.")

        title("Settings")
        fun field(label: String, value: String, number: Boolean = false, hint: String = "", save: (String) -> Unit) {
            col.addView(TextView(this).apply { text = label; textSize = 13f; setPadding(0, px(8), 0, 0) })
            col.addView(EditText(this).apply {
                setText(value); this.hint = hint; textSize = 14f; isSingleLine = true
                if (number) inputType = InputType.TYPE_CLASS_NUMBER
                setOnFocusChangeListener { _, has -> if (!has) save(text.toString()) }
                tag = save
            })
        }
        fun check(label: String, value: Boolean, save: (Boolean) -> Unit) =
            col.addView(CheckBox(this).apply { text = label; isChecked = value; setOnCheckedChangeListener { _, v -> save(v) } })

        field("Discord webhook (alerts + screenshots, optional)", prefs.webhook, hint = "https://discord.com/api/webhooks/...") { prefs.webhook = it }
        field("Name in alerts", prefs.playerName, hint = Build.MODEL) { prefs.playerName = it }
        field("Check the screen every (seconds) · weak phone: 5–8", prefs.intervalSec.toString(), true) { s -> s.toIntOrNull()?.let { prefs.intervalSec = it } }
        field("Reading size (pixels) · weak phone: 540–640, strong: 960", prefs.captureWidth.toString(), true) { s -> s.toIntOrNull()?.let { prefs.captureWidth = it } }
        field("Lobby must show (comma separated, blank = don't check)", prefs.modeWords) { prefs.modeWords = it }
        field("Wait in the lobby for prize screens (seconds)", prefs.prizeWaitSec.toString(), true) { s -> s.toIntOrNull()?.let { prefs.prizeWaitSec = it } }
        field("Warn me after nothing happens for (minutes, 0 = off)", prefs.stuckMin.toString(), true) { s -> s.toIntOrNull()?.let { prefs.stuckMin = it } }
        field("Extra buttons to tap (other languages, comma separated)", prefs.extraButtons, hint = "JUGAR, CONTINUAR") { prefs.extraButtons = it }
        check("Wait for my squad before leaving a match", prefs.waitForSquad) { prefs.waitForSquad = it }
        check("Small joystick nudges so I'm not kicked for being AFK", prefs.antiAfk) { prefs.antiAfk = it }
        check("Claim Pirate Shop Access (off = stop and tell me)", prefs.claimToken) { prefs.claimToken = it }
        check("Reopen Fortnite if it closes", prefs.relaunch) { prefs.relaunch = it }
        check("Screenshot to Discord after every match", prefs.screenshotEveryMatch) { prefs.screenshotEveryMatch = it }
        col.addView(Button(this).apply {
            text = "Save settings"
            setOnClickListener { saveFields(col); Toast.makeText(this@MainActivity, "Saved", Toast.LENGTH_SHORT).show() }
        })
        col.addView(Button(this).apply {
            text = "Send a test to Discord"
            setOnClickListener {
                saveFields(col)
                Discord.send(prefs.webhook, "✅ **${prefs.playerName.ifEmpty { Build.MODEL }}**: Lobby Loop (phone) can reach Discord")
                Toast.makeText(this@MainActivity, "Sent", Toast.LENGTH_SHORT).show()
            }
        })

        title("Log")
        logView = TextView(this).apply { textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.LTGRAY) }
        col.addView(logView)

        setContentView(ScrollView(this).apply { addView(col) })
    }

    @Suppress("UNCHECKED_CAST")
    private fun saveFields(v: View) {
        if (v is EditText) (v.tag as? (String) -> Unit)?.invoke(v.text.toString())
        if (v is LinearLayout) for (i in 0 until v.childCount) saveFields(v.getChildAt(i))
    }

    private val refresher = object : Runnable {
        override fun run() { refresh(); ui.postDelayed(this, 1000) }
    }

    override fun onResume() { super.onResume(); ui.post(refresher) }
    override fun onPause() { super.onPause(); ui.removeCallbacks(refresher); currentFocus?.clearFocus() }

    private fun refresh() {
        val tapsOn = TapService.isOn(this)
        val fnInstalled = packageManager.getLaunchIntentForPackage(TapService.FORTNITE) != null
        steps.text = (if (tapsOn) "✅ Taps are on" else "❌ Taps are off: tap step 1, find Lobby Loop, turn it on") + "\n" +
            (if (fnInstalled) "✅ Fortnite is installed" else "⚠️ Fortnite isn't installed on this phone") + "\n" +
            "Matches: ${prefs.matches}   Treasure: ${prefs.treasures}"
        status.text = if (LoopService.running) "● Running: ${LoopService.statusText}" else "○ ${LoopService.statusText}"
        startBtn.text = if (LoopService.running) "■ Stop" else "▶ Start"
        logView.text = synchronized(LoopService.logLines) { LoopService.logLines.joinToString("\n") }
    }

    private fun toggle() {
        saveFields(window.decorView)
        if (LoopService.running) { stopLoop(this); return }
        if (!TapService.isOn(this)) {
            Toast.makeText(this, "First turn on taps (step 1)", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(req, res, data)
        if (req != REQ_CAPTURE) return
        if (res != RESULT_OK || data == null) {
            Toast.makeText(this, "Lobby Loop needs to see the screen to work", Toast.LENGTH_LONG).show()
            return
        }
        startLoop(this, res, data)
        // go straight to Fortnite
        packageManager.getLaunchIntentForPackage(TapService.FORTNITE)?.let { ui.postDelayed({ startActivity(it) }, 800) }
    }
}
