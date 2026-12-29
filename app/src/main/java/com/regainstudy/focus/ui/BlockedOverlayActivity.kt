package com.regainstudy.focus.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regainstudy.focus.MainActivity
import com.regainstudy.focus.data.BlockReason
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.service.FocusTimerService
import com.regainstudy.focus.theme.LocalReGainPalette
import com.regainstudy.focus.theme.ReGainStudyTheme
import com.regainstudy.focus.ui.components.FocusMascot
import com.regainstudy.focus.ui.components.MascotMood
import kotlinx.coroutines.delay

class BlockedOverlayActivity : ComponentActivity() {

    private lateinit var repository: FocusRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = FocusRepository.getInstance(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                returnToStudyApp()
            }
        })

        renderFromIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        renderFromIntent(intent)
    }

    private fun renderFromIntent(intent: Intent) {
        val reason = runCatching {
            BlockReason.valueOf(intent.getStringExtra(EXTRA_REASON) ?: "")
        }.getOrDefault(BlockReason.FOCUS_SESSION)
        val targetLabel = intent.getStringExtra(EXTRA_TARGET_LABEL) ?: "Distracting App"
        val detail = intent.getStringExtra(EXTRA_DETAIL) ?: "Stay focused on your study goal."
        val allowPass = intent.getBooleanExtra(EXTRA_ALLOW_PASS, false)
        val passKey = intent.getStringExtra(EXTRA_PASS_KEY) ?: ""

        setContent {
            val themeId by repository.selectedTheme.collectAsState()
            val timerState by repository.timerState.collectAsState()
            val quote by repository.motivationQuote.collectAsState()
            val blockedToday by repository.blockedCountToday.collectAsState()
            val examName by repository.examName.collectAsState()

            ReGainStudyTheme(themeId = themeId) {
                BlockedShieldScreen(
                    reason = reason,
                    targetLabel = targetLabel,
                    detail = detail,
                    allowMindfulPass = allowPass && !repository.isStrictSessionLocked(),
                    timerRemainingText = if (timerState.isRunning) {
                        FocusTimerService.formatTime(timerState.remainingSeconds)
                    } else null,
                    activeSubject = timerState.subject,
                    quote = quote,
                    blockedToday = blockedToday,
                    examName = examName,
                    daysUntilExam = repository.daysUntilExam(),
                    onBackToStudy = { returnToStudyApp() },
                    onGrantFiveMinPass = {
                        if (passKey.isNotBlank()) {
                            repository.grantTempPass(passKey, 5 * 60_000L)
                        }
                        finish()
                    }
                )
            }
        }
    }

    private fun returnToStudyApp() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        )
        finish()
    }

    companion object {
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_TARGET_LABEL = "extra_target_label"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_ALLOW_PASS = "extra_allow_pass"
        const val EXTRA_PASS_KEY = "extra_pass_key"
    }
}

@Composable
private fun BlockedShieldScreen(
    reason: BlockReason,
    targetLabel: String,
    detail: String,
    allowMindfulPass: Boolean,
    timerRemainingText: String?,
    activeSubject: String,
    quote: String,
    blockedToday: Int,
    examName: String,
    daysUntilExam: Long,
    onBackToStudy: () -> Unit,
    onGrantFiveMinPass: () -> Unit
) {
    val palette = LocalReGainPalette.current
    var breathingStarted by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(10) }

    LaunchedEffect(breathingStarted) {
        if (breathingStarted) {
            countdown = 10
            while (countdown > 0) {
                delay(1000L)
                countdown--
            }
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (breathingStarted) (10 - countdown) / 10f else 0f,
        animationSpec = tween(400),
        label = "breathe"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.background, palette.surfaceElevated, palette.background)
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Exam countdown & daily shield pill
            Surface(
                color = palette.primaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = "$examName in ${daysUntilExam}d  •  $blockedToday distractions blocked today",
                    color = palette.onPrimaryContainer,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }

            FocusMascot(mood = MascotMood.SHIELD_BLOCK, size = 112.dp)

            Text(
                text = "$targetLabel Paused",
                color = palette.textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = detail,
                color = palette.textSecondary,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            if (timerRemainingText != null) {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "ACTIVE STUDY SESSION",
                                color = palette.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeSubject,
                                color = palette.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = timerRemainingText,
                            color = palette.accentWarm,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Motivational Card
            Surface(
                color = palette.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
            ) {
                Text(
                    text = "\"$quote\"",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }

            Button(
                onClick = onBackToStudy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Return to Studying", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            if (allowMindfulPass && reason != BlockReason.STRICT_SETTINGS_GUARD) {
                if (!breathingStarted) {
                    OutlinedButton(
                        onClick = { breathingStarted = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SelfImprovement,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Take 10s Mindful Pause for 5 Min Pass",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (countdown > 0) "Breathe slowly... $countdown s" else "Still want a 5 min pass?",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            color = palette.primary,
                            trackColor = palette.ringTrack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        if (countdown == 0) {
                            OutlinedButton(onClick = onGrantFiveMinPass) {
                                Text("Allow 5 Minutes Only", color = palette.accentWarm)
                            }
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.accentWarm,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Strict Focus Lock Active — Unlocks when timer finishes",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
