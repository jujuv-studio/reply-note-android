package com.jujuv.replynote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.R

/**
 * v2.5 — **C. 에디토리얼 웜 크림 (Editorial Warm Cream)** 팔레트.
 * 아이보리 페이퍼 + 먹색 잉크 + 딥 테라코타 + 세이지 그린 + 연성체(Yeon Sung) 간판.
 *
 * 기존 화면·컴포넌트가 쓰는 색 이름(Navy · NavyCard · Gold · Cream …)은 그대로 두고
 * 값만 웜 크림 팔레트로 바꿔, 앱 전체가 같은 종이·잉크 톤으로 통일됩니다.
 * (노란색 계열 색은 하나도 남기지 않았습니다)
 */
// ── C. 에디토리얼 웜 크림 핵심 색 ─────────────────────────────────────────────
val WarmBg = Color(0xFFF5F1EA)        // 배경 — 아이보리 페이퍼
val WarmCard = Color(0xFFFDFBF7)      // 카드 — 웜 화이트
val WarmBorder = Color(0xFFE2DACD)    // 테두리 — 부드러운 웜 그레이
val Ink = Color(0xFF221E1B)           // 본문 잉크 — 먹색
val Taupe = Color(0xFF786E63)         // 보조 텍스트 — 웜 토프
val Terracotta = Color(0xFFC05C3E)    // 메인 포인트 — 딥 테라코타
val TerracottaDeep = Color(0xFFAE3F2B) // 경고·위험 — 진한 테라코타
val TerracottaTint = Color(0xFFF3E5DF) // 테라코타 옅은 배경 (칩·배지)
val Sage = Color(0xFF52796F)          // 보조 포인트 — 세이지 그린 (안전·긍정)
val SageTint = Color(0xFFE3ECE9)      // 세이지 옅은 배경 (안전 배지)
val ChipBg = Color(0xFFEFEAE1)        // 칩 배경
val ChipText = Color(0xFF5C5248)      // 칩 텍스트
val SegmentTrack = Color(0xFFEEE9E0)  // 세그먼트 스위치 트랙
val NavyDeepWarm = Color(0xFFF7F2E9)  // 카드 안쪽 면 (결과 문장 카드 등)
val TrackWarm = Color(0xFFE7DFD2)     // 게이지 빈 칸 트랙

// ── 기존 이름 호환 별칭 (다른 화면·컴포넌트 코드 수정 없이 같은 팔레트 적용) ──
val Navy = WarmBg
val NavyCard = WarmCard
val NavyChip = ChipBg
val NavyDeep = NavyDeepWarm
val Gold = Terracotta
val Cream = Ink
val Mint = Sage
val Coral = TerracottaDeep
val TextMain = Ink
val TextMuted = Taupe
val LineSoft = WarmBorder
val GoldDim = TerracottaTint

/** 제목·간판 전용 디스플레이 폰트 — `res/font/yeon_sung.ttf` (연성, SIL OFL 1.1). 없으면 기본 폰트로 폴백. */
val YeonSungDisplay: FontFamily = FontFamily(
    Font(R.font.yeon_sung, FontWeight.Normal),
    Font(R.font.yeon_sung, FontWeight.Bold)
)

private val ReplyColors = lightColorScheme(
    primary = Terracotta,
    onPrimary = WarmCard,
    primaryContainer = TerracottaTint,
    onPrimaryContainer = Ink,
    secondary = Sage,
    onSecondary = WarmCard,
    secondaryContainer = SageTint,
    onSecondaryContainer = Ink,
    background = WarmBg,
    onBackground = Ink,
    surface = WarmCard,
    onSurface = Ink,
    surfaceVariant = ChipBg,
    onSurfaceVariant = Taupe,
    outline = WarmBorder,
    error = TerracottaDeep,
    onError = WarmCard
)

/** 제목(간판)에만 연성체를 쓰는 타이포그래피. 본문은 기기 기본 폰트를 그대로 씁니다. */
private val ReplyTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = YeonSungDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = YeonSungDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        letterSpacing = 0.sp
    )
)

@Composable
fun ReplyNoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ReplyColors,
        typography = ReplyTypography,
        content = content
    )
}
