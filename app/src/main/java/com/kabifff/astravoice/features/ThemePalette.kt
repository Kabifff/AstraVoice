package com.kabifff.astravoice.features

data class ThemePalette(val id: String, val background: Long, val primary: Long, val accent: Long)
object Themes {
    val palettes = listOf(
        ThemePalette("Cosmic", 0xFF100D24, 0xFFBBA6FF, 0xFF67E8F9),
        ThemePalette("Coffee Shop", 0xFF25180F, 0xFFF1C89B, 0xFFC97B42),
        ThemePalette("Radio Shack", 0xFF08150F, 0xFF91F0B0, 0xFF3FCF7D),
        ThemePalette("Minimal", 0xFF202124, 0xFFE8EAED, 0xFF8AB4F8),
        ThemePalette("OLED Black", 0xFF000000, 0xFFD7C4FF, 0xFF67E8F9)
    )
}
