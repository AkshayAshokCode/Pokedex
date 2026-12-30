package com.akshayashokcode.pokedex.data

import com.akshayashokcode.pokedex.resources.Res
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/**
 * PokeAPI's GraphQL endpoint. One request returns what would take dozens over REST.
 * The queries are files in composeResources, shared with tools/update_snapshot.py.
 */
class PokeApi(private val client: HttpClient) {
    suspend fun index(): IndexDto = query<IndexDto>("index")

    suspend fun species(id: Int): SpeciesDto =
        query<SpeciesResult>("species", id).species.firstOrNull() ?: error("PokeAPI has no species $id")

    /** Null when PokeAPI has no moves for this form. */
    suspend fun moves(pokemonId: Int): GameMovesDto? = query<MovesResult>("moves", pokemonId).games.firstOrNull()

    private suspend inline fun <reified T> query(name: String, id: Int? = null): T {
        val query = Res.readBytes("files/$name.graphql").decodeToString()
        val response = client.post(URL) {
            contentType(ContentType.Application.Json)
            setBody(Request(query, id?.let { mapOf("id" to it) } ?: emptyMap()))
        }
        check(response.status.isSuccess()) { "PokeAPI answered ${response.status}" }
        val envelope = response.body<Envelope<T>>()
        return envelope.data ?: error(envelope.errors.firstOrNull()?.message ?: "PokeAPI sent no data")
    }

    @Serializable
    private class Request(val query: String, val variables: Map<String, Int>)

    companion object {
        private const val URL = "https://graphql.pokeapi.co/v1beta2"

        fun configure(client: HttpClient): HttpClient = client.config {
            install(ContentNegotiation) { json(AppJson) }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 45_000
            }
        }
    }
}

@Serializable class Envelope<T>(val data: T? = null, val errors: List<GraphError> = emptyList())
@Serializable class GraphError(val message: String)
@Serializable class Named(val name: String)
@Serializable class TextDto(val text: String)
@Serializable class ValueDto(val v: Int)
@Serializable class TypeSlotDto(val type: Named)

@Serializable class IndexDto(val games: List<GameDto>, val species: List<IndexSpeciesDto>)
@Serializable class GameDto(val id: Int, val slug: String, val gen: Int)

@Serializable
class IndexSpeciesDto(
    val id: Int,
    val slug: String,
    val gen: Int,
    val legendary: Boolean = false,
    val mythical: Boolean = false,
    val baby: Boolean = false,
    val from: Int? = null,
    val chain: Int? = null,
    val names: List<SpeciesNameDto> = emptyList(),
    val pokemon: List<IndexPokemonDto> = emptyList(),
)

@Serializable class SpeciesNameDto(val name: String, val genus: String? = null)

@Serializable
class IndexPokemonDto(
    val id: Int,
    val slug: String,
    val main: Boolean,
    val height: Int? = null,
    val weight: Int? = null,
    val types: List<TypeSlotDto> = emptyList(),
    val stats: List<ValueDto> = emptyList(),
    val forms: List<IndexFormDto> = emptyList(),
)

@Serializable class IndexFormDto(val mega: Boolean = false, val game: Int? = null, val names: List<FormNameDto> = emptyList())
@Serializable class FormNameDto(val form: String? = null, val full: String? = null)

@Serializable class SpeciesResult(val species: List<SpeciesDto>)

@Serializable
class SpeciesDto(
    val captureRate: Int? = null,
    val happiness: Int? = null,
    val genderRate: Int? = null,
    val hatchCounter: Int? = null,
    val growth: Named? = null,
    val habitat: Named? = null,
    val eggGroups: List<EggGroupDto> = emptyList(),
    val entries: List<EntryDto> = emptyList(),
    val chain: ChainDto? = null,
    val pokemon: List<FormDetailDto> = emptyList(),
)

@Serializable class EggGroupDto(val group: Named)
@Serializable class EntryDto(val text: String, val version: Named)
@Serializable class ChainDto(val species: List<ChainSpeciesDto>)
@Serializable class ChainSpeciesDto(val id: Int, val evolutions: List<EvolutionDto> = emptyList())

@Serializable
data class EvolutionDto(
    val main: Boolean = false,
    val trigger: Named? = null,
    val minLevel: Int? = null,
    val minHappiness: Int? = null,
    val minAffection: Int? = null,
    val minBeauty: Int? = null,
    val minSteps: Int? = null,
    val minMoveCount: Int? = null,
    val minDamage: Int? = null,
    val time: String? = null,
    val rain: Boolean? = null,
    val upsideDown: Boolean? = null,
    val multiplayer: Boolean? = null,
    val physical: Int? = null,
    val item: Named? = null,
    val heldItem: Named? = null,
    val gender: Named? = null,
    val location: Named? = null,
    val knownMove: Named? = null,
    val usedMove: Named? = null,
    val moveType: Named? = null,
    val region: Named? = null,
    val toForm: Named? = null,
    val fromForm: Named? = null,
    val partySpecies: Named? = null,
    val partyType: Named? = null,
    val tradeSpecies: Named? = null,
)

@Serializable
class FormDetailDto(
    val id: Int,
    val baseExp: Int? = null,
    val effort: List<ValueDto> = emptyList(),
    val abilities: List<AbilitySlotDto> = emptyList(),
)

@Serializable class AbilitySlotDto(val hidden: Boolean = false, val ability: AbilityDto? = null)

@Serializable
class AbilityDto(
    val slug: String,
    val names: List<Named> = emptyList(),
    val effects: List<TextDto> = emptyList(),
    val flavors: List<TextDto> = emptyList(),
)

@Serializable class MovesResult(val games: List<GameMovesDto>)
@Serializable class GameMovesDto(val slug: String, val moves: List<MoveSlotDto>)
@Serializable class MoveSlotDto(val level: Int = 0, val method: Named? = null, val move: MoveDto? = null)

@Serializable
class MoveDto(
    val slug: String,
    val power: Int? = null,
    val accuracy: Int? = null,
    val pp: Int? = null,
    val type: Named? = null,
    val category: Named? = null,
    val names: List<Named> = emptyList(),
)
