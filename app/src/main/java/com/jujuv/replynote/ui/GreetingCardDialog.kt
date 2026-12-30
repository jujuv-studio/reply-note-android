package com.jujuv.replynote.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREVIEW_WIDTH = 432
private const val PREVIEW_HEIGHT = 540

/**
 * 시즌 인사말 카드 모달.
 *
 * · 4종 테마 선택 칩(색 견본 점 + 이름) → 누르면 미리보기가 곧바로 바뀝니다.
 * · 실시간 카드 미리보기(432×540 Bitmap → ImageBitmap, 백그라운드 스레드에서 렌더링).
 * · 보내는 사람 이름 입력(선택, 20자 제한).
 * · `이미지 카드로 공유` 골드 버튼 1개 — 1080×1350 PNG 로 만들어 시스템 공유 시트를 엽니다.
 *
 * 기존 앱 테마 색(Theme.kt: Navy/NavyCard/NavyChip/Gold/Cream/TextMain/TextMuted/LineSoft/GoldDim)을
 * 그대로 써서 다른 화면과 같은 톤을 유지합니다. 이모지 없이 Canvas 로 그린 단색 도형만 사용합니다.
 */
@Composable
fun GreetingCardDialog(
    onDismiss: () -> Unit,
    initialTheme: GreetingTheme = GreetingTheme.CHRISTMAS,
    initialTitle: String? = null,
    initialBody: String? = null,
    initialSender: String = "",
    footerBrand: String = GreetingCardGenerator.DEFAULT_FOOTER
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var theme by remember { mutableStateOf(initialTheme) }
    var sender by remember { mutableStateOf(initialSender) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember { mutableStateOf(false) }

    val title = initialTitle ?: theme.defaultTitle
    val body = initialBody ?: theme.defaultBody
    val cleanSender = sender.trim()

    // 테마가 바뀌거나 보내는 사람을 입력할 때마다 작은 미리보기를 다시 그립니다.
    LaunchedEffect(theme, title, body, cleanSender, footerBrand) {
        val bmp = withContext(Dispatchers.Default) {
            GreetingCardGenerator.render(
                theme = theme,
                title = title,
                bodyText = body,
                senderName = cleanSender,
                footerBrand = footerBrand,
                width = PREVIEW_WIDTH,
                height = PREVIEW_HEIGHT
            )
        }
        preview = bmp.asImageBitmap()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 430.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NavyCard)
                .border(BorderStroke(1.dp, LineSoft), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            // 헤더
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "인사 카드 보내기",
                        color = Cream,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "테마를 고르고 이미지 카드로 마음을 전해 보세요",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(NavyChip)
                        .clickable { onDismiss() }
                        .padding(8.dp)
                ) {
                    CloseGlyph()
                }
            }

            // 4종 테마 선택 칩
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GreetingTheme.entries.forEach { item ->
                    ThemeChip(item, item == theme) { theme = item }
                }
            }

            // 실시간 미리보기
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(NavyDeep)
                    .border(BorderStroke(1.dp, LineSoft), RoundedCornerShape(18.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                val img = preview
                if (img != null) {
                    Image(
                        bitmap = img,
                        contentDescription = "인사 카드 미리보기",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.8f)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.8f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NavyChip)
                    )
                }
            }

            // 보내는 사람 이름 (선택)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = sender,
                onValueChange = { if (it.length <= 20) sender = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("보내는 사람 (선택)", fontSize = 13.sp) },
                placeholder = { Text("예) 정균", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            // 골드 CTA 1개
            Spacer(Modifier.height(14.dp))
            GoldShareButton(enabled = !busy) {
                if (!busy) {
                    busy = true
                    scope.launch {
                        val bmp = withContext(Dispatchers.Default) {
                            GreetingCardGenerator.render(
                                theme = theme,
                                title = title,
                                bodyText = body,
                                senderName = cleanSender,
                                footerBrand = footerBrand
                            )
                        }
                        val ok = GreetingCardGenerator.shareBitmap(context, bmp)
                        bmp.recycle()
                        busy = false
                        if (ok) {
                            onDismiss()
                        } else {
                            Toast.makeText(
                                context,
                                "카드를 공유할 수 없어요. 잠시 후 다시 시도해 주세요.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * `답장 찾기` 화면에서 한 줄로 붙여 쓰는 진입 버튼.
 * 버튼과 다이얼로그 상태를 스스로 쥐고 있어서, 화면 코드에는 이 컴포저블 한 줄만 넣으면 됩니다.
 * 예) `GreetingCardEntryButton(modifier = Modifier.padding(top = 10.dp))`
 */
@Composable
fun GreetingCardEntryButton(
    modifier: Modifier = Modifier,
    label: String = "시즌 인사 카드",
    initialTheme: GreetingTheme = GreetingTheme.CHRISTMAS,
    initialTitle: String? = null,
    initialBody: String? = null
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(GoldDim)
            .border(BorderStroke(1.dp, Gold), shape)
            .clickable { open = true }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CardGlyph()
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = Cream,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
    if (open) {
        GreetingCardDialog(
            onDismiss = { open = false },
            initialTheme = initialTheme,
            initialTitle = initialTitle,
            initialBody = initialBody
        )
    }
}

@Composable
private fun ThemeChip(theme: GreetingTheme, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) Gold else NavyChip)
            .border(BorderStroke(1.dp, if (selected) Gold else LineSoft), shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(theme.swatch))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            theme.label,
            color = if (selected) Navy else TextMain,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun GoldShareButton(enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (enabled) Gold else Gold.copy(alpha = 0.45f))
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShareGlyph(color = Navy.copy(alpha = if (enabled) 1f else 0.5f))
        Spacer(Modifier.width(8.dp))
        Text(
            "이미지 카드로 공유",
            color = Navy.copy(alpha = if (enabled) 1f else 0.6f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** 닫기 X — 단색 선 두 개. */
@Composable
private fun CloseGlyph(color: Color = TextMuted) {
    Canvas(Modifier.size(14.dp)) {
        val s = size.width
        val stroke = 1.8.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(s, s), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(s, 0f), Offset(0f, s), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

/** 공유 아이콘 — 점 3개를 선으로 이은 단색 도형. */
@Composable
private fun ShareGlyph(color: Color = Navy) {
    Canvas(Modifier.size(15.dp)) {
        val w = size.width
        val h = size.height
        val r = w * 0.15f
        val stroke = 1.6.dp.toPx()
        val a = Offset(w * 0.2f, h * 0.5f)
        val b = Offset(w * 0.8f, h * 0.2f)
        val c = Offset(w * 0.8f, h * 0.8f)
        drawLine(color, a, b, strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, a, c, strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(color, radius = r, center = a)
        drawCircle(color, radius = r, center = b)
        drawCircle(color, radius = r, center = c)
    }
}

/** 작은 카드 아이콘 — 봉투 접힘 선이 있는 단색 도형. */
@Composable
private fun CardGlyph(color: Color = Cream) {
    Canvas(Modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        val top = h * 0.16f
        val cardH = h * 0.68f
        drawRoundRect(
            color = color,
            topLeft = Offset(0f, top),
            size = Size(w, cardH),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
            style = Stroke(width = stroke)
        )
        drawLine(color, Offset(0.5f, top), Offset(w / 2f, h * 0.56f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w - 0.5f, top), Offset(w / 2f, h * 0.56f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}
