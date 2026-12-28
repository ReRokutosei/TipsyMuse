package elfy.tipsy.muse.data

import android.content.Context
import android.util.Log
import elfy.tipsy.muse.BuildConfig
import elfy.tipsy.muse.model.AppSettings
import elfy.tipsy.muse.model.WallRecipe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class WallRepository private constructor(
    private val appContext: Context,
    val baseDir: File = appContext.filesDir,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
    internal val ioLock: Any = lockFor(baseDir)
    private val logFormatter = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    private val libraryFile = File(baseDir, "library.json")
    private val settingsFile = File(baseDir, "settings.json")
    private val logFile = File(baseDir, "events.log")

    private val _walls = MutableStateFlow(loadWalls())
    val walls: StateFlow<List<WallRecipe>> = _walls.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _logs = MutableStateFlow(loadLogs())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private fun loadWalls(): List<WallRecipe> = synchronized(ioLock) {
        if (!libraryFile.exists()) return emptyList()
        runCatching {
            json.decodeFromString<List<WallRecipe>>(libraryFile.readText())
        }.getOrElse { emptyList() }
    }

    private fun loadSettings(): AppSettings = synchronized(ioLock) {
        if (!settingsFile.exists()) return AppSettings()
        runCatching {
            json.decodeFromString<AppSettings>(settingsFile.readText())
        }.getOrElse { AppSettings() }
    }

    private fun loadLogs(): List<String> = synchronized(ioLock) {
        if (!BuildConfig.DEBUG || !logFile.exists()) return emptyList()
        runCatching { logFile.readLines().takeLast(120) }.getOrElse { emptyList() }
    }

    private fun writeAtomic(file: File, content: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            if (!tmp.renameTo(file)) {
                throw IOException("Failed to rename ${tmp.name} to ${file.name}")
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    fun addWall(recipe: WallRecipe) = addWalls(listOf(recipe))

    fun addWalls(recipes: List<WallRecipe>) {
        if (recipes.isEmpty()) return
        synchronized(ioLock) {
            val incomingIds = recipes.asSequence().map { it.id }.toHashSet()
            val next = recipes.asReversed() + _walls.value.filterNot { it.id in incomingIds }
            writeAtomic(libraryFile, json.encodeToString(next))
            _walls.value = next
        }
    }

    fun updateWall(recipe: WallRecipe) = updateWalls(listOf(recipe))

    fun updateWalls(recipes: List<WallRecipe>) {
        if (recipes.isEmpty()) return
        synchronized(ioLock) {
            val updates = recipes.associateBy { it.id }
            val next = _walls.value.map { updates[it.id] ?: it }
            writeAtomic(libraryFile, json.encodeToString(next))
            _walls.value = next
        }
    }

    fun deleteWall(id: String) = deleteWalls(setOf(id))

    fun deleteWalls(ids: Set<String>) {
        if (ids.isEmpty()) return
        synchronized(ioLock) {
            val removed = _walls.value.filter { it.id in ids }
            val next = _walls.value.filterNot { it.id in ids }
            writeAtomic(libraryFile, json.encodeToString(next))
            _walls.value = next
            removed.forEach {
                File(it.originalPath).delete()
                File(it.renderedPath).delete()
            }
            val curSettings = _settings.value
            val clearLast = curSettings.lastWallId in ids
            val clearSystem = curSettings.lastSystemWallId in ids
            val clearLock = curSettings.lastLockWallId in ids
            if (clearLast || clearSystem || clearLock) {
                updateSettingsLocked(
                    curSettings.copy(
                        lastWallId = if (clearLast) null else curSettings.lastWallId,
                        lastSystemWallId = if (clearSystem) null else curSettings.lastSystemWallId,
                        lastLockWallId = if (clearLock) null else curSettings.lastLockWallId,
                    ),
                )
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        return synchronized(ioLock) {
            val next = transform(_settings.value)
            updateSettingsLocked(next)
            next
        }
    }

    private fun updateSettingsLocked(next: AppSettings) {
        writeAtomic(settingsFile, json.encodeToString(next))
        _settings.value = next
    }

    fun log(message: String) {
        if (!BuildConfig.DEBUG) return
        val line = "${logFormatter.format(Date())} | $message"
        Log.i("TipsyMuse", message)
        synchronized(ioLock) {
            try {
                logFile.appendText("$line\n")
            } catch (_: Throwable) {
            }
            _logs.value = (_logs.value + line).takeLast(120)
        }
    }

    fun clearLogs() {
        synchronized(ioLock) {
            logFile.delete()
            _logs.value = emptyList()
        }
    }

    companion object {
        @Volatile
        private var instance: WallRepository? = null
        private val dirLocks = ConcurrentHashMap<String, Any>()

        internal fun lockFor(baseDir: File): Any {
            val key = runCatching { baseDir.canonicalFile.path }.getOrElse { baseDir.absoluteFile.path }
            return dirLocks.computeIfAbsent(key) { Any() }
        }

        fun get(context: Context): WallRepository {
            return instance ?: synchronized(this) {
                instance ?: WallRepository(context.applicationContext).also { instance = it }
            }
        }

        fun createIsolated(context: Context, baseDir: File): WallRepository {
            baseDir.mkdirs()
            return WallRepository(context.applicationContext, baseDir)
        }
    }
}
