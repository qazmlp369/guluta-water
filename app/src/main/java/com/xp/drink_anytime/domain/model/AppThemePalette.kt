package com.xp.drink_anytime.domain.model

/**
 * 双核心视觉模式（严格对标 Natural Editorial × Experimental Typography 规范）
 */
enum class AppThemePalette(
    val id: String,
    val label: String,
    val subtitle: String,
) {
    NATURAL_EDITORIAL("natural", "自然编辑风", "自然 · 优雅 · 治愈"),
    EXPERIMENTAL_TYPOGRAPHY("experimental", "实验排版风", "大胆 · 年轻 · 有趣");

    val isExperimental: Boolean
        get() = this == EXPERIMENTAL_TYPOGRAPHY

    companion object {
        fun fromId(id: String?): AppThemePalette =
            entries.firstOrNull { it.id == id } ?: NATURAL_EDITORIAL
    }
}
