package com.regainstudy.focus.data

import android.content.Context
import android.content.SharedPreferences
import com.regainstudy.focus.theme.StudyThemeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class FocusRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _selectedTheme = MutableStateFlow(
        StudyThemeId.fromKey(prefs.getString(KEY_THEME, StudyThemeId.MIDNIGHT_FOREST.key))
    )
    val selectedTheme: StateFlow<StudyThemeId> = _selectedTheme.asStateFlow()

    private val _timerState = MutableStateFlow(loadInitialTimerState())
    val timerState: StateFlow<TimerUiState> = _timerState.asStateFlow()

    private val _appRules = MutableStateFlow(loadAppRules())
    val appRules: StateFlow<Map<String, AppRule>> = _appRules.asStateFlow()

    private val _shortFormConfig = MutableStateFlow(loadShortFormConfig())
    val shortFormConfig: StateFlow<ShortFormBlockingConfig> = _shortFormConfig.asStateFlow()

    private val _websiteBlockEnabled = MutableStateFlow(prefs.getBoolean(KEY_WEB_BLOCK_ENABLED, true))
    val websiteBlockEnabled: StateFlow<Boolean> = _websiteBlockEnabled.asStateFlow()

    private val _blockedDomains = MutableStateFlow(loadBlockedDomains())
    val blockedDomains: StateFlow<List<String>> = _blockedDomains.asStateFlow()

    private val _strictAntiBypass = MutableStateFlow(prefs.getBoolean(KEY_STRICT_ANTI_BYPASS, true))
    val strictAntiBypass: StateFlow<Boolean> = _strictAntiBypass.asStateFlow()

    private val _blockSplitScreen = MutableStateFlow(prefs.getBoolean(KEY_BLOCK_SPLIT_SCREEN, true))
    val blockSplitScreen: StateFlow<Boolean> = _blockSplitScreen.asStateFlow()

    private val _schedules = MutableStateFlow(loadSchedules())
    val schedules: StateFlow<List<StudySchedule>> = _schedules.asStateFlow()

    private val _sessions = MutableStateFlow(loadSessions())
    val sessions: StateFlow<List<StudySessionRecord>> = _sessions.asStateFlow()

    private val _subjects = MutableStateFlow(loadSubjects())
    val subjects: StateFlow<List<String>> = _subjects.asStateFlow()

    private val _dailyGoalMinutes = MutableStateFlow(prefs.getInt(KEY_DAILY_GOAL_MIN, 180))
    val dailyGoalMinutes: StateFlow<Int> = _dailyGoalMinutes.asStateFlow()

    private val _examName = MutableStateFlow(prefs.getString(KEY_EXAM_NAME, "Target Exam") ?: "Target Exam")
    val examName: StateFlow<String> = _examName.asStateFlow()

    private val _examDateEpochDay = MutableStateFlow(
        prefs.getLong(KEY_EXAM_DATE_EPOCH, LocalDate.now().plusDays(45).toEpochDay())
    )
    val examDateEpochDay: StateFlow<Long> = _examDateEpochDay.asStateFlow()

    private val _motivationQuote = MutableStateFlow(
        prefs.getString(
            KEY_MOTIVATION_QUOTE,
            "Every reel you skip is an investment in your future self."
        ) ?: "Every reel you skip is an investment in your future self."
    )
    val motivationQuote: StateFlow<String> = _motivationQuote.asStateFlow()

    private val _blockedCountToday = MutableStateFlow(loadTodayBlockedCount())
    val blockedCountToday: StateFlow<Int> = _blockedCountToday.asStateFlow()

    // Temporary mindful pass expiry timestamps keyed by packageName or domain
    private val tempPasses = ConcurrentHashMap<String, Long>()

    // Cached today's app usage in minutes (refreshed from UsageStatsHelper)
    private val usageMinutesCache = ConcurrentHashMap<String, Int>()

    fun updateUsageCache(usageMap: Map<String, Int>) {
        usageMinutesCache.clear()
        usageMinutesCache.putAll(usageMap)
    }

    fun getCachedUsageMinutes(packageName: String): Int = usageMinutesCache[packageName] ?: 0

    fun setTheme(themeId: StudyThemeId) {
        _selectedTheme.value = themeId
        prefs.edit().putString(KEY_THEME, themeId.key).apply()
    }

    fun updateTimerState(transform: (TimerUiState) -> TimerUiState) {
        _timerState.update(transform)
    }

    fun setStrictModeDefault(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STRICT_DEFAULT, enabled).apply()
        _timerState.update { it.copy(strictMode = enabled) }
    }

    fun setPreferredSound(soundType: AmbientSoundType, volume: Float) {
        prefs.edit()
            .putString(KEY_SOUND_TYPE, soundType.name)
            .putFloat(KEY_SOUND_VOL, volume)
            .apply()
        _timerState.update { it.copy(soundType = soundType, soundVolume = volume) }
    }

    fun upsertAppRule(rule: AppRule) {
        _appRules.update { current ->
            val updated = current.toMutableMap()
            updated[rule.packageName] = rule
            saveAppRules(updated)
            updated
        }
    }

    fun removeAppRule(packageName: String) {
        _appRules.update { current ->
            val updated = current.toMutableMap()
            updated.remove(packageName)
            saveAppRules(updated)
            updated
        }
    }

    fun updateShortFormConfig(transform: (ShortFormBlockingConfig) -> ShortFormBlockingConfig) {
        _shortFormConfig.update { prev ->
            val next = transform(prev)
            saveShortFormConfig(next)
            next
        }
    }

    fun setWebsiteBlockEnabled(enabled: Boolean) {
        _websiteBlockEnabled.value = enabled
        prefs.edit().putBoolean(KEY_WEB_BLOCK_ENABLED, enabled).apply()
    }

    fun addBlockedDomain(domainRaw: String) {
        val cleaned = domainRaw.trim().lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
        if (cleaned.isBlank() || !cleaned.contains(".")) return
        _blockedDomains.update { current ->
            if (current.contains(cleaned)) current
            else {
                val updated = current + cleaned
                saveStringList(KEY_BLOCKED_DOMAINS, updated)
                updated
            }
        }
    }

    fun removeBlockedDomain(domain: String) {
        _blockedDomains.update { current ->
            val updated = current - domain
            saveStringList(KEY_BLOCKED_DOMAINS, updated)
            updated
        }
    }

    fun setStrictAntiBypass(enabled: Boolean) {
        _strictAntiBypass.value = enabled
        prefs.edit().putBoolean(KEY_STRICT_ANTI_BYPASS, enabled).apply()
    }

    fun setBlockSplitScreen(enabled: Boolean) {
        _blockSplitScreen.value = enabled
        prefs.edit().putBoolean(KEY_BLOCK_SPLIT_SCREEN, enabled).apply()
    }

    fun addSchedule(schedule: StudySchedule) {
        _schedules.update { current ->
            val updated = current + schedule
            saveSchedules(updated)
            updated
        }
    }

    fun toggleSchedule(id: String, enabled: Boolean) {
        _schedules.update { current ->
            val updated = current.map { if (it.id == id) it.copy(enabled = enabled) else it }
            saveSchedules(updated)
            updated
        }
    }

    fun deleteSchedule(id: String) {
        _schedules.update { current ->
            val updated = current.filterNot { it.id == id }
            saveSchedules(updated)
            updated
        }
    }

    fun recordStudySession(subject: String, durationSeconds: Int, mode: TimerMode, completed: Boolean) {
        if (durationSeconds < 10) return
        val record = StudySessionRecord(
            id = UUID.randomUUID().toString(),
            subject = subject,
            durationSeconds = durationSeconds,
            timestampMillis = System.currentTimeMillis(),
            mode = mode,
            completed = completed
        )
        _sessions.update { current ->
            val updated = (listOf(record) + current).take(500)
            saveSessions(updated)
            updated
        }
    }

    fun addSubject(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        _subjects.update { current ->
            if (current.any { it.equals(trimmed, ignoreCase = true) }) current
            else {
                val updated = current + trimmed
                saveStringList(KEY_SUBJECTS, updated)
                updated
            }
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(15, 960)
        _dailyGoalMinutes.value = clamped
        prefs.edit().putInt(KEY_DAILY_GOAL_MIN, clamped).apply()
    }

    fun setExamGoal(name: String, epochDay: Long) {
        val cleanName = name.trim().ifBlank { "Target Exam" }
        _examName.value = cleanName
        _examDateEpochDay.value = epochDay
        prefs.edit()
            .putString(KEY_EXAM_NAME, cleanName)
            .putLong(KEY_EXAM_DATE_EPOCH, epochDay)
            .apply()
    }

    fun setMotivationQuote(quote: String) {
        val clean = quote.trim().ifBlank { "Stay focused. One page at a time." }
        _motivationQuote.value = clean
        prefs.edit().putString(KEY_MOTIVATION_QUOTE, clean).apply()
    }

    fun grantTempPass(key: String, durationMillis: Long = 5 * 60_000L) {
        tempPasses[key] = System.currentTimeMillis() + durationMillis
    }

    fun hasActiveTempPass(key: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val expiry = tempPasses[key] ?: return false
        if (nowMillis < expiry) return true
        tempPasses.remove(key)
        return false
    }

    fun incrementBlockedCount(): Int {
        val todayKey = LocalDate.now().toString()
        val storedDate = prefs.getString(KEY_BLOCKED_DATE, "")
        val nextCount = if (storedDate == todayKey) {
            prefs.getInt(KEY_BLOCKED_COUNT, 0) + 1
        } else {
            1
        }
        prefs.edit()
            .putString(KEY_BLOCKED_DATE, todayKey)
            .putInt(KEY_BLOCKED_COUNT, nextCount)
            .apply()
        _blockedCountToday.value = nextCount
        return nextCount
    }

    fun isFocusSessionBlockingActive(): Boolean {
        val ts = _timerState.value
        return ts.isRunning && !ts.isPaused && !ts.isBreakPhase
    }

    fun isStrictSessionLocked(): Boolean {
        val ts = _timerState.value
        return ts.isRunning && !ts.isBreakPhase && ts.strictMode
    }

    fun activeScheduleNow(nowMillis: Long = System.currentTimeMillis()): StudySchedule? {
        return findActiveSchedule(_schedules.value, nowMillis)
    }

    fun evaluateAppBlock(packageName: String, nowMillis: Long = System.currentTimeMillis()): ActiveBlockDecision {
        return evaluateBlockRule(
            packageName = packageName,
            rule = _appRules.value[packageName],
            focusActive = isFocusSessionBlockingActive(),
            strictSession = isStrictSessionLocked(),
            activeSchedule = activeScheduleNow(nowMillis),
            todayUsageMinutes = getCachedUsageMinutes(packageName),
            hasTempPass = hasActiveTempPass(packageName, nowMillis)
        )
    }

    fun daysUntilExam(): Long {
        val today = LocalDate.now().toEpochDay()
        return (_examDateEpochDay.value - today).coerceAtLeast(0L)
    }

    fun resetAnalytics() {
        _sessions.value = emptyList()
        saveSessions(emptyList())
        prefs.edit().putInt(KEY_BLOCKED_COUNT, 0).apply()
        _blockedCountToday.value = 0
    }

    private fun loadInitialTimerState(): TimerUiState {
        val soundName = prefs.getString(KEY_SOUND_TYPE, AmbientSoundType.NONE.name)
        val sound = runCatching { AmbientSoundType.valueOf(soundName ?: "") }
            .getOrDefault(AmbientSoundType.NONE)
        return TimerUiState(
            strictMode = prefs.getBoolean(KEY_STRICT_DEFAULT, false),
            soundType = sound,
            soundVolume = prefs.getFloat(KEY_SOUND_VOL, 0.55f)
        )
    }

    private fun loadTodayBlockedCount(): Int {
        val todayKey = LocalDate.now().toString()
        val storedDate = prefs.getString(KEY_BLOCKED_DATE, "")
        return if (storedDate == todayKey) prefs.getInt(KEY_BLOCKED_COUNT, 0) else 0
    }

    private fun loadAppRules(): Map<String, AppRule> {
        val raw = prefs.getString(KEY_APP_RULES, null)
        if (raw.isNullOrBlank()) return defaultAppRules()
        return runCatching {
            val arr = JSONArray(raw)
            val map = linkedMapOf<String, AppRule>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val pkg = obj.getString("packageName")
                map[pkg] = AppRule(
                    packageName = pkg,
                    displayName = obj.optString("displayName", pkg),
                    blockDuringFocus = obj.optBoolean("blockDuringFocus", true),
                    alwaysBlock = obj.optBoolean("alwaysBlock", false),
                    dailyLimitMinutes = obj.optInt("dailyLimitMinutes", 0),
                    mindfulPauseEnabled = obj.optBoolean("mindfulPauseEnabled", true)
                )
            }
            map
        }.getOrElse { defaultAppRules() }
    }

    private fun saveAppRules(rules: Map<String, AppRule>) {
        val arr = JSONArray()
        rules.values.forEach { rule ->
            arr.put(JSONObject().apply {
                put("packageName", rule.packageName)
                put("displayName", rule.displayName)
                put("blockDuringFocus", rule.blockDuringFocus)
                put("alwaysBlock", rule.alwaysBlock)
                put("dailyLimitMinutes", rule.dailyLimitMinutes)
                put("mindfulPauseEnabled", rule.mindfulPauseEnabled)
            })
        }
        prefs.edit().putString(KEY_APP_RULES, arr.toString()).apply()
    }

    private fun loadShortFormConfig(): ShortFormBlockingConfig {
        val raw = prefs.getString(KEY_SHORT_FORM_CFG, null) ?: return ShortFormBlockingConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val kwArr = obj.optJSONArray("youtubeStudyKeywords")
            val keywords = if (kwArr != null) {
                (0 until kwArr.length()).map { kwArr.getString(it) }
            } else {
                ShortFormBlockingConfig().youtubeStudyKeywords
            }
            ShortFormBlockingConfig(
                blockYoutubeShorts = obj.optBoolean("blockYoutubeShorts", true),
                blockInstagramReels = obj.optBoolean("blockInstagramReels", true),
                blockSnapchatSpotlight = obj.optBoolean("blockSnapchatSpotlight", true),
                blockFacebookReels = obj.optBoolean("blockFacebookReels", true),
                youtubeStudyMode = obj.optBoolean("youtubeStudyMode", false),
                youtubeStudyKeywords = keywords
            )
        }.getOrDefault(ShortFormBlockingConfig())
    }

    private fun saveShortFormConfig(cfg: ShortFormBlockingConfig) {
        val obj = JSONObject().apply {
            put("blockYoutubeShorts", cfg.blockYoutubeShorts)
            put("blockInstagramReels", cfg.blockInstagramReels)
            put("blockSnapchatSpotlight", cfg.blockSnapchatSpotlight)
            put("blockFacebookReels", cfg.blockFacebookReels)
            put("youtubeStudyMode", cfg.youtubeStudyMode)
            put("youtubeStudyKeywords", JSONArray(cfg.youtubeStudyKeywords))
        }
        prefs.edit().putString(KEY_SHORT_FORM_CFG, obj.toString()).apply()
    }

    private fun loadBlockedDomains(): List<String> {
        val raw = prefs.getString(KEY_BLOCKED_DOMAINS, null)
        if (raw == null) return DEFAULT_BLOCKED_DOMAINS
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(DEFAULT_BLOCKED_DOMAINS)
    }

    private fun loadSubjects(): List<String> {
        val raw = prefs.getString(KEY_SUBJECTS, null)
        if (raw == null) return DEFAULT_SUBJECTS
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(DEFAULT_SUBJECTS)
    }

    private fun saveStringList(key: String, list: List<String>) {
        prefs.edit().putString(key, JSONArray(list).toString()).apply()
    }

    private fun loadSchedules(): List<StudySchedule> {
        val raw = prefs.getString(KEY_SCHEDULES, null)
        if (raw == null) return defaultSchedules()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                val daysArr = o.getJSONArray("daysOfWeek")
                val days = (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet()
                StudySchedule(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    startHour = o.getInt("startHour"),
                    startMinute = o.getInt("startMinute"),
                    endHour = o.getInt("endHour"),
                    endMinute = o.getInt("endMinute"),
                    daysOfWeek = days,
                    enabled = o.getBoolean("enabled"),
                    strictMode = o.optBoolean("strictMode", true)
                )
            }
        }.getOrDefault(defaultSchedules())
    }

    private fun saveSchedules(list: List<StudySchedule>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("startHour", s.startHour)
                put("startMinute", s.startMinute)
                put("endHour", s.endHour)
                put("endMinute", s.endMinute)
                put("daysOfWeek", JSONArray(s.daysOfWeek.toList()))
                put("enabled", s.enabled)
                put("strictMode", s.strictMode)
            })
        }
        prefs.edit().putString(KEY_SCHEDULES, arr.toString()).apply()
    }

    private fun loadSessions(): List<StudySessionRecord> {
        val raw = prefs.getString(KEY_SESSIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StudySessionRecord(
                    id = o.getString("id"),
                    subject = o.getString("subject"),
                    durationSeconds = o.getInt("durationSeconds"),
                    timestampMillis = o.getLong("timestampMillis"),
                    mode = runCatching { TimerMode.valueOf(o.getString("mode")) }
                        .getOrDefault(TimerMode.POMODORO),
                    completed = o.optBoolean("completed", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveSessions(list: List<StudySessionRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("subject", r.subject)
                put("durationSeconds", r.durationSeconds)
                put("timestampMillis", r.timestampMillis)
                put("mode", r.mode.name)
                put("completed", r.completed)
            })
        }
        prefs.edit().putString(KEY_SESSIONS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "regain_study_prefs"
        private const val KEY_THEME = "selected_theme"
        private const val KEY_STRICT_DEFAULT = "strict_default"
        private const val KEY_SOUND_TYPE = "sound_type"
        private const val KEY_SOUND_VOL = "sound_vol"
        private const val KEY_APP_RULES = "app_rules"
        private const val KEY_SHORT_FORM_CFG = "short_form_cfg"
        private const val KEY_WEB_BLOCK_ENABLED = "web_block_enabled"
        private const val KEY_BLOCKED_DOMAINS = "blocked_domains"
        private const val KEY_STRICT_ANTI_BYPASS = "strict_anti_bypass"
        private const val KEY_BLOCK_SPLIT_SCREEN = "block_split_screen"
        private const val KEY_SCHEDULES = "study_schedules"
        private const val KEY_SESSIONS = "study_sessions"
        private const val KEY_SUBJECTS = "study_subjects"
        private const val KEY_DAILY_GOAL_MIN = "daily_goal_minutes"
        private const val KEY_EXAM_NAME = "exam_name"
        private const val KEY_EXAM_DATE_EPOCH = "exam_date_epoch"
        private const val KEY_MOTIVATION_QUOTE = "motivation_quote"
        private const val KEY_BLOCKED_DATE = "blocked_date"
        private const val KEY_BLOCKED_COUNT = "blocked_count"

        val COMMON_DISTRACTION_PACKAGES = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.snapchat.android",
            "com.facebook.katana",
            "com.facebook.orca",
            "com.twitter.android",
            "com.reddit.frontpage",
            "com.netflix.mediaclient",
            "in.startv.hotstar",
            "com.amazon.avod.thirdpartyclient",
            "com.whatsapp",
            "org.telegram.messenger",
            "com.discord",
            "com.pubg.imobile",
            "com.dts.freefireth"
        )

        val DEFAULT_SUBJECTS = listOf(
            "Physics", "Chemistry", "Mathematics", "Biology", "Coding", "Revision", "Reading"
        )

        val DEFAULT_BLOCKED_DOMAINS = listOf(
            "instagram.com",
            "tiktok.com",
            "reddit.com",
            "x.com",
            "twitter.com",
            "facebook.com"
        )

        fun defaultAppRules(): Map<String, AppRule> = linkedMapOf(
            "com.instagram.android" to AppRule(
                packageName = "com.instagram.android",
                displayName = "Instagram",
                blockDuringFocus = true,
                alwaysBlock = false,
                dailyLimitMinutes = 30,
                mindfulPauseEnabled = true
            ),
            "com.google.android.youtube" to AppRule(
                packageName = "com.google.android.youtube",
                displayName = "YouTube",
                blockDuringFocus = false, // Allow YouTube lectures by default while Shorts are blocked!
                alwaysBlock = false,
                dailyLimitMinutes = 60,
                mindfulPauseEnabled = true
            ),
            "com.snapchat.android" to AppRule(
                packageName = "com.snapchat.android",
                displayName = "Snapchat",
                blockDuringFocus = true,
                alwaysBlock = false,
                dailyLimitMinutes = 20,
                mindfulPauseEnabled = true
            ),
            "com.facebook.katana" to AppRule(
                packageName = "com.facebook.katana",
                displayName = "Facebook",
                blockDuringFocus = true,
                alwaysBlock = false,
                dailyLimitMinutes = 20,
                mindfulPauseEnabled = true
            ),
            "com.twitter.android" to AppRule(
                packageName = "com.twitter.android",
                displayName = "X (Twitter)",
                blockDuringFocus = true,
                alwaysBlock = false,
                dailyLimitMinutes = 25,
                mindfulPauseEnabled = true
            ),
            "com.reddit.frontpage" to AppRule(
                packageName = "com.reddit.frontpage",
                displayName = "Reddit",
                blockDuringFocus = true,
                alwaysBlock = false,
                dailyLimitMinutes = 25,
                mindfulPauseEnabled = true
            )
        )

        fun defaultSchedules(): List<StudySchedule> {
            val weekdays = setOf(
                Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
                Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
            )
            val allDays = weekdays + Calendar.SUNDAY
            return listOf(
                StudySchedule(
                    id = "sched_morning",
                    title = "Morning Deep Study",
                    startHour = 6,
                    startMinute = 0,
                    endHour = 8,
                    endMinute = 30,
                    daysOfWeek = weekdays,
                    enabled = false,
                    strictMode = true
                ),
                StudySchedule(
                    id = "sched_evening",
                    title = "Evening Revision Block",
                    startHour = 17,
                    startMinute = 0,
                    endHour = 20,
                    endMinute = 0,
                    daysOfWeek = weekdays,
                    enabled = false,
                    strictMode = true
                ),
                StudySchedule(
                    id = "sched_sleep",
                    title = "Sleep Wind-Down Shield",
                    startHour = 22,
                    startMinute = 30,
                    endHour = 6,
                    endMinute = 0,
                    daysOfWeek = allDays,
                    enabled = false,
                    strictMode = false
                )
            )
        }

        @Volatile
        private var instance: FocusRepository? = null

        fun getInstance(context: Context): FocusRepository {
            return instance ?: synchronized(this) {
                instance ?: FocusRepository(context).also { instance = it }
            }
        }

        // --- Pure testable business logic helpers ---

        fun evaluateBlockRule(
            packageName: String,
            rule: AppRule?,
            focusActive: Boolean,
            strictSession: Boolean,
            activeSchedule: StudySchedule?,
            todayUsageMinutes: Int,
            hasTempPass: Boolean
        ): ActiveBlockDecision {
            if (rule == null) return ActiveBlockDecision(shouldBlock = false)

            if (rule.alwaysBlock) {
                return ActiveBlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.ALWAYS_BLOCKED,
                    targetLabel = rule.displayName,
                    detailMessage = "${rule.displayName} is on your Always Blocked list.",
                    allowMindfulPass = false
                )
            }

            if (focusActive && rule.blockDuringFocus) {
                if (strictSession || !hasTempPass) {
                    return ActiveBlockDecision(
                        shouldBlock = true,
                        reason = BlockReason.FOCUS_SESSION,
                        targetLabel = rule.displayName,
                        detailMessage = "${rule.displayName} is locked while your study session is running.",
                        allowMindfulPass = !strictSession && rule.mindfulPauseEnabled
                    )
                }
            }

            if (activeSchedule != null && rule.blockDuringFocus) {
                if (activeSchedule.strictMode || !hasTempPass) {
                    return ActiveBlockDecision(
                        shouldBlock = true,
                        reason = BlockReason.SCHEDULE_ACTIVE,
                        targetLabel = rule.displayName,
                        detailMessage = "${activeSchedule.title} schedule is active right now.",
                        allowMindfulPass = !activeSchedule.strictMode && rule.mindfulPauseEnabled
                    )
                }
            }

            if (rule.dailyLimitMinutes > 0 && todayUsageMinutes >= rule.dailyLimitMinutes) {
                if (!hasTempPass) {
                    return ActiveBlockDecision(
                        shouldBlock = true,
                        reason = BlockReason.DAILY_LIMIT_REACHED,
                        targetLabel = rule.displayName,
                        detailMessage = "Daily ${rule.dailyLimitMinutes}m limit reached for ${rule.displayName} (${todayUsageMinutes}m used today).",
                        allowMindfulPass = rule.mindfulPauseEnabled
                    )
                }
            }

            return ActiveBlockDecision(shouldBlock = false)
        }

        fun findActiveSchedule(
            schedules: List<StudySchedule>,
            nowMillis: Long,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): StudySchedule? {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val todayDay = cal.get(Calendar.DAY_OF_WEEK)
            val yesterdayCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -1)
            }
            val yesterdayDay = yesterdayCal.get(Calendar.DAY_OF_WEEK)
            val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

            return schedules.firstOrNull { schedule ->
                if (!schedule.enabled) return@firstOrNull false
                val startMin = schedule.startHour * 60 + schedule.startMinute
                val endMin = schedule.endHour * 60 + schedule.endMinute
                if (startMin < endMin) {
                    todayDay in schedule.daysOfWeek && nowMinutes in startMin until endMin
                } else {
                    // Overnight schedule (e.g. 22:30 -> 06:00)
                    (todayDay in schedule.daysOfWeek && nowMinutes >= startMin) ||
                        (yesterdayDay in schedule.daysOfWeek && nowMinutes < endMin)
                }
            }
        }

        fun computeTodayFocusMinutes(
            sessions: List<StudySessionRecord>,
            today: LocalDate = LocalDate.now(),
            zoneId: ZoneId = ZoneId.systemDefault()
        ): Int {
            val totalSec = sessions
                .filter {
                    Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate() == today
                }
                .sumOf { it.durationSeconds }
            return totalSec / 60
        }

        fun computeWeeklyFocusMinutes(
            sessions: List<StudySessionRecord>,
            today: LocalDate = LocalDate.now(),
            zoneId: ZoneId = ZoneId.systemDefault()
        ): List<Pair<LocalDate, Int>> {
            val byDate = sessions.groupBy {
                Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate()
            }
            return (6 downTo 0).map { offset ->
                val date = today.minusDays(offset.toLong())
                val mins = (byDate[date]?.sumOf { it.durationSeconds } ?: 0) / 60
                date to mins
            }
        }

        fun computeStreakDays(
            sessions: List<StudySessionRecord>,
            today: LocalDate = LocalDate.now(),
            zoneId: ZoneId = ZoneId.systemDefault()
        ): Int {
            val activeDates = sessions
                .filter { it.durationSeconds >= 60 }
                .map { Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate() }
                .toSet()
            if (activeDates.isEmpty()) return 0

            var cursor = if (today in activeDates) today else today.minusDays(1)
            if (cursor !in activeDates) return 0

            var streak = 0
            while (cursor in activeDates) {
                streak++
                cursor = cursor.minus(1, ChronoUnit.DAYS)
            }
            return streak
        }

        fun computeFocusScore(
            todayFocusMinutes: Int,
            dailyGoalMinutes: Int,
            distractionMinutesToday: Int,
            blockedCountToday: Int
        ): Int {
            val goalRatio = (todayFocusMinutes.toFloat() / dailyGoalMinutes.coerceAtLeast(30)).coerceIn(0f, 1f)
            val baseScore = (goalRatio * 65f).toInt()
            val shieldBonus = (blockedCountToday * 4).coerceAtMost(20)
            val distractionPenalty = (distractionMinutesToday / 10).coerceAtMost(25)
            return (15 + baseScore + shieldBonus - distractionPenalty).coerceIn(0, 100)
        }
    }
}
