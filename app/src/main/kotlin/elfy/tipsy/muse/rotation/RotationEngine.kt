package elfy.tipsy.muse.rotation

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
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import elfy.tipsy.muse.BuildConfig
import elfy.tipsy.muse.R
import elfy.tipsy.muse.data.WallRepository
import elfy.tipsy.muse.engine.WallpaperRenderer
import elfy.tipsy.muse.model.RotationInterval
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
import java.io.File
import java.util.concurrent.Executors
import kotlin.random.Random

private val rotationExecutor = Executors.newSingleThreadExecutor()

object RotationEngine {
    private const val SPLIT_APPLY_GUARD_MS = 150L
    private val rotationLock = Any()

    fun applyRecipe(
        context: Context,
        recipe: WallRecipe,
        target: RotationTarget,
        source: String,
        repo: WallRepository = WallRepository.get(context),
        applySystemWallpaper: Boolean = true,
    ): Boolean = synchronized(rotationLock) {
        val renderedFile = File(recipe.renderedPath)
        try {
            if (!renderedFile.exists()) {
                WallpaperRenderer.renderAndSaveFull(context, recipe, renderedFile)
            }
            val returnedId = if (applySystemWallpaper) {
                val bitmap = BitmapFactory.decodeFile(renderedFile.absolutePath)
                    ?: error("Decode failed: ${renderedFile.name}")
                try {
                    WallpaperManager.getInstance(context).setBitmap(bitmap, null, false, target.flag)
                } finally {
                    bitmap.recycle()
                }
            } else {
                -1
            }
            val now = System.currentTimeMillis()
            val latest = repo.walls.value.firstOrNull { it.id == recipe.id } ?: recipe
            repo.updateWall(latest.copy(lastShownAt = now))
            repo.updateSettings { prev ->
                prev.copy(
                    lastWallId = recipe.id,
                    lastSystemWallId = if (target == RotationTarget.SYSTEM || target == RotationTarget.BOTH) recipe.id else prev.lastSystemWallId,
                    lastLockWallId = if (target == RotationTarget.LOCK || target == RotationTarget.BOTH) recipe.id else prev.lastLockWallId,
                    lastRotatedAt = now,
                )
            }
            val prefix = if (applySystemWallpaper) "Applied" else "Demo applied"
            repo.log("$prefix [$source -> ${target.name}] ${recipe.displayName} id=$returnedId")
            true
        } catch (t: Throwable) {
            repo.log("Apply failed [$source -> ${target.name}] ${recipe.displayName}: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    fun rotateStep(
        context: Context,
        source: String,
        forward: Boolean = true,
        repo: WallRepository = WallRepository.get(context),
        applySystemWallpaper: Boolean = true,
    ): Boolean = synchronized(rotationLock) {
        val enabled = repo.walls.value.filter { it.enabled }
        if (enabled.isEmpty()) {
            repo.log("Skip [$source]: empty queue")
            return@synchronized false
        }
        val settings = repo.settings.value
        if (settings.target == RotationTarget.BOTH && settings.separateTargets) {
            val systemLast = settings.lastSystemWallId ?: settings.lastWallId
            val lockLast = settings.lastLockWallId ?: settings.lastWallId
            val nextSystem = pickWall(
                pool = enabled,
                lastId = systemLast,
                shuffle = settings.shuffle,
                forward = forward,
            )
            // When sequential split mode starts from identical pointers, advance lock by one
            // extra step so home and lock immediately stay out of phase.
            val shouldOffsetLock = !settings.shuffle && enabled.size > 1 && systemLast == lockLast
            val nextLock = pickWall(
                pool = enabled,
                lastId = if (shouldOffsetLock) nextSystem.id else lockLast,
                shuffle = settings.shuffle,
                forward = forward,
            )
            val okSystem = applyRecipe(context, nextSystem, RotationTarget.SYSTEM, source, repo, applySystemWallpaper)
            if (applySystemWallpaper) {
                try {
                    Thread.sleep(SPLIT_APPLY_GUARD_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            val okLock = applyRecipe(context, nextLock, RotationTarget.LOCK, source, repo, applySystemWallpaper)
            return@synchronized okSystem && okLock
        }
        val lastId = when (settings.target) {
            RotationTarget.SYSTEM -> settings.lastSystemWallId ?: settings.lastWallId
            RotationTarget.LOCK -> settings.lastLockWallId ?: settings.lastWallId
            RotationTarget.BOTH -> settings.lastWallId
        }
        val next = pickWall(enabled, lastId, settings.shuffle, forward)
        return@synchronized applyRecipe(context, next, settings.target, source, repo, applySystemWallpaper)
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
            pool[(idx + delta + pool.size) % pool.size]
        }
    }
}

object RotationScheduler {
    private const val ALARM_REQ_CODE = 4101
    private const val JOB_ID = 4201
    const val ACTION_ALARM_ROTATE = "elfy.tipsy.muse.ACTION_ALARM_ROTATE"

    fun sync(context: Context, forceReschedule: Boolean = false) {
        val appCtx = context.applicationContext
        val repo = WallRepository.get(appCtx)
        val settings = repo.settings.value
        if (!settings.rotationEnabled) {
            cancelAlarm(appCtx)
            cancelJob(appCtx)
            ScreenEventService.stop(appCtx)
            repo.updateSettings { it.copy(nextRotationAt = 0L) }
            return
        }

        if (settings.interval.isTimed) {
            ScreenEventService.stop(appCtx)
            val now = System.currentTimeMillis()
            val persisted = settings.nextRotationAt
            val remaining = persisted - now
            val canReuse = !forceReschedule && remaining > 0L && remaining <= settings.interval.intervalMs
            val triggerAt = if (canReuse) persisted else now + settings.interval.intervalMs
            scheduleAlarmAt(appCtx, triggerAt, updateNextRotationAt = !canReuse)
            scheduleBackupJob(appCtx, settings.interval)
        } else {
            cancelAlarm(appCtx)
            cancelJob(appCtx)
            repo.updateSettings { it.copy(nextRotationAt = 0L) }
            ScreenEventService.start(appCtx)
        }
    }

    fun scheduleNextAlarm(context: Context, interval: RotationInterval) {
        val appCtx = context.applicationContext
        val triggerAt = System.currentTimeMillis() + interval.intervalMs
        scheduleAlarmAt(appCtx, triggerAt, updateNextRotationAt = true)
    }

    private fun scheduleAlarmAt(
        context: Context,
        triggerAt: Long,
        updateNextRotationAt: Boolean,
    ) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmPendingIntent(context)
        val exact = am.canScheduleExactAlarms()
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
            if (updateNextRotationAt) {
                WallRepository.get(context).updateSettings { it.copy(nextRotationAt = triggerAt) }
            }
        } catch (t: Throwable) {
            WallRepository.get(context).log("Alarm error: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun scheduleBackupJob(context: Context, interval: RotationInterval) {
        val periodicMs = interval.intervalMs.coerceAtLeast(15 * 60_000L)
        val js = context.getSystemService(JobScheduler::class.java)
        val info = JobInfo.Builder(
            JOB_ID,
            ComponentName(context, RotationJobService::class.java),
        )
            .setPeriodic(periodicMs)
            .setPersisted(true)
            .build()
        try {
            js.schedule(info)
        } catch (_: Throwable) {
        }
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
        val wl = runCatching {
            appCtx.getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TipsyMuse:Alarm")
                ?.apply { acquire(10_000L) }
        }.getOrNull()
        try {
            rotationExecutor.execute {
                try {
                    val settings = WallRepository.get(appCtx).settings.value
                    if (settings.rotationEnabled && settings.interval.isTimed) {
                        RotationEngine.rotateStep(appCtx, "alarm")
                        RotationScheduler.scheduleNextAlarm(appCtx, settings.interval)
                    }
                } finally {
                    runCatching { if (wl?.isHeld == true) wl.release() }
                    pending.finish()
                }
            }
        } catch (_: Throwable) {
            runCatching { if (wl?.isHeld == true) wl.release() }
            pending.finish()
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
                val settings = WallRepository.get(appCtx).settings.value
                if (settings.rotationEnabled && settings.interval.isTimed) {
                    val elapsed = System.currentTimeMillis() - settings.lastRotatedAt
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
                    rotationExecutor.execute {
                        val wl = runCatching {
                            appCtx.getSystemService(PowerManager::class.java)
                                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TipsyMuse:ScreenOff")
                                ?.apply { acquire(8_000L) }
                        }.getOrNull()
                        try {
                            RotationEngine.rotateStep(appCtx, "screen_off")
                        } finally {
                            runCatching { if (wl?.isHeld == true) wl.release() }
                        }
                    }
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
        WallRepository.get(this).log("ScreenEventService started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        receiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Throwable) {
            }
        }
        receiver = null
        super.onDestroy()
    }

    private fun startNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val chId = "tipsymuse_events"
        nm.createNotificationChannel(
            NotificationChannel(
                chId,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val notification = Notification.Builder(this, chId)
            .setSmallIcon(R.drawable.ic_stat_tipsymuse)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .build()
        startForeground(4301, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    companion object {
        private const val TAG = "ScreenEventService"

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, ScreenEventService::class.java))
            } catch (t: Throwable) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Failed to start ScreenEventService", t)
                }
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, ScreenEventService::class.java))
            } catch (_: Throwable) {
            }
        }
    }
}
