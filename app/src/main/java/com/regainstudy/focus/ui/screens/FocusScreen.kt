package com.regainstudy.focus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regainstudy.focus.data.AmbientSoundType
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.data.TimerMode
import com.regainstudy.focus.service.FocusTimerService
import com.regainstudy.focus.theme.LocalReGainPalette
import com.regainstudy.focus.ui.MainViewModel
import com.regainstudy.focus.ui.components.FocusMascot
import com.regainstudy.focus.ui.components.MascotMood
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusScreen(
    viewModel: MainViewModel,
    onOpenBlockerTab: () -> Unit,
    onOpenThemesTab: () -> Unit
) {
    val palette = LocalReGainPalette.current
    val repo = viewModel.repository
    val timerState by repo.timerState.collectAsState()
    val subjects by repo.subjects.collectAsState()
    val sessions by repo.sessions.collectAsState()
    val blockedToday by repo.blockedCountToday.collectAsState()
    val examName by repo.examName.collectAsState()
    val dailyGoal by repo.dailyGoalMinutes.collectAsState()
    val permHealth by viewModel.permissionHealth.collectAsState()

    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var newSubjectText by remember { mutableStateOf("") }

    val streakDays = remember(sessions) { FocusRepository.computeStreakDays(sessions) }
    val todayFocusMinutes = remember(sessions) { FocusRepository.computeTodayFocusMinutes(sessions) }
    val daysToExam = repo.daysUntilExam()

    val mascotMood = when {
        timerState.isBreakPhase -> MascotMood.RESTING
        timerState.isRunning && !timerState.isPaused -> MascotMood.STUDYING
        else -> MascotMood.CHEERING
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header with Streak, Exam Pill, and Quick Theme Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ReGain Study",
                        color = palette.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$examName in ${daysToExam}d • Goal ${todayFocusMinutes}/${dailyGoal}m",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = palette.surfaceElevated,
                        shape = CircleShape,
                        modifier = Modifier.border(1.dp, palette.surfaceBorder, CircleShape)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = palette.accentWarm,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${streakDays}d",
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenThemesTab,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.surfaceBorder, CircleShape)
                    ) {
                        Icon(
                            Icons.Rounded.Palette,
                            contentDescription = "Themes",
                            tint = palette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Mode Switcher Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TimerMode.entries.forEach { mode ->
                    val selected = timerState.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.primary else Color.Transparent)
                            .clickable(enabled = !timerState.isRunning) {
                                viewModel.selectTimerMode(mode)
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) palette.onPrimary else palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Glowing Circular Timer Ring + Animated Lumi Mascot
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(28.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val progressFraction = when {
                        timerState.mode == TimerMode.STOPWATCH -> {
                            ((timerState.elapsedSeconds % 3600) / 3600f)
                        }
                        timerState.isBreakPhase -> {
                            val total = (timerState.pomodoroBreakMinutes * 60).coerceAtLeast(1)
                            timerState.remainingSeconds.toFloat() / total
                        }
                        else -> {
                            val total = timerState.targetSeconds.coerceAtLeast(1)
                            timerState.remainingSeconds.toFloat() / total
                        }
                    }.coerceIn(0f, 1f)

                    val animatedProgress by animateFloatAsState(
                        targetValue = progressFraction,
                        animationSpec = tween(450),
                        label = "timer_arc"
                    )

                    val pulseTransition = rememberInfiniteTransition(label = "ring_pulse")
                    val pulseScale by pulseTransition.animateFloat(
                        initialValue = 0.08f,
                        targetValue = 0.24f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1800, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "halo"
                    )

                    Box(
                        modifier = Modifier.size(236.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 14.dp.toPx()
                            val diameter = size.minDimension - strokeWidth * 2
                            val topLeft = Offset(
                                (size.width - diameter) / 2f,
                                (size.height - diameter) / 2f
                            )

                            if (timerState.isRunning && !timerState.isPaused) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            palette.primary.copy(alpha = pulseScale),
                                            Color.Transparent
                                        )
                                    ),
                                    radius = size.minDimension * 0.52f
                                )
                            }

                            drawArc(
                                color = palette.ringTrack,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(diameter, diameter),
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )

                            val sweep = animatedProgress * 360f
                            if (sweep > 0.5f) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(palette.ringStart, palette.ringEnd, palette.ringStart)
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(diameter, diameter),
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )

                                // Glowing tip dot
                                val angleRad = Math.toRadians((-90.0 + sweep))
                                val r = diameter / 2f
                                val dotX = center.x + (r * cos(angleRad)).toFloat()
                                val dotY = center.y + (r * sin(angleRad)).toFloat()
                                drawCircle(
                                    color = palette.accentWarm,
                                    radius = strokeWidth * 0.45f,
                                    center = Offset(dotX, dotY)
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FocusMascot(mood = mascotMood, size = 66.dp)

                            val displaySeconds = if (timerState.mode == TimerMode.STOPWATCH) {
                                timerState.elapsedSeconds
                            } else {
                                timerState.remainingSeconds
                            }
                            Text(
                                text = FocusTimerService.formatTime(displaySeconds),
                                color = palette.textPrimary,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1).sp
                            )

                            val subLabel = when {
                                timerState.isBreakPhase -> "Recharge Break"
                                timerState.mode == TimerMode.POMODORO ->
                                    "${timerState.subject} • Round ${timerState.currentRound}/${timerState.totalRounds}"
                                else -> timerState.subject
                            }
                            Text(
                                text = subLabel,
                                color = palette.primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Duration Presets (when idle and not stopwatch)
                    AnimatedVisibility(visible = !timerState.isRunning && timerState.mode != TimerMode.STOPWATCH) {
                        val presets = if (timerState.mode == TimerMode.POMODORO) {
                            listOf(15, 25, 45, 50, 60)
                        } else {
                            listOf(20, 30, 45, 60, 90, 120)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { mins ->
                                val active = timerState.targetSeconds / 60 == mins
                                FilterChip(
                                    selected = active,
                                    onClick = { viewModel.setTargetMinutes(mins) },
                                    label = { Text("${mins}m", fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primaryContainer,
                                        selectedLabelColor = palette.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }

                    // Action Buttons
                    if (!timerState.isRunning) {
                        Button(
                            onClick = { viewModel.startTimer() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (timerState.strictMode) "Start Strict Focus" else "Start Focus Session",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (timerState.isBreakPhase) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.skipBreak() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Skip Break", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.stopTimer() },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(50.dp)
                            ) {
                                Text("Finish", color = palette.textSecondary)
                            }
                        }
                    } else if (timerState.strictMode) {
                        Surface(
                            color = palette.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = palette.accentWarm,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Strict Mode Locked — Cannot exit until timer completes",
                                    color = palette.onPrimaryContainer,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.pauseOrResumeTimer() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Icon(
                                    if (timerState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (timerState.isPaused) "Resume" else "Pause",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.stopTimer() },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(50.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Stop,
                                    contentDescription = null,
                                    tint = palette.danger
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("End", color = palette.danger, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Subject Tags Row
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Study Subject",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        subjects.forEach { subj ->
                            val selected = timerState.subject == subj
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setSubject(subj) },
                                enabled = !timerState.isRunning,
                                label = { Text(subj) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryContainer,
                                    selectedLabelColor = palette.onPrimaryContainer
                                )
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showAddSubjectDialog = true },
                            enabled = !timerState.isRunning,
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Add") }
                        )
                    }
                }
            }
        }

        // Strict Mode Toggle Card
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.accentWarm
                            )
                        }
                        Column {
                            Text(
                                text = "Strict Mode",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "No quitting early, no mindful passes, and prevents disabling blocker until timer ends",
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = timerState.strictMode,
                        enabled = !timerState.isRunning,
                        onCheckedChange = { viewModel.setStrictMode(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onPrimary,
                            checkedTrackColor = palette.primary
                        )
                    )
                }
            }
        }

        // Ambient Focus Sound Card
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Ambient Focus Soundscapes",
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AmbientSoundType.entries.forEach { sound ->
                            val selected = timerState.soundType == sound
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateSound(sound, timerState.soundVolume) },
                                label = { Text("${sound.emoji} ${sound.label}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryContainer,
                                    selectedLabelColor = palette.onPrimaryContainer
                                )
                            )
                        }
                    }

                    if (timerState.soundType != AmbientSoundType.NONE) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Vol", color = palette.textSecondary, fontSize = 12.sp)
                            Slider(
                                value = timerState.soundVolume,
                                onValueChange = { vol -> viewModel.updateSound(timerState.soundType, vol) },
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.primary,
                                    activeTrackColor = palette.primary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Distraction Blocker Quick Health Card
        item {
            val active = permHealth.accessibilityEnabled
            Surface(
                color = if (active) palette.surface else palette.surfaceElevated,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (active) palette.primary.copy(alpha = 0.5f) else palette.accentWarm.copy(alpha = 0.65f),
                        RoundedCornerShape(20.dp)
                    )
                    .clickable { onOpenBlockerTab() }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            if (active) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (active) palette.primary else palette.accentWarm,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = if (active) "Distraction Shield Active" else "Enable App & Reels Blocker",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (active) {
                                    "$blockedToday distractions stopped today • Tap to manage apps"
                                } else {
                                    "Turn on Focus Guard permission to block Instagram, YouTube Shorts & sites"
                                },
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Icon(
                        Icons.Rounded.Security,
                        contentDescription = null,
                        tint = palette.textSecondary
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showAddSubjectDialog = false },
            title = { Text("Add Study Subject") },
            text = {
                OutlinedTextField(
                    value = newSubjectText,
                    onValueChange = { newSubjectText = it },
                    label = { Text("e.g. Organic Chemistry, Polity") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newSubjectText.isNotBlank()) {
                            repo.addSubject(newSubjectText)
                            viewModel.setSubject(newSubjectText.trim())
                        }
                        newSubjectText = ""
                        showAddSubjectDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSubjectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
