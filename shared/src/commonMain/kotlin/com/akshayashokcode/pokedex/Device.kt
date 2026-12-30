package com.akshayashokcode.pokedex

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import com.akshayashokcode.pokedex.domain.Pcm
import kotlinx.coroutines.flow.Flow

/** What the shared code needs from the phone itself. */
interface Device {
    /** Decodes compressed audio (Ogg Vorbis or MP3). Throws when it can't. */
    fun decode(audio: ByteArray): Pcm

    /** Starts playing, replacing whatever was playing. */
    fun play(sound: Pcm)

    fun stopSound()

    /** One short tap of vibration, with a strength from 0 to 1. */
    fun pulse(strength: Float)

    /** Gravity across the screen (x to the right, y up), in g. Empty when there is no sensor. */
    val gravity: Flow<Offset>

    /** The user asked the system for less animation. */
    val reduceMotion: Boolean

    /** Days since 1970 by the user's own clock, so "today" changes at their midnight. */
    fun today(): Long

    /** Adds a picture to the photo library, asking for permission if needed. */
    suspend fun savePhoto(photo: ImageBitmap): Boolean
}

val LocalDevice = staticCompositionLocalOf<Device> { error("No device") }
