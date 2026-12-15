package com.alisadeghi.tradingpro

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Create once at app startup. Call notifySignal only for a newly confirmed, closed-candle signal. */
object SignalNotifications {
    private const val CHANNEL_ID = "trading_signals"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(CHANNEL_ID, "Trading signals", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Confirmed UT Bot BUY and SELL signals"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    @Suppress("MissingPermission")
    fun notifySignal(context: Context, symbol: String, timeframe: String, side: String, price: Double) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        createChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(context)
        }.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("$symbol · UT Bot $side")
            .setContentText("$timeframe confirmed signal at ${"%.5f".format(price)}")
            .setAutoCancel(true)
            .build()
        manager.notify((symbol + timeframe + side).hashCode(), notification)
    }
}
