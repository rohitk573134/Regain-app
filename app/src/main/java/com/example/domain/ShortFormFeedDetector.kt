package com.example.domain

import android.view.accessibility.AccessibilityNodeInfo

enum class ShortFormFeedType(val label: String) {
    YOUTUBE_SHORTS("YouTube Shorts"),
    INSTAGRAM_REELS("Instagram Reels")
}

object ShortFormFeedDetector {

    private val youtubePackageNames = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube"
    )

    private val instagramPackageNames = setOf(
        "com.instagram.android"
    )

    private val youtubeMarkerSubstrings = listOf(
        "reel_watch_fragment",
        "reel_player_page_container",
        "reel_recycler",
        "shorts_player",
        "reel_pivot_button"
    )

    private val instagramMarkerSubstrings = listOf(
        "clips_viewer_view_pager",
        "clips_video_container",
        "clips_ufi_component",
        "clips_media_info"
    )

    fun isSupportedTargetPackage(packageName: String): Boolean {
        return packageName in youtubePackageNames || packageName in instagramPackageNames
    }

    fun detectFromMarkers(
        packageName: String,
        markers: List<String>,
        blockYoutubeShorts: Boolean,
        blockInstagramReels: Boolean
    ): ShortFormFeedType? {
        if (packageName in youtubePackageNames && blockYoutubeShorts) {
            val matched = markers.any { marker ->
                val lower = marker.lowercase()
                youtubeMarkerSubstrings.any { key -> lower.contains(key) }
            }
            if (matched) return ShortFormFeedType.YOUTUBE_SHORTS
        }
        if (packageName in instagramPackageNames && blockInstagramReels) {
            val matched = markers.any { marker ->
                val lower = marker.lowercase()
                instagramMarkerSubstrings.any { key -> lower.contains(key) }
            }
            if (matched) return ShortFormFeedType.INSTAGRAM_REELS
        }
        return null
    }

    fun detectInAccessibilityTree(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
        blockYoutubeShorts: Boolean,
        blockInstagramReels: Boolean
    ): ShortFormFeedType? {
        if (rootNode == null || !isSupportedTargetPackage(packageName)) return null
        val collected = ArrayList<String>(32)
        collectMarkers(rootNode, depth = 0, out = collected, budget = intArrayOf(64))
        return detectFromMarkers(packageName, collected, blockYoutubeShorts, blockInstagramReels)
    }

    private fun collectMarkers(
        node: AccessibilityNodeInfo?,
        depth: Int,
        out: MutableList<String>,
        budget: IntArray
    ) {
        if (node == null || depth > 7 || budget[0] <= 0) return
        budget[0] -= 1
        node.viewIdResourceName?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        val childCount = node.childCount.coerceAtMost(12)
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            collectMarkers(child, depth + 1, out, budget)
        }
    }
}
