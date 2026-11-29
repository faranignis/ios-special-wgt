package com.ios26.widgets

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** Menyuplai kartu ke StackView pada widget. */
class StackService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsService.RemoteViewsFactory =
        Factory(applicationContext, intent.getBooleanExtra(EXTRA_WIDE, false))

    private class Factory(private val ctx: Context, private val wide: Boolean) :
        RemoteViewsService.RemoteViewsFactory {
        private var cards: List<Card> = emptyList()
        private var weather: WeatherData? = null

        override fun onCreate() {}

        // Dijalankan di thread latar, jadi aman untuk akses jaringan.
        override fun onDataSetChanged() {
            cards = Prefs.cards(ctx)
            weather = if (Card.WEATHER in cards) WeatherRepo.get(ctx) else null
        }

        override fun onDestroy() {}
        override fun getCount(): Int = cards.size

        override fun getViewAt(position: Int): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_item)
            val card = cards.getOrNull(position) ?: return rv
            rv.setImageViewBitmap(R.id.card_image, CardRenderer.render(ctx, card, wide, weather))
            rv.setOnClickFillInIntent(R.id.card_image, Intent().putExtra(LaunchActivity.EXTRA_CARD, card.key))
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }

    companion object {
        const val EXTRA_WIDE = "wide"
    }
}
