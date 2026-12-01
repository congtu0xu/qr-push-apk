package com.example.qrpush

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class SharePushActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = if (intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else {
            null
        }

        if (sharedText.isNullOrBlank()) {
            Toast.makeText(this, "Không có dữ liệu văn bản để đẩy", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val prefs = getSharedPreferences("qr_push_cfg", MODE_PRIVATE)
        val ip = prefs.getString("ip", "192.168.95.198") ?: "192.168.95.198"
        val port = prefs.getString("port", "8765") ?: "8765"
        val rawPath = prefs.getString("path", "/push") ?: "/push"
        val path = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
        val key = prefs.getString("json_key", "raw_qr") ?: "raw_qr"
        val endpoint = "http://$ip:$port$path"

        executor.execute {
            try {
                val escaped = sharedText
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                val body = """{"$key":"$escaped"}"""

                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5000
                    readTimeout = 5000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }

                conn.outputStream.use { os ->
                    os.write(body.toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode
                conn.disconnect()

                runOnUiThread {
                    Toast.makeText(this, "Đã đẩy (HTTP $code)", Toast.LENGTH_SHORT).show()
                    finish()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Đẩy lỗi: ${e.message}", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
