package com.glass.browser

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

data class QuickLinkItem(
    val title: String,
    val url: String,
    val badge: String,
    val accentHex: Long
) {
    val accent: Color get() = Color(accentHex)
}

enum class GlassPreset(val label: String) {
    FROSTED("Матовое"),
    CLEAR("Хрусталь"),
    DARK("Тёмное"),
    MINIMAL("Минимал")
}

class BrowserSettingsState(context: Context) {
    private val prefs = context.getSharedPreferences("notmi_browser_prefs", Context.MODE_PRIVATE)

    var blurDp by mutableFloatStateOf(prefs.getFloat("blur_dp", 18f))
    var tintAlpha by mutableFloatStateOf(prefs.getFloat("tint_alpha", 0.34f))
    var refractionDp by mutableFloatStateOf(prefs.getFloat("refraction_dp", 8f))
    var cornerRadiusDp by mutableFloatStateOf(prefs.getFloat("corner_dp", 26f))
    var preset by mutableStateOf(
        runCatching { GlassPreset.valueOf(prefs.getString("preset", "FROSTED") ?: "FROSTED") }
            .getOrDefault(GlassPreset.FROSTED)
    )
    var springAnimations by mutableStateOf(prefs.getBoolean("spring_anim", true))
    var hapticsEnabled by mutableStateOf(prefs.getBoolean("haptics", true))

    val quickLinks = mutableStateListOf<QuickLinkItem>()

    init {
        loadQuickLinks()
    }

    fun applyPreset(newPreset: GlassPreset) {
        preset = newPreset
        when (newPreset) {
            GlassPreset.FROSTED -> {
                blurDp = 20f
                tintAlpha = 0.34f
                refractionDp = 7f
                cornerRadiusDp = 26f
            }
            GlassPreset.CLEAR -> {
                blurDp = 10f
                tintAlpha = 0.16f
                refractionDp = 13f
                cornerRadiusDp = 28f
            }
            GlassPreset.DARK -> {
                blurDp = 24f
                tintAlpha = 0.54f
                refractionDp = 5f
                cornerRadiusDp = 24f
            }
            GlassPreset.MINIMAL -> {
                blurDp = 6f
                tintAlpha = 0.24f
                refractionDp = 0f
                cornerRadiusDp = 20f
            }
        }
        save()
    }

    fun save() {
        prefs.edit()
            .putFloat("blur_dp", blurDp)
            .putFloat("tint_alpha", tintAlpha)
            .putFloat("refraction_dp", refractionDp)
            .putFloat("corner_dp", cornerRadiusDp)
            .putString("preset", preset.name)
            .putBoolean("spring_anim", springAnimations)
            .putBoolean("haptics", hapticsEnabled)
            .apply()
    }

    fun addQuickLink(title: String, rawUrl: String) {
        val cleanTitle = title.trim().ifEmpty { rawUrl.trim() }
        val cleanUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl.trim()
        } else {
            "https://${rawUrl.trim()}"
        }
        val badge = cleanTitle.take(2).uppercase()
        val palette = listOf(0xFF3B82F6, 0xFF8B5CF6, 0xFF06B6D4, 0xFFFF6B35, 0xFF10B981, 0xFFEC4899)
        val color = palette[quickLinks.size % palette.size]
        quickLinks.add(QuickLinkItem(cleanTitle, cleanUrl, badge, color))
        saveQuickLinks()
    }

    fun removeQuickLink(item: QuickLinkItem) {
        quickLinks.remove(item)
        saveQuickLinks()
    }

    private fun loadQuickLinks() {
        val raw = prefs.getString("quick_links_v1", null)
        if (raw.isNullOrBlank()) {
            quickLinks.addAll(defaultLinks())
            return
        }
        raw.split("\n").forEach { line ->
            val parts = line.split("|")
            if (parts.size == 4) {
                val color = parts[3].toLongOrNull() ?: 0xFF3B82F6
                quickLinks.add(QuickLinkItem(parts[0], parts[1], parts[2], color))
            }
        }
        if (quickLinks.isEmpty()) {
            quickLinks.addAll(defaultLinks())
        }
    }

    private fun saveQuickLinks() {
        val serialized = quickLinks.joinToString("\n") {
            "${it.title.replace("|", "")}|${it.url.replace("|", "")}|${it.badge.replace("|", "")}|${it.accentHex}"
        }
        prefs.edit().putString("quick_links_v1", serialized).apply()
    }

    private fun defaultLinks() = listOf(
        QuickLinkItem("YouTube", "https://m.youtube.com", "YT", 0xFFFF3B30),
        QuickLinkItem("Google", "https://www.google.com", "G", 0xFF4285F4),
        QuickLinkItem("Яндекс", "https://ya.ru", "Я", 0xFFFC3F1D),
        QuickLinkItem("ChatGPT", "https://chatgpt.com", "AI", 0xFF10A37F),
        QuickLinkItem("GitHub", "https://github.com", "GH", 0xFF8B5CF6),
        QuickLinkItem("Wikipedia", "https://ru.wikipedia.org", "W", 0xFF94A3B8),
        QuickLinkItem("Reddit", "https://www.reddit.com", "R", 0xFFFF6B35)
    )
}
