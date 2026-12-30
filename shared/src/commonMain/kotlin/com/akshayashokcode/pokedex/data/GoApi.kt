package com.akshayashokcode.pokedex.data

import com.akshayashokcode.pokedex.domain.FormKind
import com.akshayashokcode.pokedex.domain.GoMove
import com.akshayashokcode.pokedex.domain.GoPokemon
import com.akshayashokcode.pokedex.domain.GoShinies
import com.akshayashokcode.pokedex.domain.PokeType
import com.akshayashokcode.pokedex.domain.Pokemon
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Pokémon GO has no official API. These are two fan projects that publish the game's data. */
class GoApi(private val client: HttpClient) {
    /** Null when Pokémon GO has no data for this species. */
    suspend fun species(id: Int): GoSpeciesDto? {
        val response = client.get("https://pokemon-go-api.github.io/pokemon-go-api/api/pokedex/id/$id.json")
        if (response.status == HttpStatusCode.NotFound) return null
        return parseGoSpecies(response.text())
    }

    suspend fun shinies(): GoShiniesDto {
        val response = client.get("https://pogoapi.net/api/v1/shiny_pokemon.json")
        val ids = AppJson.parseToJsonElement(response.text()).jsonObject.keys.mapNotNull { it.toIntOrNull() }
        return GoShiniesDto(ids, response.headers[HttpHeaders.LastModified])
    }

    private suspend fun HttpResponse.text(): String {
        check(status.isSuccess()) { "Pokémon GO data answered $status" }
        return bodyAsText()
    }
}

/** Only what the app shows: the original is about 70 KB per species, mostly translations. */
@Serializable class GoSpeciesDto(val base: GoFormDto, val forms: List<GoFormDto>)

@Serializable
class GoFormDto(
    val id: String,
    val attack: Int,
    val defense: Int,
    val stamina: Int,
    val types: List<String>,
    val fast: List<GoMoveDto>,
    val charged: List<GoMoveDto>,
)

@Serializable
class GoMoveDto(val name: String, val type: String?, val power: Int, val energy: Int, val ms: Int, val elite: Boolean)

/** [modified] is the HTTP date of the list, such as "Sat, 31 Jan 2026 18:03:43 GMT". */
@Serializable class GoShiniesDto(val species: List<Int>, val modified: String?)

fun GoShiniesDto.toDomain() = GoShinies(species.toSet(), modified?.split(' ')?.takeIf { it.size > 3 }?.let { "${it[1].trimStart('0')} ${it[2]} ${it[3]}" })

fun parseGoSpecies(json: String): GoSpeciesDto? {
    val root = AppJson.parseToJsonElement(json) as? JsonObject ?: return null
    val base = root.toForm(null) ?: return null
    val variants = root.children("regionForms") + root.children("megaEvolutions")
    return GoSpeciesDto(base, variants.mapNotNull { (key, value) -> (value as? JsonObject)?.toForm(base, key) })
}

/** The source writes an empty map as a list, so anything that isn't an object counts as empty. */
private fun JsonObject.children(key: String): Map<String, JsonElement> = (get(key) as? JsonObject).orEmpty()

private fun JsonObject.toForm(base: GoFormDto?, key: String? = null): GoFormDto? {
    val stats = get("stats") as? JsonObject ?: return null
    fun stat(name: String) = stats[name]?.jsonPrimitive?.intOrNull ?: 0
    val fast = moves("quickMoves", false) + moves("eliteQuickMoves", true)
    val charged = moves("cinematicMoves", false) + moves("eliteCinematicMoves", true)
    return GoFormDto(
        id = key ?: text("formId") ?: text("id").orEmpty(),
        attack = stat("attack"),
        defense = stat("defense"),
        stamina = stat("stamina"),
        types = listOfNotNull(type("primaryType"), type("secondaryType")),
        // Mega forms list no moves of their own: they keep the ones they had.
        fast = fast.ifEmpty { base?.fast.orEmpty() },
        charged = charged.ifEmpty { base?.charged.orEmpty() },
    )
}

private fun JsonObject.moves(key: String, elite: Boolean) = children(key).values.filterIsInstance<JsonObject>().map { move ->
    fun number(name: String) = move[name]?.jsonPrimitive?.intOrNull ?: 0
    GoMoveDto(
        name = (move["names"] as? JsonObject)?.text("English") ?: move.text("id").orEmpty(),
        type = move.type("type"),
        power = number("power"),
        energy = number("energy"),
        ms = number("durationMs"),
        elite = elite,
    )
}

private fun JsonObject.text(key: String) = get(key)?.let { it as? kotlinx.serialization.json.JsonPrimitive }?.contentOrNull

private fun JsonObject.type(key: String) =
    (get(key) as? JsonObject)?.text("type")?.removePrefix("POKEMON_TYPE_")?.lowercase()

/** Null when GO's data doesn't have this form. */
fun GoSpeciesDto.forPokemon(pokemon: Pokemon): GoPokemon? {
    if (pokemon.kind == FormKind.Base) return base.toDomain()
    val id = goFormId(pokemon.slug)
    return forms.firstOrNull { it.id == id }?.toDomain()
}

/** "raichu-alola" is RAICHU_ALOLA in Pokémon GO, but "meowth-galar" is MEOWTH_GALARIAN. */
fun goFormId(slug: String): String = slug.uppercase().split('-').joinToString("_") {
    when (it) {
        "GALAR" -> "GALARIAN"
        "HISUI" -> "HISUIAN"
        else -> it
    }
}

private fun GoFormDto.toDomain() = GoPokemon(
    attack, defense, stamina, types.mapNotNull(PokeType::from), fast.map { it.toDomain() }, charged.map { it.toDomain() },
)

private fun GoMoveDto.toDomain() = GoMove(name, type?.let(PokeType::from), power, energy, ms / 1000.0, elite)
