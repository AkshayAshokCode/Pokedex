package com.akshayashokcode.pokedex.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.domain.PokeType
import com.akshayashokcode.pokedex.domain.Pokemon

/** Official artwork, falling back to the next best picture when one is missing. */
@Composable
fun PokemonImage(
    pokemon: Pokemon,
    modifier: Modifier = Modifier,
    artwork: Artwork = Artwork.Official,
    contentDescription: String? = null,
    colorFilter: ColorFilter? = null,
    onLoaded: () -> Unit = {},
) {
    ArtworkImage(artwork.urlsWithFallback(pokemon.id), contentDescription, modifier, colorFilter = colorFilter, onLoaded = onLoaded)
}

@Composable
fun ArtworkImage(
    urls: List<String>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    onAllFailed: () -> Unit = {},
    colorFilter: ColorFilter? = null,
    onLoaded: () -> Unit = {},
) {
    var attempt by remember(urls) { mutableIntStateOf(0) }
    val context = LocalPlatformContext.current
    AsyncImage(
        // Decoded at one size everywhere (they are only about 500 pixels wide), so a picture that is
        // already on a card shows on the detail page at once instead of fading in again.
        model = remember(context, urls, attempt) {
            ImageRequest.Builder(context).data(urls[attempt]).size(Size.ORIGINAL).build()
        },
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        colorFilter = colorFilter,
        onSuccess = { onLoaded() },
        onError = { if (attempt < urls.lastIndex) attempt++ else onAllFailed() },
        modifier = modifier,
    )
}

@Composable
fun TypeChip(type: PokeType, modifier: Modifier = Modifier, small: Boolean = false) {
    Text(
        text = type.name,
        color = type.color.readable,
        fontSize = if (small) 11.sp else 13.sp,
        lineHeight = if (small) 14.sp else 18.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = modifier
            .clip(CircleShape)
            .background(type.color)
            .padding(horizontal = if (small) 8.dp else 12.dp, vertical = if (small) 2.dp else 4.dp),
    )
}

@Composable
fun PokemonCard(
    pokemon: Pokemon,
    favourite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(typeBrush(pokemon))
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = if (favourite) "Remove from favourites" else "Add to favourites",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                pokemon.number,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            )
            Spacer(Modifier.weight(1f))
            if (favourite) {
                Icon(AppIcons.Heart, "Favourite", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            } else if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        PokemonImage(
            pokemon,
            Modifier.fillMaxWidth().height(124.dp).padding(vertical = 4.dp).sharedArtwork(pokemon.id),
        )
        Text(
            pokemon.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            pokemon.types.forEach { TypeChip(it, small = true) }
        }
    }
}

@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(if (selected) color else MaterialTheme.colorScheme.surface)
            .then(if (selected) Modifier else Modifier.border(1.dp, outline, CircleShape))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) color.readable else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
fun Message(title: String, body: String, action: String? = null, onAction: () -> Unit = {}, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (action != null) Button(onAction, Modifier.padding(top = 20.dp)) { Text(action) }
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun ScreenTitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 12.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
