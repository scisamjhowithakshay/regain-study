package com.regainstudy.focus.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.regainstudy.focus.MainActivity
import com.regainstudy.focus.R
import com.regainstudy.focus.ReGainApplication
import com.regainstudy.focus.audio.AmbientSoundEngine
import com.regainstudy.focus.data.AmbientSoundType
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.data.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private lateinit var repository: FocusRepository
    private val soundEngine = AmbientSoundEngine()

    override fun onCreate() {
        super.onCreate()
        repository = FocusRepository.getInstance(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val modeName = intent.getStringExtra(EXTRA_MODE) ?: TimerMode.POMODORO.name
                val mode = runCatching { TimerMode.valueOf(modeName) }.getOrDefault(TimerMode.POMODORO)
                val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Study"
                val targetSec = intent.getIntExtra(EXTRA_TARGET_SECONDS, 25 * 60)
                val strict = intent.getBooleanExtra(EXTRA_STRICT_MODE, false)
                val breakMin = intent.getIntExtra(EXTRA_BREAK_MINUTES, 5)
                val rounds = intent.getIntExtra(EXTRA_ROUNDS, 4)

                repository.updateTimerState { current ->
                    current.copy(
                        isRunning = true,
                        isPaused = false,
                        isBreakPhase = false,
                        mode = mode,
                        subject = subject,
                        targetSeconds = targetSec,
                        remainingSeconds = if (mode == TimerMode.STOPWATCH) 0 else targetSec,
                        elapsedSeconds = 0,
                        strictMode = strict,
                        pomodoroBreakMinutes = breakMin,
                        currentRound = 1,
                        totalRounds = rounds,
                        sessionStartWallMillis = System.currentTimeMillis()
                    )
                }

                startForegroundWithNotification()
                applyAmbientSound()
                startTicker()
            }

            ACTION_PAUSE -> {
                val state = repository.timerState.value
                if (state.isRunning && !(state.strictMode && !state.isBreakPhase)) {
                    repository.updateTimerState { it.copy(isPaused = true) }
                    soundEngine.stop()
                    updateNotification()
                }
            }

            ACTION_RESUME -> {
                val state = repository.timerState.value
                if (state.isRunning && state.isPaused) {
                    repository.updateTimerState { it.copy(isPaused = false) }
                    applyAmbientSound()
                    updateNotification()
                }
            }

            ACTION_STOP -> {
                val state = repository.timerState.value
                if (state.strictMode && state.isRunning && !state.isBreakPhase) {
                    // Strict mode prevents early exit during active focus phase
                    updateNotification()
                } else {
                    finishAndStopService(completed = false)
                }
            }

            ACTION_SKIP_BREAK -> {
                val state = repository.timerState.value
                if (state.isRunning && state.isBreakPhase) {
                    val nextRound = (state.currentRound + 1).coerceAtMost(state.totalRounds)
                    repository.updateTimerState {
                        it.copy(
                            isBreakPhase = false,
                            currentRound = nextRound,
                            remainingSeconds = it.targetSeconds,
                            elapsedSeconds = 0
                        )
                    }
                    applyAmbientSound()
                    updateNotification()
                }
            }

            ACTION_UPDATE_SOUND -> {
                val soundName = intent.getStringExtra(EXTRA_SOUND_TYPE) ?: AmbientSoundType.NONE.name
                val sound = runCatching { AmbientSoundType.valueOf(soundName) }.getOrDefault(AmbientSoundType.NONE)
                val vol = intent.getFloatExtra(EXTRA_SOUND_VOL, repository.timerState.value.soundVolume)
                repository.setPreferredSound(sound, vol)
                if (repository.timerState.value.isRunning && !repository.timerState.value.isPaused && !repository.timerState.value.isBreakPhase) {
                    soundEngine.setSound(sound, vol)
                } else if (sound == AmbientSoundType.NONE) {
                    soundEngine.stop()
                }
            }
        }
        return START_STICKY
    }

    private fun applyAmbientSound() {
        val state = repository.timerState.value
        if (state.isRunning && !state.isPaused && !state.isBreakPhase && state.soundType != AmbientSoundType.NONE) {
            soundEngine.setSound(state.soundType, state.soundVolume)
        } else {
            soundEngine.stop()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val ts = repository.timerState.value
                if (!ts.isRunning) break
                if (ts.isPaused) continue

                if (ts.mode == TimerMode.STOPWATCH) {
                    repository.updateTimerState {
                        it.copy(elapsedSeconds = it.elapsedSeconds + 1)
                    }
                } else {
                    val nextRemaining = ts.remainingSeconds - 1
                    if (nextRemaining > 0) {
                        repository.updateTimerState {
                            it.copy(
                                remainingSeconds = nextRemaining,
                                elapsedSeconds = if (it.isBreakPhase) it.elapsedSeconds else it.elapsedSeconds + 1
                            )
                        }
                    } else {
                        // Phase finished!
                        notifyPhaseComplete()
                        if (ts.mode == TimerMode.POMODORO) {
                            if (!ts.isBreakPhase) {
                                // Record finished focus round
                                repository.recordStudySession(
                                    subject = ts.subject,
                                    durationSeconds = ts.targetSeconds,
                                    mode = ts.mode,
                                    completed = true
                                )
                                if (ts.currentRound < ts.totalRounds) {
                                    // Transition to break phase
                                    soundEngine.stop()
                                    val breakSec = ts.pomodoroBreakMinutes * 60
                                    repository.updateTimerState {
                                        it.copy(
                                            isBreakPhase = true,
                                            remainingSeconds = breakSec,
                                            elapsedSeconds = 0
                                        )
                                    }
                                } else {
                                    // All rounds completed!
                                    finishAndStopService(completed = true)
                                    break
                                }
                            } else {
                                // Break ended -> start next Pomodoro focus round
                                val nextRound = ts.currentRound + 1
                                repository.updateTimerState {
                                    it.copy(
                                        isBreakPhase = false,
                                        currentRound = nextRound,
                                        remainingSeconds = it.targetSeconds,
                                        elapsedSeconds = 0
                                    )
                                }
                                applyAmbientSound()
                            }
                        } else {
                            // Deep Focus finished!
                            repository.recordStudySession(
                                subject = ts.subject,
                                durationSeconds = ts.targetSeconds,
                                mode = ts.mode,
                                completed = true
                            )
                            finishAndStopService(completed = true)
                            break
                        }
                    }
                }
                updateNotification()
            }
        }
    }

    private fun finishAndStopService(completed: Boolean) {
        tickerJob?.cancel()
        soundEngine.stop()
        val state = repository.timerState.value
        if (!completed && !state.isBreakPhase && state.elapsedSeconds >= 15) {
            repository.recordStudySession(
                subject = state.subject,
                durationSeconds = state.elapsedSeconds,
                mode = state.mode,
                completed = false
            )
        }
        repository.updateTimerState { current ->
            current.copy(
                isRunning = false,
                isPaused = false,
                isBreakPhase = false,
                remainingSeconds = current.targetSeconds,
                elapsedSeconds = 0,
                currentRound = 1
            )
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notifyPhaseComplete() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(applicationContext, uri)?.play()
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 260), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 260), -1))
            }
        }

        val state = repository.timerState.value
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val title = if (state.isBreakPhase) "Break Over — Back to Focus!" else "Study Round Complete!"
        val text = if (state.isBreakPhase) {
            "Starting round ${state.currentRound + 1} for ${state.subject}"
        } else {
            "Great work on ${state.subject}! Keep your streak growing."
        }
        val openIntent = PendingIntent.getActivity(
            this,
            99,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alert = NotificationCompat.Builder(this, ReGainApplication.CHANNEL_FOCUS_ALERTS)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(NOTIF_ID_COMPLETE, alert)
    }

    private fun startForegroundWithNotification() {
        val notification = buildTimerNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID_TIMER,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID_TIMER, notification)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_TIMER, buildTimerNotification())
    }

    private fun buildTimerNotification(): Notification {
        val ts = repository.timerState.value
        val timeText = if (ts.mode == TimerMode.STOPWATCH) {
            formatTime(ts.elapsedSeconds)
        } else {
            formatTime(ts.remainingSeconds)
        }

        val phaseLabel = when {
            ts.isBreakPhase -> "Break Time"
            ts.mode == TimerMode.POMODORO -> "${ts.subject} • Round ${ts.currentRound}/${ts.totalRounds}"
            else -> ts.subject
        }

        val lockTag = if (ts.strictMode && !ts.isBreakPhase) " • 🔒 Strict Lock" else ""
        val statusTag = if (ts.isPaused) " (Paused)" else ""

        val contentIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, ReGainApplication.CHANNEL_FOCUS_TIMER)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("$timeText$statusTag • ReGain Focus")
            .setContentText("$phaseLabel$lockTag")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)

        if (!(ts.strictMode && !ts.isBreakPhase)) {
            val toggleAction = if (ts.isPaused) ACTION_RESUME else ACTION_PAUSE
            val toggleLabel = if (ts.isPaused) "Resume" else "Pause"
            val togglePi = PendingIntent.getService(
                this,
                2,
                Intent(this, FocusTimerService::class.java).setAction(toggleAction),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val stopPi = PendingIntent.getService(
                this,
                3,
                Intent(this, FocusTimerService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, toggleLabel, togglePi)
            builder.addAction(0, "End", stopPi)
        }

        return builder.build()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        soundEngine.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.regainstudy.focus.action.START"
        const val ACTION_PAUSE = "com.regainstudy.focus.action.PAUSE"
        const val ACTION_RESUME = "com.regainstudy.focus.action.RESUME"
        const val ACTION_STOP = "com.regainstudy.focus.action.STOP"
        const val ACTION_SKIP_BREAK = "com.regainstudy.focus.action.SKIP_BREAK"
        const val ACTION_UPDATE_SOUND = "com.regainstudy.focus.action.UPDATE_SOUND"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_TARGET_SECONDS = "extra_target_seconds"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
        const val EXTRA_BREAK_MINUTES = "extra_break_minutes"
        const val EXTRA_ROUNDS = "extra_rounds"
        const val EXTRA_SOUND_TYPE = "extra_sound_type"
        const val EXTRA_SOUND_VOL = "extra_sound_vol"

        private const val NOTIF_ID_TIMER = 1001
        private const val NOTIF_ID_COMPLETE = 1002

        fun formatTime(totalSeconds: Int): String {
            val safe = totalSeconds.coerceAtLeast(0)
            val hrs = safe / 3600
            val mins = (safe % 3600) / 60
            val secs = safe % 60
            return if (hrs > 0) {
                String.format("%02d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format("%02d:%02d", mins, secs)
            }
        }

        fun startSession(
            context: Context,
            mode: TimerMode,
            subject: String,
            targetMinutes: Int,
            strictMode: Boolean,
            breakMinutes: Int = 5,
            rounds: Int = 4
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.name)
                putExtra(EXTRA_SUBJECT, subject)
                putExtra(EXTRA_TARGET_SECONDS, (targetMinutes * 60).coerceAtLeast(60))
                putExtra(EXTRA_STRICT_MODE, strictMode)
                putExtra(EXTRA_BREAK_MINUTES, breakMinutes)
                putExtra(EXTRA_ROUNDS, rounds)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, FocusTimerService::class.java).setAction(action)
            context.startService(intent)
        }

        fun updateAmbientSound(context: Context, soundType: AmbientSoundType, volume: Float) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_UPDATE_SOUND
                putExtra(EXTRA_SOUND_TYPE, soundType.name)
                putExtra(EXTRA_SOUND_VOL, volume)
            }
            context.startService(intent)
        }
    }
}
