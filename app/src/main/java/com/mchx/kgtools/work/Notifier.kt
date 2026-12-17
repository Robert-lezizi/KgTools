package com.mchx.kgtools.work

import android.Manifest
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
import com.mchx.kgtools.R
import com.mchx.kgtools.data.DormRecord
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.ui.MainActivity
import com.mchx.kgtools.util.Fmt

object Notifier {

    const val CHANNEL_DORM = "kg_dorm_result"
    const val CHANNEL_ALERT = "kg_alert"
    /** 加急任务运行时的前台服务通知渠道（低优先级，不打扰）。 */
    const val CHANNEL_WORK = "kg_dorm_worker"

    private const val ID_MORNING = 2101
    private const val ID_AFTERNOON = 2102
    private const val ID_AUTH = 2201

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val dorm = NotificationChannel(
            CHANNEL_DORM,
            context.getString(R.string.channel_dorm),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_dorm_desc)
            enableVibration(true)
            setShowBadge(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(dorm)

        val alert = NotificationChannel(
            CHANNEL_ALERT,
            context.getString(R.string.channel_alert),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_alert_desc)
        }
        manager.createNotificationChannel(alert)

        val work = NotificationChannel(
            CHANNEL_WORK,
            context.getString(R.string.channel_work),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_work_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(work)
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * 查寝通知是否真的能显示。
     *
     * 只判断 areNotificationsEnabled() 不够：用户单独把“查寝结果”渠道关掉时，
     * 系统仍然认为通知是开启的，notify() 也不报错，但通知会被静默丢弃。
     */
    fun canNotifyDorm(context: Context): Boolean {
        if (!canNotify(context)) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return true
        val channel = manager.getNotificationChannel(CHANNEL_DORM) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun notifyDorm(context: Context, record: DormRecord): Boolean {
        if (!canNotifyDorm(context)) return false
        ensureChannels(context)

        val sessionName = if (record.session == 1) {
            context.getString(R.string.dorm_morning)
        } else {
            context.getString(R.string.dorm_afternoon)
        }
        val title = context.getString(R.string.notify_dorm_title, sessionName, record.scoreText)

        val detail = if (record.deductions.isEmpty()) {
            context.getString(R.string.dorm_no_deduction)
        } else {
            record.deductions.joinToString("、") { "${it.name} -${Fmt.score(it.score)}" }
        }

        val bigText = buildString {
            append(context.getString(R.string.notify_dorm_score_line, record.scoreText))
            append('\n')
            append(context.getString(R.string.notify_dorm_detail_line, detail))
            if (record.checker.isNotBlank()) {
                append('\n')
                append(context.getString(R.string.notify_dorm_checker_line, record.checker))
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_DORM)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(ContextCompat.getColor(context, R.color.primary))
            .setContentTitle(title)
            .setContentText("${record.buildingName} ${record.roomName} · $detail")
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(mainPendingIntent(context))

        val id = if (record.session == 1) ID_MORNING else ID_AFTERNOON
        return try {
            val notification = builder.build()
            NotificationManagerCompat.from(context).notify(id, notification)
            // 系统可能静默丢弃（渠道被关/免打扰），用 activeNotifications 复核一次。
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val manager = context.getSystemService(NotificationManager::class.java)
                manager?.activeNotifications?.any { it.id == id } ?: true
            } else {
                true
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun notifyAuthExpired(context: Context) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(ContextCompat.getColor(context, R.color.warning))
            .setContentTitle(context.getString(R.string.notify_auth_title))
            .setContentText(context.getString(R.string.notify_auth_text))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.notify_auth_text))
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context))
        try {
            NotificationManagerCompat.from(context).notify(ID_AUTH, builder.build())
        } catch (_: Throwable) {
            // ignore
        }
    }

    private fun mainPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_DORM)
        }
        return PendingIntent.getActivity(
            context,
            3001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
