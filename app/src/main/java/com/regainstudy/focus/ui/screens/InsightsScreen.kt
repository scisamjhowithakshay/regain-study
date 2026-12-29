package com.regainstudy.focus.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.data.StudySchedule
import com.regainstudy.focus.theme.LocalReGainPalette
import com.regainstudy.focus.ui.MainViewModel
import com.regainstudy.focus.util.PermissionUtils
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale
import java.util.UUID

@Composable
fun InsightsScreen(viewModel: MainViewModel) {
    val palette = LocalReGainPalette.current
    val context = LocalContext.current
    val repo = viewModel.repository

    val sessions by repo.sessions.collectAsState()
    val dailyGoal by repo.dailyGoalMinutes.collectAsState()
    val blockedToday by repo.blockedCountToday.collectAsState()
    val schedules by repo.schedules.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val permHealth by viewModel.permissionHealth.collectAsState()

    var showNewScheduleDialog by remember { mutableStateOf(false) }

    val todayFocusMin = remember(sessions) { FocusRepository.computeTodayFocusMinutes(sessions) }
    val streakDays = remember(sessions) { FocusRepository.computeStreakDays(sessions) }
    val weeklyData = remember(sessions) { FocusRepository.computeWeeklyFocusMinutes(sessions) }

    val topDistractions = remember(installedApps) {
        installedApps.filter { it.todayMinutes > 0 && it.isSuggestedDistraction }
            .sortedByDescending { it.todayMinutes }
            .take(5)
    }
    val distractionMinutesToday = remember(topDistractions) {
        topDistractions.sumOf { it.todayMinutes }
    }
    val focusScore = remember(todayFocusMin, dailyGoal, distractionMinutesToday, blockedToday) {
        FocusRepository.computeFocusScore(
            todayFocusMinutes = todayFocusMin,
            dailyGoalMinutes = dailyGoal,
            distractionMinutesToday = distractionMinutesToday,
            blockedCountToday = blockedToday
        )
    }

    val subjectBreakdown = remember(sessions) {
        sessions.groupBy { it.subject }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } / 60 }
            .entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .take(6)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Insights & Schedules",
                    color = palette.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Daily study progress, screen time control & automatic focus blocks",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Focus Today",
                    value = formatMinutesCompact(todayFocusMin),
                    sub = "Goal ${formatMinutesCompact(dailyGoal)}",
                    accentColor = palette.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Focus Score",
                    value = "$focusScore/100",
                    sub = "Streak ${streakDays}d",
                    accentColor = palette.accentWarm,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Shielded",
                    value = "$blockedToday",
                    sub = "Blocked today",
                    accentColor = palette.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Weekly Focus Chart
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val weeklyTotal = weeklyData.sumOf { it.second }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Last 7 Days Focus",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${formatMinutesCompact(weeklyTotal)} total",
                            color = palette.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val maxVal = (weeklyData.maxOfOrNull { it.second } ?: 60).coerceAtLeast(30)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    ) {
                        val barCount = weeklyData.size.coerceAtLeast(1)
                        val slotWidth = size.width / barCount
                        val barWidth = (slotWidth * 0.46f).coerceAtMost(32.dp.toPx())
                        val maxHeight = size.height - 10.dp.toPx()

                        weeklyData.forEachIndexed { index, (_, mins) ->
                            val ratio = (mins.toFloat() / maxVal).coerceIn(0f, 1f)
                            val barH = (maxHeight * ratio).coerceAtLeast(6.dp.toPx())
                            val x = index * slotWidth + (slotWidth - barWidth) / 2f
                            val y = size.height - barH

                            drawRoundRect(
                                color = palette.ringTrack,
                                topLeft = Offset(x, 6.dp.toPx()),
                                size = Size(barWidth, size.height - 6.dp.toPx()),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(palette.ringEnd, palette.ringStart)
                                ),
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        weeklyData.forEach { (date, mins) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${mins}m",
                                    color = palette.textPrimary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subject Distribution
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Subject Focus Breakdown",
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (subjectBreakdown.isEmpty()) {
                        Text(
                            text = "Complete your first focus session to see subject analytics here.",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                    } else {
                        val topMins = subjectBreakdown.first().value.coerceAtLeast(1)
                        subjectBreakdown.forEach { (subj, mins) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(subj, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(formatMinutesCompact(mins), color = palette.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                LinearProgressIndicator(
                                    progress = { (mins.toFloat() / topMins).coerceIn(0.05f, 1f) },
                                    color = palette.primary,
                                    trackColor = palette.ringTrack,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real App Usage Insights
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Top Distraction Screen Time Today",
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!permHealth.usageAccessGranted) {
                        Text(
                            text = "Grant Usage Access to monitor how much time goes into Instagram, YouTube, and games.",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = { PermissionUtils.openUsageAccessSettings(context) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Grant Usage Access")
                        }
                    } else if (topDistractions.isEmpty()) {
                        Text(
                            text = "Zero distraction time detected today! Keep crushing your goals.",
                            color = palette.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        val maxAppMin = topDistractions.first().todayMinutes.coerceAtLeast(1)
                        topDistractions.forEach { app ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(app.label, color = palette.textPrimary, fontSize = 13.sp)
                                    Text("${app.todayMinutes}m", color = palette.accentWarm, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { (app.todayMinutes.toFloat() / maxAppMin).coerceIn(0.06f, 1f) },
                                    color = palette.accentWarm,
                                    trackColor = palette.ringTrack,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Repeating Study Schedules
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = palette.primary)
                            Text(
                                text = "Study Schedules",
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showNewScheduleDialog = true },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Add") }
                        )
                    }

                    schedules.forEach { sched ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surfaceElevated)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sched.title,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = String.format(
                                        "%02d:%02d – %02d:%02d • %s",
                                        sched.startHour, sched.startMinute,
                                        sched.endHour, sched.endMinute,
                                        if (sched.strictMode) "Strict" else "Mindful"
                                    ),
                                    color = palette.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = sched.enabled,
                                    onCheckedChange = { repo.toggleSchedule(sched.id, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onPrimary,
                                        checkedTrackColor = palette.primary
                                    )
                                )
                                IconButton(onClick = { repo.deleteSchedule(sched.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete schedule",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showNewScheduleDialog) {
        NewScheduleDialog(
            onDismiss = { showNewScheduleDialog = false },
            onSave = { schedule ->
                viewModel.addSchedule(schedule)
                showNewScheduleDialog = false
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalReGainPalette.current
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.border(1.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(value, color = accentColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = palette.textSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun NewScheduleDialog(
    onDismiss: () -> Unit,
    onSave: (StudySchedule) -> Unit
) {
    var title by remember { mutableStateOf("Afternoon Focus Block") }
    var startHour by remember { mutableIntStateOf(14) }
    var endHour by remember { mutableIntStateOf(16) }
    var strict by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Study Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Schedule Name") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Start: ${String.format("%02d:00", startHour)}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { startHour = (startHour + 23) % 24 }) { Text("-1h") }
                        TextButton(onClick = { startHour = (startHour + 1) % 24 }) { Text("+1h") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("End: ${String.format("%02d:00", endHour)}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { endHour = (endHour + 23) % 24 }) { Text("-1h") }
                        TextButton(onClick = { endHour = (endHour + 1) % 24 }) { Text("+1h") }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { strict = !strict },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Strict Mode during schedule")
                    Switch(checked = strict, onCheckedChange = { strict = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val allDays = setOf(
                        Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
                        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
                    )
                    onSave(
                        StudySchedule(
                            id = UUID.randomUUID().toString(),
                            title = title.ifBlank { "Study Schedule" },
                            startHour = startHour,
                            startMinute = 0,
                            endHour = endHour,
                            endMinute = 0,
                            daysOfWeek = allDays,
                            enabled = true,
                            strictMode = strict
                        )
                    )
                }
            ) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatMinutesCompact(minutes: Int): String {
    val hrs = minutes / 60
    val rem = minutes % 60
    return if (hrs > 0) "${hrs}h ${rem}m" else "${rem}m"
}
