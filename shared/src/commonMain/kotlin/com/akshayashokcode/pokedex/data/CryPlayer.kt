package com.akshayashokcode.pokedex.data

import com.akshayashokcode.pokedex.Device
import com.akshayashokcode.pokedex.domain.Pcm
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import kotlin.time.TimeSource

enum class CryState { Loading, Playing, Failed }

data class Cry(val pokemonId: Int, val state: CryState)

/** Plays the games' cries, and says how loud they are right now so the screen and vibration can follow. */
class CryPlayer(
    private val client: HttpClient,
    private val device: Device,
    private val settings: Settings,
    private val scope: CoroutineScope,
    folder: String,
) {
    private val folder = folder.toPath()
    private var job: Job? = null

    private val _current = MutableStateFlow<Cry?>(null)
    val current: StateFlow<Cry?> = _current

    private val _level = MutableStateFlow(0f)

    /** Loudness from 0 to 1. */
    val level: StateFlow<Float> = _level

    /** With the sound off, it still bounces and vibrates, unless [evenIfMuted]. */
    fun play(pokemonId: Int, evenIfMuted: Boolean = false, retro: Boolean = settings.retroCries.value) {
        val previous = job
        job = scope.launch(Dispatchers.Default) {
            previous?.cancel()
            previous?.join()
            try {
                _current.value = Cry(pokemonId, CryState.Loading)
                val sound = decode(load(pokemonId, retro && hasRetro(pokemonId)))
                _current.value = Cry(pokemonId, CryState.Playing)
                if (evenIfMuted || !settings.muted.value) device.play(sound)
                follow(sound)
                _current.value = null
            } catch (e: CancellationException) {
                device.stopSound()
                throw e
            } catch (e: Exception) {
                println("Pokedex: cry $pokemonId failed: $e")
                _current.value = Cry(pokemonId, CryState.Failed)
            } finally {
                _level.value = 0f
            }
        }
    }

    fun stop() {
        job?.cancel()
        _current.value = null
    }

    private suspend fun follow(sound: Pcm) {
        val levels = sound.loudness(SLICE)
        val start = TimeSource.Monotonic.markNow()
        var lastPulse = -1f
        while (true) {
            val now = start.elapsedNow().inWholeMilliseconds / 1000f
            val level = levels.getOrNull((now / SLICE).toInt()) ?: break
            _level.value = level
            if (level > 0.25f && now - lastPulse >= 0.06f) {
                device.pulse(level)
                lastPulse = now
            }
            delay(16)
        }
    }

    private fun decode(bytes: ByteArray): Pcm = if (Pcm.isWav(bytes)) Pcm.fromWav(bytes) else device.decode(bytes)

    private suspend fun load(id: Int, retro: Boolean): ByteArray {
        val name = if (retro) "legacy/$id.ogg" else "latest/$id.ogg"
        val file = folder / name.replace('/', '-')
        val files = FileSystem.SYSTEM
        if (files.exists(file)) return files.read(file) { readByteArray() }
        val bytes = download("$GITHUB/$name") ?: download("$CDN/$name") ?: error("No cry at $name")
        files.createDirectories(folder)
        // Written whole or not at all, so a killed app can't leave half a cry behind.
        val partial: Path = folder / "${file.name}.part"
        files.write(partial) { write(bytes) }
        files.atomicMove(partial, file)
        return bytes
    }

    private suspend fun download(url: String): ByteArray? = try {
        client.get(url).takeIf { it.status.isSuccess() }?.readRawBytes()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    companion object {
        private const val SLICE = 0.02f
        private const val GITHUB = "https://raw.githubusercontent.com/PokeAPI/cries/main/cries/pokemon"
        private const val CDN = "https://cdn.jsdelivr.net/gh/PokeAPI/cries@main/cries/pokemon"

        /** The older sounds stop at Gen 5. */
        fun hasRetro(pokemonId: Int) = pokemonId <= 649 || pokemonId in 10001..10024
    }
}
