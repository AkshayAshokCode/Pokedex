package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** What an element needs to travel between two screens. */
@OptIn(ExperimentalSharedTransitionApi::class)
class ScreenTransition(val shared: SharedTransitionScope, val screen: AnimatedContentScope)

/** Null outside the navigation host. */
val LocalScreenTransition = staticCompositionLocalOf<ScreenTransition?> { null }

/** Makes a Pokémon's artwork grow from its card into the detail page, and shrink back again. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedArtwork(pokemonId: Int): Modifier {
    val transition = LocalScreenTransition.current ?: return this
    return with(transition.shared) {
        this@sharedArtwork.sharedElement(rememberSharedContentState("artwork-$pokemonId"), transition.screen)
    }
}
