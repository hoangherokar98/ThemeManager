package com.example.thememanager

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private val overlayPackage = "com.mytheme.overlay.settings"
    private val overlayFileName = "settings_overlay.apk"
    private val shizukuCode = 1001

    private lateinit var tvStatus: TextView
    private lateinit var btnApply: Button
    private lateinit var btnDisable: Button
    private lateinit var btnUninstall: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        btnApply = findViewById(R.id.btnApply)
        btnDisable = findViewById(R.id.btnDisable)
        btnUninstall = findViewById(R.id.btnUninstall)

        checkShizuku()

        btnApply.setOnClickListener {
            if (hasShizukuPermission()) {
                applyTheme()
            } else {
                requestShizuku()
            }
        }

        btnDisable.setOnClickListener {
            if (hasShizukuPermission()) {
                Thread {
                    runShell("cmd overlay disable $overlayPackage")
                    runOnUiThread {
                        Toast.makeText(this, "Đã tắt Overlay!", Toast.LENGTH_SHORT).show()
                    }
                }.start()
            }
        }

        btnUninstall.setOnClickListener {
            if (hasShizukuPermission()) {
                Thread {
                    runShell("cmd overlay disable $overlayPackage")
                    runShell("pm uninstall $overlayPackage")
                    runOnUiThread {
                        Toast.makeText(this, "Đã gỡ cài đặt hoàn toàn!", Toast.LENGTH_SHORT).show()
                    }
                }.start()
            }
        }
    }

    private fun checkShizuku(): Boolean {
        return try {
            if (!Shizuku.pingBinder()) {
                tvStatus.text = "Shizuku chưa chạy! Hãy mở Shizuku và start service."
                false
            } else if (hasShizukuPermission()) {
                tvStatus.text = "Trạng thái: Shizuku đã sẵn sàng"
                true
            } else {
                tvStatus.text = "Trạng thái: Chưa cấp quyền Shizuku"
                false
            }
        } catch (e: Exception) {
            tvStatus.text = "Lỗi Shizuku: ${e.message}"
            false
        }
    }

    private fun hasShizukuPermission(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    private fun requestShizuku() {
        try {
            if (Shizuku.pingBinder()) {
                Shizuku.requestPermission(shizukuCode)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Không thể yêu cầu quyền: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyTheme() {
        val apkFile = copyAssetToFile(this, overlayFileName)
        if (apkFile == null || !apkFile.exists()) {
            Toast.makeText(this, "Không tìm thấy file overlay trong assets!", Toast.LENGTH_SHORT).show()
            return
        }

        tvStatus.text = "Đang cài đặt và áp dụng..."

        Thread {
            runShell("pm install -r ${apkFile.absolutePath}")
            runShell("cmd overlay enable --user 0 $overlayPackage")

            runOnUiThread {
                tvStatus.text = "Trạng thái: Đã kích hoạt Overlay thành công!"
                Toast.makeText(this, "Hoàn tất! Mở Cài đặt máy để kiểm tra.", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun runShell(cmd: String): String {
        return try {
            // Dùng reflection gọi phương thức newProcess của Shizuku để tránh giới hạn visibility của trình biên dịch Kotlin
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process

            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val output = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.append(line).append("\n")
            }
            process.waitFor()
            output.toString()
        } catch (e: Exception) {
            e.printStackTrace()
            "Error: ${e.message}"
        }
    }

    private fun copyAssetToFile(context: Context, filename: String): File? {
        val outFile = File(context.cacheDir, filename)
        return try {
            context.assets.open(filename).use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            outFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
