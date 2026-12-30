package com.akshayashokcode.pokedex

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.akshayashokcode.pokedex.data.CryPlayer
import com.akshayashokcode.pokedex.data.GoApi
import com.akshayashokcode.pokedex.data.PokeApi
import com.akshayashokcode.pokedex.data.PokedexDatabase
import com.akshayashokcode.pokedex.data.PokedexRepository
import com.akshayashokcode.pokedex.data.Settings
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/** The app's long-lived objects. One per process, made by each platform's entry point. */
class AppContainer(
    database: RoomDatabase.Builder<PokedexDatabase>,
    /** Also used for images. */
    val httpClient: HttpClient,
    /** Absolute path of a folder for downloaded artwork and sounds. */
    cachePath: String,
    val device: Device,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val dao =
        database.setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.Default).build().dao()
    private val dataClient = PokeApi.configure(httpClient)

    val imageCachePath = "$cachePath/artwork"
    val settings = Settings(dao, scope)
    val repository = PokedexRepository(dao, PokeApi(dataClient), GoApi(dataClient), scope)
    val cries = CryPlayer(dataClient, device, settings, scope, "$cachePath/cries")

    /** Set when the home-screen widget is tapped, until the app has opened the day's Pokémon. */
    val openDaily = MutableStateFlow(false)

    init {
        repository.start()
    }
}
