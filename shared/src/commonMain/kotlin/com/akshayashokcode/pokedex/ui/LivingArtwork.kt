package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.data.CryPlayer
import com.akshayashokcode.pokedex.data.CryState
import com.akshayashokcode.pokedex.domain.Pokemon
import kotlin.math.sin

/** Artwork that breathes, leans as the phone tilts, and bounces along with its cry. */
@Composable
fun LivingArtwork(
    pokemon: Pokemon,
    shiny: Boolean,
    seconds: State<Float>,
    tilt: State<Offset>,
    cries: CryPlayer,
    /** Goes up on each shiny reveal, which makes the picture jump. */
    reveal: Int,
    /** The shiny colours have just appeared. */
    onReveal: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cry by cries.current.collectAsState()
    val crying = cry?.pokemonId == pokemon.id && cry?.state == CryState.Playing
    val level = cries.level.collectAsState()
    val jump = remember { Animatable(0f) }
    LaunchedEffect(reveal) {
        if (reveal == 0) return@LaunchedEffect
        jump.snapTo(1f)
        jump.animateTo(0f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessLow))
    }
    Box(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = "Play cry",
            onClick = onTap,
        ),
    ) {
        // The old colours stay until the new ones have downloaded, so it never disappears.
        var shown by remember(pokemon.id) { mutableStateOf(shiny) }
        listOf(shown, shiny).distinct().forEach { variant ->
            key(variant) {
                PokemonImage(
                    pokemon,
                    artwork = if (variant) Artwork.OfficialShiny else Artwork.Official,
                    contentDescription = if (variant == shown) pokemon.name else null,
                    onLoaded = {
                        if (variant != shown) {
                            shown = variant
                            if (variant) onReveal()
                        }
                    },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        alpha = if (variant == shown) 1f else 0f
                        val breath = sin(seconds.value * 2.2f)
                        val loud = if (crying) level.value else 0f
                        transformOrigin = TransformOrigin(0.5f, 0.9f) // Grows from its feet.
                        scaleX = 1f - 0.006f * breath + 0.05f * loud + 0.12f * jump.value
                        scaleY = 1f + 0.014f * breath + 0.09f * loud + 0.12f * jump.value
                        rotationY = tilt.value.x * 22f
                        rotationX = tilt.value.y * 16f
                        translationX = tilt.value.x * 16.dp.toPx()
                        translationY = -tilt.value.y * 10.dp.toPx() - 10.dp.toPx() * loud
                        cameraDistance = 10f
                    },
                )
            }
        }
    }
}
