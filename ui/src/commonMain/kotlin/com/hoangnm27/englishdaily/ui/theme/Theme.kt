package com.hoangnm27.englishdaily.ui.theme

import com.hoangnm27.englishdaily.ui.res.Res
import com.hoangnm27.englishdaily.ui.res.bitter
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.Pillar

/*
 * BiKid's English - retro palette built on matte titanium tones.
 *
 * Brand colours (the owner's choice): matte titanium red, matte titanium bronze-gold, matte titanium grey.
 * Learning-friendly choices around them:
 *  - Low saturation everywhere: muted colours tire the eyes less in long study sessions than bright ones.
 *  - Warm paper background instead of pure white (less glare); warm graphite instead of black in dark mode.
 *  - Red and bronze are kept for actions and highlights, where a warm colour draws attention.
 *  - A muted retro teal carries reading-heavy and "correct" states, because blue-green tones are calm and
 *    help sustained focus.
 */

// Brand tones
val TitanRed = Color(0xFF9E4A42)
val TitanBronze = Color(0xFFB08A55)
val TitanGrey = Color(0xFF6E6C69)
val RetroTeal = Color(0xFF3F7A74)
val Paper = Color(0xFFF3EEE4)
val Graphite = Color(0xFF1F1E1C)

// Feedback colours, muted to sit in the same family. These are the fills; text and borders read the theme's
// [ExtColors] through [Good], [Warn] and [Bad] below, which are dark enough on paper and light enough on graphite.
val GoodFill = Color(0xFF4E8A5A)
val WarnFill = Color(0xFFC0852F)
val BadFill = Color(0xFFB0473D)

/**
 * Feedback colours per theme. The text colours ([good], [warn], [bad]) keep at least 4.5:1 against the background,
 * the surfaces and the card containers of their scheme (checked by ThemeContrastTest). Containers carry an icon or
 * a word as well, never colour alone.
 */
@Immutable
data class ExtColors(
    val good: Color, val warn: Color, val bad: Color,
    val goodContainer: Color, val onGoodContainer: Color,
    val warnContainer: Color, val onWarnContainer: Color,
    val badContainer: Color, val onBadContainer: Color,
    /** Pillar colours: at least 3:1 on the theme's surfaces (bars, nodes, icons), see [pillarColor]. */
    val pillars: PillarColors,
)

/**
 * One colour per learning pillar for one theme, plus [onPillar] for a numeral or icon drawn on a filled pillar
 * shape (at least 4.5:1 against every pillar). Same hues in both themes; the dark set is lighter, so it still
 * reaches 3:1 on graphite, and [onPillar] turns dark there.
 */
@Immutable
data class PillarColors(
    val pronunciation: Color, val grammar: Color, val vocab: Color,
    val listening: Color, val speaking: Color, val neutral: Color, val onPillar: Color,
) {
    val all get() = listOf(pronunciation, grammar, vocab, listening, speaking, neutral)
}

val LightExt = ExtColors(
    good = Color(0xFF2E6B3A), warn = Color(0xFF85540F), bad = Color(0xFF9A3A31),
    goodContainer = Color(0xFFD5EBD6), onGoodContainer = Color(0xFF12361A),
    warnContainer = Color(0xFFF5E3C2), onWarnContainer = Color(0xFF3D2805),
    badContainer = Color(0xFFF6D9D4), onBadContainer = Color(0xFF4A1712),
    pillars = PillarColors(
        pronunciation = TitanRed, grammar = RetroTeal, vocab = Color(0xFF8D6E42),
        listening = Color(0xFF52708C), speaking = Color(0xFFAC5E3A), neutral = TitanGrey,
        onPillar = Color.White,
    ),
)

val DarkExt = ExtColors(
    good = Color(0xFF8CC79A), warn = Color(0xFFE3B36A), bad = Color(0xFFF0A096),
    goodContainer = Color(0xFF2C4A33), onGoodContainer = Color(0xFFD3EED8),
    warnContainer = Color(0xFF4D3A1A), onWarnContainer = Color(0xFFF6E2BD),
    badContainer = Color(0xFF5A2A25), onBadContainer = Color(0xFFFADAD5),
    pillars = PillarColors(
        pronunciation = Color(0xFFC1736B), grammar = Color(0xFF4D958D), vocab = TitanBronze,
        listening = Color(0xFF6D8CA9), speaking = Color(0xFFC47450), neutral = Color(0xFF8A8885),
        onPillar = Graphite,
    ),
)

/** Light by default, so the kids theme and previews (which provide nothing) still get readable colours. */
val LocalExtColors = staticCompositionLocalOf { LightExt }

val MaterialTheme.ext: ExtColors
    @Composable @ReadOnlyComposable get() = LocalExtColors.current

/** "Correct" text and border colour of the current theme. */
val Good: Color @Composable @ReadOnlyComposable get() = LocalExtColors.current.good
/** "Almost" text colour of the current theme. */
val Warn: Color @Composable @ReadOnlyComposable get() = LocalExtColors.current.warn
/** "Wrong" text and border colour of the current theme. */
val Bad: Color @Composable @ReadOnlyComposable get() = LocalExtColors.current.bad
val Gold = Color(0xFFC9A25E)

/** Kept for older call sites; now the brand red. */
val Indigo = TitanRed

/** Titan red, retro teal, titan bronze, slate blue, burnt orange; lightness per theme (see [PillarColors]). */
@Composable @ReadOnlyComposable
fun pillarColor(p: Pillar?): Color = LocalExtColors.current.pillars.let {
    when (p) {
        Pillar.PRONUNCIATION -> it.pronunciation
        Pillar.GRAMMAR -> it.grammar
        Pillar.VOCAB -> it.vocab
        Pillar.LISTENING -> it.listening
        Pillar.SPEAKING -> it.speaking
        null -> it.neutral
    }
}

/** The band of a CEFR level for its badge: A1-A2 basic, B1-B2 intermediate, C1-C2 advanced, anything else other. */
enum class LevelBand { Basic, Intermediate, Advanced, Other }

fun levelBand(level: String): LevelBand = when (level.trim().firstOrNull()?.uppercaseChar()) {
    'A' -> LevelBand.Basic
    'B' -> LevelBand.Intermediate
    'C' -> LevelBand.Advanced
    else -> LevelBand.Other
}

/** The one colour of a level badge (Grammar, Dictation, Email, Global, Personas, Việt sang Anh): teal, bronze, titan red by band. */
@Composable @ReadOnlyComposable
fun levelColor(level: String): Color = when (levelBand(level)) {
    LevelBand.Basic -> RetroTeal
    LevelBand.Intermediate -> TitanBronze
    LevelBand.Advanced -> TitanRed
    LevelBand.Other -> MaterialTheme.colorScheme.primary
}

/** Colour for a numeral or icon drawn on a filled [pillarColor] shape. */
val OnPillar: Color @Composable @ReadOnlyComposable get() = LocalExtColors.current.pillars.onPillar

val LightScheme = lightColorScheme(
    primary = TitanRed,
    onPrimary = Color(0xFFFFF8F0),
    primaryContainer = Color(0xFFEBD3CB),
    onPrimaryContainer = Color(0xFF3E1A16),
    secondary = TitanBronze,
    onSecondary = Color(0xFF2A2116),
    secondaryContainer = Color(0xFFEDDFC6),
    onSecondaryContainer = Color(0xFF3A2D18),
    tertiary = RetroTeal,
    onTertiary = Color(0xFFF2FBF9),
    tertiaryContainer = Color(0xFFCFE3DF),
    onTertiaryContainer = Color(0xFF132E2B),
    background = Paper,
    onBackground = Color(0xFF2B2926),
    surface = Color(0xFFF8F4EC),
    onSurface = Color(0xFF2B2926),
    surfaceVariant = Color(0xFFE6E0D5),
    onSurfaceVariant = Color(0xFF5C5853),
    surfaceContainerLowest = Color(0xFFFCF9F3),
    surfaceContainerLow = Color(0xFFF5F0E7),
    surfaceContainer = Color(0xFFEFE9DE),
    surfaceContainerHigh = Color(0xFFE9E3D8),
    surfaceContainerHighest = Color(0xFFE3DCD0),
    outline = Color(0xFF8D877E),
    outlineVariant = Color(0xFFCFC7BA),
    error = BadFill,
)

val DarkScheme = darkColorScheme(
    primary = Color(0xFFD98C80),
    onPrimary = Color(0xFF3E1A16),
    primaryContainer = Color(0xFF6E332D),
    onPrimaryContainer = Color(0xFFF6DDD6),
    secondary = Color(0xFFD5B583),
    onSecondary = Color(0xFF3A2D18),
    secondaryContainer = Color(0xFF5C4828),
    onSecondaryContainer = Color(0xFFF2E3C9),
    tertiary = Color(0xFF8CC2BA),
    onTertiary = Color(0xFF132E2B),
    tertiaryContainer = Color(0xFF2C5550),
    onTertiaryContainer = Color(0xFFD3EBE7),
    background = Graphite,
    onBackground = Color(0xFFEAE4DA),
    surface = Color(0xFF252321),
    onSurface = Color(0xFFEAE4DA),
    surfaceVariant = Color(0xFF3A3734),
    onSurfaceVariant = Color(0xFFC4BDB2),
    surfaceContainerLowest = Color(0xFF1A1918),
    surfaceContainerLow = Color(0xFF242220),
    surfaceContainer = Color(0xFF2A2826),
    surfaceContainerHigh = Color(0xFF33302D),
    surfaceContainerHighest = Color(0xFF3D3A36),
    outline = Color(0xFF8F887E),
    outlineVariant = Color(0xFF4A4642),
    error = Color(0xFFE08A80),
)

// Retro feel: the Bitter slab serif (SIL OFL 1.1, full Vietnamese coverage) for headings,
// the phone's own font for reading text.
// Compose resources load fonts in composition, so the family is built inside the themes.
@Composable
private fun displayFamily() = FontFamily(
    org.jetbrains.compose.resources.Font(Res.font.bitter, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    org.jetbrains.compose.resources.Font(Res.font.bitter, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)
// Small roles start from the Material 3 defaults (weights and line-height style kept) and are raised for an
// A2 reader: 11-12sp instructions and captions are the text most likely to be skipped.
private val M3 = Typography()
val AppTypography = appTypography(FontFamily.Default)
fun appTypography(Display: FontFamily) = Typography(
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 21.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = M3.bodySmall.copy(fontFamily = FontFamily.Default, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
    labelMedium = M3.labelMedium.copy(fontFamily = FontFamily.Default, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.5.sp),
    labelSmall = M3.labelSmall.copy(fontFamily = FontFamily.Default, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
)

@Composable
fun EnglishDailyTheme(darkMode: String = "system", content: @Composable () -> Unit) {
    val dark = when (darkMode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    // No dynamic (wallpaper) colours: the retro brand palette is the design.
    CompositionLocalProvider(LocalExtColors provides if (dark) DarkExt else LightExt) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = appTypography(displayFamily()), shapes = AppShapes, content = content)
    }
}

// Kids: the same retro family, warmer and brighter, light by day (and dark in the evening if a parent chooses), with bigger type and rounder shapes.
// High contrast text on cream keeps it easy to read for early readers.
// Coral and teal carry white text and are also drawn as text on the cream background: both reach 4.5:1 for either use
// (KidsContrastTest). The 3.20.0 values (0xFFD9543F, 0xFF23897C) gave white on coral 3.97:1 and on teal 4.25:1.
val KidCoral = Color(0xFFC2402B)
val KidSun = Color(0xFFF0B13A)
val KidTeal = Color(0xFF1C7A6D)
val KidSky = Color(0xFF3F7FBF)
val KidGrape = Color(0xFF8A5BB8)
val KidLeaf = Color(0xFF5E9E3A)

internal val KidsLight = lightColorScheme(
    primary = KidCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCD3),
    onPrimaryContainer = Color(0xFF4A140B),
    secondary = KidSun,
    onSecondary = Color(0xFF3A2800),
    secondaryContainer = Color(0xFFFFE9B8),
    onSecondaryContainer = Color(0xFF3A2800),
    tertiary = KidTeal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC6EDE6),
    onTertiaryContainer = Color(0xFF00201C),
    background = Color(0xFFFFF7E8),
    onBackground = Color(0xFF2B2420),
    surface = Color(0xFFFFFBF3),
    onSurface = Color(0xFF2B2420),
    surfaceVariant = Color(0xFFF3E7D3),
    onSurfaceVariant = Color(0xFF5A4E44),
    surfaceContainerLowest = Color(0xFFFFFDF8),
    surfaceContainerLow = Color(0xFFFFF3DF),
    surfaceContainer = Color(0xFFFCEBD0),
    // Dialogs (high) and switches (highest) read these: warm cream, not the baseline lavender. High stays light enough for
    // the coral dialog buttons to reach 4.5:1.
    surfaceContainerHigh = Color(0xFFFEEFD6),
    surfaceContainerHighest = Color(0xFFF6DAB4),
    inverseSurface = Color(0xFF3B312A),
    inverseOnSurface = Color(0xFFFFF1DC),
    inversePrimary = Color(0xFFFF9C88),
    outline = Color(0xFF9A8B7C),
    outlineVariant = Color(0xFFE5D5BE),
    error = BadFill,
)

/**
 * The kids scheme for the evening (the parent's switch, 19:00 to 06:00): warm brown, not black, with every role the light scheme
 * sets. KidsContrastTest keeps each text pair at 4.5:1 and the outline at 3:1.
 */
internal val KidsNight = darkColorScheme(
    primary = Color(0xFFFF8A75),
    onPrimary = Color(0xFF3A0A02),
    primaryContainer = Color(0xFF5C2318),
    onPrimaryContainer = Color(0xFFFFDCD3),
    secondary = Color(0xFFF0B13A),
    onSecondary = Color(0xFF3A2800),
    secondaryContainer = Color(0xFF5A4310),
    onSecondaryContainer = Color(0xFFFFE9B8),
    tertiary = Color(0xFF5FCDBE),
    onTertiary = Color(0xFF00201C),
    tertiaryContainer = Color(0xFF17504A),
    onTertiaryContainer = Color(0xFFC6EDE6),
    background = Color(0xFF2A211B),
    onBackground = Color(0xFFF4E9DC),
    surface = Color(0xFF302620),
    onSurface = Color(0xFFF4E9DC),
    surfaceVariant = Color(0xFF4A3D32),
    onSurfaceVariant = Color(0xFFCDBFB0),
    surfaceContainerLowest = Color(0xFF241B16),
    surfaceContainerLow = Color(0xFF352A21),
    surfaceContainer = Color(0xFF3D3027),
    // Dialogs and switches read these: warm brown, not the baseline grey.
    surfaceContainerHigh = Color(0xFF463829),
    surfaceContainerHighest = Color(0xFF504234),
    inverseSurface = Color(0xFFF4E9DC),
    inverseOnSurface = Color(0xFF2A211B),
    inversePrimary = Color(0xFFC2402B),
    outline = Color(0xFF8A7A6A),
    outlineVariant = Color(0xFF4A3D32),
    error = Color(0xFFFF9A8B),
)

val KidsTypography = kidsTypography(FontFamily.Default)
fun kidsTypography(Display: FontFamily) = Typography(
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 34.sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 28.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    bodyLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
)

private val KidsShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

/** The kids theme: light, or the [KidsNight] scheme when [night] is on (the feedback colours follow it). */
@Composable
fun KidsTheme(night: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtColors provides if (night) DarkExt else LightExt) {
        MaterialTheme(colorScheme = if (night) KidsNight else KidsLight, typography = kidsTypography(displayFamily()), shapes = KidsShapes) {
            // The kids tree has no Surface of its own: without this, LocalContentColor stays black and plain Text is unreadable on the night background.
            Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, content = content)
        }
    }
}
