package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.example.R

@Immutable
data class DevenColorPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassSurface: Color,
    val glassHighlight: Color,
    val borderSubtle: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val diffRemove: Color,
    val info: Color,
    val onAccent: Color
)

// Soft iOS / ChatGPT Matte Charcoal Dark Palette (Surface Hierarchy, Zero Neon)
val MatteCharcoalDarkPalette = DevenColorPalette(
    background = Color(0xFF0F1115),
    surface = Color(0xFF181B21),
    surfaceElevated = Color(0xFF232731),
    glassSurface = Color(0xF5181B21),
    glassHighlight = Color(0x12FFFFFF),
    borderSubtle = Color(0xFF272C37),
    primaryAccent = Color(0xFF3B82F6),   // Calm Apple/ChatGPT Blue
    secondaryAccent = Color(0xFF6366F1), // Soft Indigo
    tertiaryAccent = Color(0xFF0EA5E9),  // Calm Sky
    primaryText = Color(0xFFF3F4F6),
    secondaryText = Color(0xFF9CA3AF),
    mutedText = Color(0xFF6B7280),
    success = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    diffRemove = Color(0xFFFF6B6B),
    info = Color(0xFF38BDF8),
    onAccent = Color.White
)

// Clean Apple iOS / Paper Light Palette
val CleanPaperLightPalette = DevenColorPalette(
    background = Color(0xFFF4F5F7),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFECEEF2),
    glassSurface = Color(0xF7FFFFFF),
    glassHighlight = Color(0x0A000000),
    borderSubtle = Color(0xFFE5E7EB),
    primaryAccent = Color(0xFF007AFF),   // Apple System Blue
    secondaryAccent = Color(0xFF5856D6), // Apple Indigo
    tertiaryAccent = Color(0xFF0284C7),  // Deep Crisp Sky
    primaryText = Color(0xFF111318),
    secondaryText = Color(0xFF525866),
    mutedText = Color(0xFF838B99),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    diffRemove = Color(0xFFB91C1C),
    info = Color(0xFF0284C7),
    onAccent = Color.White
)

private val activePalette: DevenColorPalette
    get() = if (L.isDarkTheme) MatteCharcoalDarkPalette else CleanPaperLightPalette

// Reactive theme tokens consumed across all screens and components.
val VoidemBackground: Color get() = activePalette.background
val VoidemSurface: Color get() = activePalette.surface
val VoidemSurfaceElevated: Color get() = activePalette.surfaceElevated
val VoidemGlassSurface: Color get() = activePalette.glassSurface
val VoidemGlassHighlight: Color get() = activePalette.glassHighlight
val VoidemBorderSubtle: Color get() = activePalette.borderSubtle
val VoidemPrimaryAccent: Color get() = activePalette.primaryAccent
val VoidemSecondaryAccent: Color get() = activePalette.secondaryAccent
val VoidemNeonCyan: Color get() = activePalette.tertiaryAccent
val VoidemPrimaryText: Color get() = activePalette.primaryText
val VoidemSecondaryText: Color get() = activePalette.secondaryText
val VoidemMutedText: Color get() = activePalette.mutedText
val VoidemSuccess: Color get() = activePalette.success
val VoidemWarning: Color get() = activePalette.warning
val VoidemDanger: Color get() = activePalette.danger
val VoidemDiffRemove: Color get() = activePalette.diffRemove
val VoidemInfo: Color get() = activePalette.info
val VoidemOnAccent: Color get() = activePalette.onAccent

@OptIn(ExperimentalTextApi::class)
private fun buildVariableFontFamily(resId: Int, weights: List<FontWeight>): FontFamily {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        FontFamily(
            weights.map { weight ->
                Font(
                    resId = resId,
                    weight = weight,
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(weight.weight)
                    )
                )
            }
        )
    } else {
        FontFamily(weights.map { weight -> Font(resId = resId, weight = weight) })
    }
}

private val StandardWeights = listOf(
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.SemiBold,
    FontWeight.Bold,
    FontWeight.ExtraBold
)

// Bundled Local Google Fonts with Variable Weight Support:
// Vazirmatn (Persian) + Plus Jakarta Sans (Latin) + JetBrains Mono
val PersianFontFamily: FontFamily = buildVariableFontFamily(R.font.vazirmatn, StandardWeights)

val LatinFontFamily: FontFamily = buildVariableFontFamily(R.font.plus_jakarta_sans, StandardWeights)

val AppFontFamily: FontFamily
    get() = if (L.isPersian) PersianFontFamily else LatinFontFamily

val MonoFontFamily: FontFamily = buildVariableFontFamily(
    R.font.jetbrains_mono,
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold)
)

fun buildDevenTypography(isPersian: Boolean): Typography {
    val activeFamily = if (isPersian) PersianFontFamily else LatinFontFamily
    return Typography(
        headlineLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = if (isPersian) 36.sp else 32.sp,
            letterSpacing = if (isPersian) 0.sp else (-0.4).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = if (isPersian) 32.sp else 28.sp,
            letterSpacing = if (isPersian) 0.sp else (-0.25).sp
        ),
        titleLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            lineHeight = if (isPersian) 28.sp else 24.sp
        ),
        titleMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = if (isPersian) 25.sp else 22.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = if (isPersian) 26.sp else 23.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp,
            lineHeight = if (isPersian) 24.sp else 21.sp
        ),
        labelLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 20.sp
        ),
        labelMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            lineHeight = 17.sp
        )
    )
}

val DevenPersianTypography: Typography = buildDevenTypography(isPersian = true)
val DevenLatinTypography: Typography = buildDevenTypography(isPersian = false)
val DevenLuxuryTypography: Typography = DevenPersianTypography

@Immutable
data class StringResources(
    val langName: String = "فارسی",
    val isPersian: Boolean = true
)

private val PersianStringResources = StringResources(langName = "فارسی", isPersian = true)
private val EnglishStringResources = StringResources(langName = "English", isPersian = false)

val LocalStrings = staticCompositionLocalOf { PersianStringResources }

object L {
    var isPersian by mutableStateOf(true)
    var isDarkTheme by mutableStateOf(true)
    var isAdvancedProMode by mutableStateOf(false)

    val appName: String get() = "DEVEN"
    val osSubtitle: String
        get() = if (isAdvancedProMode) {
            if (isPersian) "حالت حرفه‌ای" else "Pro Workspace"
        } else {
            if (isPersian) "فضای کار هوشمند" else "AI Workspace"
        }

    val nexusConsole: String get() = if (isPersian) "خانه" else "Home"
    val skillsNav: String get() = if (isPersian) "مهارت‌ها" else "Skills"
    val steroidsNav: String get() = if (isPersian) "استروئید" else "Steroids"
    val orchestrationNav: String get() = if (isPersian) "پردازش زنده" else "Live Flow"
    val promptMcpNav: String get() = if (isPersian) "استودیو" else "Studio"
    val archiveVaultNav: String get() = if (isPersian) "خزانه" else "Vault"
    val projects: String get() = if (isPersian) "پروژه‌ها" else "Projects"
    val aiCouncil: String get() = if (isPersian) "شورا" else "Council"
    val sharedChannels: String get() = if (isPersian) "کانال‌های هم‌اندیشی" else "Roundtable"
    val workflowBuilder: String get() = if (isPersian) "اتوماسیون" else "Workflows"
    val memory: String get() = if (isPersian) "حافظه معنایی" else "Semantic Memory"
    val subsystemsHub: String get() = if (isPersian) "هسته و زیرسیستم‌ها" else "Subsystems"

    val orchestrationTitle: String get() = if (isPersian) "هماهنگی و اجرای همزمان عامل‌ها" else "Multi-Agent Orchestrator"
    val orchestrationSubtitle: String get() = if (isPersian) "اجرای موازی وظایف، ترکیب نتایج شورا و پایش زنده" else "Parallel specialist streams & council synthesis"
    val concurrentStreamsTitle: String get() = if (isPersian) "جریان‌های پردازش موازی" else "Concurrent Streams"
    val unifiedSynthesis: String get() = if (isPersian) "جمع‌بندی نهایی شورای هوش مصنوعی" else "Unified Council Synthesis"
    val copyResult: String get() = if (isPersian) "کپی خروجی" else "Copy Output"
    val activeStreams: String get() = if (isPersian) "فعال" else "Active"
    val totalTokensLabel: String get() = if (isPersian) "توکن‌ها" else "Tokens"
    val avgLatencyLabel: String get() = if (isPersian) "سرعت پاسخ" else "Latency"
}

private val DevenDarkColorScheme = darkColorScheme(
    primary = MatteCharcoalDarkPalette.primaryAccent,
    secondary = MatteCharcoalDarkPalette.secondaryAccent,
    tertiary = MatteCharcoalDarkPalette.tertiaryAccent,
    background = MatteCharcoalDarkPalette.background,
    surface = MatteCharcoalDarkPalette.surface,
    surfaceVariant = MatteCharcoalDarkPalette.surfaceElevated,
    surfaceContainerLowest = Color(0xFF0B0D11),
    surfaceContainerLow = Color(0xFF14171D),
    surfaceContainer = MatteCharcoalDarkPalette.surface,
    surfaceContainerHigh = MatteCharcoalDarkPalette.surfaceElevated,
    surfaceContainerHighest = Color(0xFF2B303C),
    outline = MatteCharcoalDarkPalette.borderSubtle,
    outlineVariant = Color(0xFF2D3340),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = MatteCharcoalDarkPalette.primaryText,
    onSurface = MatteCharcoalDarkPalette.primaryText,
    onSurfaceVariant = MatteCharcoalDarkPalette.secondaryText,
    error = MatteCharcoalDarkPalette.danger
)

private val DevenLightColorScheme = lightColorScheme(
    primary = CleanPaperLightPalette.primaryAccent,
    secondary = CleanPaperLightPalette.secondaryAccent,
    tertiary = CleanPaperLightPalette.tertiaryAccent,
    background = CleanPaperLightPalette.background,
    surface = CleanPaperLightPalette.surface,
    surfaceVariant = CleanPaperLightPalette.surfaceElevated,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFF1F3F6),
    surfaceContainerHigh = CleanPaperLightPalette.surfaceElevated,
    surfaceContainerHighest = Color(0xFFE3E6EC),
    outline = CleanPaperLightPalette.borderSubtle,
    outlineVariant = Color(0xFFD8DCE4),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = CleanPaperLightPalette.primaryText,
    onSurface = CleanPaperLightPalette.primaryText,
    onSurfaceVariant = CleanPaperLightPalette.secondaryText,
    error = CleanPaperLightPalette.danger
)

@Composable
fun DevoidNexusTheme(
    isPersian: Boolean = L.isPersian,
    isDarkTheme: Boolean = L.isDarkTheme,
    content: @Composable () -> Unit
) {
    if (L.isPersian != isPersian) L.isPersian = isPersian
    if (L.isDarkTheme != isDarkTheme) L.isDarkTheme = isDarkTheme

    val strings = if (isPersian) PersianStringResources else EnglishStringResources
    val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
    val colorScheme = if (isDarkTheme) DevenDarkColorScheme else DevenLightColorScheme
    val typography = if (isPersian) DevenPersianTypography else DevenLatinTypography

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
