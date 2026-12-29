package com.jujuv.replynote.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.ai.GeminiReplyProvider
import com.jujuv.replynote.data.DiagRecord
import com.jujuv.replynote.engine.AiAnalysis
import com.jujuv.replynote.engine.DiagnosisEngine
import com.jujuv.replynote.engine.DiagnosisResult
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.UiStrings
import com.jujuv.replynote.util.CaptureEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * 첫 화면(홈).
 * 최상단에 큰 [📸 대화 캡처 올리기] 버튼, 그 아래 [💬 말 붙여넣기] 보조 버튼만 둡니다. (관계 칩·상황 칩 같은 메뉴 벽 없음)
 * 모든 UI 문구는 [UiStrings] t 로 들어와 12개국어로 표시됩니다.
 *
 * 흐름
 *  1) 캡처 이미지 선택(권한 없는 Photo Picker) 또는 공유(ACTION_SEND image/… MIME) → 미리보기
 *  2) [✨ AI로 분석하기] → 동의 팝업 → 기기에서 1600px JPEG로 줄여 프록시로 HTTPS 전송 → 3톤 답장 + 대화 온도
 *     · AI 서버가 설정되지 않았거나 연결 실패 → 오프라인 모드(reply_data.json 120문구 + DiagnosisEngine)로 즉시 동작
 *  3) [⚡ 오프라인으로 바로 진단하기] → 붙여넣은 문장/체크리스트로 온도 진단 + 다음 한 마디 3선
 *     · ko 는 기존 한국어 120문구의 구간별 3선 그대로
 *     · en·ja·zh-TW·vi·es(그 외 언어는 en 폴백)는 reply_data_i18n.json 의 언어별 폴백 3선 + 짧은 상황 팁
 *  4) [간편 체크] 8항목 체크만으로도 진단 가능
 */
@Composable
fun HomeScreen(
    t: UiStrings,
    lang: String,
    langLabel: String,
    onLanguageClick: () -> Unit,
    diagnosisEngine: DiagnosisEngine,
    replyEngine: ReplyEngine,
    aiProvider: GeminiReplyProvider?,
    input: String,
    onInputChange: (String) -> Unit,
    checked: Set<String>,
    onCheckedChange: (Set<String>) -> Unit,
    offlineResult: DiagnosisResult?,
    onOfflineResult: (DiagnosisResult?) -> Unit,
    aiResult: AiAnalysis?,
    onAiResult: (AiAnalysis?) -> Unit,
    incomingImage: Uri?,
    incomingNote: String,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onReadClipboard: () -> String,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onSaveDiag: (DiagRecord) -> Unit,
    onOpenFind: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rules = diagnosisEngine.rules
    val aiReady = aiProvider != null && aiProvider.isConfigured

    var pasteOpen by remember { mutableStateOf(false) }
    var checkOpen by remember { mutableStateOf(false) }
    var showConsent by remember { mutableStateOf(false) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf("") }

    fun runOffline() {
        if (input.isBlank() && checked.isEmpty()) {
            Toast.makeText(context, t.toastNeedInput, Toast.LENGTH_LONG).show()
            return
        }
        val res = diagnosisEngine.compute(input, checked, t)
        onAiResult(null)
        onOfflineResult(res)
        onSaveDiag(
            DiagRecord(
                ts = System.currentTimeMillis(),
                score = res.score,
                band = res.bandIndex,
                badge = res.badge,
                hasText = res.metrics.hasText
            )
        )
        // 계산 직후 원문 즉시 폐기(기기에도 남기지 않음)
        if (input.isNotBlank()) onInputChange("")
        onCheckedChange(emptySet())
    }

    fun runAi() {
        if (aiBusy) return
        val provider = aiProvider ?: return
        if (incomingImage == null && input.isBlank()) {
            Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
            return
        }
        val usedText = input
        val usedImage = incomingImage
        scope.launch {
            aiBusy = true
            aiError = ""
            try {
                var base64: String? = null
                if (usedImage != null) {
                    val bytes = withContext(Dispatchers.IO) { CaptureEncoder.encodeJpeg(context, usedImage) }
                    if (bytes == null) {
                        aiError = t.errImageRead
                        return@launch
                    }
                    base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
                val res = provider.analyzeCapture(
                    imageBase64 = base64,
                    mimeType = if (base64 != null) "image/jpeg" else null,
                    text = usedText.ifBlank { null }
                )
                if (res != null) {
                    onOfflineResult(null)
                    onAiResult(res)
                    // 전송 직후 캡처·문장을 화면에서도 즉시 비웁니다(휘발 처리)
                    if (usedText.isNotBlank()) onInputChange("")
                    onClearImage()
                    val temp = res.temperature
                    if (temp != null) {
                        onSaveDiag(
                            DiagRecord(
                                ts = System.currentTimeMillis(),
                                score = temp,
                                band = diagnosisEngine.bandIndexOf(temp),
                                badge = when {
                                    temp >= 70 -> "warm"
                                    temp >= 50 -> "mid"
                                    else -> "cold"
                                },
                                hasText = usedText.isNotBlank()
                            )
                        )
                    }
                } else {
                    aiError = t.errAiConnect
                }
            } finally {
                aiBusy = false
            }
        }
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            containerColor = NavyCard,
            titleContentColor = Gold,
            textContentColor = TextMain,
            title = { Text(t.consentTitle) },
            text = {
                Text(
                    t.consentBody,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConsent = false
                    runAi()
                }) { Text(t.consentConfirm, color = Gold, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false }) { Text(t.cancel, color = TextMuted) }
            }
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AppHeader(t = t, langLabel = langLabel, onLanguageClick = onLanguageClick)

        if (incomingNote.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                Text(incomingNote, color = Cream, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        // ── 1) 첫 화면 최상단: 큰 캡처 버튼 + 말 붙여넣기 보조 버튼 ──
        Spacer(Modifier.height(14.dp))
        BigActionButton(
            title = t.bigCaptureTitle,
            subtitle = t.bigCaptureSub,
            primary = true
        ) { onPickImage() }

        Spacer(Modifier.height(10.dp))
        BigActionButton(
            title = t.bigPasteTitle,
            subtitle = if (pasteOpen) t.bigPasteSubCollapse else t.bigPasteSub,
            primary = false
        ) { pasteOpen = !pasteOpen }

        if (pasteOpen) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(t.pastePlaceholder, fontSize = 13.sp) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    t.pastePrivacy,
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(t.btnClipboard, primary = true, modifier = Modifier.weight(1f)) {
                        val clip = onReadClipboard()
                        if (clip.isBlank()) {
                            Toast.makeText(context, t.clipboardEmptyToast, Toast.LENGTH_SHORT).show()
                        } else {
                            onInputChange(clip)
                        }
                    }
                    ActionButton(t.btnClear, modifier = Modifier.weight(1f)) { onInputChange("") }
                }
            }
        }

        if (incomingImage != null) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                Text(t.previewTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                SharedImagePreview(incomingImage, t)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t.previewNote,
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    MiniCopy(t.previewClear) { onClearImage() }
                }
            }
        }

        // ── 2) 분석 버튼 ──
        Spacer(Modifier.height(14.dp))
        if (aiReady) {
            ActionButton(
                text = if (aiBusy) t.aiButtonBusy else t.aiButton,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !aiBusy
            ) { showConsent = true }
            Spacer(Modifier.height(6.dp))
            Text(
                t.aiButtonNote,
                color = TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        } else {
            CardBox {
                Text(t.offlineBuildTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    t.offlineBuildBody,
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        ActionButton(
            text = t.btnOffline,
            modifier = Modifier.fillMaxWidth()
        ) { runOffline() }

        if (aiError.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                Text(aiError, color = Coral, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        // ── 3) 결과 ──
        val ai = aiResult
        if (ai != null) {
            Spacer(Modifier.height(16.dp))
            AiResultCard(ai, diagnosisEngine, t, onCopy, onShare, onOpenFind)
        }
        val off = offlineResult
        if (off != null) {
            Spacer(Modifier.height(16.dp))
            OfflineResultCard(off, t, lang, replyEngine, onCopy, onOpenFind)
        }

        // ── 4) 간편 체크 (접기/펼치기) ──
        Spacer(Modifier.height(14.dp))
        ActionButton(
            text = if (checkOpen) t.btnCheckOpen else t.btnCheck,
            modifier = Modifier.fillMaxWidth()
        ) { checkOpen = !checkOpen }

        if (checkOpen) {
            Spacer(Modifier.height(8.dp))
            CardBox {
                Text(t.checkHint, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                rules.checklist.forEach { item ->
                    val on = item.id in checked
                    val weightText = (if (item.weight >= 0) "+" else "−") + abs(item.weight)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onCheckedChange(if (on) checked - item.id else checked + item.id)
                            }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (on) Gold else Color.Transparent)
                                .border(BorderStroke(1.dp, if (on) Gold else LineSoft), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (on) Text("✓", color = Navy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = t.checklistLabel(item.id),
                            color = if (on) TextMain else TextMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = weightText,
                            color = if (item.weight >= 0) Mint else Coral,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(t.btnRecalc, primary = true, modifier = Modifier.weight(1f)) { runOffline() }
                ActionButton(t.btnReset, modifier = Modifier.weight(1f)) {
                    onInputChange("")
                    onCheckedChange(emptySet())
                    onOfflineResult(null)
                    onAiResult(null)
                    aiError = ""
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(t.disclaimer, color = TextMuted, fontSize = 11.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AiResultCard(
    ai: AiAnalysis,
    diagnosisEngine: DiagnosisEngine,
    t: UiStrings,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onOpenFind: () -> Unit
) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(t.pillAiAnalysis, bg = Color(0xFF13261F), fg = Mint)
            Spacer(Modifier.weight(1f))
            if (ai.temperature != null) {
                Pill("${ai.temperature}°C", bg = GoldDim, fg = Cream)
            }
        }
        if (ai.reading.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(t.aiReadingTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(ai.reading, color = TextMain, fontSize = 14.sp, lineHeight = 21.sp)
        }
        val temp = ai.temperature
        if (temp != null) {
            val bandIndex = diagnosisEngine.bandIndexOf(temp)
            val band = diagnosisEngine.rules.bands.getOrNull(bandIndex)
            if (band != null) {
                val bandName = t.bandLabel(bandIndex).ifBlank { band.label }
                val bandHint = t.bandHint(bandIndex).ifBlank { band.viewHint }
                Spacer(Modifier.height(10.dp))
                Text(t.aiTempLine.format(temp, bandName), color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(3.dp))
                Text(bandHint, color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    CardBox {
        Text(t.aiRepliesTitle, color = Cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        AiReplyRow(t.tonePlain, ai.plain, t, onCopy, onShare)
        Spacer(Modifier.height(8.dp))
        AiReplyRow(t.toneSoft, ai.soft, t, onCopy, onShare)
        Spacer(Modifier.height(8.dp))
        AiReplyRow(t.toneHumor, ai.humor, t, onCopy, onShare)
        Spacer(Modifier.height(8.dp))
        Text(
            t.aiRepliesNote,
            color = TextMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }

    Spacer(Modifier.height(10.dp))
    ActionButton(t.btnMoreReplies, modifier = Modifier.fillMaxWidth()) { onOpenFind() }
}

@Composable
private fun AiReplyRow(tag: String, text: String, t: UiStrings, onCopy: (String) -> Unit, onShare: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NavyDeep)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(tag, bg = GoldDim, fg = Cream)
            Spacer(Modifier.weight(1f))
            MiniCopy(t.copy) { onCopy(text) }
            Spacer(Modifier.width(6.dp))
            MiniCopy(t.share) { onShare(text) }
        }
        Spacer(Modifier.height(6.dp))
        Text(text, color = TextMain, fontSize = 15.sp, lineHeight = 23.sp)
    }
}

@Composable
private fun OfflineResultCard(
    r: DiagnosisResult,
    t: UiStrings,
    lang: String,
    replyEngine: ReplyEngine,
    onCopy: (String) -> Unit,
    onOpenFind: () -> Unit
) {
    val band = r.band
    val bandName = t.bandLabel(r.bandIndex).ifBlank { band.label }
    val bandHint = t.bandHint(r.bandIndex).ifBlank { band.viewHint }
    val bandAvoid = t.bandAvoid(r.bandIndex).ifBlank { band.avoid }
    val badgeColor = when (r.badge) {
        "warm" -> Mint
        "cold" -> Coral
        "unread" -> Cream
        else -> Gold
    }
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.relTemp, color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Pill(t.badgeLabel(r.badge), bg = badgeColor.copy(alpha = 0.18f), fg = badgeColor)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${r.score}", color = TextMain, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Text("°C", color = Gold, fontSize = 18.sp, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF1B2942))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(r.score.coerceIn(2, 100) / 100f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(badgeColor)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(bandName, color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(t.offlineReadingTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text(bandHint, color = TextMain, fontSize = 14.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(10.dp))
        Text(t.offlineAvoidTitle, color = Coral, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text(bandAvoid, color = TextMain, fontSize = 14.sp, lineHeight = 21.sp)
    }

    Spacer(Modifier.height(10.dp))
    CardBox {
        Text(t.nextThreeTitle, color = Cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        // 선택 언어에 맞는 오프라인 폴백 3선(읽씹 회복·거절·안부·호감·감사 중 진단 결과에 맞는 카테고리)
        val fallbackCategory = r.fallbackCategory.ifBlank {
            ReplyEngine.fallbackCategoryFor(r.bandIndex, r.badge)
        }
        val fallbackItems = replyEngine.fallbackItemsInCategory(lang, fallbackCategory)
        if (fallbackItems.isNotEmpty()) {
            fallbackItems.forEachIndexed { index, item ->
                if (index > 0) Spacer(Modifier.height(8.dp))
                NextLine(t.toneLabel(item.tone), item.text, item.tip, t, onCopy)
            }
        } else {
            NextLine(t.nextFormal, band.nextReply.formal, "", t, onCopy)
            Spacer(Modifier.height(8.dp))
            NextLine(t.nextCasual, band.nextReply.casual, "", t, onCopy)
            Spacer(Modifier.height(8.dp))
            NextLine(t.nextWarm, band.nextReply.warm, "", t, onCopy)
        }
    }

    if (r.hints.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        CardBox {
            Text(t.hintsTitle, color = Cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            r.hints.forEach { hint ->
                Text(
                    "· $hint",
                    color = TextMain,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }

    val m = r.metrics
    if (m.hasText) {
        Spacer(Modifier.height(10.dp))
        CardBox {
            Text(t.metricsTitle, color = Cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            val sign = if (m.textScore >= 0) "+" else ""
            Text(
                t.metricsLine.format(m.lines, m.avg, m.shortPct, m.qPct, m.urlPct, m.pos, m.cold, sign, m.textScore),
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }
    }

    Spacer(Modifier.height(10.dp))
    ActionButton(t.btnMoreReplies, modifier = Modifier.fillMaxWidth()) { onOpenFind() }
}

@Composable
private fun NextLine(tag: String, text: String, tip: String, t: UiStrings, onCopy: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NavyDeep)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(tag, bg = GoldDim, fg = Cream)
            Spacer(Modifier.weight(1f))
            MiniCopy(t.copy) { onCopy(text) }
        }
        Spacer(Modifier.height(6.dp))
        Text(text, color = TextMain, fontSize = 14.sp, lineHeight = 21.sp)
        if (tip.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("💡 $tip", color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun SharedImagePreview(uri: Uri, t: UiStrings) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxSide > 0 && maxSide / sample > 1080) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }?.asImageBitmap()
            }.getOrNull()
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = t.previewContentDesc,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NavyChip),
            contentAlignment = Alignment.Center
        ) {
            Text(t.imageLoading, color = TextMuted, fontSize = 12.sp)
        }
    }
}
