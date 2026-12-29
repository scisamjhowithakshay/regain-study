package com.regainstudy.focus

import android.app.usage.UsageEvents
import com.regainstudy.focus.data.AppRule
import com.regainstudy.focus.data.BlockReason
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.data.StudySchedule
import com.regainstudy.focus.data.StudySessionRecord
import com.regainstudy.focus.data.TimerMode
import com.regainstudy.focus.service.AccessibilityNodeScanner
import com.regainstudy.focus.service.AccessibilityNodeScanner.NodeSnapshot
import com.regainstudy.focus.util.UsageStatsHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

class FocusLogicTest {

    @Test
    fun `app rule blocks during focus and disables pass in strict mode`() {
        val rule = AppRule(
            packageName = "com.instagram.android",
            displayName = "Instagram",
            blockDuringFocus = true,
            alwaysBlock = false,
            dailyLimitMinutes = 30,
            mindfulPauseEnabled = true
        )

        val relaxedDecision = FocusRepository.evaluateBlockRule(
            packageName = "com.instagram.android",
            rule = rule,
            focusActive = true,
            strictSession = false,
            activeSchedule = null,
            todayUsageMinutes = 10,
            hasTempPass = false
        )
        assertTrue(relaxedDecision.shouldBlock)
        assertEquals(BlockReason.FOCUS_SESSION, relaxedDecision.reason)
        assertTrue(relaxedDecision.allowMindfulPass)

        val strictDecision = FocusRepository.evaluateBlockRule(
            packageName = "com.instagram.android",
            rule = rule,
            focusActive = true,
            strictSession = true,
            activeSchedule = null,
            todayUsageMinutes = 10,
            hasTempPass = true // Temp passes are ignored in Strict Mode
        )
        assertTrue(strictDecision.shouldBlock)
        assertFalse(strictDecision.allowMindfulPass)
    }

    @Test
    fun `daily limit triggers block when usage exceeds limit`() {
        val rule = AppRule(
            packageName = "com.google.android.youtube",
            displayName = "YouTube",
            blockDuringFocus = false,
            alwaysBlock = false,
            dailyLimitMinutes = 45,
            mindfulPauseEnabled = true
        )

        val underLimit = FocusRepository.evaluateBlockRule(
            packageName = "com.google.android.youtube",
            rule = rule,
            focusActive = false,
            strictSession = false,
            activeSchedule = null,
            todayUsageMinutes = 44,
            hasTempPass = false
        )
        assertFalse(underLimit.shouldBlock)

        val overLimit = FocusRepository.evaluateBlockRule(
            packageName = "com.google.android.youtube",
            rule = rule,
            focusActive = false,
            strictSession = false,
            activeSchedule = null,
            todayUsageMinutes = 45,
            hasTempPass = false
        )
        assertTrue(overLimit.shouldBlock)
        assertEquals(BlockReason.DAILY_LIMIT_REACHED, overLimit.reason)
    }

    @Test
    fun `overnight schedule matches across midnight`() {
        val allDays = setOf(
            Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
            Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
        )
        val nightSchedule = StudySchedule(
            id = "sleep",
            title = "Sleep Shield",
            startHour = 22,
            startMinute = 30,
            endHour = 6,
            endMinute = 0,
            daysOfWeek = allDays,
            enabled = true,
            strictMode = true
        )

        val at2315 = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 15)
        }.timeInMillis
        assertNotNull(FocusRepository.findActiveSchedule(listOf(nightSchedule), at2315))

        val at0230 = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 30)
        }.timeInMillis
        assertNotNull(FocusRepository.findActiveSchedule(listOf(nightSchedule), at0230))

        val at1400 = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
        assertNull(FocusRepository.findActiveSchedule(listOf(nightSchedule), at1400))
    }

    @Test
    fun `streak and focus score reflect consecutive study days`() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.of(2026, 12, 29)
        val sessions = listOf(
            StudySessionRecord(
                id = "1",
                subject = "Physics",
                durationSeconds = 3600,
                timestampMillis = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli(),
                mode = TimerMode.DEEP_FOCUS,
                completed = true
            ),
            StudySessionRecord(
                id = "2",
                subject = "Chemistry",
                durationSeconds = 1800,
                timestampMillis = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli(),
                mode = TimerMode.POMODORO,
                completed = true
            ),
            StudySessionRecord(
                id = "3",
                subject = "Maths",
                durationSeconds = 1500,
                timestampMillis = today.minusDays(2).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
                mode = TimerMode.POMODORO,
                completed = true
            )
        )

        assertEquals(3, FocusRepository.computeStreakDays(sessions, today, zone))
        assertEquals(60, FocusRepository.computeTodayFocusMinutes(sessions, today, zone))

        val score = FocusRepository.computeFocusScore(
            todayFocusMinutes = 120,
            dailyGoalMinutes = 120,
            distractionMinutesToday = 10,
            blockedCountToday = 5
        )
        assertEquals(99, score)
    }

    @Test
    fun `shorts and reels scanners avoid false positives on lectures`() {
        val normalLecture = listOf(
            NodeSnapshot("com.google.android.youtube:id/watch_player", "", "", false, "View"),
            NodeSnapshot("com.google.android.youtube:id/video_title", "Physics Electrostats Lecture 1", "", false, "TextView"),
            NodeSnapshot("com.google.android.youtube:id/pivot_bar", "Shorts", "Shorts", isSelected = false, "Tab")
        )
        assertFalse(AccessibilityNodeScanner.isYoutubeShortsActive(normalLecture))
        assertFalse(
            AccessibilityNodeScanner.isYoutubeNonStudyVideo(
                normalLecture,
                listOf("physics", "lecture")
            )
        )

        val activeShorts = listOf(
            NodeSnapshot("com.google.android.youtube:id/reel_watch_fragment_root", "", "", false, "FrameLayout")
        )
        assertTrue(AccessibilityNodeScanner.isYoutubeShortsActive(activeShorts))

        val activeReels = listOf(
            NodeSnapshot("com.instagram.android:id/clips_viewer_view_pager", "", "", false, "ViewPager")
        )
        assertTrue(AccessibilityNodeScanner.isInstagramReelsActive(activeReels))
    }

    @Test
    fun `website blocker matches blocked domains and shorts URLs`() {
        val blocked = listOf("instagram.com", "reddit.com", "x.com")
        assertEquals(
            "instagram.com",
            AccessibilityNodeScanner.matchesBlockedDomain("https://www.instagram.com/explore/", blocked)
        )
        assertNotNull(
            AccessibilityNodeScanner.matchesBlockedDomain("m.youtube.com/shorts/abc123", blocked)
        )
        assertNull(
            AccessibilityNodeScanner.matchesBlockedDomain("https://ncert.nic.in/textbook.php", blocked)
        )
    }

    @Test
    fun `usage event aggregator calculates accurate foreground minutes`() {
        val start = 1_000_000L
        val events = listOf(
            UsageStatsHelper.UsageEventSlice("com.instagram.android", UsageEvents.Event.MOVE_TO_FOREGROUND, start + 10_000L),
            UsageStatsHelper.UsageEventSlice("com.instagram.android", UsageEvents.Event.MOVE_TO_BACKGROUND, start + 1_210_000L), // 20 mins
            UsageStatsHelper.UsageEventSlice("com.google.android.youtube", UsageEvents.Event.MOVE_TO_FOREGROUND, start + 2_000_000L),
            UsageStatsHelper.UsageEventSlice("com.google.android.youtube", UsageEvents.Event.MOVE_TO_BACKGROUND, start + 2_600_000L) // 10 mins
        )
        val map = UsageStatsHelper.aggregateUsageEvents(events, start, start + 3_000_000L)
        assertEquals(20, map["com.instagram.android"])
        assertEquals(10, map["com.google.android.youtube"])
    }
}
