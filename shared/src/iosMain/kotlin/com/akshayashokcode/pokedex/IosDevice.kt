@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.akshayashokcode.pokedex

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.akshayashokcode.pokedex.domain.Pcm
import com.akshayashokcode.pokedex.vorbis.vorbis_decode
import com.akshayashokcode.pokedex.vorbis.vorbis_free
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.ShortVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.AVFAudio.AVAudioFile
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSTimeZone
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.localTimeZone
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToURL
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAssetCreationRequest
import platform.Photos.PHAssetResourceTypePhoto
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume
import kotlin.math.floor

class IosDevice : Device {
    private var player: AVAudioPlayer? = null

    override fun decode(audio: ByteArray): Pcm =
        if (audio.size > 4 && audio.decodeToString(0, 4) == "OggS") decodeVorbis(audio) else decodeFile(audio)

    private fun decodeVorbis(audio: ByteArray): Pcm = memScoped {
        val channels = alloc<IntVar>()
        val rate = alloc<IntVar>()
        val output = alloc<CPointerVar<ShortVar>>()
        val frames = audio.usePinned {
            vorbis_decode(it.addressOf(0), audio.size, channels.ptr, rate.ptr, output.ptr)
        }
        val samples = output.value
        check(frames > 0 && samples != null) { "Not a Vorbis sound" }
        val interleaved = ShortArray(frames * channels.value) { samples[it] }
        vorbis_free(samples)
        Pcm.mono(rate.value, channels.value, interleaved)
    }

    /** Apple's decoder, for MP3. It only reads files, and goes by their extension. */
    private fun decodeFile(audio: ByteArray): Pcm {
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + NSUUID().UUIDString + ".mp3")
        try {
            check(audio.toNSData().writeToURL(url, atomically = true)) { "Couldn't write the sound" }
            val file = AVAudioFile(forReading = url, error = null)
            val buffer = AVAudioPCMBuffer(pCMFormat = file.processingFormat, frameCapacity = file.length.convert())
            check(file.readIntoBuffer(buffer, null)) { "Couldn't read the sound" }
            val channels = file.processingFormat.channelCount.toInt()
            val data = buffer.floatChannelData ?: error("No samples")
            return Pcm(
                file.processingFormat.sampleRate.toInt(),
                ShortArray(buffer.frameLength.toInt()) { frame ->
                    var sum = 0f
                    for (c in 0 until channels) sum += data[c]!![frame]
                    (sum / channels * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                },
            )
        } finally {
            NSFileManager.defaultManager.removeItemAtURL(url, null)
        }
    }

    override fun play(sound: Pcm) {
        val data = sound.toWav().toNSData()
        dispatch_async(dispatch_get_main_queue()) {
            // Ambient: mixes with music, and stays quiet when the ringer switch is off.
            AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, null)
            player?.stop()
            player = AVAudioPlayer(data = data, error = null).also { it.play() }
        }
    }

    override fun stopSound() {
        dispatch_async(dispatch_get_main_queue()) {
            player?.stop()
            player = null
        }
    }

    private val impact by lazy { UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium) }

    override fun pulse(strength: Float) {
        dispatch_async(dispatch_get_main_queue()) { impact.impactOccurredWithIntensity(strength.toDouble()) }
    }

    override val gravity: Flow<Offset> = callbackFlow {
        val motion = CMMotionManager()
        if (motion.deviceMotionAvailable) {
            motion.deviceMotionUpdateInterval = 1.0 / 60
            motion.startDeviceMotionUpdatesToQueue(NSOperationQueue.mainQueue) { update, _ ->
                update?.gravity?.useContents { trySend(Offset(x.toFloat(), y.toFloat())) }
            }
        }
        awaitClose { motion.stopDeviceMotionUpdates() }
    }

    override val reduceMotion: Boolean get() = UIAccessibilityIsReduceMotionEnabled()

    override fun today(): Long {
        val now = NSDate()
        return floor((now.timeIntervalSince1970 + NSTimeZone.localTimeZone.secondsFromGMTForDate(now)) / 86_400).toLong()
    }

    override suspend fun savePhoto(photo: ImageBitmap): Boolean {
        val jpeg = Image.makeFromBitmap(photo.asSkiaBitmap()).encodeToData(EncodedImageFormat.JPEG, 92)?.bytes ?: return false
        val data = jpeg.toNSData()
        val status = suspendCancellableCoroutine { next ->
            PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelAddOnly) { next.resume(it) }
        }
        if (status != PHAuthorizationStatusAuthorized && status != PHAuthorizationStatusLimited) return false
        return suspendCancellableCoroutine { next ->
            PHPhotoLibrary.sharedPhotoLibrary().performChanges({
                PHAssetCreationRequest.creationRequestForAsset().addResourceWithType(PHAssetResourceTypePhoto, data, null)
            }) { saved, _ -> next.resume(saved) }
        }
    }
}

fun ByteArray.toNSData(): NSData = memScoped {
    if (isEmpty()) NSData() else NSData.create(bytes = allocArrayOf(this@toNSData), length = size.convert())
}
