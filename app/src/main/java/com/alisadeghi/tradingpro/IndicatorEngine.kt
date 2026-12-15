package com.alisadeghi.tradingpro

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** OHLCV candle consumed by the indicator engine. Feed this with real, closed market candles. */
data class MarketCandle(
    val time: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

data class UtResult(
    val buyTrail: Double?,
    val sellTrail: Double?,
    val buySignal: Boolean,
    val sellSignal: Boolean,
    val position: Int,
    val linRegOpen: Double?,
    val linRegHigh: Double?,
    val linRegLow: Double?,
    val linRegClose: Double?,
    val signalLine: Double?,
    val support: Double?,
    val resistance: Double?
)

/** Core UT Bot + LinReg implementation ported from the supplied Pine v6 formulas.
 * Signal confirmation is evaluated on the supplied closed candle. */
object IndicatorEngine {
    fun calculate(
        candles: List<MarketCandle>,
        buyMultiplier: Double = 2.0,
        buyAtrPeriod: Int = 1,
        sellMultiplier: Double = 2.0,
        sellAtrPeriod: Int = 1,
        linRegLength: Int = 11,
        signalLength: Int = 7
    ): List<UtResult> {
        if (candles.isEmpty()) return emptyList()
        val trueRanges = candles.mapIndexed { i, c ->
            if (i == 0) c.high - c.low else max(c.high - c.low, max(abs(c.high - candles[i-1].close), abs(c.low - candles[i-1].close)))
        }
        fun atr(period: Int, index: Int): Double? {
            if (period <= 0 || index + 1 < period) return null
            // Wilder's RMA, matching ta.atr after warm-up.
            var value = trueRanges.take(period).average()
            for (j in period..index) value = (value * (period - 1) + trueRanges[j]) / period
            return value
        }
        fun linreg(values: List<Double>, end: Int, length: Int): Double? {
            if (length <= 0 || end + 1 < length) return null
            val ys = (end - length + 1..end).map { values[it] }
            val n = length.toDouble()
            val xMean = (n - 1.0) / 2.0
            val yMean = ys.average()
            var numerator = 0.0
            var denominator = 0.0
            ys.forEachIndexed { x, y -> numerator += (x - xMean) * (y - yMean); denominator += (x - xMean) * (x - xMean) }
            val slope = if (denominator == 0.0) 0.0 else numerator / denominator
            return yMean + slope * ((length - 1) - xMean)
        }
        val buyTrail = MutableList<Double?>(candles.size) { null }
        val sellTrail = MutableList<Double?>(candles.size) { null }
        val out = mutableListOf<UtResult>()
        var state = 0
        candles.forEachIndexed { i, c ->
            val prevClose = if (i > 0) candles[i-1].close else c.close
            val buyAtr = atr(buyAtrPeriod, i)
            val sellAtr = atr(sellAtrPeriod, i)
            val prevBuy = if (i > 0) buyTrail[i-1] else null
            val prevSell = if (i > 0) sellTrail[i-1] else null
            if (buyMultiplier > 0 && buyAtrPeriod > 0 && buyAtr != null) {
                val loss = buyMultiplier * buyAtr
                buyTrail[i] = when {
                    prevBuy == null -> c.close - loss
                    c.close > prevBuy && prevClose > prevBuy -> max(prevBuy, c.close - loss)
                    c.close < prevBuy && prevClose < prevBuy -> min(prevBuy, c.close + loss)
                    else -> if (c.close > prevBuy) c.close - loss else c.close + loss
                }
            }
            if (sellMultiplier > 0 && sellAtrPeriod > 0 && sellAtr != null) {
                val loss = sellMultiplier * sellAtr
                sellTrail[i] = when {
                    prevSell == null -> c.close + loss
                    c.close > prevSell && prevClose > prevSell -> max(prevSell, c.close - loss)
                    c.close < prevSell && prevClose < prevSell -> min(prevSell, c.close + loss)
                    else -> if (c.close > prevSell) c.close - loss else c.close + loss
                }
            }
            val buyNow = buyTrail[i]
            val sellNow = sellTrail[i]
            val buyCross = i > 0 && buyNow != null && prevBuy != null && prevClose <= prevBuy && c.close > buyNow
            val sellCross = i > 0 && sellNow != null && prevSell != null && prevSell <= prevClose && sellNow > c.close
            val rawBuy = buyNow != null && c.close > buyNow && buyCross
            val rawSell = sellNow != null && c.close < sellNow && sellCross
            val confirmedBuy = rawBuy && state <= 0
            val confirmedSell = rawSell && state >= 0
            if (confirmedBuy) state = 1 else if (confirmedSell) state = -1
            val opens = candles.map { it.open }; val highs = candles.map { it.high }; val lows = candles.map { it.low }; val closes = candles.map { it.close }
            val lrO = linreg(opens, i, linRegLength)
            val lrH = linreg(highs, i, linRegLength)
            val lrL = linreg(lows, i, linRegLength)
            val lrC = linreg(closes, i, linRegLength)
            val lrHistory = (0..i).mapNotNull { linreg(closes, it, linRegLength) }
            val sig = if (lrHistory.size >= signalLength) lrHistory.takeLast(signalLength).average() else null
            val from = max(0, i - 49)
            out.add(UtResult(buyNow, sellNow, confirmedBuy, confirmedSell, state, lrO, lrH, lrL, lrC, sig,
                candles.subList(from, i + 1).minOfOrNull { it.low },
                candles.subList(from, i + 1).maxOfOrNull { it.high }))
        }
        return out
    }
}
