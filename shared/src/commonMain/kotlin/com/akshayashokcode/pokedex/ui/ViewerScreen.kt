package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.domain.Pokemon
import kotlinx.coroutines.launch

/** Full-screen artwork: pinch or double-tap to zoom, and switch between the available pictures. */
@Composable
fun ViewerScreen(pokemon: Pokemon, start: Artwork, onClose: () -> Unit) {
    var artwork by rememberSaveable { mutableStateOf(start) }
    var missing by remember(artwork) { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(typeBrush(pokemon))) {
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, change, _ ->
                        val new = (zoom * change).coerceIn(1f, 5f)
                        // Keep the point under the fingers still while zooming.
                        val fromCentre = centroid - Offset(size.width / 2f, size.height / 2f)
                        val moved = (offset - fromCentre) * (new / zoom) + fromCentre + pan
                        zoom = new
                        offset = clamp(moved, new, size.width, size.height)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        val from = zoom
                        val fromOffset = offset
                        val to = if (zoom > 1.1f) 1f else 2.5f
                        scope.launch {
                            animate(0f, 1f) { t, _ ->
                                zoom = from + (to - from) * t
                                offset = fromOffset * (1f - t)
                            }
                        }
                    })
                },
            contentAlignment = Alignment.Center,
        ) {
            if (missing) {
                Message("No picture", "There is no “${artwork.label}” picture of ${pokemon.name}.")
            } else {
                ArtworkImage(
                    urls = remember(pokemon.id, artwork) { artwork.urls(pokemon.id) },
                    contentDescription = "${pokemon.name}, ${artwork.label}",
                    onAllFailed = { missing = true },
                    modifier = Modifier.fillMaxSize().padding(12.dp).graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = offset.x
                        translationY = offset.y
                    },
                )
            }
        }
        Row(Modifier.statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(AppIcons.Close, "Close") }
            Text(pokemon.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Artwork.entries.forEach { ChoiceChip(it.label, artwork == it, { artwork = it }) }
        }
    }
}

private fun clamp(offset: Offset, zoom: Float, width: Int, height: Int): Offset {
    val x = width * (zoom - 1) / 2
    val y = height * (zoom - 1) / 2
    return Offset(offset.x.coerceIn(-x, x), offset.y.coerceIn(-y, y))
}
