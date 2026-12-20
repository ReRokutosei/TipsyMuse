package com.frameshift.wallpaper.rotation

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.WallpaperManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.frameshift.wallpaper.data.WallRepository
import com.frameshift.wallpaper.engine.WallpaperRenderer
import com.frameshift.wallpaper.model.RotationInterval
import com.frameshift.wallpaper.model.RotationTarget
import com.frameshift.wallpaper.model.WallRecipe
import java.io.File
import java.util.concurrent.Executors
import kotlin.random.Random

private val rotationExecutor = Executors.newSingleThreadExecutor()

object RotationEngine {
    fun applyRecipe(
        context: Context,
        recipe: WallRecipe,
        target: RotationTarget,
        source: String,
    ): Boolean {
        val repo = WallRepository.get(context)
        val renderedFile = File(recipe.renderedPath)
        return try {
            if (!renderedFile.exists()) {
                WallpaperRenderer.renderAndSaveFull(context, recipe, renderedFile)
            }
            val bitmap = BitmapFactory.decodeFile(renderedFile.absolutePath)
                ?: error("成品图片解码失败: ${renderedFile.name}")
            val returnedId = try {
                WallpaperManager.getInstance(context).setBitmap(bitmap, null, false, target.flag)
            } finally {
                bitmap.recycle()
            }
            val now = System.currentTimeMillis()
            repo.updateWall(recipe.copy(lastShownAt = now))
            repo.updateSettings { it.copy(lastWallId = recipe.id, lastRotatedAt = now) }
            repo.log("已切换 [$source -> ${target.label}] ${recipe.displayName} (id=$returnedId)")
            true
        } catch (t: Throwable) {
            repo.log("切换失败 [$source -> ${target.label}] ${recipe.displayName}: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    fun rotateStep(context: Context, source: String, forward: Boolean = true): Boolean {
        val repo = WallRepository.get(context)
        val enabled = repo.walls.value.filter { it.enabled }
        if (enabled.isEmpty()) {
            repo.log("跳过轮换 [$source]: 没有已启用的壁纸")
            return false
        }
        val settings = repo.settings.value
        val next = pickWall(enabled, settings.lastWallId, settings.shuffle, forward)
        return applyRecipe(context, next, settings.target, source)
    }

    private fun pickWall(
        pool: List<WallRecipe>,
        lastId: String?,
        shuffle: Boolean,
        forward: Boolean,
    ): WallRecipe {
        if (pool.size == 1) return pool.first()
        if (shuffle) {
            val candidates = pool.filterNot { it.id == lastId }
            return candidates[Random.nextInt(candidates.size)]
        }
        val idx = pool.indexOfFirst { it.id == lastId }
        return if (idx == -1) {
            pool.first()
        } else {
            val delta = if (forward) 1 else -1
            val nextIdx = (idx + delta + pool.size) % pool.size
            pool[nextIdx]
        }
    }
}

object RotationScheduler {
    private const val ALARM_REQ_CODE = 4101
    private const val JOB_ID = 4201
    const val ACTION_ALARM_ROTATE = "com.frameshift.wallpaper.ACTION_ALARM_ROTATE"

    fun sync(context: Context) {
        val appCtx = context.applicationContext
        val settings = WallRepository.get(appCtx).settings.value
        if (!settings.rotationEnabled) {
            cancelAlarm(appCtx)
            cancelJob(appCtx)
            ScreenEventService.stop(appCtx)
            WallRepository.get(appCtx).updateSettings { it.copy(nextRotationAt = 0L) }
            return
        }

        if (settings.interval.isTimed) {
            ScreenEventService.stop(appCtx)
            scheduleNextAlarm(appCtx, settings.interval)
            scheduleBackupJob(appCtx, settings.interval)
        } else {
            cancelAlarm(appCtx)
            cancelJob(appCtx)
            WallRepository.get(appCtx).updateSettings { it.copy(nextRotationAt = 0L) }
            ScreenEventService.start(appCtx)
        }
    }

    fun scheduleNextAlarm(context: Context, interval: RotationInterval) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(AlarmManager::class.java)
        val triggerAt = System.currentTimeMillis() + interval.intervalMs
        val pi = alarmPendingIntent(appCtx)
        val exact = am.canScheduleExactAlarms()
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
            WallRepository.get(appCtx).updateSettings { it.copy(nextRotationAt = triggerAt) }
        } catch (t: Throwable) {
            WallRepository.get(appCtx).log("闹钟调度失败: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun scheduleBackupJob(context: Context, interval: RotationInterval) {
        // Android enforces >= 15min periodic JobInfo
        val periodicMs = interval.intervalMs.coerceAtLeast(15 * 60_000L)
        val js = context.getSystemService(JobScheduler::class.java)
        val info = JobInfo.Builder(
            JOB_ID,
            ComponentName(context, RotationJobService::class.java),
        )
            .setPeriodic(periodicMs)
            .setPersisted(true)
            .build()
        runCatching { js.schedule(info) }
    }

    private fun cancelAlarm(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(alarmPendingIntent(context))
    }

    private fun cancelJob(context: Context) {
        context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_ALARM_ROTATE }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != RotationScheduler.ACTION_ALARM_ROTATE) return
        val appCtx = context.applicationContext
        val pending = goAsync()
        val pm = appCtx.getSystemService(PowerManager::class.java)
        val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FrameShift:Alarm").apply {
            acquire(20_000L)
        }
        rotationExecutor.execute {
            try {
                val settings = WallRepository.get(appCtx).settings.value
                if (settings.rotationEnabled && settings.interval.isTimed) {
                    RotationEngine.rotateStep(appCtx, "alarm")
                    RotationScheduler.scheduleNextAlarm(appCtx, settings.interval)
                }
            } finally {
                if (wl.isHeld) wl.release()
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            RotationScheduler.sync(context.applicationContext)
        }
    }
}

class RotationJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val appCtx = applicationContext
        rotationExecutor.execute {
            try {
                val repo = WallRepository.get(appCtx)
                val settings = repo.settings.value
                if (settings.rotationEnabled && settings.interval.isTimed) {
                    val elapsed = System.currentTimeMillis() - settings.lastRotatedAt
                    // Only fire fallback if the exact alarm missed its window by > 80% of interval
                    if (elapsed >= (settings.interval.intervalMs * 0.90).toLong()) {
                        RotationEngine.rotateStep(appCtx, "job_fallback")
                        RotationScheduler.scheduleNextAlarm(appCtx, settings.interval)
                    }
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}

class ScreenEventService : Service() {
    private var receiver: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startNotification()
        val rx = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                val appCtx = context.applicationContext
                val settings = WallRepository.get(appCtx).settings.value
                if (!settings.rotationEnabled) return
                val act = intent?.action ?: return
                if (act == Intent.ACTION_SCREEN_OFF && settings.interval == RotationInterval.SCREEN_OFF) {
                    rotationExecutor.execute { RotationEngine.rotateStep(appCtx, "screen_off") }
                } else if (act == Intent.ACTION_USER_PRESENT && settings.interval == RotationInterval.UNLOCK) {
                    rotationExecutor.execute { RotationEngine.rotateStep(appCtx, "unlock") }
                }
            }
        }
        receiver = rx
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(rx, filter, RECEIVER_NOT_EXPORTED)
        WallRepository.get(this).log("屏幕事件监听服务已启动")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        receiver?.let { runCatching { unregisterReceiver(it) } }
        receiver = null
        super.onDestroy()
    }

    private fun startNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val chId = "frameshift_events"
        nm.createNotificationChannel(
            NotificationChannel(chId, "FrameShift 壁纸轮换", NotificationManager.IMPORTANCE_LOW),
        )
        val notification = Notification.Builder(this, chId)
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentTitle("FrameShift 正在守护壁纸轮换")
            .setContentText("按熄屏/解锁事件自动切换")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(4301, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(4301, notification)
        }
    }

    companion object {
        fun start(context: Context) {
            runCatching {
                context.startForegroundService(Intent(context, ScreenEventService::class.java))
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, ScreenEventService::class.java))
            }
        }
    }
}
