package com.alisadeghi.tradingpro

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/** Public Biquote API client. No API key is required for public market-data endpoints. */
object BiquoteRepository {
    private const val BASE = "https://biquote.io/api"

    private suspend fun get(path: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) error("Biquote HTTP $code: $body")
            body
        } finally {
            connection.disconnect()
        }
    }

    suspend fun tick(symbol: String): MarketTick {
        val json = JSONObject(get("/$symbol?allowStale=false"))
        return MarketTick(
            symbol = json.optString("symbol", symbol),
            bid = json.optDouble("bid", Double.NaN),
            ask = json.optDouble("ask", Double.NaN),
            mid = json.optDouble("mid", Double.NaN),
            dayChangePercent = json.optDouble("dayDiffPercent", Double.NaN),
            timestamp = json.optString("timestamp", ""),
            source = json.optString("source", "Biquote MT5 feed"),
            marketState = json.optString("marketState", "open"),
            stale = json.optBoolean("stale", false)
        )
    }

    suspend fun latest(symbols: List<String>): Map<String, MarketTick> {
        val query = symbols.joinToString("&") { "symbols=$it" }
        val root = JSONObject(get("/latest?$query"))
        return symbols.mapNotNull { symbol ->
            val j = root.optJSONObject(symbol) ?: return@mapNotNull null
            symbol to MarketTick(
                symbol, j.optDouble("bid", Double.NaN), j.optDouble("ask", Double.NaN),
                j.optDouble("mid", Double.NaN), j.optDouble("dayDiffPercent", Double.NaN),
                j.optString("timestamp", ""), j.optString("source", "Biquote"),
                j.optString("marketState", "open"), j.optBoolean("stale", false)
            )
        }.toMap()
    }

    suspend fun candles(symbol: String, interval: String, limit: Int = 300): List<FeedCandle> {
        val rootText = get("/$symbol/ohlc?interval=$interval&limit=$limit")
        val array = when {
            rootText.trimStart().startsWith("[") -> JSONArray(rootText)
            else -> {
                val envelope = JSONObject(rootText)
                envelope.optJSONArray("bars") ?: envelope.optJSONArray("data") ?: JSONArray()
            }
        }
        val result = mutableListOf<FeedCandle>()
        for (i in 0 until array.length()) {
            val j = array.optJSONObject(i) ?: continue
            val timeText = j.optString("openTime", "")
            val time = runCatching { Instant.parse(timeText).toEpochMilli() }.getOrNull() ?: continue
            val open = j.optDouble("open", Double.NaN)
            val high = j.optDouble("high", Double.NaN)
            val low = j.optDouble("low", Double.NaN)
            val close = j.optDouble("close", Double.NaN)
            if (listOf(open, high, low, close).any { it.isNaN() || it.isInfinite() }) continue
            result += FeedCandle(
                MarketCandle(time, open, high, low, close,
                    j.optDouble("tickVolume", j.optDouble("volume", 0.0))),
                j.optBoolean("isOpen", false)
            )
        }
        return result.sortedBy { it.candle.time }
    }
}

data class MarketTick(
    val symbol: String, val bid: Double, val ask: Double, val mid: Double,
    val dayChangePercent: Double, val timestamp: String, val source: String,
    val marketState: String, val stale: Boolean
)

data class FeedCandle(val candle: MarketCandle, val isOpen: Boolean)
