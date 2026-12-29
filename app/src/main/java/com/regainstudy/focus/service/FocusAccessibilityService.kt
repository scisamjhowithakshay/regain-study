package com.regainstudy.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.regainstudy.focus.data.BlockReason
import com.regainstudy.focus.data.FocusRepository
import com.regainstudy.focus.ui.BlockedOverlayActivity
import com.regainstudy.focus.util.UsageStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: FocusRepository
    private val mainHandler = Handler(Looper.getMainLooper())

    private var defaultLauncherPackage: String? = null
    private var lastUsageRefreshMillis: Long = 0L
    private var lastInterventionMillis: Long = 0L
    private var lastShortFeedInterventionMillis: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = FocusRepository.getInstance(this)
        defaultLauncherPackage = resolveDefaultLauncherPackage()
        refreshUsageStatsAsync()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (isSystemAllowlisted(pkg)) return

        val now = System.currentTimeMillis()
        if (now - lastUsageRefreshMillis > 30_000L) {
            lastUsageRefreshMillis = now
            refreshUsageStatsAsync()
        }

        // 1. Check strict anti-bypass guard (prevents disabling ReGain during Strict Mode)
        if (repository.strictAntiBypass.value && repository.isStrictSessionLocked()) {
            val root = rootInActiveWindow
            val snapshots = AccessibilityNodeScanner.captureSnapshots(root)
            if (AccessibilityNodeScanner.isAttemptingStrictBypass(pkg, snapshots)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                launchShieldScreen(
                    reason = BlockReason.STRICT_SETTINGS_GUARD,
                    targetLabel = "Strict Mode Guard",
                    detail = "Strict Focus Lock prevents changing permissions or uninstalling until your study timer finishes.",
                    allowMindfulPass = false,
                    passKey = pkg
                )
                return
            }
        }

        // 2. Check full-app blocking rules (Focus Session, Always Blocked, Schedule, Daily Limit)
        val appDecision = repository.evaluateAppBlock(pkg, now)
        if (appDecision.shouldBlock) {
            launchShieldScreen(
                reason = appDecision.reason ?: BlockReason.FOCUS_SESSION,
                targetLabel = appDecision.targetLabel,
                detail = appDecision.detailMessage,
                allowMindfulPass = appDecision.allowMindfulPass,
                passKey = pkg
            )
            return
        }

        // 3. Inspect active window nodes for Shorts/Reels, YouTube Study Mode, or Browser URLs
        val root = rootInActiveWindow ?: return
        val snapshots = AccessibilityNodeScanner.captureSnapshots(root)
        val shortCfg = repository.shortFormConfig.value

        // 3a. Split-screen / floating window check if enabled for distracting apps
        if (repository.blockSplitScreen.value &&
            (repository.isFocusSessionBlockingActive() || repository.activeScheduleNow(now) != null)
        ) {
            if (event.isFullScreen == false && pkg in FocusRepository.COMMON_DISTRACTION_PACKAGES) {
                val rule = repository.appRules.value[pkg]
                if (rule?.blockDuringFocus == true) {
                    launchShieldScreen(
                        reason = BlockReason.FOCUS_SESSION,
                        targetLabel = rule.displayName,
                        detail = "Split-screen and floating windows for ${rule.displayName} are blocked while studying.",
                        allowMindfulPass = !repository.isStrictSessionLocked(),
                        passKey = pkg
                    )
                    return
                }
            }
        }

        // 3b. Short-form doomscrolling intervention (Reels / Shorts / Spotlight)
        when (pkg) {
            "com.google.android.youtube" -> {
                if (shortCfg.blockYoutubeShorts && AccessibilityNodeScanner.isYoutubeShortsActive(snapshots)) {
                    interveneShortFeed("YouTube Shorts blocked — keep studying!")
                    return
                }
                if (shortCfg.youtubeStudyMode &&
                    (repository.isFocusSessionBlockingActive() || repository.activeScheduleNow(now) != null) &&
                    AccessibilityNodeScanner.isYoutubeNonStudyVideo(snapshots, shortCfg.youtubeStudyKeywords)
                ) {
                    launchShieldScreen(
                        reason = BlockReason.SHORT_FORM_FEED,
                        targetLabel = "YouTube Study Mode",
                        detail = "Only educational videos matching your study topics are allowed right now.",
                        allowMindfulPass = !repository.isStrictSessionLocked(),
                        passKey = "yt_study_mode"
                    )
                    return
                }
            }

            "com.instagram.android" -> {
                if (shortCfg.blockInstagramReels && AccessibilityNodeScanner.isInstagramReelsActive(snapshots)) {
                    interveneShortFeed("Instagram Reels blocked — DMs remain open!")
                    return
                }
            }

            "com.snapchat.android" -> {
                if (shortCfg.blockSnapchatSpotlight && AccessibilityNodeScanner.isSnapchatSpotlightActive(snapshots)) {
                    interveneShortFeed("Snapchat Spotlight blocked — stay focused!")
                    return
                }
            }

            "com.facebook.katana" -> {
                if (shortCfg.blockFacebookReels && AccessibilityNodeScanner.isFacebookReelsActive(snapshots)) {
                    interveneShortFeed("Facebook Reels blocked — stay focused!")
                    return
                }
            }
        }

        // 3c. Website blocker for mobile browsers
        if (repository.websiteBlockEnabled.value && pkg in AccessibilityNodeScanner.BROWSER_PACKAGES) {
            val url = AccessibilityNodeScanner.extractBrowserUrl(snapshots)
            if (url != null) {
                val matchedDomain = AccessibilityNodeScanner.matchesBlockedDomain(
                    urlText = url,
                    blockedDomains = repository.blockedDomains.value
                )
                if (matchedDomain != null && !repository.hasActiveTempPass("web:$matchedDomain", now)) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    launchShieldScreen(
                        reason = BlockReason.BLOCKED_WEBSITE,
                        targetLabel = matchedDomain,
                        detail = "$matchedDomain is blocked to protect your study focus.",
                        allowMindfulPass = !repository.isStrictSessionLocked(),
                        passKey = "web:$matchedDomain"
                    )
                }
            }
        }
    }

    private fun interveneShortFeed(toastMessage: String) {
        val now = System.currentTimeMillis()
        if (now - lastShortFeedInterventionMillis < 1200L) return
        lastShortFeedInterventionMillis = now
        repository.incrementBlockedCount()
        performGlobalAction(GLOBAL_ACTION_BACK)
        mainHandler.post {
            Toast.makeText(applicationContext, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchShieldScreen(
        reason: BlockReason,
        targetLabel: String,
        detail: String,
        allowMindfulPass: Boolean,
        passKey: String
    ) {
        val now = System.currentTimeMillis()
        if (now - lastInterventionMillis < 1200L) return
        lastInterventionMillis = now
        repository.incrementBlockedCount()

        val intent = Intent(this, BlockedOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(BlockedOverlayActivity.EXTRA_REASON, reason.name)
            putExtra(BlockedOverlayActivity.EXTRA_TARGET_LABEL, targetLabel)
            putExtra(BlockedOverlayActivity.EXTRA_DETAIL, detail)
            putExtra(BlockedOverlayActivity.EXTRA_ALLOW_PASS, allowMindfulPass)
            putExtra(BlockedOverlayActivity.EXTRA_PASS_KEY, passKey)
        }
        startActivity(intent)
    }

    private fun isSystemAllowlisted(pkg: String): Boolean {
        if (pkg == packageName) return true
        if (pkg == defaultLauncherPackage) return true
        return pkg == "com.android.systemui" ||
            pkg == "com.android.dialer" ||
            pkg == "com.google.android.dialer" ||
            pkg == "com.android.incallui" ||
            pkg.contains("inputmethod") ||
            pkg.contains("gboard") ||
            pkg.contains("keyboard")
    }

    private fun resolveDefaultLauncherPackage(): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val ri = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName
    }

    private fun refreshUsageStatsAsync() {
        scope.launch {
            val map = UsageStatsHelper.getTodayUsageMinutesMap(applicationContext)
            repository.updateUsageCache(map)
        }
    }

    override fun onInterrupt() {
        // Required override
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
