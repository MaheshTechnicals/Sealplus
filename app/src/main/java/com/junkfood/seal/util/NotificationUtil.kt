package com.junkfood.seal.util

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.MainActivity
import com.junkfood.seal.NotificationActionReceiver
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_CANCEL_TASK
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_ERROR_REPORT
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_PAUSE_TASK
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_RESUME_TASK
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_RETRY_TASK
import com.junkfood.seal.NotificationActionReceiver.Companion.ERROR_REPORT_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.NOTIFICATION_ID_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.TASK_ID_KEY
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Stage
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.ui.page.home.errorSummary
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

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
    private const val SEPARATOR = " · "
    private const val THUMBNAIL_SIZE = 256
    /** The violet of the app icon. */
    private const val ACCENT_COLOR = 0xFF8B5CF6.toInt()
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

    /** For the old downloader, which only runs custom commands from other apps. */
    fun notifyProgress(
        title: String,
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        progress: Int = PROGRESS_INITIAL,
        taskId: String? = null,
        text: String? = null,
    ) {
        if (!NOTIFICATION.getBoolean()) return
        val builder =
            progressBuilder(title)
                .setProgress(PROGRESS_MAX, progress, progress < 0)
                .setContentText(text?.removePrefix("[download]")?.trim())
        taskId?.let {
            builder.addAction(
                R.drawable.outline_cancel_24,
                context.getString(R.string.cancel),
                buttonIntent(notificationId, ACTION_CANCEL_TASK, TASK_ID_KEY, it),
            )
        }
        notificationManager.notify(notificationId, builder.build())
    }

    private fun openAppIntent(notificationId: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            notificationId,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun progressBuilder(title: String) =
        NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setColor(ACCENT_COLOR)
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

    /** Shows a task that is running, reads its info or is paused. */
    fun showTask(notificationId: Int, task: Task, state: Task.State) {
        if (!NOTIFICATION.getBoolean()) return
        val downloadState = state.downloadState
        val running = downloadState as? DownloadState.Running
        val paused = downloadState as? DownloadState.Paused
        if (running == null && paused == null && downloadState !is DownloadState.FetchingInfo) return

        val progress = (running?.progress ?: paused?.progress ?: -1f).takeIf { it >= 0 }
        val percent = progress?.let { (it * PROGRESS_MAX).toInt().coerceIn(0, PROGRESS_MAX) }
        val stage =
            when {
                paused?.reason == Task.PauseReason.Network ->
                    context.getString(R.string.status_waiting_for_network)
                paused != null -> context.getString(R.string.status_paused)
                running != null ->
                    context.getString(running.stage.textId) + running.attempt?.let { " ($it)" }.orEmpty()
                else -> context.getString(R.string.fetching_info)
            }
        val isRecording = running?.stage == Stage.Live
        val detail = running?.detail
        val amount =
            detail?.total?.let {
                context.getString(
                    R.string.amount_of_total,
                    sizeText(detail.done ?: 0),
                    (if (detail.isTotalEstimate) "~" else "") + sizeText(it),
                )
            } ?: detail?.recordedBytes?.let(::sizeText)
        val speed = detail?.speed?.takeIf { it > 0 }?.let { sizeText(it) + "/s" }
        val timeLeft =
            detail?.secondsLeft?.takeIf { it > 0 }?.let {
                context.getString(R.string.time_left, it.toDurationText())
            }
        val recordedTime = detail?.recordedSeconds?.toDurationText()
        val numbers = listOfNotNull(speed, timeLeft, recordedTime).joinToString(SEPARATOR)

        val builder =
            progressBuilder(state.viewState.title)
                .setContentIntent(openAppIntent(notificationId))
                .setLargeIcon(thumbnailOf(state.viewState.thumbnailUrl) { showTaskAgain(task) })
                .setOngoing(paused == null)
        if (paused == null) builder.setGroup(NOTIFICATION_GROUP_ID)
        // The line next to the app name.
        builder.setSubText(
            if (percent != null) stage.trimEnd('…', '.') + SEPARATOR + "$percent%" else stage
        )
        val text = listOfNotNull(amount, numbers.ifEmpty { null }).joinToString(SEPARATOR)
        if (text.isNotEmpty()) builder.setContentText(text)

        fun addButton(icon: Int, textId: Int, action: Int) =
            builder.addAction(
                icon,
                context.getString(textId),
                buttonIntent(notificationId, action, TASK_ID_KEY, task.id),
            )
        val isCommand = task.type is Task.TypeInfo.CustomCommand
        when {
            paused != null ->
                addButton(R.drawable.outline_play_arrow_24, R.string.resume, ACTION_RESUME_TASK)
            isRecording ->
                addButton(R.drawable.outline_stop_24, R.string.stop_and_save, ACTION_PAUSE_TASK)
            !isCommand -> addButton(R.drawable.outline_pause_24, R.string.pause, ACTION_PAUSE_TASK)
        }
        addButton(R.drawable.outline_cancel_24, R.string.cancel, ACTION_CANCEL_TASK)

        if (Build.VERSION.SDK_INT >= 36 && paused == null) {
            // A "live update": Android shows it first, on the lock screen and in the status bar.
            builder
                .setStyle(
                    NotificationCompat.ProgressStyle()
                        .setProgressIndeterminate(percent == null)
                        .setProgressSegments(
                            listOf(
                                NotificationCompat.ProgressStyle.Segment(PROGRESS_MAX)
                                    .setColor(ACCENT_COLOR)
                            )
                        )
                        .setProgress(percent ?: 0)
                )
                .setRequestPromotedOngoing(true)
                .setShortCriticalText(percent?.let { "$it%" })
        } else if (paused == null || percent != null) {
            builder.setProgress(PROGRESS_MAX, percent ?: 0, percent == null)
        }
        if (paused != null) {
            notificationManager.cancel(notificationId)
            notificationManager.notify(pausedId(notificationId), builder.build())
        } else {
            notificationManager.cancel(pausedId(notificationId))
            notificationManager.notify(notificationId, builder.build())
        }
    }

    /**
     * When the service ends, Android removes its notification with the whole group, and that takes
     * effect after the task has left the group. A paused task has to stay, with its button to go on,
     * so it is another notification.
     */
    private fun pausedId(notificationId: Int) = notificationId xor 0x40000000

    /** Called when the picture of a task has arrived. */
    private fun showTaskAgain(task: Task) {
        val state = GlobalContext.getOrNull()?.get<DownloaderV2>()?.getTaskStateMap()?.get(task)
        if (state != null) showTask(task.id.hashCode(), task, state)
    }

    private val thumbnails = LruCache<String, Bitmap>(8)
    private val loadingThumbnails = ConcurrentHashMap.newKeySet<String>()

    /** Null while the picture is loading. [onLoaded] is called when it is there. */
    private fun thumbnailOf(url: String?, onLoaded: () -> Unit): Bitmap? {
        if (url.isNullOrBlank()) return null
        thumbnails[url]?.let { return it }
        // Once is enough, also when it fails.
        if (!loadingThumbnails.add(url)) return null
        App.applicationScope.launch(Dispatchers.IO) {
            val request =
                ImageRequest.Builder(context)
                    .data(url.toHttpsUrl())
                    .size(THUMBNAIL_SIZE)
                    // A notification needs the pixels in memory.
                    .allowHardware(false)
                    .build()
            val bitmap = context.imageLoader.execute(request).image?.toBitmap() ?: return@launch
            thumbnails.put(url, bitmap.centerSquare())
            onLoaded()
        }
        return null
    }

    private fun Bitmap.centerSquare(): Bitmap {
        val side = minOf(width, height)
        return Bitmap.createBitmap(this, (width - side) / 2, (height - side) / 2, side, side)
    }

    private fun sizeText(bytes: Long) = shortSizeText(context, bytes)

    fun showFinished(notificationId: Int, title: String, path: String?, thumbnailUrl: String?) {
        cancelNotification(notificationId)
        if (!NOTIFICATION.getBoolean()) return
        val alert = currentAlert(isError = false)
        val size = path?.let { runCatching { with(FileUtil) { it.getFileSize() } }.getOrNull() }
        val text =
            listOfNotNull(
                    context.getString(R.string.status_completed),
                    size?.takeIf { it > 0 }?.let(::sizeText),
                )
                .joinToString(SEPARATOR)
        val builder =
            NotificationCompat.Builder(context, alert.channelId)
                .setSmallIcon(R.drawable.ic_stat_seal)
                .setColor(ACCENT_COLOR)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setLargeIcon(thumbnails[thumbnailUrl.orEmpty()])
                .setContentIntent(openAppIntent(notificationId))
        FileUtil.createIntentForOpeningFile(path)?.let {
            builder.setContentIntent(fileIntent(notificationId, it))
        }
        FileUtil.createIntentForSharingFile(path)?.let {
            val chooser = Intent.createChooser(it, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            builder.addAction(
                R.drawable.outline_share_24,
                context.getString(R.string.share),
                fileIntent(notificationId + 1, chooser),
            )
        }
        applySmartNotificationSettings(builder, alert)
        notificationManager.notify(notificationId, builder.build())
    }

    private fun fileIntent(requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** The notification of the service. It holds those of the single downloads together. */
    fun updateSummary(running: Int, waiting: Int) {
        if (!::serviceNotification.isInitialized) return
        val text =
            if (waiting > 0) context.getString(R.string.downloads_running_waiting, running, waiting)
            else context.getString(R.string.downloads_running, running)
        if (text == summaryText) return
        summaryText = text
        // Not a new one: when the service has just ended, nothing would remove it again.
        if (notificationManager.activeNotifications.none { it.id == SERVICE_NOTIFICATION_ID }) return
        serviceNotification =
            NotificationCompat.Builder(context, serviceNotification).setContentText(text).build()
        notificationManager.notify(SERVICE_NOTIFICATION_ID, serviceNotification)
    }

    private var summaryText: String? = null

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
                .setContentText(text ?: summaryText)
                .setOngoing(true)
                .setContentIntent(intent)
                .setColor(ACCENT_COLOR)
                .setShowWhen(false)
                .setGroup(NOTIFICATION_GROUP_ID)
                .setGroupSummary(true)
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
        notificationManager.cancel(pausedId(notificationId))
    }

    fun notifyError(
        title: String,
        textId: Int = R.string.download_error_msg,
        notificationId: Int,
        report: String,
        taskId: String? = null,
    ) {
        if (!NOTIFICATION.getBoolean()) return

        val pendingIntent =
            buttonIntent(notificationId, ACTION_ERROR_REPORT, ERROR_REPORT_KEY, report)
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
            .setContentIntent(openAppIntent(notificationId))
            .setAutoCancel(true)
            .setOngoing(false)
            .setColor(ACCENT_COLOR)
            .apply {
                if (taskId != null) {
                    addAction(
                        R.drawable.outline_refresh_24,
                        context.getString(R.string.retry),
                        buttonIntent(notificationId, ACTION_RETRY_TASK, TASK_ID_KEY, taskId),
                    )
                }
            }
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
