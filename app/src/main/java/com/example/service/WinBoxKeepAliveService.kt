package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

class WinBoxKeepAliveService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    createChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    val containerName = intent?.getStringExtra(EXTRA_CONTAINER_NAME) ?: "Prefix Utama"
    val activePath = intent?.getStringExtra(EXTRA_VIRTUAL_PATH) ?: "C:\\"
    val netLabel = intent?.getStringExtra(EXTRA_NETWORK_LABEL) ?: "Aktif"

    val notification = buildNotification(containerName, activePath, netLabel)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
    return START_STICKY
  }

  private fun createChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "Sesi Latar Belakang Avox EXE Runner",
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = "Menjaga kontainer Drive C:\\ dan jembatan jaringan tetap aktif saat berpindah aplikasi."
        setShowBadge(false)
      }
      val nm = getSystemService(NotificationManager::class.java)
      nm?.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(
    containerName: String,
    activePath: String,
    netLabel: String
  ): Notification {
    val openIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPending = PendingIntent.getActivity(
      this,
      0,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val stopIntent = Intent(this, WinBoxKeepAliveService::class.java).apply {
      action = ACTION_STOP
    }
    val stopPending = PendingIntent.getService(
      this,
      1,
      stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("Avox EXE Runner · $containerName")
      .setContentText("$activePath · Jaringan: $netLabel")
      .setOngoing(true)
      .setSilent(true)
      .setContentIntent(openPending)
      .addAction(0, "Hentikan", stopPending)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "winbox_keep_alive_channel"
    const val NOTIFICATION_ID = 2048
    const val ACTION_START = "com.example.action.KEEP_ALIVE_START"
    const val ACTION_STOP = "com.example.action.KEEP_ALIVE_STOP"
    const val EXTRA_CONTAINER_NAME = "container_name"
    const val EXTRA_VIRTUAL_PATH = "virtual_path"
    const val EXTRA_NETWORK_LABEL = "network_label"

    fun start(
      context: Context,
      containerName: String,
      virtualPath: String,
      networkLabel: String
    ) {
      val intent = Intent(context, WinBoxKeepAliveService::class.java).apply {
        action = ACTION_START
        putExtra(EXTRA_CONTAINER_NAME, containerName)
        putExtra(EXTRA_VIRTUAL_PATH, virtualPath)
        putExtra(EXTRA_NETWORK_LABEL, networkLabel)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      val intent = Intent(context, WinBoxKeepAliveService::class.java).apply {
        action = ACTION_STOP
      }
      context.stopService(intent)
    }
  }
}
