package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.data.Load
import com.akshayashokcode.pokedex.data.PokedexRepository
import com.akshayashokcode.pokedex.domain.FormKind
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon

enum class DetailTab(val label: String) { About("About"), Stats("Stats"), Evolution("Evolution"), Moves("Moves") }

/** Swiping sideways moves through the list the Pokémon was opened from. */
@Composable
fun DetailScreen(
    repository: PokedexRepository,
    pokedex: Pokedex,
    startId: Int,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onView: (Int, Artwork) -> Unit,
) {
    val ids = rememberSaveable { repository.browsing.value.takeIf { startId in it } ?: listOf(startId) }
    val pager = rememberPagerState(initialPage = ids.indexOf(startId)) { ids.size }
    // Shared by all pages, so comparing stats across Pokémon is just a swipe.
    var tab by rememberSaveable { mutableStateOf(DetailTab.About) }
    var shiny by rememberSaveable { mutableStateOf(false) }

    HorizontalPager(pager, Modifier.fillMaxSize(), key = { ids[it] }) { page ->
        val opened = pokedex.byId[ids[page]] ?: return@HorizontalPager
        // The pager would place a page's children side by side, so stack them here.
        Box(Modifier.fillMaxSize()) {
            DetailPage(repository, pokedex, opened, tab, { tab = it }, shiny, { shiny = it }, onBack, onOpen, onView)
        }
    }
}

@Composable
private fun DetailPage(
    repository: PokedexRepository,
    pokedex: Pokedex,
    opened: Pokemon,
    tab: DetailTab,
    onTab: (DetailTab) -> Unit,
    shiny: Boolean,
    onShiny: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onView: (Int, Artwork) -> Unit,
) {
    var formId by rememberSaveable { mutableIntStateOf(opened.id) }
    val pokemon = pokedex.byId[formId] ?: opened
    val forms = pokedex.forms(pokemon.speciesId)
    val favourites by repository.favourites.collectAsStateWithLifecycle()
    var attempt by remember { mutableIntStateOf(0) }
    val detail by remember(pokemon.speciesId, attempt) { repository.species(pokemon.speciesId) }
        .collectAsStateWithLifecycle(Load.Loading)
    val moves by remember(pokemon.id, attempt) { repository.moves(pokemon.id) }
        .collectAsStateWithLifecycle(Load.Loading)
    val brush = typeBrush(pokemon)
    val retry = { attempt++; Unit }

    val list = rememberLazyListState()
    val pastArtwork by remember {
        derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 200 }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "hero") {
            Box(Modifier.fillMaxWidth().background(brush)) {
                Hero(
                    pokemon = pokemon,
                    shiny = shiny,
                    onView = { onView(pokemon.id, if (shiny) Artwork.OfficialShiny else Artwork.Official) },
                )
            }
        }
        if (forms.size > 1) item(key = "forms") { Forms(forms, pokemon, shiny) { formId = it } }
        item(key = "tabs") { Tabs(tab, onTab) }
        when (tab) {
            DetailTab.About -> loaded(detail, retry) { aboutTab(pokemon, it) }
            DetailTab.Stats -> statsTab(pokedex, pokemon)
            DetailTab.Evolution -> evolutionTab(pokedex, pokemon, detail, retry, onOpen)
            DetailTab.Moves -> loaded(moves, retry) { movesTab(it) }
        }
    }
    TopBar(
        title = if (pastArtwork) pokemon.name else pokemon.number,
        solid = pastArtwork,
        favourite = pokemon.id in favourites,
        onFavourite = { repository.toggleFavourite(pokemon.id) },
        shiny = shiny,
        onShiny = onShiny,
        onBack = onBack,
    )
}

/** Stays in place while the page scrolls, and turns solid once there is text under it. */
@Composable
private fun TopBar(
    title: String,
    solid: Boolean,
    favourite: Boolean,
    onFavourite: () -> Unit,
    shiny: Boolean,
    onShiny: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val alpha by animateFloatAsState(if (solid) 1f else 0f)
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background.copy(alpha = alpha))
            .statusBarsPadding()
            .height(BarHeight)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onBack) { Icon(AppIcons.Back, "Back") }
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (solid) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconToggleButton(shiny, onShiny) {
            Icon(
                AppIcons.Sparkle,
                "Shiny colours",
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (shiny) 1f else 0.45f),
            )
        }
        IconToggleButton(favourite, {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onFavourite()
        }) {
            Icon(
                if (favourite) AppIcons.Heart else AppIcons.HeartOutline,
                "Favourite",
                tint = if (favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

/** Shows [content] once loaded, or a spinner or retry message until then. */
fun <T> LazyListScope.loaded(load: Load<T>, onRetry: () -> Unit, content: LazyListScope.(T) -> Unit) {
    when (load) {
        Load.Loading -> item(key = "loading") { Loading(Modifier.fillMaxWidth().height(200.dp)) }
        Load.Failed -> item(key = "failed") {
            Message("Couldn’t load this", "Check your internet connection. Pages you have opened before work offline.", "Try again", onRetry)
        }
        is Load.Ready -> content(load.value)
    }
}

@Composable
private fun Hero(
    pokemon: Pokemon,
    shiny: Boolean,
    onView: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(BarHeight))
        PokemonImage(
            pokemon,
            artwork = if (shiny) Artwork.OfficialShiny else Artwork.Official,
            contentDescription = pokemon.name,
            modifier = Modifier
                .size(288.dp)
                .sharedArtwork(pokemon.id)
                .clip(RoundedCornerShape(32.dp))
                .clickable(onClickLabel = "View full screen", onClick = onView),
        )
        Text(
            pokemon.name,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            listOfNotNull(
                pokemon.genus.ifBlank { null },
                "Legendary".takeIf { pokemon.legendary },
                "Mythical".takeIf { pokemon.mythical },
                "Baby".takeIf { pokemon.baby },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pokemon.types.forEach { TypeChip(it) }
        }
    }
}

@Composable
private fun Forms(forms: List<Pokemon>, current: Pokemon, shiny: Boolean, onPick: (Int) -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(forms, key = { it.id }) { form ->
            val selected = form.id == current.id
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .width(104.dp)
                    .clip(shape)
                    .background(typeBrush(form))
                    .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, shape) else Modifier)
                    .selectable(selected, role = Role.RadioButton) { onPick(form.id) }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PokemonImage(
                    form,
                    Modifier.size(64.dp),
                    artwork = if (shiny) Artwork.OfficialShiny else Artwork.Official,
                )
                Text(
                    if (form.kind == FormKind.Base) "Base" else form.name,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Tabs(selected: DetailTab, onSelect: (DetailTab) -> Unit) {
    Row(
        Modifier
            .padding(16.dp)
            .widthIn(max = ContentWidth)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        DetailTab.entries.forEach { tab ->
            val active = tab == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(if (active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant)
                    .selectable(active, role = Role.Tab) { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    color = if (active) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Keeps lines readable on tablets. */
val ContentWidth = 640.dp

private val BarHeight = 48.dp
