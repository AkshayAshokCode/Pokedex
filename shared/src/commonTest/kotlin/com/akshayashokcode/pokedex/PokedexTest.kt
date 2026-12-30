package com.akshayashokcode.pokedex

import com.akshayashokcode.pokedex.data.AppJson
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.data.EvolutionDto
import com.akshayashokcode.pokedex.data.IndexDto
import com.akshayashokcode.pokedex.data.Named
import com.akshayashokcode.pokedex.data.toDomain
import com.akshayashokcode.pokedex.data.toEntities
import com.akshayashokcode.pokedex.data.toMethod
import com.akshayashokcode.pokedex.domain.Category
import com.akshayashokcode.pokedex.domain.EvolutionMethod
import com.akshayashokcode.pokedex.domain.Evolutions
import com.akshayashokcode.pokedex.domain.Filter
import com.akshayashokcode.pokedex.domain.FormKind
import com.akshayashokcode.pokedex.domain.Game
import com.akshayashokcode.pokedex.domain.Level100
import com.akshayashokcode.pokedex.domain.Names
import com.akshayashokcode.pokedex.domain.PokeType
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import com.akshayashokcode.pokedex.domain.SortBy
import com.akshayashokcode.pokedex.domain.SpeciesDetail
import com.akshayashokcode.pokedex.domain.Stat
import com.akshayashokcode.pokedex.domain.TypeChart
import com.akshayashokcode.pokedex.domain.Units
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PokedexTest {
    private fun pokemon(
        id: Int,
        name: String,
        speciesId: Int = id,
        slug: String = name.lowercase().replace(' ', '-'),
        kind: FormKind = FormKind.Base,
        generation: Int = 1,
        gameId: Int = 1,
        types: List<PokeType> = listOf(PokeType.Normal),
        stats: List<Int> = List(6) { 50 },
        evolvesFrom: Int? = null,
        chainId: Int? = null,
    ) = Pokemon(
        id, speciesId, slug, name, name, "", generation, gameId, kind, legendary = false, mythical = false,
        baby = false, types, stats, height = 10, weight = 100, evolvesFrom, chainId,
    )

    private val pokedex = Pokedex(
        listOf(
            pokemon(25, "Pikachu", types = listOf(PokeType.Electric), chainId = 10),
            pokemon(26, "Raichu", types = listOf(PokeType.Electric), stats = List(6) { 80 }, evolvesFrom = 25, chainId = 10),
            pokemon(
                10100, "Alolan Raichu", speciesId = 26, slug = "raichu-alola", kind = FormKind.Regional, generation = 7,
                gameId = 17, types = listOf(PokeType.Electric, PokeType.Psychic), evolvesFrom = 25, chainId = 10,
            ),
            pokemon(669, "Flabébé", types = listOf(PokeType.Fairy), generation = 6, gameId = 15),
        ),
        listOf(Game(1, "red-blue", 1), Game(15, "x-y", 6), Game(17, "sun-moon", 7), Game(28, "red-green-japan", 1)),
    )

    private fun names(filter: Filter) = filter.apply(pokedex).map { it.name }

    @Test
    fun typeChart() {
        assertEquals(4.0, TypeChart.multiplier(PokeType.Ice, listOf(PokeType.Dragon, PokeType.Flying)))
        assertEquals(0.0, TypeChart.multiplier(PokeType.Ground, listOf(PokeType.Electric, PokeType.Flying)))
        assertEquals(0.25, TypeChart.multiplier(PokeType.Fire, listOf(PokeType.Water, PokeType.Dragon)))
        val charizard = TypeChart.matchups(listOf(PokeType.Fire, PokeType.Flying)).toMap()
        assertEquals(listOf(PokeType.Rock), charizard[4.0])
        assertEquals(listOf(PokeType.Ground), charizard[0.0])
        assertTrue(1.0 !in charizard)
        // The full chart has 51 super effective, 61 resisted and 8 immune pairs.
        val all = PokeType.entries.flatMap { a -> PokeType.entries.map { TypeChart.multiplier(a, listOf(it)) } }
        assertEquals(listOf(51, 61, 8), listOf(2.0, 0.5, 0.0).map { m -> all.count { it == m } })
    }

    @Test
    fun search() {
        assertEquals(listOf("Flabébé"), names(Filter(query = "flabebe")))
        assertEquals(listOf("Pikachu"), names(Filter(query = "#0025")))
        assertEquals(listOf("Pikachu", "Raichu"), names(Filter(query = "2")))
        assertEquals(emptyList(), names(Filter(query = "#0")))
    }

    @Test
    fun filters() {
        assertEquals(listOf("Pikachu", "Raichu", "Flabébé"), names(Filter()))
        assertEquals(listOf("Pikachu", "Raichu", "Alolan Raichu", "Flabébé"), names(Filter(showForms = true)))
        assertEquals(listOf("Alolan Raichu"), names(Filter(category = Category.Regional)))
        assertEquals(listOf("Raichu", "Pikachu", "Flabébé"), names(Filter(sort = SortBy.Speed)))
        assertEquals(listOf("Alolan Raichu"), names(Filter(showForms = true, types = setOf(PokeType.Psychic))))
    }

    @Test
    fun additionsAreNewestFirst() {
        assertEquals(listOf("sun-moon", "x-y", "red-blue"), pokedex.additions(5).map { it.game.slug })
        val paldea = Pokedex(
            listOf(pokemon(10250, "Paldean Tauros", speciesId = 128, kind = FormKind.Regional), pokemon(906, "Sprigatito")),
            listOf(Game(1, "scarlet-violet", 9)),
        )
        assertEquals(listOf("Sprigatito", "Paldean Tauros"), paldea.additions(1).single().pokemon.map { it.name })
    }

    @Test
    fun regionalFormsGetTheirOwnEvolutionStep() {
        assertEquals(1, Evolutions.steps(pokedex, 10, null).size)
        val detail = SpeciesDetail(
            null, null, null, null, null, null, emptyList(), emptyList(),
            mapOf(26 to listOf(EvolutionMethod("Use Thunder Stone", null, null), EvolutionMethod("In Alola", null, "alola"))),
            emptyMap(),
        )
        val steps = Evolutions.steps(pokedex, 10, detail)
        assertEquals(listOf("Raichu", "Alolan Raichu"), steps.map { it.to.name })
        assertEquals(listOf("Use Thunder Stone"), steps.first().methods)
    }

    @Test
    fun evolutionText() {
        fun text(dto: EvolutionDto) = dto.toMethod().description
        assertEquals("Level 16", text(EvolutionDto(trigger = Named("level-up"), minLevel = 16)))
        assertEquals(
            "Level up with high friendship at night",
            text(EvolutionDto(trigger = Named("level-up"), minHappiness = 160, time = "night")),
        )
        assertEquals("Trade holding Metal Coat", text(EvolutionDto(trigger = Named("trade"), heldItem = Named("metal-coat"))))
        assertEquals(
            "Use Rage Fist 20 times",
            text(EvolutionDto(trigger = Named("use-move"), usedMove = Named("rage-fist"), minMoveCount = 20)),
        )
    }

    @Test
    fun indexParsing() {
        val json = """{"games":[{"id":25,"slug":"scarlet-violet","gen":9},{"id":31,"slug":"mega-dimension","gen":9}],
            "species":[{"id":448,"slug":"lucario","gen":4,"from":447,"chain":232,"legendary":false,"extra":1,
            "names":[{"name":"Lucario","genus":"Aura Pokémon"}],"pokemon":[
            {"id":448,"slug":"lucario","main":true,"height":12,"weight":540,"types":[{"type":{"name":"fighting"}},{"type":{"name":"steel"}}],
             "stats":[{"v":70},{"v":110},{"v":70},{"v":115},{"v":70},{"v":90}],"forms":[{"mega":false,"game":25,"names":[]}]},
            {"id":10310,"slug":"lucario-mega-z","main":false,"height":null,"weight":null,"types":[],
             "stats":[],"forms":[{"mega":true,"game":31,"names":[{"form":"Mega","full":"Mega Lucario Z"}]}]}]},
            {"id":1007,"slug":"koraidon","gen":9,"names":[{"name":"Koraidon"}],"pokemon":[
            {"id":1007,"slug":"koraidon","main":true},{"id":10264,"slug":"koraidon-limited-build","main":false}]}]}"""
        val all = AppJson.decodeFromString<IndexDto>(json).toEntities().map { it.toDomain() }
        assertEquals(listOf("Lucario", "Mega Lucario Z", "Koraidon"), all.map { it.name })
        assertEquals(listOf(4, 9, 9), all.map { it.generation })
        assertEquals(FormKind.Mega, all[1].kind)
        assertEquals(525, all[0].total)
        assertEquals(PokeType.Normal, all[1].primaryType)
    }

    @Test
    fun text() {
        assertEquals("Z-A: Mega Dimension", Game(31, "mega-dimension", 9).name)
        assertEquals("Some Future Game", Names.game("some-future-game"))
        assertEquals("X", Names.generation(10))
        assertEquals("a Pokémon with two lines", Names.cleanText("a Poké\u00AD\nmon\nwith\u000Ctwo  lines"))
        assertEquals("1.7 m", Units.metres(17))
        assertEquals("5′07″", Units.feet(17))
        assertEquals("0.4 m", Units.metres(4))
    }

    @Test
    fun level100() {
        // Garchomp, checked against the games.
        assertEquals(326..420, Level100.range(Stat.Hp, 108))
        assertEquals(238..394, Level100.range(Stat.Attack, 130))
        assertEquals(1..1, Level100.range(Stat.Hp, 1))
    }

    @Test
    fun artworkFallsBackWithoutLosingTheOfficialPicture() {
        val urls = Artwork.Official.urlsWithFallback(25)
        assertTrue(urls.first().endsWith("official-artwork/25.png"))
        assertEquals(urls.size, urls.distinct().size)
    }
}
