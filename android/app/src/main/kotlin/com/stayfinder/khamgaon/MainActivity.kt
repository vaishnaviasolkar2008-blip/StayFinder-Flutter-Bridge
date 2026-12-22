package com.stayfinder.khamgaon

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.File

class MainActivity : FlutterFragmentActivity() {

    private val channelName = "com.stayfinder.khamgaon/camera"
    private var pendingPhotoFile: File? = null
    private var pendingPhotoUri: Uri? = null
    private var pendingResult: MethodChannel.Result? = null

    private val requestCameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                launchCameraIntent()
            } else {
                pendingResult?.error(
                    "PERMISSION_DENIED",
                    "Camera permission was denied by user.",
                    null
                )
                clearPending()
            }
        }

    private val takePictureLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val result = pendingResult
            val file = pendingPhotoFile
            clearPending()

            if (result == null) return@registerForActivityResult
            if (success && file != null && file.exists()) {
                result.success(file.absolutePath)
            } else {
                result.error(
                    "CAMERA_CANCELLED",
                    "Photo capture cancelled or failed.",
                    null
                )
            }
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
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        } catch (e: Exception) {
            pendingResult?.error(
                "PERMISSION_ERROR",
                "${e.javaClass.simpleName}: ${e.message}",
                null
            )
            clearPending()
        }
    }

    private fun launchCameraIntent() {
        try {
            val imagesDir = File(cacheDir, "images").apply { mkdirs() }
            val photoFile = File.createTempFile("stayfinder_", ".jpg", imagesDir)
            val authority = "$packageName.fileprovider"
            val photoUri = FileProvider.getUriForFile(this, authority, photoFile)

            val captureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            if (captureIntent.resolveActivity(packageManager) == null) {
                pendingResult?.error(
                    "NO_CAMERA_APP",
                    "No camera app found to handle IMAGE_CAPTURE.",
                    null
                )
                clearPending()
                return
            }

            pendingPhotoFile = photoFile
            pendingPhotoUri = photoUri
            takePictureLauncher.launch(photoUri)
        } catch (e: Exception) {
            pendingResult?.error(
                "CAMERA_LAUNCH_ERROR",
                "${e.javaClass.simpleName}: ${e.message}",
                null
            )
            clearPending()
        }
    }

    private fun clearPending() {
        pendingResult = null
        pendingPhotoFile = null
        pendingPhotoUri = null
    }
}
