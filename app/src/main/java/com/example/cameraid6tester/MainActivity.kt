package com.example.cameraid6tester

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var manager: CameraManager
    private lateinit var report: TextView
    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private val lines = StringBuilder()
    private val requestedId = "6"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manager = getSystemService(CAMERA_SERVICE) as CameraManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF101820.toInt())
        }
        val title = TextView(this).apply {
            text = "CAMERA ID 6 TESTER"
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
        }
        val desc = TextView(this).apply {
            text = "Tes akses logical camera, physical camera IDs, dan EIS. Jalankan saat aplikasi kamera lain ditutup."
            textSize = 14f
            setTextColor(0xFFD6E0E8.toInt())
            setPadding(0, 12, 0, 16)
        }
        val scan = Button(this).apply {
            text = "PERIKSA CAMERA & EIS"
            setOnClickListener { checkPermissionThenScan() }
        }
        val open = Button(this).apply {
            text = "UJI OPEN CAMERA ID 6"
            setOnClickListener { checkPermissionThenOpen() }
        }
        report = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 18, 0, 18)
            typeface = android.graphics.Typeface.MONOSPACE
            text = "Tekan PERIKSA CAMERA & EIS."
        }
        val scroll = ScrollView(this).apply { addView(report) }
        root.addView(title)
        root.addView(desc)
        root.addView(scan)
        root.addView(open)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        cameraThread = HandlerThread("CameraId6Test").also { it.start() }
        cameraHandler = Handler(cameraThread!!.looper)
    }

    private fun append(s: String) {
        runOnUiThread {
            report.append(s + "\n")
        }
    }

    private fun checkPermissionThenScan() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 10)
        } else scan()
    }

    private fun checkPermissionThenOpen() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 11)
        } else openLogicalId6()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (requestCode == 10) scan()
            if (requestCode == 11) openLogicalId6()
        } else append("IZIN KAMERA DITOLAK.")
    }

    private fun scan() {
        report.text = ""
        append("=== INFO PERANGKAT ===")
        append("Model: ${android.os.Build.MODEL}")
        append("Android: ${android.os.Build.VERSION.RELEASE} / API ${android.os.Build.VERSION.SDK_INT}")
        try {
            val ids = manager.cameraIdList
            append("CameraManager.cameraIdList = ${ids.joinToString()}")
            append("")
            ids.forEach { id ->
                append("--- CAMERA ID $id ---")
                inspectCharacteristics(id)
            }
            append("")
            append("--- UJI KARAKTERISTIK ID $requestedId ---")
            inspectCharacteristics(requestedId)
        } catch (e: Exception) {
            append("SCAN ERROR: ${e.javaClass.simpleName}: ${e.message}")
        }
        append("")
        append("Catatan: daftar cameraIdList berisi kamera yang dapat dibuka langsung. Physical camera anggota logical camera tidak selalu muncul di daftar.")
    }

    private fun inspectCharacteristics(id: String) {
        try {
            val c = manager.getCameraCharacteristics(id)
            val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
                CameraCharacteristics.LENS_FACING_BACK -> "BACK"
                CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
                CameraCharacteristics.LENS_FACING_EXTERNAL -> "EXTERNAL"
                else -> "UNKNOWN/NULL"
            }
            val focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            val caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
            val logical = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA)
            val physical = try { c.physicalCameraIds.joinToString().ifEmpty { "(kosong)" } }
                            catch (e: Exception) { "ERROR: ${e.message}" }
            val eis = c.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
            val eisText = when {
                eis == null -> "tidak dilaporkan"
                eis.contains(CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON) -> "ON didukung (1); daftar=${eis.joinToString()}"
                else -> "ON tidak tercantum; daftar=${eis.joinToString()}"
            }
            append("Facing: $facing")
            append("Focal length: ${focal?.joinToString() ?: "n/a"}")
            append("Logical multi-camera: $logical")
            append("Physical IDs: $physical")
            append("EIS: $eisText")
            append("Capabilities: ${caps.joinToString()}")
        } catch (e: Exception) {
            append("GAGAL membaca ID $id: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    
private fun openLogicalId6() {
    append("")
    append("=== MENCOBA OPEN CAMERA ID 6 ===")

    try {
        manager.openCamera(
            requestedId,
            object : CameraDevice.StateCallback() {

                override fun onOpened(camera: CameraDevice) {
                    append("OPEN BERHASIL: Camera ID ${camera.id}")
                    append("Ini membuktikan ID 6 bisa dibuka oleh aplikasi ini.")
                    camera.close()
                }

                override fun onDisconnected(camera: CameraDevice) {
                    append("DISCONNECTED: ${camera.id}")
                    camera.close()
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    append("OPEN ERROR callback: id=${camera.id}, error=$error")
                    camera.close()
                }
            },
            cameraHandler!!
        )

        append("Permintaan openCamera(ID 6) dikirim. Tunggu hasil callback.")

    } catch (e: Exception) {
        append("OPEN GAGAL: ${e.javaClass.simpleName}: ${e.message}")
        append("Jika ID 6 tidak ada di cameraIdList, Camera2 publik biasanya menolak ID tersebut.")
    }
}


    override fun onDestroy() {
        super.onDestroy()
        cameraThread?.quitSafely()
        cameraThread = null
        cameraHandler = null
    }
}
