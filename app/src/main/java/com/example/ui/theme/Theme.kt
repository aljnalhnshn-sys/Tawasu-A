package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.models.AppLanguage
import com.example.models.ThemePreference
import com.example.ui.localization.AppStrings
import com.example.ui.localization.ArabicStrings
import com.example.ui.localization.EnglishStrings

private val TawasolDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = DarkEmeraldOnPrimaryContainer,
    secondary = DarkEmeraldSecondary,
    onSecondary = DarkEmeraldOnSecondary,
    secondaryContainer = DarkEmeraldSecondaryContainer,
    onSecondaryContainer = DarkEmeraldOnSecondaryContainer,
    tertiary = EmeraldTertiary,
    onTertiary = EmeraldOnTertiary,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorCrimson,
    onError = Color.White
)

private val TawasolLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = EmeraldSecondary,
    onSecondary = EmeraldOnSecondary,
    secondaryContainer = EmeraldSecondaryContainer,
    onSecondaryContainer = EmeraldOnSecondaryContainer,
    tertiary = EmeraldTertiary,
    onTertiary = EmeraldOnTertiary,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorCrimson,
    onError = Color.White
)

val TawasolShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class TawasolExtendedColors(
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val readReceipt: Color,
    val onlineDot: Color,
    val warningBanner: Color
)

val LocalTawasolColors = staticCompositionLocalOf {
    TawasolExtendedColors(
        outgoingBubble = OutgoingBubbleLight,
        onOutgoingBubble = OutgoingBubbleTextLight,
        incomingBubble = IncomingBubbleLight,
        onIncomingBubble = IncomingBubbleTextLight,
        readReceipt = ReadReceiptBlueMint,
        onlineDot = OnlineEmeraldDot,
        warningBanner = WarningAmber
    )
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { ArabicStrings }

@Composable
fun TawasolTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    language: AppLanguage = AppLanguage.ARABIC,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (isDark) TawasolDarkColorScheme else TawasolLightColorScheme
    val extendedColors = if (isDark) {
        TawasolExtendedColors(
            outgoingBubble = OutgoingBubbleDark,
            onOutgoingBubble = OutgoingBubbleTextDark,
            incomingBubble = IncomingBubbleDark,
            onIncomingBubble = IncomingBubbleTextDark,
            readReceipt = ReadReceiptBlueMint,
            onlineDot = OnlineEmeraldDot,
            warningBanner = WarningAmber
        )
    } else {
        TawasolExtendedColors(
            outgoingBubble = OutgoingBubbleLight,
            onOutgoingBubble = OutgoingBubbleTextLight,
            incomingBubble = IncomingBubbleLight,
            onIncomingBubble = IncomingBubbleTextLight,
            readReceipt = ReadReceiptBlueMint,
            onlineDot = OnlineEmeraldDot,
            warningBanner = WarningAmber
        )
    }

    val layoutDirection = if (language == AppLanguage.ARABIC) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }
    val strings = if (language == AppLanguage.ARABIC) ArabicStrings else EnglishStrings

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalTawasolColors provides extendedColors,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TawasolTypography,
            shapes = TawasolShapes,
            content = content
        )
    }
}
