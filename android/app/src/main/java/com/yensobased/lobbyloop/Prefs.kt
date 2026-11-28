package com.yensobased.lobbyloop

import android.content.Context
import android.content.SharedPreferences

/** All settings, saved on the phone. Defaults are tuned for weak phones. */
class Prefs(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("lobby_loop", Context.MODE_PRIVATE)

    var webhook: String
        get() = p.getString("webhook", "") ?: ""
        set(v) = p.edit().putString("webhook", v.trim()).apply()

    /** Seconds between screen checks. Higher = less battery and heat. */
    var intervalSec: Int
        get() = p.getInt("interval", 4)
        set(v) = p.edit().putInt("interval", v.coerceIn(2, 15)).apply()

    /** Width the screen is shrunk to before reading it. Lower = faster on weak phones. */
    var captureWidth: Int
        get() = p.getInt("capture_w", 720)
        set(v) = p.edit().putInt("capture_w", v.coerceIn(480, 1280)).apply()

    /** Words that must be on the lobby before Play is tapped (blank = don't check). */
    var modeWords: String
        get() = p.getString("mode_words", "SQUAD") ?: ""
        set(v) = p.edit().putString("mode_words", v.trim()).apply()

    var waitForSquad: Boolean
        get() = p.getBoolean("wait_squad", true)
        set(v) = p.edit().putBoolean("wait_squad", v).apply()

    var antiAfk: Boolean
        get() = p.getBoolean("anti_afk", true)
        set(v) = p.edit().putBoolean("anti_afk", v).apply()

    var claimToken: Boolean
        get() = p.getBoolean("claim_token", true)
        set(v) = p.edit().putBoolean("claim_token", v).apply()

    var relaunch: Boolean
        get() = p.getBoolean("relaunch", true)
        set(v) = p.edit().putBoolean("relaunch", v).apply()

    var screenshotEveryMatch: Boolean
        get() = p.getBoolean("shot_match", false)
        set(v) = p.edit().putBoolean("shot_match", v).apply()

    /** Seconds to wait in the lobby for prize screens before tapping Play. */
    var prizeWaitSec: Int
        get() = p.getInt("prize_wait", 8)
        set(v) = p.edit().putInt("prize_wait", v.coerceIn(0, 60)).apply()

    /** Minutes with nothing happening before Lobby Loop warns you (0 = off). */
    var stuckMin: Int
        get() = p.getInt("stuck_min", 15)
        set(v) = p.edit().putInt("stuck_min", v.coerceIn(0, 120)).apply()

    /** Extra words for buttons Lobby Loop should tap (other languages), comma separated. */
    var extraButtons: String
        get() = p.getString("extra_buttons", "") ?: ""
        set(v) = p.edit().putString("extra_buttons", v.trim()).apply()

    var playerName: String
        get() = p.getString("player", "") ?: ""
        set(v) = p.edit().putString("player", v.trim()).apply()

    var matches: Int
        get() = p.getInt("matches", 0)
        set(v) = p.edit().putInt("matches", v).apply()

    var treasures: Int
        get() = p.getInt("treasures", 0)
        set(v) = p.edit().putInt("treasures", v).apply()
}

fun wordList(s: String): List<String> =
    s.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }
