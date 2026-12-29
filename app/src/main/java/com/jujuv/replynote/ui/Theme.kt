package com.jujuv.replynote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 미드나잇 네이비 × 샴페인 골드 (웹 버전과 같은 색 계열)
val Navy = Color(0xFF070D1A)
val NavyCard = Color(0xFF101A2E)
val NavyChip = Color(0xFF18243C)
val NavyDeep = Color(0xFF0C1526)
val Gold = Color(0xFFD9B978)
val Cream = Color(0xFFF4DFA8)
val Mint = Color(0xFF6FD3B0)
val Coral = Color(0xFFF08A7E)
val TextMain = Color(0xFFF2EEE4)
val TextMuted = Color(0xFF9AA3B2)
val LineSoft = Color(0xFF2C3A55)
val GoldDim = Color(0xFF2A2414)

private val ReplyColors = darkColorScheme(
    primary = Gold,
    onPrimary = Navy,
    primaryContainer = GoldDim,
    onPrimaryContainer = Cream,
    secondary = Mint,
    onSecondary = Navy,
    background = Navy,
    onBackground = TextMain,
    surface = NavyCard,
    onSurface = TextMain,
    surfaceVariant = NavyChip,
    onSurfaceVariant = TextMuted,
    outline = LineSoft,
    error = Coral
)

@Composable
fun ReplyNoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ReplyColors, content = content)
}
