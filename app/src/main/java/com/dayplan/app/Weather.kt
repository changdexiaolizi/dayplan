package com.dayplan.app

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.Month

/** 天气：open-meteo，免 key。城市名用时先换经纬度。 */
object Weather {

    data class Data(
        val city: String,
        val temp: Double,
        val feels: Double,
        val code: Int,
        val wind: Double,
        val pop: Int,
        val tmax: Double,
        val tmin: Double
    )

    fun fetch(onDone: (Data?) -> Unit) {
        val city = Store.city()
        val lat = Store.lat()
        val lon = Store.lon()
        if (city.isEmpty() || (lat == 0.0 && lon == 0.0)) {
            onDone(null)
            return
        }
        Thread {
            val d = runCatching { query(city, lat, lon) }.getOrNull()
            Handler(Looper.getMainLooper()).post { onDone(d) }
        }.start()
    }

    fun geocode(name: String, onDone: (Triple<String, Double, Double>?) -> Unit) {
        val q = name.trim()
        if (q.isEmpty()) {
            onDone(null)
            return
        }
        Thread {
            val r = runCatching {
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=" +
                    URLEncoder.encode(q, "UTF-8") + "&count=1&language=zh&format=json"
                val jo = JSONObject(get(url))
                val arr = jo.optJSONArray("results") ?: return@runCatching null
                if (arr.length() == 0) return@runCatching null
                val o = arr.getJSONObject(0)
                val label = o.optString("name", q)
                val admin = o.optString("admin1", "")
                val display = if (admin.isNotEmpty() && admin != label) "$label · $admin" else label
                Triple(display, o.getDouble("latitude"), o.getDouble("longitude"))
            }.getOrNull()
            Handler(Looper.getMainLooper()).post { onDone(r) }
        }.start()
    }

    private fun query(city: String, lat: Double, lon: Double): Data {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=1"
        val jo = JSONObject(get(url))
        val cur = jo.getJSONObject("current")
        val daily = jo.getJSONObject("daily")
        return Data(
            city = city,
            temp = cur.getDouble("temperature_2m"),
            feels = cur.getDouble("apparent_temperature"),
            code = cur.getInt("weather_code"),
            wind = cur.optDouble("wind_speed_10m", 0.0),
            pop = daily.optJSONArray("precipitation_probability_max")?.optInt(0, 0) ?: 0,
            tmax = daily.optJSONArray("temperature_2m_max")?.optDouble(0, 0.0) ?: 0.0,
            tmin = daily.optJSONArray("temperature_2m_min")?.optDouble(0, 0.0) ?: 0.0
        )
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.setRequestProperty("Accept", "application/json")
        try {
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use(BufferedReader::readText)
        } finally {
            conn.disconnect()
        }
    }

    fun season(): String {
        val m = LocalDate.now().month
        return when (m) {
            Month.MARCH, Month.APRIL, Month.MAY -> "春天"
            Month.JUNE, Month.JULY, Month.AUGUST -> "夏天"
            Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER -> "秋天"
            else -> "冬天"
        }
    }

    fun describe(code: Int): String = when (code) {
        0 -> "晴"
        1 -> "晴间多云"
        2 -> "多云"
        3 -> "阴"
        45, 48 -> "有雾"
        51, 53, 55 -> "毛毛雨"
        56, 57, 66, 67 -> "冻雨"
        61 -> "小雨"
        63 -> "中雨"
        65 -> "大雨"
        71 -> "小雪"
        73 -> "中雪"
        75 -> "大雪"
        77 -> "雪粒"
        80 -> "阵雨"
        81 -> "强阵雨"
        82 -> "暴雨"
        85, 86 -> "阵雪"
        95 -> "雷阵雨"
        96, 99 -> "雷暴冰雹"
        else -> "未知"
    }

    private fun wet(code: Int): Boolean = code in setOf(
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99
    )

    fun clothing(d: Data): String {
        val t = d.feels
        val base = when {
            t >= 30 -> "短袖短裤，正午别久晒，多喝水"
            t >= 26 -> "短袖就行，室内备一件薄外套"
            t >= 22 -> "长袖或薄 T 恤，早晚加件薄外套"
            t >= 18 -> "薄外套 / 卫衣"
            t >= 14 -> "卫衣加薄夹克"
            t >= 10 -> "夹克或薄毛衣，怕冷加一层"
            t >= 5 -> "厚外套、毛衣"
            t >= 0 -> "羽绒服或厚呢大衣，围巾"
            t >= -10 -> "羽绒服加保暖内衣，帽子和手套"
            else -> "最厚的羽绒服，出门别久留"
        }
        val extra = StringBuilder()
        if (wet(d.code)) extra.append("，带伞")
        if (d.wind >= 25) extra.append("，风大注意防风")
        if (d.tmax - d.tmin >= 10) extra.append("，昼夜温差大")
        return base + extra
    }
}
