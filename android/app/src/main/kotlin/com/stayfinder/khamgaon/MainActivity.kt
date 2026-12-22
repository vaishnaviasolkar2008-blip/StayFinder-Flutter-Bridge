package com.stayfinder.khamgaon

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.io.FileOutputStream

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
                    checkAndRequestCamera()
                } else {
                    result.notImplemented()
                }
            }
    }

    private fun checkAndRequestCamera() {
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
            launchCamera()
        } catch (e: Throwable) {
            finishError("PERM_ERR", "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == reqCameraPermission) {
            val ok = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (ok) launchCamera() else finishError("DENIED", "Camera permission denied")
        }
    }

    private fun launchCamera() {
        try {
            val dir = File(cacheDir, "images").apply { mkdirs() }
            val photoFile = File(dir, "stayfinder_${System.currentTimeMillis()}.jpg")
            val authority = "$packageName.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(this, authority, photoFile)

            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            pendingPhotoFile = photoFile

            val targets = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (info in targets) {
                grantUriPermission(
                    info.activityInfo.packageName,
                    uri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            startActivityForResult(intent, reqCaptureImage)
        } catch (e: Throwable) {
            finishError("LAUNCH_ERR", "${e.javaClass.simpleName}: ${e.message}")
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

        if (resultCode != Activity.RESULT_OK) {
            result.error("CANCELLED", "Camera cancelled (code=$resultCode)", null)
            return
        }

        try {
            if (file != null && file.exists() && file.length() > 0L) {
                saveToGalleryIfPossible(file)
                result.success(file.absolutePath)
                return
            }

            @Suppress("DEPRECATION")
            val bmp = data?.extras?.get("data") as? Bitmap
            if (bmp != null) {
                val outFile = File(cacheDir, "images/thumb_${System.currentTimeMillis()}.jpg")
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                saveToGalleryIfPossible(outFile)
                result.success(outFile.absolutePath)
                return
            }

            result.error("EMPTY_PHOTO", "No image file or thumbnail returned", null)
        } catch (e: Throwable) {
            result.error("SAVE_ERR", "${e.javaClass.simpleName}: ${e.message}", null)
        }
    }

    private fun saveToGalleryIfPossible(file: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/StayFinder")
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun finishError(code: String, message: String) {
        val r = pendingResult
        pendingPhotoFile = null
        pendingResult = null
        r?.error(code, message, null)
    }
}
