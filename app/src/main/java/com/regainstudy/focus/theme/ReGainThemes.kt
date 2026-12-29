package com.regainstudy.focus.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class StudyThemeId(val key: String) {
    MIDNIGHT_FOREST("midnight_forest"),
    REGA_MEADOW("rega_meadow"),
    LOFI_DUSK("lofi_dusk"),
    OCEAN_FOCUS("ocean_focus"),
    SAKURA_LIBRARY("sakura_library"),
    AMOLED_PURE("amoled_pure");

    companion object {
        fun fromKey(key: String?): StudyThemeId =
            entries.firstOrNull { it.key == key } ?: MIDNIGHT_FOREST
    }
}

data class ReGainPalette(
    val id: StudyThemeId,
    val name: String,
    val subtitle: String,
    val badge: String,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceBorder: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val accentWarm: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val ringStart: Color,
    val ringEnd: Color,
    val ringTrack: Color,
    val mascotBody: Color,
    val mascotAccent: Color
)

object ReGainPalettes {
    val MidnightForest = ReGainPalette(
        id = StudyThemeId.MIDNIGHT_FOREST,
        name = "Midnight Forest",
        subtitle = "Deep emerald night study",
        badge = "Default",
        isDark = true,
        background = Color(0xFF0A1411),
        surface = Color(0xFF11201C),
        surfaceElevated = Color(0xFF182C26),
        surfaceBorder = Color(0xFF234037),
        primary = Color(0xFF34D399),
        onPrimary = Color(0xFF04261B),
        primaryContainer = Color(0xFF134E3A),
        onPrimaryContainer = Color(0xFFA7F3D0),
        secondary = Color(0xFF6EE7B7),
        accentWarm = Color(0xFFFBBF24),
        danger = Color(0xFFF87171),
        textPrimary = Color(0xFFF0FDF8),
        textSecondary = Color(0xFF94B5AA),
        ringStart = Color(0xFF10B981),
        ringEnd = Color(0xFF6EE7B7),
        ringTrack = Color(0xFF1A332C),
        mascotBody = Color(0xFF34D399),
        mascotAccent = Color(0xFFFBBF24)
    )

    val RegaMeadow = ReGainPalette(
        id = StudyThemeId.REGA_MEADOW,
        name = "Rega Meadow",
        subtitle = "Warm paper & botanical green",
        badge = "Daylight",
        isDark = false,
        background = Color(0xFFF7F5EE),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFEEF5EE),
        surfaceBorder = Color(0xFFD6E5D8),
        primary = Color(0xFF15803D),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCFCE7),
        onPrimaryContainer = Color(0xFF0F5129),
        secondary = Color(0xFF0D9488),
        accentWarm = Color(0xFFEA580C),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF14241B),
        textSecondary = Color(0xFF546B5C),
        ringStart = Color(0xFF16A34A),
        ringEnd = Color(0xFF0D9488),
        ringTrack = Color(0xFFE0ECE1),
        mascotBody = Color(0xFF22C55E),
        mascotAccent = Color(0xFFF59E0B)
    )

    val LofiDusk = ReGainPalette(
        id = StudyThemeId.LOFI_DUSK,
        name = "Lo-Fi Dusk",
        subtitle = "Cozy twilight study lamp",
        badge = "Aesthetic",
        isDark = true,
        background = Color(0xFF110D1C),
        surface = Color(0xFF1B152C),
        surfaceElevated = Color(0xFF251E3C),
        surfaceBorder = Color(0xFF382E59),
        primary = Color(0xFFA78BFA),
        onPrimary = Color(0xFF1E1038),
        primaryContainer = Color(0xFF3B286E),
        onPrimaryContainer = Color(0xFFEDE9FE),
        secondary = Color(0xFFF472B6),
        accentWarm = Color(0xFFFDBA74),
        danger = Color(0xFFFB7185),
        textPrimary = Color(0xFFF5F3FF),
        textSecondary = Color(0xFFACA3C7),
        ringStart = Color(0xFFA78BFA),
        ringEnd = Color(0xFFF472B6),
        ringTrack = Color(0xFF2A2145),
        mascotBody = Color(0xFFA78BFA),
        mascotAccent = Color(0xFFFDBA74)
    )

    val OceanFocus = ReGainPalette(
        id = StudyThemeId.OCEAN_FOCUS,
        name = "Oceanic Focus",
        subtitle = "Calm abyssal clarity",
        badge = "Deep Work",
        isDark = true,
        background = Color(0xFF07121E),
        surface = Color(0xFF0E1D2F),
        surfaceElevated = Color(0xFF152A44),
        surfaceBorder = Color(0xFF203E62),
        primary = Color(0xFF38BDF8),
        onPrimary = Color(0xFF042136),
        primaryContainer = Color(0xFF0E496E),
        onPrimaryContainer = Color(0xFFE0F2FE),
        secondary = Color(0xFF2DD4BF),
        accentWarm = Color(0xFFFACC15),
        danger = Color(0xFFF87171),
        textPrimary = Color(0xFFF0F9FF),
        textSecondary = Color(0xFF90AECB),
        ringStart = Color(0xFF0EA5E9),
        ringEnd = Color(0xFF2DD4BF),
        ringTrack = Color(0xFF17314F),
        mascotBody = Color(0xFF38BDF8),
        mascotAccent = Color(0xFF2DD4BF)
    )

    val SakuraLibrary = ReGainPalette(
        id = StudyThemeId.SAKURA_LIBRARY,
        name = "Sakura Library",
        subtitle = "Soft cherry blossom calm",
        badge = "Pastel",
        isDark = false,
        background = Color(0xFFFFF7F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFFCEEF2),
        surfaceBorder = Color(0xFFF5D5DF),
        primary = Color(0xFFDB2777),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFCE7F3),
        onPrimaryContainer = Color(0xFF831843),
        secondary = Color(0xFF9333EA),
        accentWarm = Color(0xFFD97706),
        danger = Color(0xFFE11D48),
        textPrimary = Color(0xFF2E1220),
        textSecondary = Color(0xFF7B5467),
        ringStart = Color(0xFFEC4899),
        ringEnd = Color(0xFFA855F7),
        ringTrack = Color(0xFFF7DDE6),
        mascotBody = Color(0xFFF472B6),
        mascotAccent = Color(0xFFF59E0B)
    )

    val AmoledPure = ReGainPalette(
        id = StudyThemeId.AMOLED_PURE,
        name = "AMOLED Pure",
        subtitle = "Zero-distraction pitch black",
        badge = "Battery",
        isDark = true,
        background = Color(0xFF000000),
        surface = Color(0xFF0B0D10),
        surfaceElevated = Color(0xFF14181F),
        surfaceBorder = Color(0xFF232A35),
        primary = Color(0xFF00E676),
        onPrimary = Color(0xFF002411),
        primaryContainer = Color(0xFF004D27),
        onPrimaryContainer = Color(0xFFB9F6CA),
        secondary = Color(0xFF69F0AE),
        accentWarm = Color(0xFFFFD740),
        danger = Color(0xFFFF5252),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFF9AA4B2),
        ringStart = Color(0xFF00E676),
        ringEnd = Color(0xFF00B0FF),
        ringTrack = Color(0xFF1A2029),
        mascotBody = Color(0xFF00E676),
        mascotAccent = Color(0xFFFFD740)
    )

    val all: List<ReGainPalette> = listOf(
        MidnightForest,
        RegaMeadow,
        LofiDusk,
        OceanFocus,
        SakuraLibrary,
        AMOLED_PURE_REF()
    )

    private fun AMOLED_PURE_REF() = AmoledPure

    fun forId(id: StudyThemeId): ReGainPalette = when (id) {
        StudyThemeId.MIDNIGHT_FOREST -> MidnightForest
        StudyThemeId.REGA_MEADOW -> RegaMeadow
        StudyThemeId.LOFI_DUSK -> LofiDusk
        StudyThemeId.OCEAN_FOCUS -> OceanFocus
        StudyThemeId.SAKURA_LIBRARY -> SakuraLibrary
        StudyThemeId.AMOLED_PURE -> AmoledPure
    }
}

val LocalReGainPalette = staticCompositionLocalOf { ReGainPalettes.MidnightForest }

private val ReGainTypography = Typography(
    displayLarge = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun ReGainStudyTheme(
    themeId: StudyThemeId,
    content: @Composable () -> Unit
) {
    val palette = ReGainPalettes.forId(themeId)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.secondary,
            tertiary = palette.accentWarm,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.surfaceBorder,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.secondary,
            tertiary = palette.accentWarm,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.surfaceBorder,
            error = palette.danger
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = palette.background.toArgb()
            window.navigationBarColor = palette.surface.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    CompositionLocalProvider(LocalReGainPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ReGainTypography,
            content = content
        )
    }
}
