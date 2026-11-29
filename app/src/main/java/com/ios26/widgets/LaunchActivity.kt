package com.ios26.widgets

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock

/** Aktivitas tak terlihat: membuka aplikasi yang sesuai dengan kartu yang diketuk. */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val card = Card.fromKey(intent.getStringExtra(EXTRA_CARD) ?: "")
        val target: Intent = when (card) {
            Card.CLOCK -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            Card.CALENDAR -> Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/${System.currentTimeMillis()}"))
            Card.BATTERY -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            Card.GOOGLE -> Intent(Intent.ACTION_WEB_SEARCH)
            Card.MUSIC -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
            else -> Intent(this, MainActivity::class.java)
        }
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(target)
        } catch (e: Exception) {
            // aplikasi tujuan tidak ada: buka aplikasi ini
            try {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: ActivityNotFoundException) {
            }
        }
        finish()
    }

    companion object {
        const val EXTRA_CARD = "card"
    }
}
