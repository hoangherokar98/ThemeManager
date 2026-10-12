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

    private val OVERLAY_PACKAGE = "com.mytheme.overlay.settings"
    private val OVERLAY_FILE_NAME = "settings_overlay.apk"
    private val SHIZUKU_CODE = 1001

    private lateinit var tvStatus: TextView
    private lateinit var btnApply: Button
    private lateinit var btnDisable: Button
    private lateinit var btnUninstall: Button

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode: Int, grantResult: Int ->
        if (requestCode == SHIZUKU_CODE) {
            runOnUiThread {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    tvStatus.text = "Trạng thái Shizuku: Đã cấp quyền thành công"
                } else {
                    tvStatus.text = "Trạng thái Shizuku: Bị từ chối quyền"
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        btnApply = findViewById(R.id.btnApply)
        btnDisable = findViewById(R.id.btnDisable)
        btnUninstall = findViewById(R.id.btnUninstall)

        try {
            Shizuku.addRequestPermissionResultListener(permissionListener)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        checkShizukuPermission()

        btnApply.setOnClickListener {
            if (checkShizukuPermission()) {
                applyTheme()
            }
        }

        btnDisable.setOnClickListener {
            if (checkShizukuPermission()) {
                Thread {
                    executeCommand("cmd overlay disable $OVERLAY_PACKAGE")
                    runOnUiThread {
                        Toast.makeText(this, "Đã tắt Overlay!", Toast.LENGTH_SHORT).show()
                    }
                }.start()
            }
        }

        btnUninstall.setOnClickListener {
            if (checkShizukuPermission()) {
                Thread {
                    executeCommand("cmd overlay disable $OVERLAY_PACKAGE")
                    executeCommand("pm uninstall $OVERLAY_PACKAGE")
                    runOnUiThread {
                        Toast.makeText(this, "Đã gỡ bỏ Overlay hoàn toàn!", Toast.LENGTH_SHORT).show()
                    }
                }.start()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun checkShizukuPermission(): Boolean {
        return try {
            if (!Shizuku.pingBinder()) {
                tvStatus.text = "Shizuku chưa chạy! Hãy mở Shizuku và start service."
                false
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                tvStatus.text = "Trạng thái Shizuku: Sẵn sàng hoạt động"
                true
            } else {
                Shizuku.requestPermission(SHIZUKU_CODE)
                false
            }
        } catch (e: Exception) {
            tvStatus.text = "Lỗi kết nối Shizuku: ${e.message}"
            false
        }
    }

    private fun applyTheme() {
        val apkFile = copyAssetToInternalStorage(this, OVERLAY_FILE_NAME)
        if (apkFile == null || !apkFile.exists()) {
            Toast.makeText(this, "Chưa có file overlay trong assets!", Toast.LENGTH_SHORT).show()
            return
        }

        tvStatus.text = "Đang cài đặt và áp dụng..."

        Thread {
            executeCommand("pm install -r ${apkFile.absolutePath}")
            executeCommand("cmd overlay enable --user 0 $OVERLAY_PACKAGE")

            runOnUiThread {
                tvStatus.text = "Trạng thái: Đã kích hoạt Overlay thành công!"
                Toast.makeText(this, "Áp dụng thành công! Hãy mở Cài đặt để kiểm tra.", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun executeCommand(cmd: String): String {
        return try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null)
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
            "Lỗi: ${e.message}"
        }
    }

    private fun copyAssetToInternalStorage(context: Context, filename: String): File? {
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
