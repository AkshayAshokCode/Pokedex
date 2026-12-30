package com.akshayashokcode.pokedex

import androidx.compose.ui.window.ComposeUIViewController
import androidx.room.Room
import com.akshayashokcode.pokedex.data.PokedexDatabase
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathDirectory
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIViewController

private val container by lazy {
    AppContainer(
        // Application Support is backed up, so favourites survive moving to a new iPhone.
        database = Room.databaseBuilder<PokedexDatabase>(folder(NSApplicationSupportDirectory) + "/pokedex.db"),
        httpClient = HttpClient(Darwin),
        cachePath = folder(NSCachesDirectory),
        device = IosDevice(),
    )
}

@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController(): UIViewController = ComposeUIViewController { App(container) }

/** Called from Swift when the home-screen widget is tapped. */
@Suppress("unused")
fun openDaily() {
    container.openDaily.value = true
}

@OptIn(ExperimentalForeignApi::class)
private fun folder(directory: NSSearchPathDirectory): String = NSFileManager.defaultManager.URLForDirectory(
    directory = directory,
    inDomain = NSUserDomainMask,
    appropriateForURL = null,
    create = true,
    error = null,
)!!.path!!
