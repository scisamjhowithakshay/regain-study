package com.regainstudy.focus.service

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Pure detection helpers + bounded AccessibilityNodeInfo tree scanner for:
 * - Instagram Reels
 * - YouTube Shorts (+ optional YouTube Study Mode)
 * - Snapchat Spotlight & Facebook Reels
 * - Browser URL bar extraction & blocked website matching
 * - Strict anti-bypass guard in Android Settings / PackageInstaller
 */
object AccessibilityNodeScanner {

    data class NodeSnapshot(
        val viewId: String,
        val text: String,
        val contentDesc: String,
        val isSelected: Boolean,
        val className: String
    )

    val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.brave.browser",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android"
    )

    private val URL_BAR_ID_TOKENS = listOf(
        "url_bar",
        "location_bar",
        "omnibox",
        "addressbar",
        "mozac_browser_toolbar_url_view",
        "url_field"
    )

    private val YOUTUBE_SHORTS_CONTAINER_IDS = listOf(
        "reel_recycler",
        "reel_watch_fragment_root",
        "reel_player_page_container",
        "reel_watch_player",
        "reel_player_overlay",
        "shorts_player",
        "shorts_video_view"
    )

    private val INSTAGRAM_REELS_CONTAINER_IDS = listOf(
        "clips_viewer",
        "clips_video_container",
        "clips_swipe_refresh",
        "clips_author_info",
        "clips_media_component",
        "reel_viewer_root"
    )

    fun captureSnapshots(root: AccessibilityNodeInfo?, maxNodes: Int = 110): List<NodeSnapshot> {
        if (root == null) return emptyList()
        val result = ArrayList<NodeSnapshot>(48)
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)

        while (queue.isNotEmpty() && result.size < maxNodes) {
            val (node, depth) = queue.removeFirst()
            result.add(
                NodeSnapshot(
                    viewId = node.viewIdResourceName ?: "",
                    text = node.text?.toString() ?: "",
                    contentDesc = node.contentDescription?.toString() ?: "",
                    isSelected = node.isSelected,
                    className = node.className?.toString() ?: ""
                )
            )
            if (depth < 14) {
                val count = node.childCount.coerceAtMost(24)
                for (i in 0 until count) {
                    node.getChild(i)?.let { child -> queue.add(child to (depth + 1)) }
                }
            }
        }
        return result
    }

    fun isYoutubeShortsActive(snapshots: List<NodeSnapshot>): Boolean {
        return snapshots.any { node ->
            val id = node.viewId.lowercase()
            val hasContainer = YOUTUBE_SHORTS_CONTAINER_IDS.any { id.contains(it) }
            val hasSelectedTab = node.isSelected && (
                node.contentDesc.equals("Shorts", ignoreCase = true) ||
                    node.text.equals("Shorts", ignoreCase = true)
                )
            hasContainer || hasSelectedTab
        }
    }

    fun isInstagramReelsActive(snapshots: List<NodeSnapshot>): Boolean {
        return snapshots.any { node ->
            val id = node.viewId.lowercase()
            val hasContainer = INSTAGRAM_REELS_CONTAINER_IDS.any { id.contains(it) }
            val hasSelectedTab = (id.contains("clips_tab") && node.isSelected) ||
                (node.isSelected && node.contentDesc.equals("Reels", ignoreCase = true))
            hasContainer || hasSelectedTab
        }
    }

    fun isSnapchatSpotlightActive(snapshots: List<NodeSnapshot>): Boolean {
        return snapshots.any { node ->
            val id = node.viewId.lowercase()
            id.contains("spotlight") ||
                (node.isSelected && node.contentDesc.contains("Spotlight", ignoreCase = true))
        }
    }

    fun isFacebookReelsActive(snapshots: List<NodeSnapshot>): Boolean {
        return snapshots.any { node ->
            val id = node.viewId.lowercase()
            id.contains("fb_shorts") ||
                id.contains("reels_viewer") ||
                (node.isSelected && node.contentDesc.equals("Reels", ignoreCase = true))
        }
    }

    /**
     * In YouTube Study Mode, if a video player is open, checks whether the visible video title/channel
     * matches any allowed study keyword. Allows search bars and browse screens so students can search lectures.
     */
    fun isYoutubeNonStudyVideo(
        snapshots: List<NodeSnapshot>,
        studyKeywords: List<String>
    ): Boolean {
        val playerOpen = snapshots.any {
            val id = it.viewId.lowercase()
            id.contains("watch_player") || id.contains("player_view") || id.contains("video_title")
        }
        if (!playerOpen) return false

        val normalizedKeywords = studyKeywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (normalizedKeywords.isEmpty()) return false

        val combinedText = snapshots.joinToString(" ") { "${it.text} ${it.contentDesc}" }.lowercase()
        return normalizedKeywords.none { kw -> combinedText.contains(kw) }
    }

    fun extractBrowserUrl(snapshots: List<NodeSnapshot>): String? {
        val urlNode = snapshots.firstOrNull { node ->
            val id = node.viewId.lowercase()
            URL_BAR_ID_TOKENS.any { token -> id.contains(token) } && node.text.isNotBlank()
        } ?: return null
        return urlNode.text.trim()
    }

    fun matchesBlockedDomain(urlText: String, blockedDomains: List<String>): String? {
        if (urlText.isBlank()) return null
        val lower = urlText.lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        // Check explicit shorts/reels paths too
        if (lower.contains("youtube.com/shorts") || lower.contains("instagram.com/reels")) {
            return lower.substringBefore("?")
        }
        val host = lower.substringBefore("/").substringBefore("?").substringBefore(":")
        return blockedDomains.firstOrNull { domain ->
            val clean = domain.lowercase().removePrefix("www.")
            host == clean || host.endsWith(".$clean") || lower.contains(clean)
        }
    }

    fun isAttemptingStrictBypass(packageName: String, snapshots: List<NodeSnapshot>): Boolean {
        val isGuardTarget = packageName == "com.android.settings" ||
            packageName.contains("packageinstaller")
        if (!isGuardTarget) return false

        val joined = snapshots.joinToString(" ") { "${it.text} ${it.contentDesc}" }.lowercase()
        val mentionsApp = joined.contains("regain")
        val mentionsAction = joined.contains("accessibility") ||
            joined.contains("uninstall") ||
            joined.contains("force stop") ||
            joined.contains("deactivate")
        return mentionsApp && mentionsAction
    }
}
