package ru.mikkikss.myschool.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import ru.mikkikss.myschool.data.ThemeMode

object Palette {
    val AccentBlue = Color(0xFF4E74F9)
    val AccentBlueSoft = Color(0xFF82A6FF)
    val AvatarBlue = Color(0xFF00669E)
    val HomeworkOrange = Color(0xFFEB7324)

    val MarkFive = Color(0xFF34C759)
    val MarkFour = Color(0xFF5288F9)
    val MarkThree = Color(0xFFF5A623)
    val MarkTwo = Color(0xFFEF4444)

    val Gold = Color(0xFFF59E0B)
    val Silver = Color(0xFFA8B3C4)
    val Bronze = Color(0xFFD08342)

    fun gradeColor(value: String): Color = when (value.trim().toIntOrNull()) {
        5 -> MarkFive
        4 -> MarkFour
        3 -> MarkThree
        2, 1 -> MarkTwo
        else -> AccentBlueSoft
    }

    fun averageColor(avg: Double): Color = when {
        avg >= 4.5 -> MarkFive
        avg >= 3.5 -> MarkFour
        avg >= 2.5 -> MarkThree
        avg > 0.0 -> MarkTwo
        else -> AccentBlueSoft
    }

    fun medalColors(place: Int): Pair<Color, Color> = when (place) {
        1 -> Gold to Color(0xFF1F1500)
        2 -> Silver to Color(0xFF14181F)
        3 -> Bronze to Color(0xFF1F1206)
        else -> Color.Transparent to Color.Unspecified
    }
}

private val DarkScheme = darkColorScheme(
    primary = Palette.AccentBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1F2B52),
    onPrimaryContainer = Color(0xFFDDE5FF),
    secondary = Palette.AccentBlueSoft,
    onSecondary = Color(0xFF0E1B42),
    secondaryContainer = Color(0xFF232838),
    onSecondaryContainer = Color(0xFFDDE3F5),
    background = Color(0xFF0E0F12),
    onBackground = Color(0xFFF1F2F6),
    surface = Color(0xFF0E0F12),
    onSurface = Color(0xFFF1F2F6),
    surfaceVariant = Color(0xFF1C1E24),
    onSurfaceVariant = Color(0xFF9DA3B4),
    surfaceContainerLowest = Color(0xFF090A0D),
    surfaceContainerLow = Color(0xFF14151A),
    surfaceContainer = Color(0xFF1A1C22),
    surfaceContainerHigh = Color(0xFF23262E),
    surfaceContainerHighest = Color(0xFF2C303A),
    outline = Color(0xFF454957),
    outlineVariant = Color(0xFF2A2D37),
    error = Color(0xFFF87171),
    onError = Color(0xFF3A0808),
    errorContainer = Color(0xFF4C181B),
    onErrorContainer = Color(0xFFFFDADA),
)

private val LightScheme = lightColorScheme(
    primary = Palette.AccentBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E8FF),
    onPrimaryContainer = Color(0xFF102463),
    secondary = Color(0xFF4B5E94),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8EDFA),
    onSecondaryContainer = Color(0xFF1B2748),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF14161C),
    surface = Color(0xFFF4F6FA),
    onSurface = Color(0xFF14161C),
    surfaceVariant = Color(0xFFE6EAF3),
    onSurfaceVariant = Color(0xFF5D6579),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEF1F7),
    surfaceContainerHighest = Color(0xFFE4E8F1),
    outline = Color(0xFF9EA6BA),
    outlineVariant = Color(0xFFD8DEE9),
)

@Composable
fun MySchoolTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    amoledBlack: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current

    var scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> DarkScheme
        else -> LightScheme
    }

    if (isDark && amoledBlack) {
        scheme = scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF090A0D),
            surfaceContainer = Color(0xFF121318),
            surfaceContainerHigh = Color(0xFF1A1C23),
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(),
        content = content,
    )
}
