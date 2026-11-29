package com.ios26.widgets

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

data class HourPoint(val label: String, val code: Int, val isDay: Boolean, val temp: Int)

data class WeatherData(
    val city: String,
    val temp: Int,
    val code: Int,
    val isDay: Boolean,
    val hi: Int,
    val lo: Int,
    val hours: List<HourPoint>
)

/** Cuaca dari Open-Meteo (gratis, tanpa API key). */
object WeatherRepo {
    private const val TTL = 30 * 60 * 1000L

    /** Dipanggil dari thread latar (RemoteViewsFactory). Boleh memblok. */
    fun get(ctx: Context): WeatherData? {
        val cache = Prefs.weatherCache(ctx)
        if (cache != null && System.currentTimeMillis() - cache.second < TTL) {
            parse(ctx, cache.first)?.let { return it }
        }
        val fresh = try { fetch(Prefs.lat(ctx), Prefs.lon(ctx)) } catch (e: Exception) { null }
        if (fresh != null) {
            Prefs.setWeatherCache(ctx, fresh)
            parse(ctx, fresh)?.let { return it }
        }
        // jaringan gagal: pakai cache lama kalau ada
        return cache?.let { parse(ctx, it.first) }
    }

    private fun fetch(lat: Double, lon: Double): String {
        val u = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=2"
        return httpGet(u)
    }

    fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        try {
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(ctx: Context, json: String): WeatherData? {
        return try {
            val o = JSONObject(json)
            val cur = o.getJSONObject("current")
            val daily = o.getJSONObject("daily")
            val hourly = o.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val temps = hourly.getJSONArray("temperature_2m")
            val codes = hourly.getJSONArray("weather_code")
            val days = hourly.getJSONArray("is_day")
            val nowStr = cur.getString("time") // yyyy-MM-ddTHH:mm
            val nowHour = nowStr.substring(0, 13)
            var start = 0
            for (i in 0 until times.length()) {
                if (times.getString(i).startsWith(nowHour)) { start = i; break }
            }
            val hours = ArrayList<HourPoint>()
            var i = start + 1
            while (i < times.length() && hours.size < 5) {
                val t = times.getString(i)
                val h = t.substring(11, 13)
                hours.add(
                    HourPoint(
                        label = h,
                        code = codes.getInt(i),
                        isDay = days.getInt(i) == 1,
                        temp = temps.getDouble(i).roundToInt()
                    )
                )
                i++
            }
            WeatherData(
                city = Prefs.city(ctx),
                temp = cur.getDouble("temperature_2m").roundToInt(),
                code = cur.getInt("weather_code"),
                isDay = cur.getInt("is_day") == 1,
                hi = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
                lo = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
                hours = hours
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Cari kota lewat geocoding Open-Meteo. Hasil: (nama, lat, lon) atau null. */
    fun geocode(name: String): Triple<String, Double, Double>? {
        return try {
            val q = URLEncoder.encode(name, "UTF-8")
            val r = JSONObject(httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=id"))
            val res = r.optJSONArray("results") ?: return null
            if (res.length() == 0) return null
            val f = res.getJSONObject(0)
            Triple(f.getString("name"), f.getDouble("latitude"), f.getDouble("longitude"))
        } catch (e: Exception) {
            null
        }
    }

    /** Kode cuaca WMO -> nama aset ikon (paket ikon dari file pengguna). */
    fun iconAsset(code: Int, isDay: Boolean): String {
        val n = when (code) {
            0 -> return if (isDay) "Weather/weather_0_0.png" else "Weather/weather_0_1.png"
            1, 2 -> return if (isDay) "Weather/weather_1_0.png" else "Weather/weather_1_1.png"
            3 -> "2"
            45, 48 -> "3"
            51, 53, 55, 56, 57 -> "4"
            61, 63 -> "5"
            65 -> "6"
            66, 67 -> "22"
            71, 73, 75, 77, 85, 86 -> "12"
            80, 81, 82 -> "8"
            95, 96, 99 -> "7"
            else -> "2"
        }
        return "Weather/weather_$n.png"
    }

    fun describe(code: Int): String = when (code) {
        0 -> "Cerah"
        1 -> "Cerah berawan"
        2 -> "Berawan sebagian"
        3 -> "Berawan"
        45, 48 -> "Berkabut"
        51, 53, 55, 56, 57 -> "Gerimis"
        61, 63 -> "Hujan"
        65 -> "Hujan lebat"
        66, 67 -> "Hujan es"
        71, 73, 75, 77, 85, 86 -> "Salju"
        80, 81, 82 -> "Hujan deras"
        95, 96, 99 -> "Badai petir"
        else -> "Berawan"
    }
}
