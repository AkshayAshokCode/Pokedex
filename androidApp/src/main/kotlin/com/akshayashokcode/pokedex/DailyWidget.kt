package com.akshayashokcode.pokedex

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.akshayashokcode.pokedex.data.Artwork
import com.akshayashokcode.pokedex.domain.Daily
import com.akshayashokcode.pokedex.ui.color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId

/** The Pokémon of the day. Tapping it opens the app, ready to catch it. */
class DailyWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Android allows a widget about ten seconds to update.
                withTimeoutOrNull(9_000) { update(context, manager, ids) }
            } finally {
                pending.finish()
            }
        }
        updateAtMidnight(context, ids)
    }

    private suspend fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val container = (context.applicationContext as PokedexApplication).container
        val pokedex = container.repository.pokedex.filterNotNull().first()
        val pokemon = pokedex.byId[Daily.speciesId(container.device.today())] ?: return
        val views = RemoteViews(context.packageName, R.layout.daily_widget)
        views.setTextViewText(R.id.name, pokemon.name)
        views.setInt(R.id.background, "setColorFilter", lerp(Color.White, pokemon.primaryType.color, 0.55f).toArgb())
        val open = Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_DAILY)
        views.setOnClickPendingIntent(
            R.id.widget, PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
        // Show the name straight away, then the picture once it is here.
        manager.updateAppWidget(ids, views)
        val picture = Artwork.Official.urls(pokemon.id).firstNotNullOfOrNull(::download) ?: return
        views.setImageViewBitmap(R.id.picture, picture)
        manager.updateAppWidget(ids, views)
    }

    private fun download(url: String): Bitmap? = runCatching {
        val connection = URL(url).openConnection().apply { connectTimeout = 3_000; readTimeout = 3_000 }
        connection.getInputStream().use(BitmapFactory::decodeStream)
    }.getOrNull()

    /** An approximate alarm that doesn't wake the phone: nobody is looking at a sleeping one. */
    private fun updateAtMidnight(context: Context, ids: IntArray) {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .setComponent(ComponentName(context, DailyWidget::class.java))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        context.getSystemService(AlarmManager::class.java).set(
            AlarmManager.RTC, midnight,
            PendingIntent.getBroadcast(context, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
    }
}
