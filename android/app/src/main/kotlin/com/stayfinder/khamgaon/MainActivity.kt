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
    private var pendingResult: MethodChannel.Result? = null

    private val requestCameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                launchSystemCameraInternal()
            } else {
                pendingResult?.success(null)
                pendingResult = null
            }
        }

    private val takePictureLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val outPath = if (success) pendingPhotoFile?.absolutePath else null
            pendingResult?.success(outPath)
            pendingResult = null
            pendingPhotoFile = null
        }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                if (call.method == "openCamera") {
                    pendingResult = result
                    val perm = Manifest.permission.CAMERA
                    if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED) {
                        launchSystemCameraInternal()
                    } else {
                        requestCameraPermissionLauncher.launch(perm)
                    }
                } else {
                    result.notImplemented()
                }
            }
    }

    private fun launchSystemCameraInternal() {
        val dir = File(cacheDir, "stayfinder_camera").apply { mkdirs() }
        val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        pendingPhotoFile = photoFile

        val authority = "${packageName}.fileprovider"
        val uri: Uri = FileProvider.getUriForFile(this, authority, photoFile)

        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        takePictureLauncher.launch(uri)
    }
}
