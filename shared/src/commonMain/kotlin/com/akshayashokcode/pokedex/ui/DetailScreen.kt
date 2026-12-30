package com.akshayashokcode.pokedex.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akshayashokcode.pokedex.AppContainer
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.data.CryPlayer
import com.akshayashokcode.pokedex.data.CryState
import com.akshayashokcode.pokedex.data.Load
import com.akshayashokcode.pokedex.domain.FormKind
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

enum class DetailTab(val label: String) { About("About"), Stats("Stats"), Evolution("Evolution"), Moves("Moves"), Go("GO") }

/** Swiping sideways moves through the list the Pokémon was opened from. */
@Composable
fun DetailScreen(
    container: AppContainer,
    pokedex: Pokedex,
    startId: Int,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onView: (Int, Artwork) -> Unit,
    onCamera: (Int, Boolean) -> Unit,
) {
    val repository = container.repository
    val ids = rememberSaveable { repository.browsing.value.takeIf { startId in it } ?: listOf(startId) }
    val pager = rememberPagerState(initialPage = ids.indexOf(startId)) { ids.size }
    // Shared by all pages, so comparing stats across Pokémon is just a swipe.
    var tab by rememberSaveable { mutableStateOf(DetailTab.About) }
    var shiny by rememberSaveable { mutableStateOf(false) }

    HorizontalPager(pager, Modifier.fillMaxSize(), key = { ids[it] }) { page ->
        val opened = pokedex.byId[ids[page]] ?: return@HorizontalPager
        // The pager would place a page's children side by side, so stack them here.
        Box(Modifier.fillMaxSize()) {
            DetailPage(
                container, pokedex, opened, pager.settledPage == page, tab, { tab = it }, shiny, { shiny = it }, onBack, onOpen, onView, onCamera,
            )
        }
    }
}

@Composable
private fun DetailPage(
    container: AppContainer,
    pokedex: Pokedex,
    opened: Pokemon,
    /** On screen, rather than a neighbour waiting to be swiped to. */
    current: Boolean,
    tab: DetailTab,
    onTab: (DetailTab) -> Unit,
    shiny: Boolean,
    onShiny: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onView: (Int, Artwork) -> Unit,
    onCamera: (Int, Boolean) -> Unit,
) {
    val repository = container.repository
    val settings = container.settings
    val device = container.device
    var formId by rememberSaveable { mutableIntStateOf(opened.id) }
    val pokemon = pokedex.byId[formId] ?: opened
    val forms = pokedex.forms(pokemon.speciesId)
    val favourites by repository.favourites.collectAsStateWithLifecycle()
    var attempt by remember { mutableIntStateOf(0) }
    val detail by remember(pokemon.speciesId, attempt) { repository.species(pokemon.speciesId) }
        .collectAsStateWithLifecycle(Load.Loading)
    val moves by remember(pokemon.id, attempt) { repository.moves(pokemon.id) }
        .collectAsStateWithLifecycle(Load.Loading)
    // Only asked for once the GO tab is open.
    val onGo = tab == DetailTab.Go
    val go by remember(pokemon.id, attempt, onGo) { if (onGo) repository.go(pokemon) else emptyFlow() }
        .collectAsStateWithLifecycle(Load.Loading)
    val shinies by remember(attempt, onGo) { if (onGo) repository.goShinies() else emptyFlow() }
        .collectAsStateWithLifecycle(Load.Loading)
    val muted by settings.muted.collectAsStateWithLifecycle()
    var reveal by remember { mutableIntStateOf(0) }
    val brush = typeBrush(pokemon)
    val retry = { attempt++; Unit }
    val scope = rememberCoroutineScope()

    val list = rememberLazyListState()
    val pastArtwork by remember {
        derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 200 }
    }

    val moving = current && !pastArtwork && !device.reduceMotion
    val seconds = rememberSeconds(moving)
    val tilt = rememberTilt(moving)
    // Swiping or going back shouldn't leave the last cry playing.
    DisposableEffect(current) { onDispose { if (current) container.cries.stop() } }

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
                TypeEffects(pokemon.primaryType, seconds, Modifier.matchParentSize())
                Hero(
                    container = container,
                    pokemon = pokemon,
                    shiny = shiny,
                    reveal = reveal,
                    onReveal = {
                        // The pages either side change colour too, but quietly.
                        if (current) reveal++
                        if (current) scope.launch {
                            // A rising flutter, then a thump.
                            for (strength in listOf(0.2f, 0.35f, 0.5f, 0.7f, 1f)) {
                                device.pulse(strength)
                                delay(70)
                            }
                        }
                    },
                    seconds = seconds,
                    tilt = tilt,
                    onView = { onView(pokemon.id, if (shiny) Artwork.OfficialShiny else Artwork.Official) },
                    onCamera = { onCamera(pokemon.id, shiny) },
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
            DetailTab.Go -> loaded(go, retry) { goTab(pokemon, it, shinies) }
        }
    }
    TopBar(
        title = if (pastArtwork) pokemon.name else pokemon.number,
        solid = pastArtwork,
        favourite = pokemon.id in favourites,
        onFavourite = { repository.toggleFavourite(pokemon.id) },
        muted = muted,
        onMuted = settings::setMuted,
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
    muted: Boolean,
    onMuted: (Boolean) -> Unit,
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
        IconToggleButton(!muted, { onMuted(!it) }) {
            Icon(
                if (muted) AppIcons.SoundOff else AppIcons.Sound,
                "Sound",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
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
    container: AppContainer,
    pokemon: Pokemon,
    shiny: Boolean,
    reveal: Int,
    onReveal: () -> Unit,
    seconds: State<Float>,
    tilt: State<Offset>,
    onView: () -> Unit,
    onCamera: () -> Unit,
) {
    val cries = container.cries
    Column(
        Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(BarHeight))
        Box(Modifier.size(288.dp), contentAlignment = Alignment.Center) {
            LivingArtwork(
                pokemon, shiny, seconds, tilt, cries, reveal, onReveal,
                onTap = { cries.play(pokemon.id) },
                modifier = Modifier.fillMaxSize().sharedArtwork(pokemon.id),
            )
            StarBurst(reveal, Modifier.requiredSize(380.dp))
        }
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
        HeroActions(container, pokemon, onView, onCamera)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroActions(container: AppContainer, pokemon: Pokemon, onView: () -> Unit, onCamera: () -> Unit) {
    val cries = container.cries
    val cry by cries.current.collectAsState()
    val retro by container.settings.retroCries.collectAsStateWithLifecycle()
    FlowRow(
        Modifier.padding(top = 16.dp, start = 12.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HeroButton(AppIcons.Sound, "Cry") { cries.play(pokemon.id) }
        if (CryPlayer.hasRetro(pokemon.id)) {
            HeroButton(null, "Retro", selected = retro) {
                container.settings.setRetroCries(!retro)
                cries.play(pokemon.id, retro = !retro)
            }
        }
        HeroButton(AppIcons.Expand, "View", onView)
        HeroButton(AppIcons.Camera, "Camera", onCamera)
    }
    if (cry?.pokemonId == pokemon.id && cry?.state == CryState.Failed) {
        Text(
            "Couldn’t load the cry. Check your internet connection.",
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun HeroButton(icon: ImageVector?, label: String, onClick: () -> Unit) = HeroButton(icon, label, null, onClick)

/** [selected] is null for a button that isn't a switch. */
@Composable
private fun HeroButton(icon: ImageVector?, label: String, selected: Boolean?, onClick: () -> Unit) {
    val on = selected == true
    val content = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (selected != null) this.selected = selected }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, Modifier.size(18.dp), tint = content)
        Text(label, style = MaterialTheme.typography.labelLarge, color = content)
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
                    // Longer labels get more room, so five tabs fit on a phone.
                    .weight(tab.label.length + 3f)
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
