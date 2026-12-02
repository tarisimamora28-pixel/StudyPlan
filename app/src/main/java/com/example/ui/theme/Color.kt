package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Mode — Soft Pastel Academic (berwarna lembut, cerah, nyaman di mata)
val LightPrimary = Color(0xFF4F7DF3)         // Soft Cornflower Blue
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFE3EBFF)
val LightOnPrimaryContainer = Color(0xFF183276)

val LightSecondary = Color(0xFFD9698C)       // Soft Rose Berry
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFFFE6EE)
val LightOnSecondaryContainer = Color(0xFF641933)

val LightTertiary = Color(0xFF2FA385)        // Soft Mint Jade
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFDDF6EE)
val LightOnTertiaryContainer = Color(0xFF0E4939)

val LightBackground = Color(0xFFFAF7F4)      // Warm Soft Cream Paper
val LightOnBackground = Color(0xFF212432)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF212432)
val LightSurfaceVariant = Color(0xFFF0EBF9)  // Subtle Soft Lavender Tint
val LightOnSurfaceVariant = Color(0xFF53566B)
val LightOutline = Color(0xFFDDD8EA)
val LightError = Color(0xFFD85B5B)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFE5E5)
val LightOnErrorContainer = Color(0xFF6B1818)

// Dark Mode — Soft Pastel Midnight (lembut di malam hari tapi tetap berwarna)
val DarkPrimary = Color(0xFF93B4FF)
val DarkOnPrimary = Color(0xFF0F2764)
val DarkPrimaryContainer = Color(0xFF243970)
val DarkOnPrimaryContainer = Color(0xFFE3EBFF)

val DarkSecondary = Color(0xFFF49AB6)
val DarkOnSecondary = Color(0xFF5A152C)
val DarkSecondaryContainer = Color(0xFF5E2840)
val DarkOnSecondaryContainer = Color(0xFFFFE6EE)

val DarkTertiary = Color(0xFF7AD8BE)
val DarkOnTertiary = Color(0xFF0A3D30)
val DarkTertiaryContainer = Color(0xFF1D4F43)
val DarkOnTertiaryContainer = Color(0xFFDDF6EE)

val DarkBackground = Color(0xFF141621)
val DarkOnBackground = Color(0xFFECEEF6)
val DarkSurface = Color(0xFF1C2030)
val DarkOnSurface = Color(0xFFECEEF6)
val DarkSurfaceVariant = Color(0xFF272B3F)
val DarkOnSurfaceVariant = Color(0xFFB7BCD0)
val DarkOutline = Color(0xFF393F58)
val DarkError = Color(0xFFF28E8E)
val DarkOnError = Color(0xFF561313)
val DarkErrorContainer = Color(0xFF62252A)
val DarkOnErrorContainer = Color(0xFFFFE5E5)

data class PastelSwatch(
    val cardBg: Color,
    val iconBg: Color,
    val content: Color
)

object StudyPastels {
    private val lightSwatches = listOf(
        PastelSwatch(Color(0xFFEEF3FF), Color(0xFFD8E4FF), Color(0xFF274AA6)), // Soft Sky Blue
        PastelSwatch(Color(0xFFFFEFF4), Color(0xFFFFD9E6), Color(0xFF8C244A)), // Soft Rose
        PastelSwatch(Color(0xFFEBFAF4), Color(0xFFCDF2E4), Color(0xFF14654F)), // Soft Mint
        PastelSwatch(0xFFF4EEFF.let(::Color), Color(0xFFE4D8FF), Color(0xFF502C96)), // Soft Lavender
        PastelSwatch(Color(0xFFFFF3E8), Color(0xFFFFDFC4), Color(0xFF8C4810)), // Soft Peach
        PastelSwatch(Color(0xFFFFF8E1), Color(0xFFFFECB3), Color(0xFF7A5600)), // Soft Buttercream
        PastelSwatch(Color(0xFFEAF8FC), Color(0xFFCCEBF7), Color(0xFF145D78)), // Soft Aqua
        PastelSwatch(Color(0xFFFCEEFF), Color(0xFFF3D4FF), Color(0xFF722487))  // Soft Lilac
    )

    private val darkSwatches = listOf(
        PastelSwatch(Color(0xFF1F2844), Color(0xFF2C3B66), Color(0xFFBFD4FF)), // Soft Sky Blue Dark
        PastelSwatch(Color(0xFF33202D), Color(0xFF4D2D42), Color(0xFFFFC8DA)), // Soft Rose Dark
        PastelSwatch(Color(0xFF1B2F2B), Color(0xFF254942), Color(0xFFB0EEDB)), // Soft Mint Dark
        PastelSwatch(Color(0xFF29223E), Color(0xFF3C305E), Color(0xFFD8C6FF)), // Soft Lavender Dark
        PastelSwatch(Color(0xFF36271F), Color(0xFF50382B), Color(0xFFFFD1AD)), // Soft Peach Dark
        PastelSwatch(Color(0xFF332D1D), Color(0xFF4C4328), Color(0xFFFFE59E)), // Soft Butter Dark
        PastelSwatch(Color(0xFF1B2E38), Color(0xFF254454), Color(0xFFB5E7F7)), // Soft Aqua Dark
        PastelSwatch(Color(0xFF312138), Color(0xFF492F54), Color(0xFFF0C4FF))  // Soft Lilac Dark
    )

    fun swatch(index: Int, isDark: Boolean): PastelSwatch {
        val list = if (isDark) darkSwatches else lightSwatches
        return list[((index % list.size) + list.size) % list.size]
    }
}
