package elfy.tipsy.muse.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import java.time.LocalDate
import kotlin.random.Random

/**
 * Randomly cycles the launcher icon palette via <activity-alias> at most once per day
 * when the app moves to background. Always enables the next alias before disabling previous
 * aliases to avoid any 0-launcher gap.
 */
object LauncherIconRotator {
    private val ALIAS_CLASSES = listOf(
        "elfy.tipsy.muse.LauncherOriginAbyss",
        "elfy.tipsy.muse.LauncherIrisDusk",
        "elfy.tipsy.muse.LauncherSakuraMist",
        "elfy.tipsy.muse.LauncherGlacierRipple",
        "elfy.tipsy.muse.LauncherCrystalBloom",
        "elfy.tipsy.muse.LauncherEgoPearl",
        "elfy.tipsy.muse.LauncherObsidianPrism",
        "elfy.tipsy.muse.LauncherDuskChampagne",
    )

    private const val DEFAULT_ALIAS = "elfy.tipsy.muse.LauncherOriginAbyss"
    private const val PREFS_NAME = "launcher_icon"
    private const val KEY_LAST_DAY = "last_rotated_day"

    fun rotateDailyIfNeeded(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        val lastDay = prefs.getString(KEY_LAST_DAY, null)

        if (lastDay == null) {
            // Keep the default Origin Abyss icon on the first day.
            prefs.edit().putString(KEY_LAST_DAY, today).apply()
            return
        }
        if (lastDay == today) return

        val pm = appContext.packageManager
        val pkg = appContext.packageName
        val currentEnabled = ALIAS_CLASSES.filter { className ->
            val component = ComponentName(pkg, className)
            when (pm.getComponentEnabledSetting(component)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> className == DEFAULT_ALIAS
                else -> false
            }
        }

        val candidates = ALIAS_CLASSES.filterNot { it in currentEnabled }.ifEmpty { ALIAS_CLASSES }
        val nextClass = candidates[Random.nextInt(candidates.size)]
        val nextComponent = ComponentName(pkg, nextClass)

        try {
            // Enable target alias first so launcher always sees at least one valid entry.
            pm.setComponentEnabledSetting(
                nextComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            ALIAS_CLASSES.forEach { className ->
                if (className != nextClass) {
                    val component = ComponentName(pkg, className)
                    val state = pm.getComponentEnabledSetting(component)
                    if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                        (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && className == DEFAULT_ALIAS)
                    ) {
                        pm.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP,
                        )
                    }
                }
            }
            prefs.edit().putString(KEY_LAST_DAY, today).apply()
        } catch (_: Exception) {
            // Best-effort icon rotation; ignore vendor PackageManager restrictions.
        }
    }
}
