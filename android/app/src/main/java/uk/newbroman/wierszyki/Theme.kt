package uk.newbroman.wierszyki

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.sp

/* The colours of the web page, gold on dark brown, and the same gold on cream for daylight. */

private val Dark = darkColorScheme(
    primary = Color(0xFFF5C842), onPrimary = Color(0xFF2A1D00), primaryContainer = Color(0xFF4F3B05), onPrimaryContainer = Color(0xFFFFE9A8),
    secondary = Color(0xFFD9C49C), onSecondary = Color(0xFF2C2108), secondaryContainer = Color(0xFF4A3A1C), onSecondaryContainer = Color(0xFFF7E8C6),
    tertiary = Color(0xFF93D494), onTertiary = Color(0xFF0B3812), tertiaryContainer = Color(0xFF1F4A24), onTertiaryContainer = Color(0xFFC3F2C1),
    error = Color(0xFFFFB4AB), onError = Color(0xFF5B1310), errorContainer = Color(0xFF6B2520), onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF1A1208), onBackground = Color(0xFFF2E7D0), surface = Color(0xFF1A1208), onSurface = Color(0xFFF2E7D0),
    surfaceVariant = Color(0xFF3A2C18), onSurfaceVariant = Color(0xFFD2C3A5), outline = Color(0xFF9F8E6F), outlineVariant = Color(0xFF4C3D25),
    surfaceContainerLowest = Color(0xFF140D05), surfaceContainerLow = Color(0xFF22180C), surfaceContainer = Color(0xFF281D0F),
    surfaceContainerHigh = Color(0xFF332614), surfaceContainerHighest = Color(0xFF3E301C), surfaceTint = Color(0xFFF5C842),
    inverseSurface = Color(0xFFF2E7D0), inverseOnSurface = Color(0xFF2C2110), inversePrimary = Color(0xFF765800)
)

private val Light = lightColorScheme(
    primary = Color(0xFF765800), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFFFE08A), onPrimaryContainer = Color(0xFF251A00),
    secondary = Color(0xFF6A5C3E), onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFF3DFB8), onSecondaryContainer = Color(0xFF231A04),
    tertiary = Color(0xFF2B6A32), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFC0EFBD), onTertiaryContainer = Color(0xFF002106),
    error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF), errorContainer = Color(0xFFFFDAD5), onErrorContainer = Color(0xFF410001),
    background = Color(0xFFFFF9EE), onBackground = Color(0xFF211A0D), surface = Color(0xFFFFF9EE), onSurface = Color(0xFF211A0D),
    surfaceVariant = Color(0xFFEFE1C6), onSurfaceVariant = Color(0xFF54472E), outline = Color(0xFF85775B), outlineVariant = Color(0xFFD9C9A8),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFCF3E2), surfaceContainer = Color(0xFFF8EDD8),
    surfaceContainerHigh = Color(0xFFF2E6CE), surfaceContainerHighest = Color(0xFFECDFC4), surfaceTint = Color(0xFF765800),
    inverseSurface = Color(0xFF372F20), inverseOnSurface = Color(0xFFFCEFD9), inversePrimary = Color(0xFFF5C842)
)

@OptIn(ExperimentalTextApi::class)
val Playfair = FontFamily(
    Font(R.font.playfair, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.playfair, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.playfair_italic, FontWeight.Normal, FontStyle.Italic, variationSettings = FontVariation.Settings(FontVariation.weight(400)))
)

private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = Playfair, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = Playfair, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Playfair, fontWeight = FontWeight.SemiBold)
    )
}

/** Polish texts: the phone's screen reader then says them in Polish. */
private val POLISH = LocaleList("pl-PL")
val PolishLine = TextStyle(fontFamily = Playfair, fontSize = 21.sp, lineHeight = 31.sp, localeList = POLISH)
val PolishBig = TextStyle(fontFamily = Playfair, fontSize = 26.sp, lineHeight = 36.sp, localeList = POLISH)
val PolishWord = TextStyle(fontFamily = Playfair, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, localeList = POLISH)

@Composable
fun isDark(look: Look) = when (look) { Look.DARK -> true; Look.LIGHT -> false; Look.SYSTEM -> isSystemInDarkTheme() }

@Composable
fun WierszykiTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
