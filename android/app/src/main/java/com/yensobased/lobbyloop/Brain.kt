package com.yensobased.lobbyloop

import android.graphics.Rect
import kotlin.random.Random

/** One line of text read from the screen, in capture-image pixels. */
data class Line(val text: String, val box: Rect) {
    val norm: String = normalize(text)
    val cx: Float get() = box.exactCenterX()
    val cy: Float get() = box.exactCenterY()
}

fun normalize(s: String): String =
    s.uppercase().replace(Regex("[^A-Z0-9!# ]"), " ").replace(Regex("\\s+"), " ").trim()

/** What the brain can do. Coordinates are capture-image pixels. */
interface Hands {
    fun tap(x: Float, y: Float)
    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long)
    fun openFortnite(): Boolean
    fun log(s: String)
    fun status(s: String)
    fun alert(text: String, withShot: Boolean)
    fun stop(reason: String)
}

/**
 * The squad-fill AFK loop, the same idea as the PC version:
 * popups -> end screen (wait for the squad, then Return to lobby) -> lobby (prize screens,
 * mode check, Play) -> in the match (small joystick nudges so Fortnite doesn't kick you).
 */
class Brain(private val prefs: Prefs, private val hands: Hands) {

    private val popupWords = listOf("CLAIM", "CLAIM ALL", "COLLECT", "CONTINUE", "TAP TO CONTINUE", "OK", "OKAY",
        "CLOSE", "ACCEPT", "SKIP", "GOT IT", "DISMISS", "RECONNECT", "TRY AGAIN", "RETRY")
    private val returnWords = listOf("RETURN TO LOBBY", "BACK TO LOBBY", "RETURN TO THE LOBBY", "EXIT TO LOBBY")
    private val confirmWords = listOf("CONFIRM", "YES", "LEAVE", "LEAVE MATCH")
    private val lobbyWords = listOf("PLAY", "READY UP", "READY")
    private val queueWords = listOf("CANCEL", "MATCHMAKING", "FINDING MATCH", "FINDING NEXT MATCH", "SEARCHING")
    private val endWords = listOf("SQUAD ELIMINATED", "VICTORY ROYALE", "PLACED #", "YOU PLACED", "MATCH STATS")
    private val foundWords = listOf("YOU FOUND", "TREASURE FOUND")
    private val tokenWords = listOf("PIRATE SHOP ACCESS", "SHOP ACCESS")

    private var lastTap = HashMap<String, Long>()
    private var lastProgress = now()
    private var stuckWarned = false
    private var lobbySince = 0L
    private var modeWarned = false
    private var returnSeenSince = 0L
    private var lastReturnTap = 0L
    private var nextNudge = now() + 60_000
    private var lastLaunch = 0L
    private var notFrontSince = 0L
    private var inMatch = false
    private val seenTreasure = HashMap<String, Long>()
    private var tokenStopped = false

    private fun now() = System.currentTimeMillis()

    private fun has(lines: List<Line>, words: List<String>): Boolean =
        lines.any { l -> words.any { l.norm.contains(it) } }

    /** A button: the line is the word, maybe with a little OCR junk around it. */
    private fun button(lines: List<Line>, words: List<String>): Line? {
        for (w in words) {
            val hits = lines.filter { l ->
                l.norm == w || (l.norm.startsWith("$w ") && l.norm.length <= w.length + 3)
                    || (l.norm.endsWith(" $w") && l.norm.length <= w.length + 3)
            }
            // the real button has the biggest text (the PLAY tab label at the top is small)
            if (hits.isNotEmpty()) return hits.maxBy { it.box.height() * 4 + it.box.width() / 4 }
        }
        return null
    }

    private fun tapLine(key: String, l: Line, cooldownMs: Long = 2500): Boolean {
        val t = now()
        if (t - (lastTap[key] ?: 0) < cooldownMs) return false
        lastTap[key] = t
        hands.tap(l.cx, l.cy)
        hands.log("Tapped '${l.text}'")
        lastProgress = t
        stuckWarned = false
        return true
    }

    /** Called when Fortnite isn't the app in front. */
    fun notInFront(front: String) {
        val t = now()
        if (notFrontSince == 0L) notFrontSince = t
        lastProgress = t
        hands.status("Paused: Fortnite isn't open in front ($front)")
        if (prefs.relaunch && t - notFrontSince > 45_000 && t - lastLaunch > 120_000) {
            lastLaunch = t
            hands.log(if (hands.openFortnite()) "Opening Fortnite" else "Couldn't open Fortnite (is it installed?)")
        }
    }

    private var lastSeenLog = 0L

    fun tick(lines: List<Line>, w: Int, h: Int) {
        notFrontSince = 0L
        val t = now()
        if (t - lastSeenLog > 30_000) {
            lastSeenLog = t
            hands.log("Sees: " + lines.sortedByDescending { it.box.height() }.take(6).joinToString(" | ") { it.text })
        }

        // ---- treasure banners (checked before anything gets tapped away)
        checkTreasure(lines)
        if (tokenStopped) return

        // ---- popups (Claim, Continue, OK...). Never Claim a Pirate Shop Access when that's switched off.
        val tokenOnScreen = has(lines, tokenWords)
        val popupList = popupWords + wordList(prefs.extraButtons)
        val pop = button(lines, popupList)
        if (pop != null && !(tokenOnScreen && !prefs.claimToken && pop.norm.startsWith("CLAIM"))) {
            if (tapLine("pop:" + pop.norm, pop)) { hands.status("Tapped '${pop.text}'"); return }
        }

        // ---- confirm after Return to lobby ("Are you sure?")
        if (t - lastReturnTap < 10_000) {
            button(lines, confirmWords)?.let { if (tapLine("confirm", it)) return }
        }

        // ---- end screen / spectating
        val ret = button(lines, returnWords)
        val spectating = has(lines, listOf("SPECTATING"))
        if (ret != null) {
            if (returnSeenSince == 0L) returnSeenSince = t
            val ended = has(lines, endWords)
            val waitedLong = t - returnSeenSince > 25 * 60_000       // safety: never wait forever
            if (prefs.waitForSquad && spectating && !ended && !waitedLong) {
                hands.status("Spectating: waiting for my squad to finish")
                lastProgress = t
                return
            }
            if (tapLine("return", ret, 4000)) {
                lastReturnTap = t
                returnSeenSince = 0L
                if (inMatch) {
                    inMatch = false
                    prefs.matches = prefs.matches + 1
                    hands.log("Match done (#${prefs.matches})")
                    if (prefs.screenshotEveryMatch) hands.alert("🏁 Match #${prefs.matches} done", true)
                }
                hands.status("Back to the lobby")
            }
            return
        }
        returnSeenSince = 0L

        // ---- Discover / home page: its yellow PLAY starts someone's island, so go to the lobby instead
        val goLobby = button(lines, listOf("GO TO LOBBY"))
        if (goLobby != null) {
            if (tapLine("golobby", goLobby, 5000)) hands.status("Discover page: going to the lobby")
            return
        }

        // ---- lobby
        val play = button(lines, lobbyWords)
        val queued = has(lines, queueWords)
        if (play != null && !queued) {
            if (lobbySince == 0L) { lobbySince = t; modeWarned = false }
            lastProgress = t
            val wait = prefs.prizeWaitSec * 1000L - (t - lobbySince)
            if (wait > 0) { hands.status("Lobby: checking for prize screens (${wait / 1000 + 1}s)"); return }
            val mode = wordList(prefs.modeWords)
            if (mode.isNotEmpty() && !has(lines, mode)) {
                hands.status("Wrong mode? Can't see ${mode.joinToString("/")} on the lobby, not tapping Play")
                if (!modeWarned) {
                    modeWarned = true
                    hands.alert("⚠️ Lobby doesn't show ${mode.joinToString("/")}, so I'm not readying up. Check the mode.", true)
                }
                return
            }
            if (tapLine("play", play, 6000)) {
                inMatch = true
                lobbySince = 0L
                hands.status("Play tapped, waiting for a match")
            }
            return
        }
        lobbySince = 0L

        if (queued) { hands.status("Finding a match..."); lastProgress = t; return }

        // ---- in the match
        if (spectating) {
            hands.status("Spectating teammates")
            lastProgress = t
            return
        }
        if (inMatch) lastProgress = t
        if (prefs.antiAfk && t >= nextNudge) {
            nextNudge = t + Random.nextLong(55_000, 85_000)
            // small move on the left joystick, then back
            val x = w * 0.17f; val y = h * 0.74f
            val dx = w * Random.nextDouble(-0.05, 0.05).toFloat(); val dy = h * Random.nextDouble(-0.06, 0.02).toFloat()
            hands.swipe(x, y, x + dx, y + dy, Random.nextLong(450, 900))
            hands.log("Anti-AFK nudge")
        }
        hands.status(if (inMatch) "In the match" else "Waiting for Fortnite's lobby")

        // ---- stuck warning
        val stuck = prefs.stuckMin
        if (stuck > 0 && !stuckWarned && t - lastProgress > stuck * 60_000L) {
            stuckWarned = true
            hands.alert("😴 Nothing has happened for $stuck min. Here's the screen.", true)
        }
    }

    private fun checkTreasure(lines: List<Line>) {
        val token = lines.firstOrNull { l -> tokenWords.any { l.norm.contains(it) } }
        if (token != null && !prefs.claimToken && !tokenStopped) {
            tokenStopped = true
            hands.alert("🏴‍☠️ **Pirate Shop Access** is on screen and claiming it is off. Stopped so you can claim it yourself.", true)
            hands.stop("Pirate Shop Access found")
            return
        }
        val banner = lines.firstOrNull { l -> foundWords.any { l.norm.contains(it) } } ?: return
        // the prize name is on the lines right next to the banner
        val near = lines.filter { it !== banner && kotlin.math.abs(it.cy - banner.cy) < banner.box.height() * 4 }
        val text = (listOf(banner) + near).joinToString(" ") { it.text }.trim()
        val key = normalize(text)
        val t = now()
        seenTreasure.entries.removeAll { t - it.value > 30 * 60_000 }
        if (seenTreasure.containsKey(key)) return
        seenTreasure[key] = t
        prefs.treasures = prefs.treasures + 1
        val kind = if (token != null) "Pirate Shop Access" else "Treasure"
        hands.log("Treasure: $text")
        hands.alert("🏴‍☠️ **$kind**: $text (#${prefs.treasures} on this phone)", true)
    }
}
