package com.ios26.widgets

import android.content.Context

/** Jenis kartu yang bisa ditumpuk di widget. */
enum class Card(val key: String, val label: String) {
    CLOCK("clock", "Jam"),
    CALENDAR("calendar", "Kalender"),
    WEATHER("weather", "Cuaca"),
    BATTERY("battery", "Baterai"),
    NOTES("notes", "Catatan"),
    PHOTOS("photos", "Foto"),
    GOOGLE("google", "Google"),
    MUSIC("music", "Musik");

    companion object {
        fun fromKey(k: String): Card? = values().firstOrNull { it.key == k }
    }
}

/** Penyimpanan pengaturan sederhana (SharedPreferences). */
object Prefs {
    private const val NAME = "ios26"
    private const val K_ORDER = "order"
    private const val K_ENABLED = "enabled"
    private const val K_NOTE = "note"
    private const val K_CITY = "city"
    private const val K_LAT = "lat"
    private const val K_LON = "lon"
    private const val K_WEATHER_CACHE = "weather_cache"
    private const val K_WEATHER_TIME = "weather_time"

    private fun sp(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** Urutan semua kartu (termasuk yang nonaktif). */
    fun order(c: Context): List<Card> {
        val saved = sp(c).getString(K_ORDER, null)
            ?.split(",")?.mapNotNull { Card.fromKey(it) } ?: emptyList()
        val rest = Card.values().filter { it !in saved }
        return saved + rest
    }

    fun enabledSet(c: Context): Set<Card> {
        val s = sp(c).getString(K_ENABLED, null) ?: return Card.values().toSet()
        return s.split(",").mapNotNull { Card.fromKey(it) }.toSet()
    }

    /** Kartu aktif sesuai urutan. */
    fun cards(c: Context): List<Card> {
        val en = enabledSet(c)
        return order(c).filter { it in en }
    }

    fun save(c: Context, order: List<Card>, enabled: Set<Card>) {
        sp(c).edit()
            .putString(K_ORDER, order.joinToString(",") { it.key })
            .putString(K_ENABLED, enabled.joinToString(",") { it.key })
            .apply()
    }

    fun note(c: Context): String = sp(c).getString(K_NOTE, "") ?: ""
    fun setNote(c: Context, v: String) = sp(c).edit().putString(K_NOTE, v).apply()

    fun city(c: Context): String = sp(c).getString(K_CITY, "Jakarta") ?: "Jakarta"
    fun lat(c: Context): Double = sp(c).getFloat(K_LAT, -6.2088f).toDouble()
    fun lon(c: Context): Double = sp(c).getFloat(K_LON, 106.8456f).toDouble()
    fun setLocation(c: Context, name: String, lat: Double, lon: Double) {
        sp(c).edit().putString(K_CITY, name)
            .putFloat(K_LAT, lat.toFloat()).putFloat(K_LON, lon.toFloat())
            .remove(K_WEATHER_CACHE).remove(K_WEATHER_TIME).apply()
    }

    fun weatherCache(c: Context): Pair<String, Long>? {
        val s = sp(c).getString(K_WEATHER_CACHE, null) ?: return null
        return s to sp(c).getLong(K_WEATHER_TIME, 0L)
    }
    fun setWeatherCache(c: Context, json: String) {
        sp(c).edit().putString(K_WEATHER_CACHE, json)
            .putLong(K_WEATHER_TIME, System.currentTimeMillis()).apply()
    }
}
