package com.xp.drink_anytime.domain.model

/**
 * 澄水 ClearWater 绘本手绘萌宠家族（6 款高精度手绘透明贴纸，告别丑陋代码几何图）
 */
enum class MascotSpecies(
    val id: String,
    val title: String,
    val tagline: String,
    val defaultNickname: String,
) {
    OTTER("otter", "豆沙水獭", "4阶喝水养成 · 温柔治愈", "小水獭"),
    WHITE_OTTER("white_otter", "糯米白獭", "4阶元气进化 · 软糯陪伴", "糯米团"),
    PENGUIN("penguin", "耳机企鹅", "4阶潮酷变身 · 活泼有趣", "酷企鹅"),
    PUPPY("puppy", "暖杏小狗", "4阶摇尾进化 · 暖心陪伴", "小布丁"),
    SNAKE("snake", "嫩芽小蛇", "4阶开花成长 · 清新软萌", "小青芽"),
    BIRD("bird", "云朵小鸟", "4阶展翅欢呼 · 轻盈解渴", "小团雀");

    companion object {
        fun fromId(id: String?): MascotSpecies =
            entries.firstOrNull { it.id == id } ?: OTTER
    }
}

/**
 * 成长卡片氛围色系（保留用于数据兼容与工坊氛围底色自定义）
 */
enum class MascotColorStyle(
    val id: String,
    val label: String,
) {
    RAINBOW_BY_DRINK("rainbow", "清新草坡"),
    CREAM_BLUE("blue", "冰川浅蓝"),
    MINT_LEAF("mint", "嫩叶薄荷"),
    PEACH_APRICOT("peach", "暖杏奶油"),
    LAVENDER_MIST("lavender", "柔雾薰衣草"),
    MOCHI_WHITE("mochi", "极简纯白");

    companion object {
        fun fromId(id: String?): MascotColorStyle =
            entries.firstOrNull { it.id == id } ?: RAINBOW_BY_DRINK
    }
}

data class MascotConfig(
    val species: MascotSpecies = MascotSpecies.OTTER,
    val colorStyle: MascotColorStyle = MascotColorStyle.RAINBOW_BY_DRINK,
    val nickname: String = "",
) {
    val displayName: String
        get() = nickname.trim().ifEmpty { species.defaultNickname }
}
