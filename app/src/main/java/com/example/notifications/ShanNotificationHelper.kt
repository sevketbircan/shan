package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object ShanNotificationHelper {
  const val CHANNEL_READ_RECEIPTS = "shan_read_receipts"
  private const val NOTIFICATION_ID_READ_RECEIPT = 4102

  fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    val existing = manager.getNotificationChannel(CHANNEL_READ_RECEIPTS)
    if (existing != null) return

    val channel = NotificationChannel(
      CHANNEL_READ_RECEIPTS,
      context.getString(R.string.receipt_notification_channel_name),
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = context.getString(R.string.receipt_notification_channel_desc)
      enableVibration(true)
      setShowBadge(true)
    }
    manager.createNotificationChannel(channel)
  }

  @SuppressLint("MissingPermission")
  fun showReadReceiptNotification(
    context: Context,
    peerDisplayName: String,
    openedCount: Int,
    isViewOnceOpened: Boolean,
  ) {
    val appCtx = context.applicationContext
    if (!hasNotificationPermission(appCtx)) return
    ensureChannels(appCtx)

    val safeLabel = peerDisplayName.ifBlank { "Shan" }
    val body = when {
      isViewOnceOpened && openedCount <= 1 ->
        appCtx.getString(R.string.receipt_notification_view_once, safeLabel)
      openedCount <= 1 ->
        appCtx.getString(R.string.receipt_notification_single, safeLabel)
      else ->
        appCtx.getString(R.string.receipt_notification_multiple, safeLabel, openedCount)
    }

    val openIntent = Intent(appCtx, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      appCtx,
      NOTIFICATION_ID_READ_RECEIPT,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(appCtx, CHANNEL_READ_RECEIPTS)
      .setSmallIcon(R.drawable.ic_notification_shan)
      .setContentTitle(appCtx.getString(R.string.receipt_notification_title))
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_STATUS)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    runCatching {
      NotificationManagerCompat.from(appCtx).notify(NOTIFICATION_ID_READ_RECEIPT, notification)
    }
  }
}
