package com.example.qrpush

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("qr_push_cfg", MODE_PRIVATE)

        val etIp = EditText(this).apply {
            hint = "IP máy chủ (vd: 192.168.95.198)"
            setText(prefs.getString("ip", "192.168.95.198"))
        }
        val etPort = EditText(this).apply {
            hint = "Port (vd: 8765)"
            setText(prefs.getString("port", "8765"))
        }
        val etPath = EditText(this).apply {
            hint = "Path (vd: /push)"
            setText(prefs.getString("path", "/push"))
        }
        val etKey = EditText(this).apply {
            hint = "Tên trường JSON (vd: raw_qr)"
            setText(prefs.getString("json_key", "raw_qr"))
        }

        val btnSave = Button(this).apply {
            text = "Lưu cấu hình"
            setOnClickListener {
                val ip = etIp.text.toString().trim()
                val port = etPort.text.toString().trim()
                val rawPath = etPath.text.toString().trim()
                val path = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
                val key = etKey.text.toString().trim().ifEmpty { "raw_qr" }

                if (ip.isEmpty() || port.isEmpty()) {
                    Toast.makeText(context, "IP và Port không được để trống", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                prefs.edit()
                    .putString("ip", ip)
                    .putString("port", port)
                    .putString("path", path)
                    .putString("json_key", key)
                    .apply()

                Toast.makeText(context, "Đã lưu: http://$ip:$port$path", Toast.LENGTH_SHORT).show()
            }
        }

        val btnTest = Button(this).apply {
            text = "Gửi thử gói test"
            setOnClickListener {
                btnSave.performClick()
                val ip = prefs.getString("ip", "192.168.95.198") ?: "192.168.95.198"
                val port = prefs.getString("port", "8765") ?: "8765"
                val path = prefs.getString("path", "/push") ?: "/push"
                val key = prefs.getString("json_key", "raw_qr") ?: "raw_qr"

                sendJsonPost("http://$ip:$port$path", key, "TEST_QR_PAYLOAD")
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            addView(etIp)
            addView(etPort)
            addView(etPath)
            addView(etKey)
            addView(btnSave)
            addView(btnTest)
        }

        setContentView(ScrollView(this).apply { addView(layout) })
    }

    private fun sendJsonPost(endpoint: String, key: String, value: String) {
        executor.execute {
            try {
                val escaped = value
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
                    Toast.makeText(this, "HTTP $code -> $endpoint", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Lỗi: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
