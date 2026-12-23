package org.aquamarine5.brainspark.chaoxingsignfaker.utilities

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
import kotlinx.coroutines.CancellationException
import org.aquamarine5.brainspark.chaoxingsignfaker.ExternalSignEntry
import org.aquamarine5.brainspark.chaoxingsignfaker.MainActivity
import org.aquamarine5.brainspark.chaoxingsignfaker.R
import org.aquamarine5.brainspark.chaoxingsignfaker.api.ChaoxingLessonHelper
import org.aquamarine5.brainspark.chaoxingsignfaker.entity.RecommendActivityEntity
import java.util.Collections

object SignNotificationHelper {
    const val CHANNEL_ID = "chaoxing_sign_reminder"
    const val CHANNEL_NAME = "签到提醒"
    const val POLL_INTERVAL_IN_CLASS_MS = 25_000L
    const val POLL_INTERVAL_IDLE_MS = 90_000L

    private val notifiedKeys = Collections.synchronizedSet(mutableSetOf<String>())

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "检测到正在进行的课程签到时发送即时提醒"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun isNotificationPermissionGranted(context: Context): Boolean {
        val isRuntimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return isRuntimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun buildDedupeKey(activeId: Long?, classId: Int, startTime: Long): String =
        if (activeId != null && activeId > 0L) {
            "active:$activeId"
        } else {
            "class:$classId:$startTime"
        }

    fun clearNotifiedCache() {
        notifiedKeys.clear()
    }

    fun notifySignActivity(
        context: Context,
        activity: RecommendActivityEntity,
        activeId: Long? = null,
        signType: String? = null,
        fid: Int? = null
    ): Boolean {
        val title = "检测到新签到：${activity.className.ifBlank { "课程签到" }}"
        val content = activity.activityName.ifBlank { "点击立即进入签到页面" }
        return notifySignEvent(
            context = context,
            title = title,
            content = content,
            classId = activity.classId,
            courseId = activity.courseId,
            startTime = activity.startTime,
            activeId = activeId,
            signType = signType,
            fid = fid,
            courseName = activity.className
        )
    }

    fun notifySignEvent(
        context: Context,
        title: String,
        content: String,
        classId: Int,
        courseId: Long,
        startTime: Long,
        activeId: Long? = null,
        signType: String? = null,
        fid: Int? = null,
        courseName: String? = null
    ): Boolean {
        if (!isNotificationPermissionGranted(context)) return false
        val dedupeKey = buildDedupeKey(activeId, classId, startTime)
        if (!notifiedKeys.add(dedupeKey)) return false

        return runCatching {
            ensureChannel(context)
            val launchIntent = buildLaunchIntent(
                context = context,
                classId = classId,
                courseId = courseId,
                activeId = activeId,
                signType = signType,
                fid = fid,
                courseName = courseName
            )
            val notificationId = dedupeKey.hashCode()
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_clipboard_pen_line)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            postNotification(context, notificationId, notification)
            true
        }.getOrElse { throwable ->
            notifiedKeys.remove(dedupeKey)
            if (throwable is CancellationException) throw throwable
            false
        }
    }

    suspend fun computeAdaptivePollIntervalMs(context: Context): Long {
        val currentLessons = runCatching {
            ChaoxingLessonHelper.getCurrentLessons(context, beforeMinute = 15, afterMinute = 15)
        }.getOrElse { throwable ->
            if (throwable is CancellationException) throw throwable
            emptyList()
        }
        return if (currentLessons.isNotEmpty()) {
            POLL_INTERVAL_IN_CLASS_MS
        } else {
            POLL_INTERVAL_IDLE_MS
        }
    }

    private fun buildLaunchIntent(
        context: Context,
        classId: Int,
        courseId: Long,
        activeId: Long?,
        signType: String?,
        fid: Int?,
        courseName: String?
    ): Intent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (classId > 0 && courseId > 0L) {
            intent.action = ExternalSignEntry.ACTION_OPEN_SIGN
            intent.putExtra("classId", classId)
            intent.putExtra("courseId", courseId)
            if (fid != null && fid > 0) {
                intent.putExtra("fid", fid)
            }
            if (!courseName.isNullOrBlank()) {
                intent.putExtra("courseName", courseName)
            }
            if (activeId != null && activeId > 0L && !signType.isNullOrBlank()) {
                intent.putExtra("activeId", activeId)
                intent.putExtra("signType", signType)
            }
        }
        return intent
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(
        context: Context,
        notificationId: Int,
        notification: android.app.Notification
    ) {
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
