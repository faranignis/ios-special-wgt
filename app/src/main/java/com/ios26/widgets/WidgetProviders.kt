package com.ios26.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews

abstract class BaseProvider(private val wide: Boolean) : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) mgr.updateAppWidget(id, buildViews(context, id))
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.stack)
        Ticker.schedule(context)
    }

    override fun onEnabled(context: Context) {
        Ticker.schedule(context)
    }

    override fun onDisabled(context: Context) {
        if (!Ticker.hasWidgets(context)) Ticker.cancel(context)
    }

    private fun buildViews(ctx: Context, id: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_stack)
        val svc = Intent(ctx, StackService::class.java)
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        svc.putExtra(StackService.EXTRA_WIDE, wide)
        svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
        rv.setRemoteAdapter(R.id.stack, svc)
        rv.setEmptyView(R.id.stack, R.id.empty)

        val tpl = Intent(ctx, LaunchActivity::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        rv.setPendingIntentTemplate(R.id.stack, PendingIntent.getActivity(ctx, 0, tpl, flags))
        return rv
    }
}

class SmallProvider : BaseProvider(false)
class WideProvider : BaseProvider(true)

/** Menjadwalkan penyegaran berkala (jam butuh per menit). */
object Ticker {
    private const val ACTION = "com.ios26.widgets.TICK"

    private fun pi(ctx: Context): PendingIntent {
        val i = Intent(ctx, TickReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(ctx, 1, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun hasWidgets(ctx: Context): Boolean {
        val m = AppWidgetManager.getInstance(ctx)
        return listOf(SmallProvider::class.java, WideProvider::class.java).any {
            m.getAppWidgetIds(ComponentName(ctx, it)).isNotEmpty()
        }
    }

    fun schedule(ctx: Context) {
        if (!hasWidgets(ctx)) return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val clockOn = Card.CLOCK in Prefs.cards(ctx)
        val step = if (clockOn) 60_000L else 15 * 60_000L
        val next = (now / step + 1) * step
        am.setAndAllowWhileIdle(AlarmManager.RTC, next, pi(ctx))
    }

    fun cancel(ctx: Context) {
        (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(ctx))
    }

    fun refreshAll(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        for (cls in listOf(SmallProvider::class.java, WideProvider::class.java)) {
            val ids = m.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isNotEmpty()) m.notifyAppWidgetViewDataChanged(ids, R.id.stack)
        }
    }
}

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Ticker.refreshAll(context)
        Ticker.schedule(context)
    }
}
