package com.stayfinder.khamgaon

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.File

class MainActivity : FlutterActivity() {

    private val channelName = "com.stayfinder.khamgaon/camera"
    private val reqCameraPermission = 1001
    private val reqCaptureImage = 1002

    private var pendingPhotoFile: File? = null
    private var pendingResult: MethodChannel.Result? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                if (call.method == "openCamera") {
                    if (pendingResult != null) {
                        result.error("BUSY", "Camera already opening", null)
                        return@setMethodCallHandler
                    }
                    pendingResult = result
                    startCameraFlow()
                } else {
                    result.notImplemented()
                }
            }
    }

    private fun startCameraFlow() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val granted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    ActivityCompat.requestPermissions(
                        this,
                        arrayOf(Manifest.permission.CAMERA),
                        reqCameraPermission
                    )
                    return
                }
            }
            openSystemCamera()
        } catch (e: Throwable) {
            finishWithError("PERM_ERR", e.message ?: "Permission check failed")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == reqCameraPermission) {
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (granted) {
                openSystemCamera()
            } else {
                finishWithError("DENIED", "Camera permission denied")
            }
        }
    }

    private fun openSystemCamera() {
        try {
            val imagesDir = File(cacheDir, "images")
            if (!imagesDir.exists()) imagesDir.mkdirs()

            val photoFile = File(imagesDir, "stayfinder_${System.currentTimeMillis()}.jpg")
            val authority = "$packageName.fileprovider"
            val photoUri: Uri = FileProvider.getUriForFile(this, authority, photoFile)

            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            pendingPhotoFile = photoFile

            val resInfoList = packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            for (resolveInfo in resInfoList) {
                val pkg = resolveInfo.activityInfo.packageName
                grantUriPermission(
                    pkg,
                    photoUri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            startActivityForResult(intent, reqCaptureImage)
        } catch (e: Throwable) {
            finishWithError("LAUNCH_ERR", "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqCaptureImage) return

        val file = pendingPhotoFile
        val result = pendingResult
        pendingPhotoFile = null
        pendingResult = null

        if (result == null) return

        try {
            if (resultCode == Activity.RESULT_OK && file != null && file.exists() && file.length() > 0L) {
                result.success(file.absolutePath)
            } else if (resultCode == Activity.RESULT_OK && data?.extras?.get("data") != null) {
                val bmp = data.extras?.get("data") as android.graphics.Bitmap
                val fallbackFile = File(cacheDir, "images/thumb_${System.currentTimeMillis()}.jpg")
                fallbackFile.parentFile?.mkdirs()
                fallbackFile.outputStream().use { out ->
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                }
                result.success(fallbackFile.absolutePath)
            } else {
                result.error("CANCELLED", "Capture cancelled or empty image", null)
            }
        } catch (e: Throwable) {
            result.error("SAVE_ERR", "${e.javaClass.simpleName}: ${e.message}", null)
        }
    }

    private fun finishWithError(code: String, message: String) {
        val r = pendingResult
        pendingPhotoFile = null
        pendingResult = null
        r?.error(code, message, null)
    }
}
