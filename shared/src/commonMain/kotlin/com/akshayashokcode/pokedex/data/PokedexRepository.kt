package com.akshayashokcode.pokedex.data

import com.akshayashokcode.pokedex.domain.GoPokemon
import com.akshayashokcode.pokedex.domain.GoShinies
import com.akshayashokcode.pokedex.domain.MoveSet
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import com.akshayashokcode.pokedex.domain.SpeciesDetail
import com.akshayashokcode.pokedex.resources.Res
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.nullable
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data object Failed : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
}

/** Offline first: the screens read the database, and the network only updates it. */
class PokedexRepository(
    private val dao: PokedexDao,
    private val api: PokeApi,
    private val go: GoApi,
    private val scope: CoroutineScope,
) {
    /** Null until the first read, which takes a moment on a fresh install. */
    val pokedex: StateFlow<Pokedex?> = combine(dao.pokemon(), dao.games()) { pokemon, games ->
        if (pokemon.isEmpty()) null else Pokedex(pokemon.map { it.toDomain() }, games.map { it.toDomain() })
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    /** Newest first. */
    val favourites: StateFlow<List<Int>> = dao.favourites().stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Latest first. */
    val caught: StateFlow<List<CaughtEntity>> = dao.caught().stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** The list the user opened a Pokémon from, so the detail screen can swipe through the same one. */
    val browsing = MutableStateFlow<List<Int>>(emptyList())

    private val refreshing = Mutex()

    fun start() {
        scope.launch(Dispatchers.Default) {
            if (dao.pokemonCount() == 0) {
                val snapshot = Res.readBytes("files/index.json").decodeToString()
                save(AppJson.decodeFromString<Envelope<IndexDto>>(snapshot).data!!)
            }
            refreshIfStale()
        }
    }

    /** Picks up new Pokémon, at most once a day. Failing is fine: the saved index still works. */
    suspend fun refreshIfStale() = refreshing.withLock {
        val last = dao.response(INDEX_KEY)
        if (last != null && !last.isOlderThan(1.days)) return@withLock
        try {
            save(api.index())
            dao.saveResponse(ResponseEntity(INDEX_KEY, "", now()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Pokedex: index refresh failed: $e")
        }
    }

    private suspend fun save(index: IndexDto) =
        dao.saveIndex(index.games.map { it.toEntity() }, index.toEntities())

    fun toggleFavourite(id: Int) {
        scope.launch {
            if (dao.removeFavourite(id) == 0) dao.addFavourite(FavouriteEntity(id, now()))
        }
    }

    suspend fun isDailyCaught(day: Long): Boolean = dao.caught().first().any { it.day == day }

    fun addCaught(pokemonId: Int, shiny: Boolean, day: Long?) {
        scope.launch { dao.addCaught(CaughtEntity(pokemonId = pokemonId, shiny = shiny, caughtAt = now(), day = day)) }
    }

    fun species(id: Int): Flow<Load<SpeciesDetail>> =
        cached("species/$id", SpeciesDto.serializer(), { api.species(id) }, { it.toDomain() })

    /** Ready(null) when PokeAPI lists no moves for this form. */
    fun moves(pokemonId: Int): Flow<Load<MoveSet?>> =
        cached("moves/$pokemonId", GameMovesDto.serializer().nullable, { api.moves(pokemonId) }, { it?.toDomain() })

    /** Ready(null) when Pokémon GO's data doesn't have this Pokémon. */
    fun go(pokemon: Pokemon): Flow<Load<GoPokemon?>> = cached(
        "go/${pokemon.speciesId}", GoSpeciesDto.serializer().nullable, { go.species(pokemon.speciesId) }, { it?.forPokemon(pokemon) },
    )

    fun goShinies(): Flow<Load<GoShinies>> =
        cached("go/shinies", GoShiniesDto.serializer(), { go.shinies() }, { it.toDomain() })

    /** Emits the saved copy at once, then a fresh one if the saved copy is old or missing. */
    private fun <D, T> cached(
        key: String,
        serializer: KSerializer<D>,
        fetch: suspend () -> D,
        map: (D) -> T,
    ): Flow<Load<T>> = flow {
        val saved = dao.response(key)
        // A copy this version can't read is the same as no copy.
        val value = saved?.let { runCatching { map(AppJson.decodeFromString(serializer, it.json)) } }?.getOrNull()
        val usable = saved != null && (value != null || saved.json == "null")
        @Suppress("UNCHECKED_CAST")
        emit(if (usable) Load.Ready(value as T) else Load.Loading)
        if (usable && !saved.isOlderThan(14.days)) return@flow
        val fresh = try {
            fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Pokedex: $key failed: $e")
            if (!usable) emit(Load.Failed)
            return@flow
        }
        dao.saveResponse(ResponseEntity(key, AppJson.encodeToString(serializer, fresh), now()))
        emit(Load.Ready(map(fresh)))
    }.flowOn(Dispatchers.Default)

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private fun ResponseEntity.isOlderThan(age: Duration) = (now() - fetchedAt).milliseconds > age

    private companion object {
        const val INDEX_KEY = "index"
    }
}
