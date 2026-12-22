package com.stayfinder.khamgaon

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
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
    private var pendingPhotoUri: Uri? = null
    private var pendingResult: MethodChannel.Result? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "openCamera" -> {
                        if (pendingResult != null) {
                            result.error("BUSY", "Camera is already opening.", null)
                            return@setMethodCallHandler
                        }
                        pendingResult = result
                        checkPermissionAndOpenCamera()
                    }
                    else -> result.notImplemented()
                }
            }
    }

    private fun checkPermissionAndOpenCamera() {
        try {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

            if (granted) {
                launchCameraIntent()
            } else {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.CAMERA),
                    reqCameraPermission
                )
            }
        } catch (e: Exception) {
            sendError("PERMISSION_ERROR", "${e.javaClass.simpleName}: ${e.message}")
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
                launchCameraIntent()
            } else {
                sendError("PERMISSION_DENIED", "Camera permission was denied by user.")
            }
        }
    }

    private fun launchCameraIntent() {
        try {
            val imagesDir = File(cacheDir, "images").apply { mkdirs() }
            val photoFile = File.createTempFile("stayfinder_", ".jpg", imagesDir)
            val authority = "$packageName.fileprovider"
            val photoUri = FileProvider.getUriForFile(this, authority, photoFile)

            val captureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            if (captureIntent.resolveActivity(packageManager) == null) {
                sendError("NO_CAMERA_APP", "No camera app found to handle IMAGE_CAPTURE.")
                return
            }

            pendingPhotoFile = photoFile
            pendingPhotoUri = photoUri
            startActivityForResult(captureIntent, reqCaptureImage)
        } catch (e: Exception) {
            sendError("CAMERA_LAUNCH_ERROR", "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqCaptureImage) return

        val result = pendingResult
        val file = pendingPhotoFile
        clearPending()

        if (result == null) return

        if (resultCode == Activity.RESULT_OK && file != null && file.exists()) {
            result.success(file.absolutePath)
        } else {
            result.error("CAMERA_CANCELLED", "Photo capture cancelled or failed.", null)
        }
    }

    private fun sendError(code: String, message: String) {
        val result = pendingResult
        clearPending()
        result?.error(code, message, null)
    }

    private fun clearPending() {
        pendingResult = null
        pendingPhotoFile = null
        pendingPhotoUri = null
    }
}
