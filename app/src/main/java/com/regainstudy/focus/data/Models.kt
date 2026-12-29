package com.regainstudy.focus.data

enum class TimerMode(val label: String, val defaultMinutes: Int) {
    POMODORO("Pomodoro", 25),
    DEEP_FOCUS("Deep Focus", 50),
    STOPWATCH("Stopwatch", 0)
}

enum class AmbientSoundType(val label: String, val emoji: String) {
    NONE("Silent", "🔇"),
    RAIN("Warm Rain", "🌧️"),
    BROWN_NOISE("Brown Noise", "🌊"),
    GAMMA_FOCUS("40Hz Focus", "🧠"),
    FIREPLACE("Fireplace", "🔥")
}

data class TimerUiState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isBreakPhase: Boolean = false,
    val mode: TimerMode = TimerMode.POMODORO,
    val subject: String = "Physics",
    val targetSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0,
    val strictMode: Boolean = false,
    val pomodoroBreakMinutes: Int = 5,
    val currentRound: Int = 1,
    val totalRounds: Int = 4,
    val soundType: AmbientSoundType = AmbientSoundType.NONE,
    val soundVolume: Float = 0.55f,
    val sessionStartWallMillis: Long = 0L
)

data class AppRule(
    val packageName: String,
    val displayName: String,
    val blockDuringFocus: Boolean = true,
    val alwaysBlock: Boolean = false,
    val dailyLimitMinutes: Int = 0, // 0 = no daily limit
    val mindfulPauseEnabled: Boolean = true
)

data class ShortFormBlockingConfig(
    val blockYoutubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val blockSnapchatSpotlight: Boolean = true,
    val blockFacebookReels: Boolean = true,
    val youtubeStudyMode: Boolean = false,
    val youtubeStudyKeywords: List<String> = listOf(
        "lecture", "physics", "chemistry", "maths", "biology", "ncert",
        "jee", "neet", "upsc", "coding", "tutorial", "course", "revision"
    )
)

data class StudySchedule(
    val id: String,
    val title: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysOfWeek: Set<Int>, // java.util.Calendar.MONDAY .. SUNDAY
    val enabled: Boolean,
    val strictMode: Boolean = true
)

data class StudySessionRecord(
    val id: String,
    val subject: String,
    val durationSeconds: Int,
    val timestampMillis: Long,
    val mode: TimerMode,
    val completed: Boolean
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val todayMinutes: Int,
    val isSuggestedDistraction: Boolean
)

data class PermissionHealth(
    val accessibilityEnabled: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationsGranted: Boolean = false
)

enum class BlockReason {
    FOCUS_SESSION,
    ALWAYS_BLOCKED,
    SCHEDULE_ACTIVE,
    DAILY_LIMIT_REACHED,
    BLOCKED_WEBSITE,
    SHORT_FORM_FEED,
    STRICT_SETTINGS_GUARD
}

data class ActiveBlockDecision(
    val shouldBlock: Boolean,
    val reason: BlockReason? = null,
    val targetLabel: String = "",
    val detailMessage: String = "",
    val allowMindfulPass: Boolean = true
)
