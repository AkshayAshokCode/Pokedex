package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.Image
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.akshayashokcode.pokedex.LocalDevice
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.domain.Pokemon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Connects the shared screen to the phone's camera. */
class CameraState {
    /** Null until known. False without a camera, or without permission to use it. */
    var available by mutableStateOf<Boolean?>(null)
    var front by mutableStateOf(false)

    /** Takes an upright photo. Set by [CameraPreview] while it is running. */
    var takePhoto: (suspend () -> ImageBitmap?)? = null
}

@Composable
expect fun CameraPreview(state: CameraState, modifier: Modifier)

/** A bitmap that can be drawn into another one. */
expect fun Image.toDrawableBitmap(): ImageBitmap

/** Puts a Pokémon in the room: drag to move it, pinch to resize it, and take a photo. */
@Composable
fun CameraScreen(pokemon: Pokemon, startShiny: Boolean, onClose: () -> Unit) {
    val device = LocalDevice.current
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val camera = remember { CameraState() }
    var shiny by rememberSaveable { mutableStateOf(startShiny) }
    var view by remember { mutableStateOf(IntSize.Zero) }
    var move by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var saving by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>("Drag to move, pinch to resize") }
    val brush = typeBrush(pokemon)
    val artwork = if (shiny) Artwork.OfficialShiny else Artwork.Official

    LaunchedEffect(note) {
        if (note == null) return@LaunchedEffect
        delay(3500)
        note = null
    }

    suspend fun save() {
        val photo = if (camera.available == true) camera.takePhoto?.invoke() ?: return run { note = "Couldn’t take the photo" } else null
        val urls = artwork.urlsWithFallback(pokemon.id)
        val art = urls.firstNotNullOfOrNull {
            SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(it).size(coil3.size.Size.ORIGINAL).build()).image
        }?.toDrawableBitmap() ?: return run { note = "Couldn’t load the picture" }
        val picture = withContext(Dispatchers.Default) { combine(photo, brush, art, view, move, zoom) }
        note = if (device.savePhoto(picture)) "Saved to your photos" else "Couldn’t save. Allow adding photos in Settings"
    }

    Box(Modifier.fillMaxSize().background(brush).onSizeChanged { view = it }) {
        if (camera.available != false) CameraPreview(camera, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTransformGestures { _, pan, change, _ ->
                    zoom = (zoom * change).coerceIn(0.3f, 3f)
                    move += pan
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            PokemonImage(
                pokemon,
                Modifier.size(with(androidx.compose.ui.platform.LocalDensity.current) { (view.width * ART_WIDTH).toDp() }).graphicsLayer {
                    translationX = move.x
                    translationY = move.y
                    scaleX = zoom
                    scaleY = zoom
                },
                artwork = artwork,
                contentDescription = pokemon.name,
            )
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            RoundButton(AppIcons.Close, "Close", onClose)
            RoundButton(AppIcons.Sparkle, if (shiny) "Normal colours" else "Shiny colours") { shiny = !shiny }
        }
        val text = note ?: "No camera to use here. You can still save a picture on this background.".takeIf { camera.available == false }
        if (text != null) {
            Text(
                text,
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                color = Color.White,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp))
            Box(
                Modifier
                    .size(76.dp)
                    .border(4.dp, Color.White, CircleShape)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (saving) 0.4f else 1f))
                    .clickable(enabled = !saving, onClickLabel = "Take photo", role = Role.Button) {
                        saving = true
                        device.pulse(0.8f)
                        scope.launch {
                            try { save() } finally { saving = false }
                        }
                    },
            )
            if (camera.available == true) {
                RoundButton(AppIcons.Flip, "Switch camera") { camera.front = !camera.front }
            } else {
                Box(Modifier.size(48.dp))
            }
        }
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))) {
        Icon(icon, label, tint = Color.White)
    }
}

/** How much of the screen's width the Pokémon takes before resizing. */
private const val ART_WIDTH = 0.7f

/** Draws the same thing the screen shows, at photo size. */
private fun combine(photo: ImageBitmap?, brush: Brush, art: ImageBitmap, view: IntSize, move: Offset, zoom: Float): ImageBitmap {
    val scale = maxOf(1f, 1600f / maxOf(1, minOf(view.width, view.height)))
    val out = ImageBitmap((view.width * scale).roundToInt(), (view.height * scale).roundToInt())
    val size = Size(out.width.toFloat(), out.height.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(out), size) {
        if (photo == null) {
            drawRect(brush)
        } else {
            // Fill the frame and crop the rest, like the preview does.
            val fill = maxOf(size.width / photo.width, size.height / photo.height)
            fitted(photo, Size(photo.width * fill, photo.height * fill), center)
        }
        val box = size.width * ART_WIDTH * zoom
        val fit = minOf(box / art.width, box / art.height)
        fitted(art, Size(art.width * fit, art.height * fit), center + move * scale)
    }
    return out
}

private fun DrawScope.fitted(image: ImageBitmap, size: Size, centre: Offset) = drawImage(
    image,
    dstOffset = IntOffset((centre.x - size.width / 2).roundToInt(), (centre.y - size.height / 2).roundToInt()),
    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
)
