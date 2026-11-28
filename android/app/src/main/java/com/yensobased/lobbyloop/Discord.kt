package com.yensobased.lobbyloop

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Sends messages (and an optional screenshot) to your own Discord webhook. */
object Discord {
    private val pool = Executors.newSingleThreadExecutor()

    fun send(webhook: String, text: String, shot: Bitmap? = null) {
        if (!webhook.startsWith("https://")) return
        val jpg = shot?.let {
            val out = ByteArrayOutputStream()
            it.compress(Bitmap.CompressFormat.JPEG, 60, out)   // small upload on slow data
            out.toByteArray()
        }
        pool.execute {
            try { post(webhook, text, jpg) } catch (_: Exception) { }
        }
    }

    private fun json(s: String): String = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> {}
            else -> if (c < ' ') append(String.format("\\u%04x", c.code)) else append(c)
        }
        append('"')
    }

    private fun post(webhook: String, text: String, jpg: ByteArray?) {
        val payload = "{\"content\":${json(text.take(1900))},\"username\":\"Lobby Loop (phone)\"}"
        val con = URL(webhook).openConnection() as HttpURLConnection
        con.connectTimeout = 15000; con.readTimeout = 30000
        con.requestMethod = "POST"; con.doOutput = true
        if (jpg == null) {
            con.setRequestProperty("Content-Type", "application/json")
            con.outputStream.use { it.write(payload.toByteArray()) }
        } else {
            val b = "----LobbyLoop" + System.currentTimeMillis()
            con.setRequestProperty("Content-Type", "multipart/form-data; boundary=$b")
            DataOutputStream(con.outputStream).use { o ->
                o.writeBytes("--$b\r\nContent-Disposition: form-data; name=\"payload_json\"\r\nContent-Type: application/json\r\n\r\n")
                o.write(payload.toByteArray()); o.writeBytes("\r\n")
                o.writeBytes("--$b\r\nContent-Disposition: form-data; name=\"files[0]\"; filename=\"screen.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n")
                o.write(jpg); o.writeBytes("\r\n--$b--\r\n")
            }
        }
        con.responseCode
        con.disconnect()
    }
}
