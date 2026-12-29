package com.regainstudy.focus.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regainstudy.focus.data.BlockReason
import com.regainstudy.focus.theme.LocalReGainPalette
import com.regainstudy.focus.theme.ReGainPalette
import com.regainstudy.focus.theme.ReGainPalettes
import com.regainstudy.focus.ui.BlockedOverlayActivity
import com.regainstudy.focus.ui.MainViewModel
import com.regainstudy.focus.util.PermissionUtils
import java.time.LocalDate

@Composable
fun ThemesMoreScreen(viewModel: MainViewModel) {
    val palette = LocalReGainPalette.current
    val context = LocalContext.current
    val repo = viewModel.repository

    val selectedTheme by repo.selectedTheme.collectAsState()
    val strictAntiBypass by repo.strictAntiBypass.collectAsState()
    val blockSplitScreen by repo.blockSplitScreen.collectAsState()
    val examName by repo.examName.collectAsState()
    val dailyGoal by repo.dailyGoalMinutes.collectAsState()
    val quote by repo.motivationQuote.collectAsState()

    var showGoalDialog by remember { mutableStateOf(false) }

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
                    text = "Themes & Protection",
                    color = palette.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Customize your study environment, target exam & anti-bypass rules",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Visual Theme Studio (2-column grid built cleanly inside LazyColumn)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.primary)
                        Text(
                            text = "Study Themes (All Unlocked)",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    val pairs = ReGainPalettes.all.chunked(2)
                    pairs.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { itemPalette ->
                                ThemePreviewCard(
                                    itemPalette = itemPalette,
                                    selected = itemPalette.id == selectedTheme,
                                    onClick = { viewModel.selectTheme(itemPalette.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Study Goal & Exam Countdown Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exam & Study Target",
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$examName • ${repo.daysUntilExam()} days left • Daily goal ${dailyGoal / 60}h ${dailyGoal % 60}m",
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        OutlinedButton(onClick = { showGoalDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Edit")
                        }
                    }

                    Text(
                        text = "Shield Quote: \"$quote\"",
                        color = palette.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Block Protection & Shield Preview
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = palette.accentWarm)
                        Text(
                            text = "Strict Block Protection",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Anti-Bypass Uninstall & Settings Guard",
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Blocks disabling Accessibility or uninstalling ReGain while Strict Mode runs",
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = strictAntiBypass,
                            onCheckedChange = { repo.setStrictAntiBypass(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimary,
                                checkedTrackColor = palette.primary
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Block Split-Screen & Floating Windows",
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Prevents opening Instagram or games in pop-up / split view during study",
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = blockSplitScreen,
                            onCheckedChange = { repo.setBlockSplitScreen(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimary,
                                checkedTrackColor = palette.primary
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val previewIntent = Intent(context, BlockedOverlayActivity::class.java).apply {
                                    putExtra(BlockedOverlayActivity.EXTRA_REASON, BlockReason.FOCUS_SESSION.name)
                                    putExtra(BlockedOverlayActivity.EXTRA_TARGET_LABEL, "Instagram")
                                    putExtra(
                                        BlockedOverlayActivity.EXTRA_DETAIL,
                                        "Preview of your distraction lock screen when someone opens Instagram."
                                    )
                                    putExtra(BlockedOverlayActivity.EXTRA_ALLOW_PASS, true)
                                    putExtra(BlockedOverlayActivity.EXTRA_PASS_KEY, "preview")
                                }
                                context.startActivity(previewIntent)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Preview Lock Screen", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { PermissionUtils.openBatterySettings(context) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.BatteryChargingFull,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(4.dp))
                            Text("Battery Keep-Alive", color = palette.textPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showGoalDialog) {
        var nameInput by remember { mutableStateOf(examName) }
        var daysInput by remember { mutableIntStateOf(repo.daysUntilExam().toInt().coerceIn(1, 365)) }
        var goalMinInput by remember { mutableIntStateOf(dailyGoal) }
        var quoteInput by remember { mutableStateOf(quote) }

        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Customize Study Target") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Exam / Goal (e.g. NEET 2027, Finals)") },
                        singleLine = true
                    )
                    Text("Days until exam: $daysInput days", fontSize = 13.sp)
                    Slider(
                        value = daysInput.toFloat(),
                        onValueChange = { daysInput = it.toInt() },
                        valueRange = 1f..365f
                    )
                    Text("Daily Study Goal: ${goalMinInput / 60}h ${goalMinInput % 60}m", fontSize = 13.sp)
                    Slider(
                        value = goalMinInput.toFloat(),
                        onValueChange = { goalMinInput = (it.toInt() / 15) * 15 },
                        valueRange = 30f..480f
                    )
                    OutlinedTextField(
                        value = quoteInput,
                        onValueChange = { quoteInput = it },
                        label = { Text("Shield Motivation Quote") },
                        maxLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        repo.setExamGoal(nameInput, LocalDate.now().plusDays(daysInput.toLong()).toEpochDay())
                        repo.setDailyGoalMinutes(goalMinInput)
                        repo.setMotivationQuote(quoteInput)
                        showGoalDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ThemePreviewCard(
    itemPalette: ReGainPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePalette = LocalReGainPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(itemPalette.background)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) activePalette.primary else itemPalette.surfaceBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = itemPalette.primaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = itemPalette.badge,
                    color = itemPalette.onPrimaryContainer,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            if (selected) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = itemPalette.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Color swatch strip
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(itemPalette.primary)
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(itemPalette.secondary)
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(itemPalette.accentWarm)
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(itemPalette.surfaceElevated)
            )
        }

        Column {
            Text(
                text = itemPalette.name,
                color = itemPalette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = itemPalette.subtitle,
                color = itemPalette.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}
