package com.austinauyeung.nyuma.c9.core.notification

import org.ponydroidos.t.Tr.tr

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.settings.ui.SettingsActivity

/**
 * Manages notifications for active cursor modes.
 */
class NotificationManager(private val context: Context) {

    companion object {
        private const val CHANNEL_ID = "cursor_active_channel"
        private const val NOTIFICATION_ID = 1001
    }

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                tr(R.string.active_cursor),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = tr(R.string.shows_when_a_cursor_mode_is_active)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showNotification(mode: ModeCoordinator.OverlayMode) {
        try {
            val (title, text, icon) = when (mode) {
                ModeCoordinator.OverlayMode.GRID -> Triple(
                    tr(R.string.grid_cursor_active),
                    tr(R.string.tap_to_open_settings),
                    R.drawable.ic_blur_on
                )
                ModeCoordinator.OverlayMode.CURSOR -> Triple(
                    tr(R.string.standard_cursor_active),
                    tr(R.string.tap_to_open_settings),
                    R.drawable.ic_blur_on
                )
                ModeCoordinator.OverlayMode.AUTOHIDDEN -> Triple(
                    tr(R.string.cursor_autohidden),
                    tr(R.string.tap_to_open_settings),
                    R.drawable.ic_blur_off
                )
                ModeCoordinator.OverlayMode.OFF -> {
                    hideNotification()
                    return
                }
            }

            val settingsIntent = Intent(context, SettingsActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                settingsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(icon)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setAutoCancel(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setShowWhen(false)
                .build()

            notificationManager.notify(NOTIFICATION_ID, notification)
            Logger.d("Cursor notification shown for mode: $mode")

        } catch (e: Exception) {
            Logger.e("Error showing cursor notification", e)
        }
    }

    fun hideNotification() {
        try {
            notificationManager.cancel(NOTIFICATION_ID)
            Logger.d("Cursor notification hidden")
        } catch (e: Exception) {
            Logger.e("Error hiding cursor notification", e)
        }
    }

    fun cleanup() {
        hideNotification()
    }
}