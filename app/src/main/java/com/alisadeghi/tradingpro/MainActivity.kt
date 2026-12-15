package com.alisadeghi.tradingpro

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.DecimalFormat

private val Bg = Color(0xFF111216)
private val Panel = Color(0xFF191B21)
private val Muted = Color(0xFF9296A2)
private val Green = Color(0xFF16B99A)
private val Red = Color(0xFFE45D70)
private val White = Color(0xFFF4F5F7)
private val priceFormat = DecimalFormat("#,##0.000")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TradingApp() }
    }
}

private data class WatchItem(val symbol: String, val title: String, val mark: String)
private val watchItems = listOf(
    WatchItem("NVDA", "NVIDIA Corporation", "◉"),
    WatchItem("MSFT", "Microsoft Corporation", "▦"),
    WatchItem("AMZN", "Amazon.com, Inc.", "a"),
    WatchItem("TSLA", "Tesla, Inc.", "T"),
    WatchItem("GBPNZD", "GBP / NZD", "🇬🇧"),
    WatchItem("EURUSD", "EUR / USD", "🇪🇺"),
    WatchItem("XAUUSD", "Gold / US Dollar", "Au"),
    WatchItem("USDJPY", "USD / JPY", "🇺🇸"),
    WatchItem("USDCAD", "USD / CAD", "🇨🇦")
)

@Composable
fun TradingApp() {
    var selected by remember { mutableStateOf("Watchlist") }
    var timeframe by remember { mutableStateOf("5m") }
    var selectedSymbol by remember { mutableStateOf("XAUUSD") }
    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, onBackground = White, onSurface = White, primary = Green, secondary = Red)) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF15171C), contentColor = White) {
                    listOf("Watchlist", "Chart", "Quant", "Alerts", "Menu").forEach { label ->
                        val icon = when (label) {
                            "Watchlist" -> Icons.Default.FormatListBulleted
                            "Chart" -> Icons.Default.CandlestickChart
                            "Quant" -> Icons.Default.AutoAwesome
                            "Alerts" -> Icons.Default.Notifications
                            else -> Icons.Default.Menu
                        }
                        NavigationBarItem(selected == label, { selected = label }, icon = { Icon(icon, label) }, label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Green, selectedTextColor = White, unselectedIconColor = Muted, unselectedTextColor = Muted, indicatorColor = Color(0xFF292D35)))
                    }
                }
            }
        ) { padding ->
            when (selected) {
                "Watchlist" -> WatchlistScreen(Modifier.padding(padding)) { selectedSymbol = it; selected = "Chart" }
                "Chart" -> ChartScreen(Modifier.padding(padding), selectedSymbol, timeframe) { timeframe = it }
                "Quant" -> SimpleScreen(Modifier.padding(padding), "Quant", "تحلیل‌های کمی در نسخه‌های بعدی تکمیل می‌شوند.")
                "Alerts" -> SimpleScreen(Modifier.padding(padding), "Alerts", "هشدارهای UT Bot هنگام دریافت کندل بسته‌شده و فعال بودن برنامه ارسال می‌شوند.")
                else -> SimpleScreen(Modifier.padding(padding), "Menu", "منبع قیمت: Biquote · داده عمومی MT5")
            }
        }
    }
}

@Composable
fun WatchlistScreen(modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    var ticks by remember { mutableStateOf<Map<String, MarketTick>>(emptyMap()) }
    var feedError by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { BiquoteRepository.latest(watchItems.map { it.symbol }) }
                .onSuccess { ticks = it; feedError = "" }
                .onFailure { feedError = "Live feed unavailable · retrying" }
            delay(15_000)
        }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("US tech leaders", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = {}) { Icon(Icons.Default.Add, null, tint = White) }
            IconButton(onClick = {}) { Icon(Icons.Default.MoreHoriz, null, tint = White) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(bottom = 20.dp)) {
            Text("My Watchlist", color = Muted, fontSize = 13.sp)
            Text("Crypto majors", color = Muted, fontSize = 13.sp)
            Text("US tech leaders", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SYMBOL", color = Muted, fontSize = 12.sp)
            Text("LAST · CHG%", color = Muted, fontSize = 12.sp)
        }
        if (feedError.isNotEmpty()) Text(feedError, color = Color(0xFFFFC857), fontSize = 11.sp)
        LazyColumn {
            items(watchItems) { item ->
                val tick = ticks[item.symbol]
                val valid = tick != null && tick.mid.isFinite()
                val up = tick?.dayChangePercent?.let { it >= 0 } ?: true
                Row(Modifier.fillMaxWidth().clickable { onSelect(item.symbol) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).background(Color(0xFF242832), CircleShape), contentAlignment = Alignment.Center) {
                        Text(item.mark, color = if (item.symbol == "XAUUSD") Color(0xFFFFD43B) else White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(item.symbol, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(item.title, color = Muted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (valid) priceFormat.format(tick!!.mid) else "—", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (valid && tick!!.dayChangePercent.isFinite()) String.format("%+.2f%%", tick.dayChangePercent) else "No quote", color = if (up) Green else Red, fontSize = 12.sp)
                    }
                }
                HorizontalDivider(color = Color(0xFF292C33), thickness = 0.7.dp)
            }
        }
    }
}

@Composable
fun ChartScreen(modifier: Modifier = Modifier, symbol: String, timeframe: String, onTimeframe: (String) -> Unit) {
    val context = LocalContext.current
    var candles by remember(symbol, timeframe) { mutableStateOf<List<FeedCandle>>(emptyList()) }
    var tick by remember(symbol) { mutableStateOf<MarketTick?>(null) }
    var error by remember(symbol, timeframe) { mutableStateOf("") }
    var alertsEnabled by remember { mutableStateOf(false) }
    var lastAlertedBar by remember(symbol, timeframe) { mutableStateOf<Long?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) alertsEnabled = false
    }

    LaunchedEffect(symbol, timeframe) {
        while (true) {
            runCatching {
                val newTick = BiquoteRepository.tick(symbol)
                val newCandles = BiquoteRepository.candles(symbol, timeframe, 300)
                newTick to newCandles
            }.onSuccess { (newTick, newCandles) ->
                tick = newTick
                candles = newCandles
                error = ""
                val closed = newCandles.filterNot { it.isOpen }.map { it.candle }
                if (alertsEnabled && closed.isNotEmpty()) {
                    val latestClosed = closed.last()
                    if (lastAlertedBar != null && lastAlertedBar != latestClosed.time) {
                        val result = IndicatorEngine.calculate(closed).lastOrNull()
                        if (result?.buySignal == true) SignalNotifications.notifySignal(context, symbol, timeframe, "BUY", latestClosed.close)
                        if (result?.sellSignal == true) SignalNotifications.notifySignal(context, symbol, timeframe, "SELL", latestClosed.close)
                    }
                    lastAlertedBar = latestClosed.time
                }
            }.onFailure { error = it.message ?: "Could not load market data" }
            delay(15_000)
        }
    }

    LaunchedEffect(Unit) { SignalNotifications.createChannel(context) }
    val closedCandles = candles.filterNot { it.isOpen }.map { it.candle }
    val latestResult = remember(closedCandles) { IndicatorEngine.calculate(closedCandles).lastOrNull() }
    val lastPrice = tick?.mid ?: candles.lastOrNull()?.candle?.close

    Column(modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(symbol, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp)); Text("· $timeframe", color = Muted, fontSize = 15.sp)
            Spacer(Modifier.weight(1f)); Text("LIVE", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text("BIQUOTE · MT5 INDICATIVE FEED", color = Muted, fontSize = 10.sp)
        Text(lastPrice?.let { priceFormat.format(it) } ?: "Waiting for quote…", color = if ((tick?.dayChangePercent ?: 0.0) >= 0) Green else Red, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
        Text(tick?.let { "Bid ${priceFormat.format(it.bid)}   Ask ${priceFormat.format(it.ask)}   ${if (it.stale) "STALE" else it.marketState.uppercase()}" } ?: "Loading market data…", color = Muted, fontSize = 11.sp)
        if (error.isNotEmpty()) Text("Feed error: $error", color = Color(0xFFFFC857), fontSize = 11.sp)

        Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(Modifier.padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("UT Bot + LinReg + S/R", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Auto-loaded · confirmed closed candles", color = Green, fontSize = 10.sp)
                    }
                    Switch(checked = alertsEnabled, onCheckedChange = { enabled ->
                        alertsEnabled = enabled
                        if (enabled && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    })
                }
                val signalText = when {
                    latestResult?.buySignal == true -> "BUY signal"
                    latestResult?.sellSignal == true -> "SELL signal"
                    latestResult?.position == 1 -> "Market state: LONG"
                    latestResult?.position == -1 -> "Market state: SHORT"
                    else -> "Waiting for UT Bot signal"
                }
                Text(signalText, color = when { latestResult?.buySignal == true || latestResult?.position == 1 -> Green; latestResult?.sellSignal == true || latestResult?.position == -1 -> Red; else -> Muted }, fontSize = 12.sp)
                Text("Phone alerts ${if (alertsEnabled) "ON" else "OFF"} · on-device while app is active", color = Muted, fontSize = 10.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            listOf("1m", "5m", "15m", "30m", "1h", "4h", "1d").forEach { tf ->
                FilterChip(selected = timeframe == tf, onClick = { onTimeframe(tf) }, label = { Text(tf, fontSize = 10.sp) })
            }
        }
        if (candles.isNotEmpty()) {
            Text("Volume / Tick volume · ${candles.last().candle.volume.toLong()}", color = Muted, fontSize = 10.sp)
            Box(Modifier.weight(1f).fillMaxWidth().background(Bg)) {
                LiveCandlestickChart(Modifier.fillMaxSize(), candles.map { it.candle }, latestResult?.support, latestResult?.resistance)
                Text("UT Bot + LinReg", color = White, fontSize = 11.sp, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
            }
            Text("Support: ${latestResult?.support?.let { priceFormat.format(it) } ?: "—"}     Resistance: ${latestResult?.resistance?.let { priceFormat.format(it) } ?: "—"}", color = Muted, fontSize = 10.sp)
        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Green) }
        }
        Text("Price source: Biquote public MT5 feed. Quotes are indicative and may differ from your broker.", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(vertical = 5.dp))
    }
}

@Composable
fun LiveCandlestickChart(modifier: Modifier, candles: List<MarketCandle>, support: Double?, resistance: Double?) {
    Canvas(modifier) {
        val visible = candles.takeLast(100)
        if (visible.isEmpty()) return@Canvas
        val maxPrice = visible.maxOf { it.high }.let { maxOf(it, resistance ?: it) }
        val minPrice = visible.minOf { it.low }.let { minOf(it, support ?: it) }
        val range = (maxPrice - minPrice).takeIf { it > 0.0 } ?: 1.0
        val chartBottom = size.height * 0.84f
        val chartHeight = chartBottom - 12f
        for (i in 0..6) {
            val y = chartHeight * i / 6f + 6f
            drawLine(Color(0xFF292C33), Offset(0f, y), Offset(size.width, y), 1f)
        }
        fun y(price: Double) = chartBottom - ((price - minPrice) / range).toFloat() * chartHeight
        val candleWidth = (size.width / visible.size * 0.58f).coerceAtLeast(2f)
        visible.forEachIndexed { index, candle ->
            val x = (index + 0.5f) * size.width / visible.size
            val color = if (candle.close >= candle.open) Green else Red
            drawLine(color, Offset(x, y(candle.high)), Offset(x, y(candle.low)), 2f)
            val top = minOf(y(candle.open), y(candle.close))
            val bottom = maxOf(y(candle.open), y(candle.close))
            drawRect(color, Offset(x - candleWidth / 2, top), androidx.compose.ui.geometry.Size(candleWidth, (bottom - top).coerceAtLeast(2f)))
            val volumeHeight = (candle.volume / (visible.maxOf { it.volume }.coerceAtLeast(1.0))).toFloat() * size.height * 0.12f
            drawRect(color.copy(alpha = 0.35f), Offset(x - candleWidth / 2, size.height - volumeHeight), androidx.compose.ui.geometry.Size(candleWidth, volumeHeight))
        }
        support?.let { drawLine(Green.copy(alpha = .7f), Offset(0f, y(it)), Offset(size.width, y(it)), 1.5f) }
        resistance?.let { drawLine(Red.copy(alpha = .7f), Offset(0f, y(it)), Offset(size.width, y(it)), 1.5f) }
    }
}

@Composable
fun SimpleScreen(modifier: Modifier, title: String, message: String) {
    Column(modifier.fillMaxSize().padding(24.dp)) {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp)); Text(message, color = Muted, fontSize = 16.sp)
    }
}
