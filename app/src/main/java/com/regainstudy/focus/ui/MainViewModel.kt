package com.regainstudy.focus.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.regainstudy.focus.data.AmbientSoundType
import com.regainstudy.focus.data.AppRule
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.data.InstalledAppInfo
import com.regainstudy.focus.data.PermissionHealth
import com.regainstudy.focus.data.StudySchedule
import com.regainstudy.focus.data.TimerMode
import com.regainstudy.focus.service.FocusTimerService
import com.regainstudy.focus.theme.StudyThemeId
import com.regainstudy.focus.util.PermissionUtils
import com.regainstudy.focus.util.UsageStatsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val repository: FocusRepository = FocusRepository.getInstance(application)

    private val _permissionHealth = MutableStateFlow(PermissionHealth())
    val permissionHealth: StateFlow<PermissionHealth> = _permissionHealth.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _usageMap = MutableStateFlow<Map<String, Int>>(emptyMap())
    val usageMap: StateFlow<Map<String, Int>> = _usageMap.asStateFlow()

    private val _appsLoading = MutableStateFlow(false)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    init {
        refreshPermissionsAndUsage()
    }

    fun refreshPermissionsAndUsage() {
        val ctx = getApplication<Application>()
        _permissionHealth.value = PermissionUtils.getPermissionHealth(ctx)

        viewModelScope.launch {
            if (_installedApps.value.isEmpty()) {
                _appsLoading.value = true
            }
            val (usage, apps) = withContext(Dispatchers.IO) {
                val u = UsageStatsHelper.getTodayUsageMinutesMap(ctx)
                repository.updateUsageCache(u)
                val list = UsageStatsHelper.loadLaunchableApps(ctx, u)
                u to list
            }
            _usageMap.value = usage
            _installedApps.value = apps
            _appsLoading.value = false
        }
    }

    fun selectTheme(themeId: StudyThemeId) {
        repository.setTheme(themeId)
    }

    fun selectTimerMode(mode: TimerMode) {
        val state = repository.timerState.value
        if (state.isRunning) return
        val defaultMin = when (mode) {
            TimerMode.POMODORO -> 25
            TimerMode.DEEP_FOCUS -> 50
            TimerMode.STOPWATCH -> 0
        }
        repository.updateTimerState {
            it.copy(
                mode = mode,
                targetSeconds = defaultMin * 60,
                remainingSeconds = defaultMin * 60,
                elapsedSeconds = 0
            )
        }
    }

    fun setTargetMinutes(minutes: Int) {
        val state = repository.timerState.value
        if (state.isRunning) return
        val sec = minutes * 60
        repository.updateTimerState {
            it.copy(targetSeconds = sec, remainingSeconds = sec)
        }
    }

    fun setSubject(subject: String) {
        val state = repository.timerState.value
        if (state.isRunning) return
        repository.updateTimerState { it.copy(subject = subject) }
    }

    fun setStrictMode(enabled: Boolean) {
        if (repository.timerState.value.isRunning) return
        repository.setStrictModeDefault(enabled)
    }

    fun startTimer() {
        val ctx = getApplication<Application>()
        val ts = repository.timerState.value
        val mins = if (ts.mode == TimerMode.STOPWATCH) 1 else (ts.targetSeconds / 60).coerceAtLeast(1)
        FocusTimerService.startSession(
            context = ctx,
            mode = ts.mode,
            subject = ts.subject,
            targetMinutes = mins,
            strictMode = ts.strictMode,
            breakMinutes = ts.pomodoroBreakMinutes,
            rounds = ts.totalRounds
        )
    }

    fun pauseOrResumeTimer() {
        val ctx = getApplication<Application>()
        val ts = repository.timerState.value
        if (!ts.isRunning) return
        if (ts.strictMode && !ts.isBreakPhase) return
        val action = if (ts.isPaused) FocusTimerService.ACTION_RESUME else FocusTimerService.ACTION_PAUSE
        FocusTimerService.sendAction(ctx, action)
    }

    fun stopTimer() {
        val ctx = getApplication<Application>()
        val ts = repository.timerState.value
        if (ts.strictMode && ts.isRunning && !ts.isBreakPhase) return
        FocusTimerService.sendAction(ctx, FocusTimerService.ACTION_STOP)
    }

    fun skipBreak() {
        FocusTimerService.sendAction(getApplication(), FocusTimerService.ACTION_SKIP_BREAK)
    }

    fun updateSound(soundType: AmbientSoundType, volume: Float) {
        FocusTimerService.updateAmbientSound(getApplication(), soundType, volume)
    }

    fun toggleFocusBlockForApp(app: InstalledAppInfo, enabled: Boolean) {
        val existing = repository.appRules.value[app.packageName]
        val next = (existing ?: AppRule(packageName = app.packageName, displayName = app.label))
            .copy(displayName = app.label, blockDuringFocus = enabled)
        repository.upsertAppRule(next)
    }

    fun toggleAlwaysBlockForApp(app: InstalledAppInfo, enabled: Boolean) {
        val existing = repository.appRules.value[app.packageName]
        val next = (existing ?: AppRule(packageName = app.packageName, displayName = app.label))
            .copy(displayName = app.label, alwaysBlock = enabled)
        repository.upsertAppRule(next)
    }

    fun setDailyLimitForApp(app: InstalledAppInfo, limitMinutes: Int) {
        val existing = repository.appRules.value[app.packageName]
        val next = (existing ?: AppRule(packageName = app.packageName, displayName = app.label))
            .copy(displayName = app.label, dailyLimitMinutes = limitMinutes)
        repository.upsertAppRule(next)
    }

    fun toggleMindfulPauseForApp(app: InstalledAppInfo, enabled: Boolean) {
        val existing = repository.appRules.value[app.packageName]
        val next = (existing ?: AppRule(packageName = app.packageName, displayName = app.label))
            .copy(displayName = app.label, mindfulPauseEnabled = enabled)
        repository.upsertAppRule(next)
    }

    fun addSchedule(schedule: StudySchedule) {
        repository.addSchedule(schedule)
    }
}
