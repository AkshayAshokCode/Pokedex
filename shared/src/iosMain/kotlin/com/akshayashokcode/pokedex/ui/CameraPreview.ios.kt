@file:OptIn(ExperimentalForeignApi::class)

package com.akshayashokcode.pokedex.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.viewinterop.UIKitView
import coil3.toBitmap
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDevicePositionFront
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCaptureInput
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureVideoOrientationLandscapeLeft
import platform.AVFoundation.AVCaptureVideoOrientationLandscapeRight
import platform.AVFoundation.AVCaptureVideoOrientationPortrait
import platform.AVFoundation.AVCaptureVideoOrientationPortraitUpsideDown
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.defaultDeviceWithDeviceType
import platform.AVFoundation.fileDataRepresentation
import platform.AVFoundation.position
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.QuartzCore.CATransaction
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationPortraitUpsideDown
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.coroutines.resume

@Composable
actual fun CameraPreview(state: CameraState, modifier: Modifier) {
    val camera = remember { IosCamera() }
    LaunchedEffect(state.front) {
        val allowed = suspendCancellableCoroutine { next ->
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { next.resume(it) }
        }
        if (!allowed || !camera.use(state.front)) {
            state.available = false
            return@LaunchedEffect
        }
        state.takePhoto = camera::takePhoto
        state.available = true
        try {
            // Starting the camera blocks for a moment, so keep it off the main thread.
            withContext(Dispatchers.IO) { camera.session.startRunning() }
            awaitCancellation()
        } finally {
            state.takePhoto = null
            camera.session.stopRunning()
        }
    }
    UIKitView(factory = { PreviewView(camera) }, modifier = modifier)
}

private class IosCamera {
    val session = AVCaptureSession()
    private val output = AVCapturePhotoOutput()

    /** Held while a photo is being taken, because the camera itself doesn't. */
    private var receiver: PhotoReceiver? = null

    /** False when there is no such camera, as in the simulator. */
    fun use(front: Boolean): Boolean {
        val side = if (front) AVCaptureDevicePositionFront else AVCaptureDevicePositionBack
        val device = AVCaptureDevice.defaultDeviceWithDeviceType(AVCaptureDeviceTypeBuiltInWideAngleCamera, AVMediaTypeVideo, side)
            ?: return false
        val input = AVCaptureDeviceInput.deviceInputWithDevice(device, null) ?: return false
        session.beginConfiguration()
        session.sessionPreset = AVCaptureSessionPresetPhoto
        session.inputs.forEach { session.removeInput(it as AVCaptureInput) }
        if (session.canAddInput(input)) session.addInput(input)
        if (session.outputs.isEmpty() && session.canAddOutput(output)) session.addOutput(output)
        session.commitConfiguration()
        return true
    }

    suspend fun takePhoto(): ImageBitmap? {
        val connection = output.connectionWithMediaType(AVMediaTypeVideo) ?: return null
        orient(connection)
        val data = suspendCancellableCoroutine { next ->
            val new = PhotoReceiver { next.resume(it) }
            receiver = new
            output.capturePhotoWithSettings(AVCapturePhotoSettings.photoSettings(), new)
        }
        receiver = null
        return data?.let { withContext(Dispatchers.Default) { upright(it) } }
    }

    private var orientation = AVCaptureVideoOrientationPortrait

    fun orient(connection: AVCaptureConnection?, view: UIView? = null) {
        if (view != null) {
            orientation = when (view.window?.windowScene?.interfaceOrientation) {
                UIInterfaceOrientationLandscapeLeft -> AVCaptureVideoOrientationLandscapeLeft
                UIInterfaceOrientationLandscapeRight -> AVCaptureVideoOrientationLandscapeRight
                UIInterfaceOrientationPortraitUpsideDown -> AVCaptureVideoOrientationPortraitUpsideDown
                else -> AVCaptureVideoOrientationPortrait
            }
        }
        if (connection == null) return
        if (connection.supportsVideoOrientation) connection.videoOrientation = orientation
        // Selfies are saved the way the preview showed them.
        val front = (session.inputs.firstOrNull() as? AVCaptureDeviceInput)?.device?.position == AVCaptureDevicePositionFront
        if (connection.supportsVideoMirroring) {
            connection.automaticallyAdjustsVideoMirroring = false
            connection.videoMirrored = front
        }
    }

    /** Applies the photo's rotation, turns HEIC into something Compose can read, and keeps it a sensible size. */
    private fun upright(data: NSData): ImageBitmap? {
        val photo = UIImage(data = data)
        val (width, height) = photo.size.useContents { width to height }
        if (width == 0.0 || height == 0.0) return null
        val scale = minOf(1.0, 3000 / maxOf(width, height))
        val format = UIGraphicsImageRendererFormat().apply { this.scale = 1.0 }
        val renderer = UIGraphicsImageRenderer(size = CGSizeMake(width * scale, height * scale), format = format)
        val drawn = renderer.imageWithActions { photo.drawInRect(CGRectMake(0.0, 0.0, width * scale, height * scale)) }
        return UIImageJPEGRepresentation(drawn, 0.95)?.let { Image.makeFromEncoded(it.toByteArray()).toComposeImageBitmap() }
    }
}

private class PhotoReceiver(private val onPhoto: (NSData?) -> Unit) : NSObject(), AVCapturePhotoCaptureDelegateProtocol {
    override fun captureOutput(output: AVCapturePhotoOutput, didFinishProcessingPhoto: AVCapturePhoto, error: NSError?) {
        onPhoto(if (error == null) didFinishProcessingPhoto.fileDataRepresentation() else null)
    }
}

private class PreviewView(private val camera: IosCamera) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private val preview = AVCaptureVideoPreviewLayer(session = camera.session).apply {
        videoGravity = AVLayerVideoGravityResizeAspectFill
    }

    init {
        layer.addSublayer(preview)
        setUserInteractionEnabled(false)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        preview.setFrame(bounds)
        CATransaction.commit()
        camera.orient(preview.connection, this)
    }
}

private fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { bytes ->
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
}

actual fun coil3.Image.toDrawableBitmap(): ImageBitmap = toBitmap().asComposeImageBitmap()
