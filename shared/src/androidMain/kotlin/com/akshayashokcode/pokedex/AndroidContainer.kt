package com.akshayashokcode.pokedex

import android.content.Context
import androidx.room.Room
import com.akshayashokcode.pokedex.data.PokedexDatabase
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

fun createContainer(context: Context): AppContainer {
    val app = context.applicationContext
    return AppContainer(
        database = Room.databaseBuilder<PokedexDatabase>(app, app.getDatabasePath("pokedex.db").absolutePath),
        httpClient = HttpClient(OkHttp),
        cachePath = app.cacheDir.absolutePath,
        device = AndroidDevice(app),
    )
}
