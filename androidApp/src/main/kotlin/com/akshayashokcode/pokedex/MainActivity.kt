package com.akshayashokcode.pokedex

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Not again when the screen is only being rebuilt.
        if (savedInstanceState == null) openDaily(intent)
        setContent { App((application as PokedexApplication).container) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openDaily(intent)
    }

    private fun openDaily(intent: Intent) {
        if (intent.action == ACTION_DAILY) (application as PokedexApplication).container.openDaily.value = true
    }

    companion object {
        const val ACTION_DAILY = "com.akshayashokcode.pokedex.DAILY"
    }
}
