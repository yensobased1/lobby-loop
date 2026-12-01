package com.yensobased.lobbyloop

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Runs the loop: grabs a small copy of the screen every few seconds, reads its text
 * on the phone (no internet needed), and lets the Brain decide what to tap.
 */
class LoopService : Service(), Hands {

    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val ACTION_STOP = "stop"
        private const val CH = "loop"

        @Volatile var running = false
            private set
        @Volatile var statusText = "Stopped"
            private set
        val logLines = ArrayDeque<String>()

        fun addLog(s: String) = synchronized(logLines) {
            logLines.addFirst(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) + "  " + s)
            while (logLines.size > 80) logLines.removeLast()
        }
    }

    private lateinit var prefs: Prefs
    private lateinit var brain: Brain
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var wake: PowerManager.WakeLock? = null
    private val ocr by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    private var capW = 0; private var capH = 0       // capture size
    private var realW = 0; private var realH = 0     // screen size (for taps)
    private var lastFrame: Bitmap? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stop("stopped from the notification"); return START_NOT_STICKY }
        prefs = Prefs(this)
        startForegroundNow()
        val code = intent?.getIntExtra(EXTRA_CODE, 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                            else @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_DATA)
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        projection = mpm.getMediaProjection(code, data)
        if (projection == null) { stopSelf(); return START_NOT_STICKY }

        thread = HandlerThread("loop").also { it.start() }
        handler = Handler(thread!!.looper)
        projection!!.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stop("screen sharing ended") }
        }, handler)

        brain = Brain(prefs, this)
        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lobbyloop:loop").also { it.acquire(12 * 60 * 60_000L) }
        setupCapture()
        running = true
        log("Started (checks every ${prefs.intervalSec}s, reads at ${prefs.captureWidth}px wide)")
        alert("▶️ Lobby Loop started on ${phoneName()}", false)
        handler!!.postDelayed(::loop, 1500)
        return START_NOT_STICKY
    }

    private fun phoneName() = prefs.playerName.ifEmpty { Build.MODEL }

    private fun startForegroundNow() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Lobby Loop", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, buildNote("Starting..."), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    }

    private fun buildNote(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stopI = PendingIntent.getService(this, 1, Intent(this, LoopService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CH)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Lobby Loop")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Stop", stopI).build())
            .build()
    }

    /** (Re)creates the capture at a small size that matches the current screen rotation. */
    private fun setupCapture() {
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(m)
        // Fortnite always runs sideways, so capture sideways too, even if the phone is upright now.
        // Otherwise the picture gets black bars and taps land in the wrong place.
        realW = maxOf(m.widthPixels, m.heightPixels); realH = minOf(m.widthPixels, m.heightPixels)
        val target = prefs.captureWidth
        // shrink the long side to the chosen width: weak phones read small images much faster
        val scale = target.toFloat() / realW
        capW = (realW * scale).toInt().coerceAtLeast(2) and 0x7FFFFFFE
        capH = (realH * scale).toInt().coerceAtLeast(2) and 0x7FFFFFFE
        reader?.close()
        reader = ImageReader.newInstance(capW, capH, PixelFormat.RGBA_8888, 2)
        val d = display
        if (d == null) {
            display = projection!!.createVirtualDisplay("lobbyloop", capW, capH, m.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, handler)
        } else {
            d.resize(capW, capH, m.densityDpi)
            d.surface = reader!!.surface
        }
    }

    private fun landscapeNow(): Boolean {
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(m)
        return m.widthPixels > m.heightPixels
    }

    private fun grab(): Bitmap? {
        val img = reader?.acquireLatestImage() ?: return null
        try {
            val plane = img.planes[0]
            val pad = (plane.rowStride - plane.pixelStride * capW) / plane.pixelStride
            val bmp = Bitmap.createBitmap(capW + pad, capH, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(plane.buffer)
            return if (pad > 0) Bitmap.createBitmap(bmp, 0, 0, capW, capH).also { bmp.recycle() } else bmp
        } finally { img.close() }
    }

    private fun loop() {
        if (!running) return
        try {
            step()
        } catch (e: Exception) {
            log("Error: ${e.message}")
        }
        handler?.postDelayed(::loop, prefs.intervalSec * 1000L)
    }

    private fun step() {
        if (!TapService.isOn(this) || TapService.instance == null) {
            status("Turn on Lobby Loop in Settings > Accessibility")
            return
        }
        val front = TapService.frontPackage
        if (front == packageName) { status("Waiting: open Fortnite"); return }
        if (front.isNotEmpty() && front != TapService.FORTNITE) {
            brain.notInFront(front)
            return
        }
        if (!landscapeNow()) { status("Waiting: turn the phone sideways / open Fortnite"); return }
        val bmp = grab() ?: return
        lastFrame?.recycle()
        lastFrame = bmp
        val result = Tasks.await(ocr.process(InputImage.fromBitmap(bmp, 0)), 20, TimeUnit.SECONDS)
        val lines = ArrayList<Line>()
        for (b in result.textBlocks) for (l in b.lines) l.boundingBox?.let { lines.add(Line(l.text, it)) }
        brain.tick(lines, capW, capH)
    }

    // ---- Hands: what the Brain can do

    private fun toReal(x: Float, y: Float) = Pair(x * realW / capW, y * realH / capH)

    override fun tap(x: Float, y: Float) {
        val (rx, ry) = toReal(x, y)
        TapService.instance?.tap(rx, ry)
    }

    override fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val (a, b) = toReal(x1, y1); val (c, d) = toReal(x2, y2)
        TapService.instance?.swipe(a, b, c, d, ms)
    }

    override fun openFortnite(): Boolean = TapService.instance?.openFortnite() ?: false

    override fun log(s: String) = addLog(s)

    override fun status(s: String) {
        if (s == statusText) return
        statusText = s
        try { getSystemService(NotificationManager::class.java).notify(1, buildNote(s)) } catch (_: Exception) { }
    }

    override fun alert(text: String, withShot: Boolean) {
        log(text.replace("*", ""))
        val shot = if (withShot) lastFrame?.let { it.copy(it.config ?: Bitmap.Config.ARGB_8888, false) } else null
        Discord.send(prefs.webhook, "**${phoneName()}**: $text", shot)
    }

    override fun stop(reason: String) {
        if (!running && projection == null) { stopSelf(); return }
        running = false
        log("Stopped: $reason")
        statusText = "Stopped: $reason"
        if (::prefs.isInitialized) Discord.send(prefs.webhook, "⏹️ **${phoneName()}**: stopped ($reason)")
        try { display?.release() } catch (_: Exception) { }
        try { reader?.close() } catch (_: Exception) { }
        try { projection?.stop() } catch (_: Exception) { }
        projection = null
        try { if (wake?.isHeld == true) wake?.release() } catch (_: Exception) { }
        thread?.quitSafely()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (running) stop("app closed")
        super.onDestroy()
    }
}

fun startLoop(ctx: Context, code: Int, data: Intent) {
    ctx.startForegroundService(Intent(ctx, LoopService::class.java)
        .putExtra(LoopService.EXTRA_CODE, code).putExtra(LoopService.EXTRA_DATA, data))
}

fun stopLoop(ctx: Context) {
    ctx.startService(Intent(ctx, LoopService::class.java).setAction(LoopService.ACTION_STOP))
}
