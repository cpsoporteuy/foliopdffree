package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class FolioPalette(
    val canvas: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val hairline: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val danger: Color = Color(0xFFDC2626)
)

val DarkPalette = FolioPalette(
    canvas = Color(0xFF0E1116),
    surface = Color(0xFF151A22),
    surfaceSubtle = Color(0xFF1D2430),
    hairline = Color(0x17E8ECF2),
    ink = Color(0xFFE8ECF2),
    inkMuted = Color(0xFF939FAE),
    accent = Color(0xFF60A5FA)
)

val LightPalette = FolioPalette(
    canvas = Color(0xFFF6F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFECEFF4),
    hairline = Color(0x1714181F),
    ink = Color(0xFF14181F),
    inkMuted = Color(0xFF5A6475),
    accent = Color(0xFF1D4ED8)
)

val PeachPalette = FolioPalette(
    canvas = Color(0xFFF6E7D7),
    surface = Color(0xFFFDF4EA),
    surfaceSubtle = Color(0xFFECD8C5),
    hairline = Color(0x247A4E33),
    ink = Color(0xFF2E2018),
    inkMuted = Color(0xFF705545),
    accent = Color(0xFF9A5533)
)

val SepiaReaderCanvas = Color(0xFFF4ECD8)
val SepiaReaderInk = Color(0xFF2C2113)
val SoftDarkReaderCanvas = Color(0xFF11151B)
val SoftDarkReaderInk = Color(0xFFDCE1E8)
val LogoCardBg = Color(0xFF151A22)
val LogoBackSheet = Color(0xFF1B2330)
val LogoFrontSheet = Color(0xFF1D2430)
val LogoAccentBlue = Color(0xFF60A5FA)
val LogoLinePrimary = Color(0xFFE8ECF2)
val LogoLineSecondary = Color(0xFF939FAE)
