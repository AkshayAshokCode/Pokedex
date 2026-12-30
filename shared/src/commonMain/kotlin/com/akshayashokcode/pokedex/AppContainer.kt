package com.akshayashokcode.pokedex

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.akshayashokcode.pokedex.data.PokeApi
import com.akshayashokcode.pokedex.data.PokedexDatabase
import com.akshayashokcode.pokedex.data.PokedexRepository
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app's long-lived objects. One per process, made by each platform's entry point. */
class AppContainer(
    database: RoomDatabase.Builder<PokedexDatabase>,
    /** Also used for images. */
    val httpClient: HttpClient,
    /** Absolute path of a folder for downloaded artwork. */
    val imageCachePath: String,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository = PokedexRepository(
        dao = database.setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.Default).build().dao(),
        api = PokeApi(PokeApi.configure(httpClient)),
        scope = scope,
    )

    init {
        repository.start()
    }
}
