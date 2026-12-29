package com.jujuv.replynote.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.i18n.Langs
import com.jujuv.replynote.i18n.UiStrings

/**
 * 화면 최상단 헤더 — 앱 이름·한 줄 소개·신뢰 배지와 함께, 오른쪽 위에 컴팩트 언어 전환 버튼을 둡니다.
 * (버튼을 누르면 12개국어 목록 시트가 열립니다)
 */
@Composable
fun AppHeader(
    t: UiStrings,
    langLabel: String,
    onLanguageClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(t.appName, color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(t.tagline, color = TextMuted, fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            LangButton(langLabel, onLanguageClick)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(t.pillOnDevice, bg = Color(0xFF13261F), fg = Mint)
            Spacer(Modifier.width(6.dp))
            Pill(t.pillZeroPerm, bg = GoldDim, fg = Cream)
        }
    }
}

/** 상단 바 컴팩트 언어 전환 버튼(🌐 + 현재 언어의 원어 이름). */
@Composable
fun LangButton(langLabel: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(NavyChip)
            .border(BorderStroke(1.dp, LineSoft), shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            "🌐 $langLabel",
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
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = if (primary) Gold else Color.Transparent
    val fg = if (primary) Navy else Gold
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, if (primary) Gold else LineSoft), shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) fg else fg.copy(alpha = 0.4f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

/** 첫 화면 최상단의 큰 버튼(📸 대화 캡처 올리기 / 💬 말 붙여넣기). */
@Composable
fun BigActionButton(
    title: String,
    subtitle: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (primary) Gold else NavyCard)
            .border(BorderStroke(1.dp, if (primary) Gold else LineSoft), shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 18.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                color = if (primary) Navy else Gold,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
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
