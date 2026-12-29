package com.regainstudy.focus.util

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.data.InstalledAppInfo
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

object UsageStatsHelper {

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    data class UsageEventSlice(
        val packageName: String,
        val eventType: Int,
        val timestampMillis: Long
    )

    fun getTodayStartMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Queries exact today's per-app foreground minutes via UsageEvents.
     * Returns empty map if Usage Access is not granted.
     */
    fun getTodayUsageMinutesMap(context: Context): Map<String, Int> {
        if (!PermissionUtils.isUsageAccessGranted(context)) return emptyMap()

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val start = getTodayStartMillis(now)

        val slices = mutableListOf<UsageEventSlice>()
        runCatching {
            val events = usm.queryEvents(start, now)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                slices.add(
                    UsageEventSlice(
                        packageName = event.packageName ?: continue,
                        eventType = event.eventType,
                        timestampMillis = event.timeStamp
                    )
                )
            }
        }

        val aggregated = aggregateUsageEvents(slices, start, now)
        if (aggregated.isNotEmpty()) return aggregated

        // Fallback to queryUsageStats if events returned empty on certain OEMs
        return runCatching {
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now)
            stats.orEmpty()
                .filter { it.totalTimeInForeground >= 60_000L }
                .associate { it.packageName to (it.totalTimeInForeground / 60_000L).toInt() }
        }.getOrDefault(emptyMap())
    }

    /**
     * Pure testable aggregator converting raw UsageEvents into today's usage minutes per package.
     */
    fun aggregateUsageEvents(
        events: List<UsageEventSlice>,
        windowStartMillis: Long,
        windowEndMillis: Long
    ): Map<String, Int> {
        val activeStart = mutableMapOf<String, Long>()
        val totalMillis = mutableMapOf<String, Long>()

        val foregroundResumed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        val foregroundPaused = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_PAUSED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_BACKGROUND
        }

        for (ev in events.sortedBy { it.timestampMillis }) {
            when (ev.eventType) {
                foregroundResumed, UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    activeStart.putIfAbsent(ev.packageName, ev.timestampMillis.coerceAtLeast(windowStartMillis))
                }
                foregroundPaused, UsageEvents.Event.MOVE_TO_BACKGROUND, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val started = activeStart.remove(ev.packageName)
                    if (started != null && ev.timestampMillis > started) {
                        totalMillis[ev.packageName] = (totalMillis[ev.packageName] ?: 0L) +
                            (ev.timestampMillis - started)
                    }
                }
            }
        }

        // Close still-foreground apps at windowEndMillis
        for ((pkg, started) in activeStart) {
            if (windowEndMillis > started) {
                totalMillis[pkg] = (totalMillis[pkg] ?: 0L) + (windowEndMillis - started)
            }
        }

        return totalMillis
            .mapValues { (_, ms) -> (ms / 60_000L).toInt() }
            .filterValues { it > 0 }
    }

    fun loadLaunchableApps(context: Context, usageMap: Map<String, Int>): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seenPackages = mutableSetOf<String>()
        val result = mutableListOf<InstalledAppInfo>()
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue
            val label = ri.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            val isSuggested = pkg in FocusRepository.COMMON_DISTRACTION_PACKAGES
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    todayMinutes = usageMap[pkg] ?: 0,
                    isSuggestedDistraction = isSuggested
                )
            )
        }

        return result.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isSuggestedDistraction }
                .thenByDescending { it.todayMinutes }
                .thenBy { it.label.lowercase() }
        )
    }

    fun getAppIconBitmap(context: Context, packageName: String): ImageBitmap? {
        iconCache[packageName]?.let { return it }
        val drawable: Drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null

        val sizePx = 96
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        val imageBitmap = bitmap.asImageBitmap()
        iconCache[packageName] = imageBitmap
        return imageBitmap
    }
}
