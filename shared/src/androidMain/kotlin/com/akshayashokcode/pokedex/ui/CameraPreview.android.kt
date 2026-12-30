package com.akshayashokcode.pokedex.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.Image
import coil3.toBitmap
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

@Composable
actual fun CameraPreview(state: CameraState, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        if (!it) state.available = false
    }
    LaunchedEffect(Unit) { if (!allowed) ask.launch(Manifest.permission.CAMERA) }
    if (!allowed) return

    val view = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    LaunchedEffect(state.front) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        try {
            val capture = ImageCapture.Builder().build()
            val preview = Preview.Builder().build().apply { surfaceProvider = view.surfaceProvider }
            val side = if (state.front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            provider.bindToLifecycle(owner, side, preview, capture)
            state.takePhoto = {
                suspendCancellableCoroutine { next ->
                    capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) = next.resume(image.use { it.upright(state.front) })
                        override fun onError(exception: ImageCaptureException) = next.resume(null)
                    })
                }
            }
            state.available = true
            awaitCancellation()
        } catch (e: IllegalArgumentException) {
            state.available = false // No camera on this side.
        } finally {
            state.takePhoto = null
            provider.unbindAll()
        }
    }
    AndroidView({ view }, modifier)
}

private fun ImageProxy.upright(mirrored: Boolean): ImageBitmap {
    val bitmap = toBitmap()
    val turn = Matrix().apply {
        postRotate(imageInfo.rotationDegrees.toFloat())
        if (mirrored) postScale(-1f, 1f) // As the preview showed it.
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, turn, true).asImageBitmap()
}

/** Coil keeps pictures in graphics memory, which an ordinary canvas can't read. */
actual fun Image.toDrawableBitmap(): ImageBitmap =
    toBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }.asImageBitmap()
