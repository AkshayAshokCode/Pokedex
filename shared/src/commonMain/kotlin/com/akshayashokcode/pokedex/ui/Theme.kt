package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.akshayashokcode.pokedex.domain.PokeType
import com.akshayashokcode.pokedex.domain.Pokemon

private val Light = lightColorScheme(
    primary = Color(0xFFC8203A),
    onPrimary = Color.White,
    background = Color(0xFFF5F5F2),
    onBackground = Color(0xFF17181C),
    surface = Color.White,
    onSurface = Color(0xFF17181C),
    surfaceVariant = Color(0xFFE9E9E4),
    onSurfaceVariant = Color(0xFF5B5D66),
    surfaceContainerLow = Color(0xFFF5F5F2),
    outlineVariant = Color(0xFFDCDCD6),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF6274),
    onPrimary = Color(0xFF2B0007),
    background = Color(0xFF0F1014),
    onBackground = Color(0xFFF1F1F4),
    surface = Color(0xFF1A1C22),
    onSurface = Color(0xFFF1F1F4),
    surfaceVariant = Color(0xFF262932),
    onSurfaceVariant = Color(0xFFA9ABB7),
    surfaceContainerLow = Color(0xFF15171C),
    outlineVariant = Color(0xFF31343E),
)

val LocalDark = staticCompositionLocalOf { false }

@Composable
fun PokedexTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
    }
}

val PokeType.color: Color
    get() = when (this) {
        PokeType.Normal -> Color(0xFF9FA19F)
        PokeType.Fire -> Color(0xFFF2703A)
        PokeType.Water -> Color(0xFF3F8BE0)
        PokeType.Electric -> Color(0xFFF7C62F)
        PokeType.Grass -> Color(0xFF4FB054)
        PokeType.Ice -> Color(0xFF63CBC3)
        PokeType.Fighting -> Color(0xFFD03E5C)
        PokeType.Poison -> Color(0xFFA45BC9)
        PokeType.Ground -> Color(0xFFCB7A41)
        PokeType.Flying -> Color(0xFF86A6E6)
        PokeType.Psychic -> Color(0xFFF2667A)
        PokeType.Bug -> Color(0xFF93B52B)
        PokeType.Rock -> Color(0xFFB9A873)
        PokeType.Ghost -> Color(0xFF6A5FAE)
        PokeType.Dragon -> Color(0xFF3B62CF)
        PokeType.Dark -> Color(0xFF5B5262)
        PokeType.Steel -> Color(0xFF5B92A8)
        PokeType.Fairy -> Color(0xFFE98BDD)
    }

/** Black or white, whichever reads better on this colour. */
val Color.readable: Color get() = if (luminance() > 0.3f) Color(0xFF17181C) else Color.White

/** The background a Pokémon stands on. Tinted rather than solid, so text and the status bar stay readable. */
@Composable
fun typeBrush(pokemon: Pokemon): Brush {
    val base = if (LocalDark.current) MaterialTheme.colorScheme.background else Color.White
    val first = pokemon.primaryType.color
    val second = pokemon.types.getOrNull(1)?.color ?: first
    val strength = if (LocalDark.current) 0.46f else 0.52f
    return Brush.linearGradient(listOf(lerp(base, first, strength), lerp(base, second, strength * 0.5f)))
}

fun statColor(value: Int): Color = when {
    value < 50 -> Color(0xFFE5533D)
    value < 80 -> Color(0xFFEE9A2E)
    value < 110 -> Color(0xFF9DB92C)
    value < 140 -> Color(0xFF3FAE62)
    else -> Color(0xFF1FA3A8)
}
