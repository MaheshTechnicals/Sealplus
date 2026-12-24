package com.junkfood.seal.util

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.MainActivity
import com.junkfood.seal.NotificationActionReceiver
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_CANCEL_TASK
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_ERROR_REPORT
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.ERROR_REPORT_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.NOTIFICATION_ID_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.TASK_ID_KEY
import com.junkfood.seal.R
import com.junkfood.seal.ui.page.home.errorSummary
import com.junkfood.seal.util.PreferenceUtil.getBoolean

private const val TAG = "NotificationUtil"

private const val RESULT_CHANNEL_PREFIX = "download_result_"
private val VIBRATION_PATTERN = longArrayOf(0, 250, 250, 250)

/**
 * How a finished or failed download alerts the user. An app cannot change sound, vibration or
 * light of an existing channel, so every combination has a channel of its own.
 */
internal data class ResultAlert(
    val isError: Boolean,
    val sound: Boolean,
    val vibrate: Boolean,
    val light: Boolean,
) {
    val channelId: String
        get() = buildString {
            append(RESULT_CHANNEL_PREFIX)
            append(if (isError) "error" else "success")
            if (sound) append("_sound")
            if (vibrate) append("_vibrate")
            if (light) append("_light")
        }
}

/** [soundEnabled] is the main switch: without it there is no sound, vibration or light at all. */
internal fun resultAlert(
    isError: Boolean,
    soundEnabled: Boolean,
    kindEnabled: Boolean,
    vibrate: Boolean,
    light: Boolean,
) =
    ResultAlert(
        isError = isError,
        sound = soundEnabled && kindEnabled,
        vibrate = soundEnabled && vibrate,
        light = soundEnabled && light,
    )

@SuppressLint("StaticFieldLeak")
object NotificationUtil {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private const val PROGRESS_MAX = 100
    private const val PROGRESS_INITIAL = 0
    private const val OLD_CHANNEL_ID = "download_notification"
    private const val PROGRESS_CHANNEL_ID = "download_progress"
    private const val SERVICE_CHANNEL_ID = "download_service"
    private const val NOTIFICATION_GROUP_ID = "seal.download.notification"
    private const val DEFAULT_NOTIFICATION_ID = 100
    const val SERVICE_NOTIFICATION_ID = 123
    private lateinit var serviceNotification: Notification

    private fun applySmartNotificationSettings(
        builder: NotificationCompat.Builder,
        alert: ResultAlert? = null, // null: progress, which is always silent
    ) {
        // Android 8+ takes these from the channel. The builder values are for older versions.
        if (alert?.sound == true) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        }
        if (alert?.vibrate == true) builder.setVibrate(VIBRATION_PATTERN)
        if (alert?.light == true) builder.setLights(alert.lightColor, 1000, 1000)
        
        // Android 13+ (API 33+) specific enhancements
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Ensure notification shows badge on app icon
            builder.setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
        }
        
        // Android 12+ (API 31+) - Set notification category for better system handling
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setCategory(
                if (alert?.isError == true) NotificationCompat.CATEGORY_ERROR
                else NotificationCompat.CATEGORY_PROGRESS
            )
        }
    }

    private val ResultAlert.lightColor: Int
        get() = if (isError) Color.RED else Color.GREEN

    /** The user's current choices for a success or error notification. */
    private fun currentAlert(isError: Boolean) =
        resultAlert(
            isError = isError,
            soundEnabled = NOTIFICATION_SOUND.getBoolean(),
            kindEnabled =
                (if (isError) NOTIFICATION_ERROR_SOUND else NOTIFICATION_SUCCESS_SOUND).getBoolean(),
            vibrate = NOTIFICATION_VIBRATE.getBoolean(),
            light = NOTIFICATION_LED.getBoolean(),
        )

    /**
     * Creates the channels for the current notification settings and removes outdated ones. Call it
     * at app start and after one of these settings has changed.
     */
    @RequiresApi(Build.VERSION_CODES.O)
    fun createNotificationChannel() {
        notificationManager.createNotificationChannelGroup(
            NotificationChannelGroup(NOTIFICATION_GROUP_ID, context.getString(R.string.download))
        )

        fun createSilentChannel(id: String, nameId: Int, descriptionId: Int) =
            notificationManager.createNotificationChannel(
                NotificationChannel(
                        id,
                        context.getString(nameId),
                        NotificationManager.IMPORTANCE_LOW,
                    )
                    .apply {
                        description = context.getString(descriptionId)
                        group = NOTIFICATION_GROUP_ID
                        setSound(null, null)
                        enableVibration(false)
                        enableLights(false)
                    }
            )
        createSilentChannel(SERVICE_CHANNEL_ID, R.string.channel_name, R.string.service_title)
        createSilentChannel(
            PROGRESS_CHANNEL_ID,
            R.string.channel_progress,
            R.string.channel_description,
        )

        val alerts = listOf(currentAlert(isError = false), currentAlert(isError = true))
        alerts.forEach { alert ->
            notificationManager.createNotificationChannel(
                NotificationChannel(
                        alert.channelId,
                        context.getString(
                            if (alert.isError) R.string.channel_error else R.string.channel_success
                        ),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    )
                    .apply {
                        group = NOTIFICATION_GROUP_ID
                        // A new channel plays the default sound unless told otherwise.
                        if (!alert.sound) setSound(null, null)
                        if (alert.vibrate) vibrationPattern = VIBRATION_PATTERN
                        enableVibration(alert.vibrate)
                        lightColor = alert.lightColor
                        enableLights(alert.light)
                    }
            )
        }

        val currentIds = alerts.map { it.channelId }
        notificationManager.notificationChannels
            .map { it.id }
            .filter {
                it == OLD_CHANNEL_ID || (it.startsWith(RESULT_CHANNEL_PREFIX) && it !in currentIds)
            }
            .forEach(notificationManager::deleteNotificationChannel)
    }

    /**
     * Intent for a notification button. The system treats two PendingIntents that differ only in
     * their extras as the same one, so each action also needs its own intent action.
     */
    private fun buttonIntent(notificationId: Int, action: Int, extraKey: String, extra: String) =
        PendingIntent.getBroadcast(
            context.applicationContext,
            notificationId,
            Intent(context.applicationContext, NotificationActionReceiver::class.java)
                .setAction("${context.packageName}.notification.$action")
                .putExtra(NOTIFICATION_ID_KEY, notificationId)
                .putExtra(ACTION_KEY, action)
                .putExtra(extraKey, extra),
            PendingIntent.FLAG_ONE_SHOT or
                PendingIntent.FLAG_IMMUTABLE or
                PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun notifyProgress(
        title: String,
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        progress: Int = PROGRESS_INITIAL,
        taskId: String? = null,
        text: String? = null,
    ) {
        if (!NOTIFICATION.getBoolean()) return
        val pendingIntent =
            taskId?.let { buttonIntent(notificationId, ACTION_CANCEL_TASK, TASK_ID_KEY, it) }

        // FIX 1: Use progress < 0 (not <= 0) as indeterminate threshold.
        // progressPercentage.toInt() truncates 0.1%–0.9% to 0, so the old
        // "progress <= 0" made the bar show an indeterminate spinner for the
        // first ~1% of every download. Only -1 truly means "unknown progress".
        val isIndeterminate = progress < 0

        // FIX 2: Strip the "[download] " prefix that yt-dlp adds to every progress
        // line. Showing raw yt-dlp log output in a notification is noisy. After
        // stripping we get clean text like "45.2% of 128.00MiB at 8.24MiB/s ETA 00:30".
        val displayText = text
            ?.removePrefix("[download] ")
            ?.removePrefix("[download]")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val builder = NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setContentTitle(title)
            .setProgress(PROGRESS_MAX, progress, isIndeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayText))
        
        pendingIntent?.let {
            builder.addAction(R.drawable.outline_cancel_24, context.getString(R.string.cancel), it)
        }
        
        applySmartNotificationSettings(builder)
        
        notificationManager.notify(notificationId, builder.build())
    }

    fun updateNotification(
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        title: String? = null,
        text: String? = null,
    ) {
        if (!NOTIFICATION.getBoolean()) return

        val builder =
            NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setContentText(text)
                .setOngoing(false)
                .setAutoCancel(true)
        title?.let { builder.setContentTitle(title) }
        applySmartNotificationSettings(builder)
        notificationManager.notify(notificationId, builder.build())
    }

    fun finishNotification(
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        title: String? = null,
        text: String? = null,
        intent: PendingIntent? = null,
    ) {
        Log.d(TAG, "finishNotification: ")
        notificationManager.cancel(notificationId)
        if (!NOTIFICATION.getBoolean()) return

        val alert = currentAlert(isError = false)
        val builder =
            NotificationCompat.Builder(context, alert.channelId)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setContentText(text)
                .setOngoing(false)
                .setAutoCancel(true)
        title?.let { builder.setContentTitle(title) }
        intent?.let { builder.setContentIntent(intent) }
        applySmartNotificationSettings(builder, alert)
        notificationManager.notify(notificationId, builder.build())
    }

    fun finishNotificationForCustomCommands(
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        title: String? = null,
        text: String? = null,
    ) {
        //        notificationManager.cancel(notificationId)
        val alert = currentAlert(isError = false)
        val builder =
            NotificationCompat.Builder(context, alert.channelId)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setContentText(text)
                .setProgress(0, 0, false)
                .setAutoCancel(true)
                .setOngoing(false)
                .setStyle(null)
        title?.let { builder.setContentTitle(title) }
        applySmartNotificationSettings(builder, alert)

        notificationManager.notify(notificationId, builder.build())
    }

    fun makeServiceNotification(intent: PendingIntent, text: String? = null): Notification {
        serviceNotification =
            NotificationCompat.Builder(context, SERVICE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setContentTitle(context.getString(R.string.service_title))
                .setContentText(text)
                .setOngoing(true)
                .setContentIntent(intent)
                .setForegroundServiceBehavior(FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        return serviceNotification
    }

    fun updateServiceNotificationForPlaylist(index: Int, itemCount: Int) {
        serviceNotification =
            NotificationCompat.Builder(context, serviceNotification)
                .setContentTitle(context.getString(R.string.service_title) + " ($index/$itemCount)")
                .build()
        notificationManager.notify(SERVICE_NOTIFICATION_ID, serviceNotification)
    }

    fun cancelNotification(notificationId: Int) {
        notificationManager.cancel(notificationId)
    }

    fun notifyError(
        title: String,
        textId: Int = R.string.download_error_msg,
        notificationId: Int,
        report: String,
    ) {
        if (!NOTIFICATION.getBoolean()) return

        val pendingIntent =
            buttonIntent(notificationId, ACTION_ERROR_REPORT, ERROR_REPORT_KEY, report)
        val openAppIntent =
            PendingIntent.getActivity(
                context,
                notificationId,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val text = context.getString(textId)
        val alert = currentAlert(isError = true)
        NotificationCompat.Builder(context, alert.channelId)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(listOfNotNull(text, errorSummary(report)).joinToString("\n"))
            )
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .setOngoing(false)
            .addAction(
                R.drawable.outline_content_copy_24,
                context.getString(R.string.copy_error_report),
                pendingIntent,
            )
            .run {
                applySmartNotificationSettings(this, alert)
                notificationManager.notify(notificationId, build())
            }
    }

    fun makeNotificationForCustomCommand(
        notificationId: Int,
        taskId: String,
        progress: Int,
        text: String? = null,
        templateName: String,
        taskUrl: String,
    ) {
        if (!NOTIFICATION.getBoolean()) return

        val pendingIntent = buttonIntent(notificationId, ACTION_CANCEL_TASK, TASK_ID_KEY, taskId)

        val builder = NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setContentTitle(
                "[${templateName}_${taskUrl}] " +
                    context.getString(R.string.execute_command_notification)
            )
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(PROGRESS_MAX, progress, progress == -1)
            .addAction(
                R.drawable.outline_cancel_24,
                context.getString(R.string.cancel),
                pendingIntent,
            )
        
        applySmartNotificationSettings(builder)
        
        notificationManager.notify(notificationId, builder.build())
    }

    fun cancelAllNotifications() {
        notificationManager.cancelAll()
    }

    fun areNotificationsEnabled(): Boolean {
        return when {
            // Android 13+ (API 33+) - Check POST_NOTIFICATIONS permission
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                notificationManager.areNotificationsEnabled()
            }
            // Android 7.1+ (API 25+) - Check if notifications are enabled
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.N -> {
                notificationManager.areNotificationsEnabled()
            }
            // Android 7.0 and below - Notifications always enabled
            else -> true
        }
    }
    
    /**
     * Check if a specific notification channel is enabled
     * Useful for Android 8.0+ (API 26+) where users can disable specific channels
     */
    fun isChannelEnabled(channelId: String = PROGRESS_CHANNEL_ID): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                val channel = notificationManager.getNotificationChannel(channelId)
                channel?.importance != NotificationManager.IMPORTANCE_NONE
            }
            else -> areNotificationsEnabled()
        }
    }
}
