package com.akshayashokcode.pokedex.data

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pokemon")
data class PokemonEntity(
    @PrimaryKey val id: Int,
    val speciesId: Int,
    val slug: String,
    val name: String,
    val speciesName: String,
    val genus: String,
    val generation: Int,
    val gameId: Int,
    val kind: String,
    val legendary: Boolean,
    val mythical: Boolean,
    val baby: Boolean,
    /** Comma-separated type slugs. */
    val types: String,
    /** Comma-separated base stats, in the games' order. */
    val stats: String,
    val height: Int,
    val weight: Int,
    val evolvesFrom: Int?,
    val chainId: Int?,
)

@Entity(tableName = "game")
data class GameEntity(@PrimaryKey val id: Int, val slug: String, val generation: Int)

@Entity(tableName = "favourite")
data class FavouriteEntity(@PrimaryKey val pokemonId: Int, val addedAt: Long)

/** A PokeAPI answer, kept as JSON: details are always read whole, never queried. */
@Entity(tableName = "response")
data class ResponseEntity(@PrimaryKey val key: String, val json: String, val fetchedAt: Long)

@Dao
abstract class PokedexDao {
    @Query("SELECT * FROM pokemon ORDER BY speciesId, id")
    abstract fun pokemon(): Flow<List<PokemonEntity>>

    @Query("SELECT COUNT(*) FROM pokemon")
    abstract suspend fun pokemonCount(): Int

    @Query("SELECT * FROM game")
    abstract fun games(): Flow<List<GameEntity>>

    @Upsert
    abstract suspend fun upsertPokemon(pokemon: List<PokemonEntity>)

    @Upsert
    abstract suspend fun upsertGames(games: List<GameEntity>)

    @Transaction
    open suspend fun saveIndex(games: List<GameEntity>, pokemon: List<PokemonEntity>) {
        upsertGames(games)
        upsertPokemon(pokemon)
    }

    @Query("SELECT pokemonId FROM favourite ORDER BY addedAt DESC")
    abstract fun favourites(): Flow<List<Int>>

    @Upsert
    abstract suspend fun addFavourite(favourite: FavouriteEntity)

    @Query("DELETE FROM favourite WHERE pokemonId = :id")
    abstract suspend fun removeFavourite(id: Int): Int

    @Query("SELECT * FROM response WHERE `key` = :key")
    abstract suspend fun response(key: String): ResponseEntity?

    @Upsert
    abstract suspend fun saveResponse(response: ResponseEntity)
}

@Database(
    entities = [PokemonEntity::class, GameEntity::class, FavouriteEntity::class, ResponseEntity::class],
    version = 1,
)
@ConstructedBy(PokedexDatabaseConstructor::class)
abstract class PokedexDatabase : RoomDatabase() {
    abstract fun dao(): PokedexDao
}

// Room generates the actual implementations.
@Suppress("KotlinNoActualForExpect")
expect object PokedexDatabaseConstructor : RoomDatabaseConstructor<PokedexDatabase> {
    override fun initialize(): PokedexDatabase
}
