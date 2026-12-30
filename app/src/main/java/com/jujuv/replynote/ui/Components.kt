package com.jujuv.replynote.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.i18n.Langs
import com.jujuv.replynote.i18n.UiStrings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 화면 곳곳에서 쓰는 단색 벡터 아이콘 모음.
 * 시스템 이모지 대신 Compose Canvas 로 직접 그려서, 새 아이콘 라이브러리(material-icons-extended 등) 없이도
 * 색·크기를 화면 테마에 맞춰 통일할 수 있습니다.
 */
enum class AppIcon {
    Home,
    Chat,
    Tips,
    Star,
    StarFilled,
    Camera,
    Sparkle,
    Bolt,
    Globe,
    Refresh,
    Close,
    Expand,
    SoundOn,
    SoundOff
}

/** [AppIcon] 하나를 [tint] 단색으로 그립니다. */
@Composable
fun VectorIcon(
    icon: AppIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val unit = minOf(w, h)
        val sw = unit * 0.085f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (icon) {
            AppIcon.Home -> {
                drawPath(
                    Path().apply {
                        moveTo(w * 0.14f, h * 0.50f)
                        lineTo(w * 0.50f, h * 0.15f)
                        lineTo(w * 0.86f, h * 0.50f)
                    },
                    color = tint,
                    style = stroke
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.24f, h * 0.46f)
                        lineTo(w * 0.24f, h * 0.86f)
                        lineTo(w * 0.76f, h * 0.86f)
                        lineTo(w * 0.76f, h * 0.46f)
                    },
                    color = tint,
                    style = stroke
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.42f, h * 0.86f)
                        lineTo(w * 0.42f, h * 0.63f)
                        lineTo(w * 0.58f, h * 0.63f)
                        lineTo(w * 0.58f, h * 0.86f)
                    },
                    color = tint,
                    style = stroke
                )
            }

            AppIcon.Chat -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.15f),
                    size = Size(w * 0.76f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                    style = stroke
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.28f, h * 0.67f)
                        lineTo(w * 0.22f, h * 0.87f)
                        lineTo(w * 0.46f, h * 0.67f)
                    },
                    color = tint,
                    style = stroke
                )
                drawCircle(color = tint, radius = w * 0.035f, center = Offset(w * 0.34f, h * 0.41f))
                drawCircle(color = tint, radius = w * 0.035f, center = Offset(w * 0.50f, h * 0.41f))
                drawCircle(color = tint, radius = w * 0.035f, center = Offset(w * 0.66f, h * 0.41f))
            }

            AppIcon.Tips -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.25f,
                    center = Offset(w * 0.50f, h * 0.38f),
                    style = stroke
                )
                drawLine(color = tint, start = Offset(w * 0.40f, h * 0.63f), end = Offset(w * 0.40f, h * 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.60f, h * 0.63f), end = Offset(w * 0.60f, h * 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.40f, h * 0.80f), end = Offset(w * 0.60f, h * 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.43f, h * 0.90f), end = Offset(w * 0.57f, h * 0.90f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            AppIcon.Star, AppIcon.StarFilled -> {
                val star = Path()
                val cx = w * 0.50f
                val cy = h * 0.53f
                val outer = unit * 0.40f
                val inner = unit * 0.17f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outer else inner
                    val a = -PI / 2.0 + i * PI / 5.0
                    val x = cx + (r * cos(a)).toFloat()
                    val y = cy + (r * sin(a)).toFloat()
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(star, color = tint, style = if (icon == AppIcon.StarFilled) Fill else stroke)
            }

            AppIcon.Camera -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.08f, h * 0.27f),
                    size = Size(w * 0.84f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.13f, w * 0.13f),
                    style = stroke
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.32f, h * 0.27f)
                        lineTo(w * 0.38f, h * 0.15f)
                        lineTo(w * 0.62f, h * 0.15f)
                        lineTo(w * 0.68f, h * 0.27f)
                    },
                    color = tint,
                    style = stroke
                )
                drawCircle(color = tint, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.56f), style = stroke)
                drawCircle(color = tint, radius = w * 0.035f, center = Offset(w * 0.76f, h * 0.37f))
            }

            AppIcon.Sparkle -> {
                drawPath(
                    Path().apply {
                        moveTo(w * 0.50f, h * 0.08f)
                        lineTo(w * 0.57f, h * 0.43f)
                        lineTo(w * 0.92f, h * 0.50f)
                        lineTo(w * 0.57f, h * 0.57f)
                        lineTo(w * 0.50f, h * 0.92f)
                        lineTo(w * 0.43f, h * 0.57f)
                        lineTo(w * 0.08f, h * 0.50f)
                        lineTo(w * 0.43f, h * 0.43f)
                        close()
                    },
                    color = tint
                )
                drawCircle(color = tint, radius = unit * 0.055f, center = Offset(w * 0.82f, h * 0.19f))
            }

            AppIcon.Bolt -> {
                drawPath(
                    Path().apply {
                        moveTo(w * 0.60f, h * 0.06f)
                        lineTo(w * 0.22f, h * 0.56f)
                        lineTo(w * 0.46f, h * 0.56f)
                        lineTo(w * 0.38f, h * 0.94f)
                        lineTo(w * 0.78f, h * 0.42f)
                        lineTo(w * 0.53f, h * 0.42f)
                        close()
                    },
                    color = tint
                )
            }

            AppIcon.Globe -> {
                val cx = w * 0.50f
                val cy = h * 0.50f
                drawCircle(color = tint, radius = unit * 0.40f, center = Offset(cx, cy), style = stroke)
                drawOval(
                    color = tint,
                    topLeft = Offset(cx - unit * 0.18f, cy - unit * 0.40f),
                    size = Size(unit * 0.36f, unit * 0.80f),
                    style = stroke
                )
                drawLine(color = tint, start = Offset(cx - unit * 0.38f, cy), end = Offset(cx + unit * 0.38f, cy), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(cx - unit * 0.33f, cy - unit * 0.19f), end = Offset(cx + unit * 0.33f, cy - unit * 0.19f), strokeWidth = sw * 0.7f, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(cx - unit * 0.33f, cy + unit * 0.19f), end = Offset(cx + unit * 0.33f, cy + unit * 0.19f), strokeWidth = sw * 0.7f, cap = StrokeCap.Round)
            }

            AppIcon.Refresh -> {
                drawArc(
                    color = tint,
                    startAngle = 45f,
                    sweepAngle = 285f,
                    useCenter = false,
                    topLeft = Offset(w * 0.14f, h * 0.14f),
                    size = Size(w * 0.72f, h * 0.72f),
                    style = stroke
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.62f, h * 0.20f)
                        lineTo(w * 0.84f, h * 0.31f)
                        lineTo(w * 0.69f, h * 0.47f)
                    },
                    color = tint,
                    style = stroke
                )
            }

            AppIcon.Close -> {
                drawLine(color = tint, start = Offset(w * 0.22f, h * 0.22f), end = Offset(w * 0.78f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.78f, h * 0.22f), end = Offset(w * 0.22f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            AppIcon.Expand -> {
                drawLine(color = tint, start = Offset(w * 0.46f, h * 0.54f), end = Offset(w * 0.78f, h * 0.22f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.56f, h * 0.22f), end = Offset(w * 0.78f, h * 0.22f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.78f, h * 0.22f), end = Offset(w * 0.78f, h * 0.44f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.54f, h * 0.46f), end = Offset(w * 0.22f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.22f, h * 0.56f), end = Offset(w * 0.22f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.22f, h * 0.78f), end = Offset(w * 0.44f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
            }

            AppIcon.SoundOn, AppIcon.SoundOff -> {
                // 스피커 몸통(채움) + 켜짐이면 두 겹 음파 호, 꺼짐이면 X
                drawPath(
                    Path().apply {
                        moveTo(w * 0.10f, h * 0.38f)
                        lineTo(w * 0.26f, h * 0.38f)
                        lineTo(w * 0.48f, h * 0.18f)
                        lineTo(w * 0.48f, h * 0.82f)
                        lineTo(w * 0.26f, h * 0.62f)
                        lineTo(w * 0.10f, h * 0.62f)
                        close()
                    },
                    color = tint
                )
                if (icon == AppIcon.SoundOn) {
                    val cx = w * 0.48f
                    val cy = h * 0.50f
                    drawArc(
                        color = tint,
                        startAngle = -42f,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(cx - unit * 0.20f, cy - unit * 0.20f),
                        size = Size(unit * 0.40f, unit * 0.40f),
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = tint,
                        startAngle = -42f,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(cx - unit * 0.34f, cy - unit * 0.34f),
                        size = Size(unit * 0.68f, unit * 0.68f),
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                } else {
                    drawLine(color = tint, start = Offset(w * 0.66f, h * 0.38f), end = Offset(w * 0.90f, h * 0.62f), strokeWidth = sw, cap = StrokeCap.Round)
                    drawLine(color = tint, start = Offset(w * 0.90f, h * 0.38f), end = Offset(w * 0.66f, h * 0.62f), strokeWidth = sw, cap = StrokeCap.Round)
                }
            }
        }
    }
}

/**
 * 화면 최상단 헤더 — 앱 이름·한 줄 소개·신뢰 배지와 함께, 오른쪽 위에 컴팩트 언어 전환 버튼을 둡니다.
 * (버튼을 누르면 12개국어 목록 시트가 열립니다)
 * [onSfxToggle] 을 넘긴 화면(홈)에는 언어 버튼 왼쪽에 작은 효과음 켜기/끄기 토글을 함께 둡니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppHeader(
    t: UiStrings,
    langLabel: String,
    onLanguageClick: () -> Unit,
    sfxEnabled: Boolean = true,
    sfxDesc: String = "",
    onSfxToggle: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(t.appName, color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(t.tagline, color = TextMuted, fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            if (onSfxToggle != null) {
                SfxToggleButton(
                    enabled = sfxEnabled,
                    desc = sfxDesc,
                    onClick = onSfxToggle
                )
                Spacer(Modifier.width(6.dp))
            }
            LangButton(langLabel, onLanguageClick)
        }
        Spacer(Modifier.height(8.dp))
        // 배지 문구가 길어진 언어에서도 잘리지 않도록 좁은 화면에서는 자연스럽게 다음 줄로 흐릅니다.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Pill(t.pillOnDevice, bg = Color(0xFF13261F), fg = Mint)
            Pill(t.pillZeroPerm, bg = GoldDim, fg = Cream)
        }
    }
}

/**
 * 헤더의 작은 효과음 켜기/끄기 토글 — 단색 벡터 스피커 아이콘만 씁니다. (이모지 없음)
 * 켜짐: 골드 테두리 + 음파 호 / 꺼짐: 회색 테두리 + X. 누르면 [onClick] 으로 상태를 뒤집습니다.
 */
@Composable
fun SfxToggleButton(enabled: Boolean, desc: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .size(30.dp)
            .clip(shape)
            .background(NavyChip)
            .border(BorderStroke(1.dp, if (enabled) Gold else LineSoft), shape)
            .semantics { this.contentDescription = desc }
            .clickable(role = Role.Button) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        VectorIcon(
            icon = if (enabled) AppIcon.SoundOn else AppIcon.SoundOff,
            tint = if (enabled) Gold else TextMuted,
            iconSize = 15.dp
        )
    }
}

/** 상단 바 컴팩트 언어 전환 버튼(지구본 벡터 아이콘 + 현재 언어의 원어 이름). */
@Composable
fun LangButton(langLabel: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(NavyChip)
            .border(BorderStroke(1.dp, LineSoft), shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VectorIcon(AppIcon.Globe, tint = Cream, iconSize = 12.dp)
        Spacer(Modifier.width(4.dp))
        Text(
            text = langLabel,
            color = Cream,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/** 12개국어 선택 시트(AlertDialog + 스크롤 목록). 고른 코드는 Prefs.setLang 으로 저장됩니다. */
@Composable
fun LanguageDialog(
    t: UiStrings,
    currentLang: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        titleContentColor = Gold,
        textContentColor = TextMain,
        title = { Text(t.languageTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Langs.SUPPORTED.forEach { code ->
                    val selected = code == currentLang
                    SelectChip(
                        text = if (selected) Langs.nativeName(code) + "  ✓" else Langs.nativeName(code),
                        selected = selected
                    ) { onPick(code) }
                    Spacer(Modifier.height(6.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(t.cancel, color = TextMuted) }
        }
    )
}

@Composable
fun Pill(text: String, bg: Color, fg: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(top = 18.dp, bottom = 8.dp),
        color = Cream,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) Gold else NavyChip)
            .border(BorderStroke(1.dp, if (selected) Gold else LineSoft), shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Navy else TextMain,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
fun CardBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NavyCard)
            .border(BorderStroke(1.dp, LineSoft), shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun ActionButton(
    text: String,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
    subtle: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = if (primary) Gold else Color.Transparent
    val fg = if (primary) Navy else if (subtle) TextMuted else Gold
    val fgColor = if (enabled) fg else fg.copy(alpha = 0.4f)
    val fontSize = if (subtle) 13.sp else 14.sp
    val fontWeight = if (subtle) FontWeight.SemiBold else FontWeight.Bold
    // subtle = 테두리 없는 가벼운 텍스트 보조 버튼 (‘처음부터’·‘간편 체크 접기’용, v2.3)
    val borderMod = if (subtle) Modifier else Modifier.border(BorderStroke(1.dp, if (primary) Gold else LineSoft), shape)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(borderMod)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = if (subtle) 9.dp else 11.dp),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                VectorIcon(icon, tint = fgColor, iconSize = 16.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = text,
                    color = fgColor,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        } else {
            Text(
                text = text,
                color = fgColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

/** 첫 화면 최상단의 큰 버튼(대화 캡처 올리기 / 말 붙여넣기). */
@Composable
fun BigActionButton(
    title: String,
    subtitle: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val titleColor = if (primary) Navy else Gold
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (primary) Gold else NavyCard)
            .border(BorderStroke(1.dp, if (primary) Gold else LineSoft), shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    VectorIcon(icon, tint = titleColor, iconSize = 22.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    color = titleColor,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = subtitle,
                color = if (primary) Color(0xFF3A2E12) else TextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MiniCopy(text: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(GoldDim)
            .border(BorderStroke(1.dp, Gold), shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(text, color = Cream, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** 별(★) 토글처럼 아이콘+짧은 글자를 함께 쓰는 작은 칩 버튼(저장/저장됨). */
@Composable
fun MiniToggleButton(
    text: String,
    icon: AppIcon,
    active: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(if (active) GoldDim else NavyChip)
            .border(BorderStroke(1.dp, if (active) Gold else LineSoft), shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VectorIcon(icon, tint = if (active) Gold else TextMuted, iconSize = 12.dp)
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            color = if (active) Cream else TextMain,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
