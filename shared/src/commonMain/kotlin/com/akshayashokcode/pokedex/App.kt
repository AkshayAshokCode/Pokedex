package com.akshayashokcode.pokedex

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.disk.DiskCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.domain.Daily
import com.akshayashokcode.pokedex.ui.CameraScreen
import com.akshayashokcode.pokedex.ui.CatchScreen
import com.akshayashokcode.pokedex.ui.DetailScreen
import com.akshayashokcode.pokedex.ui.HomeScreen
import com.akshayashokcode.pokedex.ui.Loading
import com.akshayashokcode.pokedex.ui.LocalScreenTransition
import com.akshayashokcode.pokedex.ui.PlayActions
import com.akshayashokcode.pokedex.ui.PokedexTheme
import com.akshayashokcode.pokedex.ui.QuizScreen
import com.akshayashokcode.pokedex.ui.ScreenTransition
import com.akshayashokcode.pokedex.ui.ViewerScreen
import kotlinx.serialization.Serializable
import okio.Path.Companion.toPath

@Serializable private data object HomeRoute
@Serializable private data class DetailRoute(val id: Int)
@Serializable private data class CameraRoute(val id: Int, val shiny: Boolean)
@Serializable private data class CatchRoute(val daily: Boolean)
@Serializable private data class QuizRoute(val cryOnly: Boolean)
@Serializable private data class ViewerRoute(val id: Int, val artwork: Int)

@OptIn(ExperimentalCoilApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun App(container: AppContainer) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(container.httpClient)) }
            // Room for all the official artwork, so anything seen once works offline.
            .diskCache {
                DiskCache.Builder()
                    .directory(container.imageCachePath.toPath())
                    .maxSizeBytes(600L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    val repository = container.repository
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        // The app can sit in memory for days, so check again whenever it comes back.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (repository.pokedex.value != null) repository.refreshIfStale()
        }
    }

    PokedexTheme {
        CompositionLocalProvider(LocalDevice provides container.device) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val current by repository.pokedex.collectAsStateWithLifecycle()
                val pokedex = current
                if (pokedex == null) {
                    Loading()
                    return@Surface
                }
                val nav = rememberNavController()
                val openAlone = { id: Int ->
                    repository.browsing.value = emptyList()
                    nav.navigate(DetailRoute(id)) { launchSingleTop = true }
                }
                val openDaily by container.openDaily.collectAsStateWithLifecycle()
                LaunchedEffect(openDaily) {
                    if (!openDaily) return@LaunchedEffect
                    nav.popBackStack(HomeRoute, inclusive = false)
                    val today = container.device.today()
                    if (repository.isDailyCaught(today)) openAlone(Daily.speciesId(today)) else nav.navigate(CatchRoute(daily = true))
                    // Last, because clearing it cancels this effect.
                    container.openDaily.value = false
                }
                SharedTransitionLayout {
                    val shared = this
                    NavHost(nav, startDestination = HomeRoute) {
                        composable<HomeRoute> {
                            CompositionLocalProvider(LocalScreenTransition provides ScreenTransition(shared, this)) {
                                val play = PlayActions(
                                    onCatch = { nav.navigate(CatchRoute(it)) { launchSingleTop = true } },
                                    onQuiz = { nav.navigate(QuizRoute(it)) { launchSingleTop = true } },
                                )
                                HomeScreen(container, pokedex, play) { id, list ->
                                    repository.browsing.value = list
                                    nav.navigate(DetailRoute(id)) { launchSingleTop = true }
                                }
                            }
                        }
                        composable<DetailRoute> { entry ->
                            CompositionLocalProvider(LocalScreenTransition provides ScreenTransition(shared, this)) {
                                DetailScreen(
                                    container = container,
                                    pokedex = pokedex,
                                    startId = entry.toRoute<DetailRoute>().id,
                                    onBack = { nav.popBackStack() },
                                    onOpen = { id ->
                                        // An evolution isn't necessarily in the list being browsed, so it opens on its own.
                                        repository.browsing.value = emptyList()
                                        nav.navigate(DetailRoute(id))
                                    },
                                    onView = { id, artwork -> nav.navigate(ViewerRoute(id, artwork.ordinal)) { launchSingleTop = true } },
                                    onCamera = { id, shiny -> nav.navigate(CameraRoute(id, shiny)) { launchSingleTop = true } },
                                )
                            }
                        }
                        composable<CatchRoute> { entry ->
                            CatchScreen(container, pokedex, entry.toRoute<CatchRoute>().daily, openAlone) { nav.popBackStack() }
                        }
                        composable<QuizRoute> { entry ->
                            QuizScreen(container, pokedex, entry.toRoute<QuizRoute>().cryOnly, openAlone) { nav.popBackStack() }
                        }
                        composable<CameraRoute> { entry ->
                            val route = entry.toRoute<CameraRoute>()
                            pokedex.byId[route.id]?.let { CameraScreen(it, route.shiny) { nav.popBackStack() } }
                        }
                        composable<ViewerRoute> { entry ->
                            val route = entry.toRoute<ViewerRoute>()
                            pokedex.byId[route.id]?.let { pokemon ->
                                ViewerScreen(pokemon, Artwork.entries[route.artwork]) { nav.popBackStack() }
                            }
                        }
                    }
                }
            }
        }
    }
}
