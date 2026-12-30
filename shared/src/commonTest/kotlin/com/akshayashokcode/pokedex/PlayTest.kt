package com.akshayashokcode.pokedex

import com.akshayashokcode.pokedex.data.AppJson
import com.akshayashokcode.pokedex.data.GoShiniesDto
import com.akshayashokcode.pokedex.data.GoSpeciesDto
import com.akshayashokcode.pokedex.data.forPokemon
import com.akshayashokcode.pokedex.data.goFormId
import com.akshayashokcode.pokedex.data.parseGoSpecies
import com.akshayashokcode.pokedex.data.toDomain
import com.akshayashokcode.pokedex.domain.Catching
import com.akshayashokcode.pokedex.domain.Daily
import com.akshayashokcode.pokedex.domain.FormKind
import com.akshayashokcode.pokedex.domain.GoLevel
import com.akshayashokcode.pokedex.domain.GoPokemon
import com.akshayashokcode.pokedex.domain.Pcm
import com.akshayashokcode.pokedex.domain.PokeType
import com.akshayashokcode.pokedex.domain.Pokedex
import com.akshayashokcode.pokedex.domain.Pokemon
import com.akshayashokcode.pokedex.domain.Quiz
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayTest {
    private fun pokemon(id: Int, kind: FormKind = FormKind.Base, slug: String = "p$id", legendary: Boolean = false, chain: Int? = id / 3) =
        Pokemon(
            id, id, slug, "P$id", "P$id", "", generation = 1 + id / 20, gameId = 1, kind, legendary, mythical = false,
            baby = false, listOf(PokeType.entries[id % 18]), List(6) { 50 + id % 50 }, 10, 100, evolvesFrom = null, chainId = chain,
        )

    private val pokedex = Pokedex((1..100).map { pokemon(it, legendary = it % 10 == 0) }, emptyList())

    @Test
    fun everyPokemonGetsADay() {
        assertEquals((1..1025).toSet(), (20_000L until 21_025L).map(Daily::speciesId).toSet())
        // The widgets repeat this sum: these are the same numbers they must give.
        assertEquals(listOf(1, 578, 130), listOf(0L, 1L, 2L).map(Daily::speciesId))
    }

    @Test
    fun quizQuestionsAreFair() {
        val random = Random(1)
        repeat(300) {
            val recent = listOf(1, 2, 3)
            val question = Quiz.question(pokedex, recent, random)
            assertEquals(4, question.options.toSet().size)
            assertTrue(question.answer in question.options)
            assertTrue(question.answer.id !in recent)
            assertTrue(question.options.none { it != question.answer && it.chainId == question.answer.chainId })
        }
    }

    @Test
    fun aSmallerRingCatchesMoreOften() {
        val ordinary = pokemon(1)
        val legendary = pokemon(10, legendary = true)
        assertTrue(Catching.chance(ordinary, 0.1f) > Catching.chance(ordinary, 1f))
        assertTrue(Catching.chance(legendary, 0.5f) < Catching.chance(ordinary, 0.5f))
        assertTrue(Catching.chance(ordinary, 0f) <= 0.95f)
        val random = Random(1)
        val wild = List(5000) { Catching.wild(pokedex, random) }
        assertTrue(wild.count { it.legendary } in 50..250) // 10% of species, but a quarter as likely.
    }

    @Test
    fun goCpMatchesTheGame() {
        // Mewtwo's published maximums.
        val mewtwo = GoPokemon(300, 182, 214, listOf(PokeType.Psychic), emptyList(), emptyList())
        assertEquals(4724, mewtwo.maxCp(GoLevel.Fifty))
        assertEquals(4178, mewtwo.maxCp(GoLevel.Forty))
        assertEquals(2387, mewtwo.maxCp(GoLevel.Raid))
    }

    @Test
    fun readsGoDataWithItsQuirks() {
        val fast = """{"id":"X_FAST","power":10,"energy":10,"durationMs":1000,"type":{"type":"POKEMON_TYPE_FIRE"},"names":{"English":"Ember"}}"""
        val big = """{"id":"Y","power":100,"energy":-50,"durationMs":2000,"type":{"type":"POKEMON_TYPE_DRAGON"},"names":{"English":"Claw"}}"""
        val stats = """{"stamina":100,"attack":100,"defense":100}"""
        val json = """{"id":"A","formId":"A","stats":$stats,"primaryType":{"type":"POKEMON_TYPE_FIRE"},"secondaryType":null,
            "quickMoves":{"X_FAST":$fast},"cinematicMoves":{"Y":$big},"eliteQuickMoves":[],"eliteCinematicMoves":{"Z":$big},
            "regionForms":[],"megaEvolutions":{"A_MEGA_X":{"id":"A_MEGA_X","stats":{"stamina":100,"attack":200,"defense":100},
            "primaryType":{"type":"POKEMON_TYPE_FIRE"},"secondaryType":{"type":"POKEMON_TYPE_DRAGON"}}}}"""
        val parsed = assertNotNull(parseGoSpecies(json))
        val species = AppJson.decodeFromString<GoSpeciesDto>(AppJson.encodeToString(GoSpeciesDto.serializer(), parsed))
        val base = assertNotNull(species.forPokemon(pokemon(1)))
        assertEquals(listOf(false, true), base.charged.map { it.elite })
        // 5 embers (10 power, 20% own-type bonus) and one claw, over 7 seconds.
        assertEquals(160 / 7.0, base.bestMoves().first().damagePerSecond, 0.001)
        val mega = assertNotNull(species.forPokemon(pokemon(2, FormKind.Mega, "a-mega-x")))
        assertEquals(200, mega.attack)
        assertEquals(base.fast, mega.fast)
        assertNull(species.forPokemon(pokemon(3, FormKind.Regional, "a-alola")))
        assertEquals("MEOWTH_GALARIAN", goFormId("meowth-galar"))
        assertEquals("31 Jan 2026", GoShiniesDto(listOf(1), "Sat, 31 Jan 2026 18:03:43 GMT").toDomain().asOf)
    }

    @Test
    fun soundSurvivesWav() {
        val sound = Pcm(1000, ShortArray(100) { if (it < 50) 0 else (it * 100).toShort() })
        val back = Pcm.fromWav(sound.toWav())
        assertEquals(1000, back.sampleRate)
        assertContentEquals(sound.samples, back.samples)
        assertContentEquals(shortArrayOf(2, 5), Pcm.mono(1000, 2, shortArrayOf(1, 3, 4, 6)).samples)
        val levels = sound.loudness(0.025f)
        assertEquals(4, levels.size)
        assertEquals(0f, levels.first())
        assertEquals(1f, levels.last())
    }
}
