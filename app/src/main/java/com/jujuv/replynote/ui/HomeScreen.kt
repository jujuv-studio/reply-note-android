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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jujuv.replynote.ai.GeminiReplyProvider
import com.jujuv.replynote.data.DiagRecord
import com.jujuv.replynote.engine.AiAnalysis
import com.jujuv.replynote.engine.DiagnosisEngine
import com.jujuv.replynote.engine.DiagnosisResult
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.UiStrings
import com.jujuv.replynote.util.CaptureEncoder
import com.jujuv.replynote.util.SfxPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/** '다시 뽑기'용 — 이 화면에 머무는 동안만 마지막 AI 요청을 기억합니다. (디스크 저장 없음, 화면을 떠나면 소멸) */
private data class LastAiRequest(
    val text: String,
    val imageBase64: String?
)

/**
 * 첫 화면(홈).
 * 최상단에 큰 [대화 캡처 올리기] 버튼, 그 아래 [말 붙여넣기] 보조 버튼만 둡니다. (관계 칩·상황 칩 같은 메뉴 벽 없음)
 * 모든 UI 문구는 [UiStrings] t 로 들어와 12개국어로 표시됩니다.
 * 아이콘은 시스템 이모지 대신 [VectorIcon] 단색 벡터로 통일했고, 골드(주요) 버튼은 한 화면에 1개만 둡니다.
 *
 * 흐름
 *  1) 캡처 이미지 선택(권한 없는 Photo Picker) 또는 공유(ACTION_SEND image/… MIME) → 미리보기(탭하면 전체화면 확대·핀치 줌)
 *  2) [AI로 분석하기] → 동의 팝업 → 기기에서 보내기 좋게 최적화한 이미지/문장을 안전한 분석 서버로 전송 → 3톤 답장 + 대화 온도
 *     · AI 서버가 설정되지 않았거나 연결 실패 → 오프라인 모드(reply_data.json 120문구 + DiagnosisEngine)로 즉시 동작
 *     · 결과가 도착하면 결과 카드로 자동 스크롤하고, 완료된 안내 배너는 숨깁니다
 *  3) [오프라인으로 바로 진단하기] → 붙여넣은 문장/체크리스트로 온도 진단 + 다음 한 마디 3선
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
    onOpenFind: () -> Unit,
    isAiReplySaved: (String, String) -> Boolean,
    onToggleAiSaved: (String, String) -> Unit,
    sfxEnabled: Boolean,
    onToggleSfx: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rules = diagnosisEngine.rules
    val aiReady = aiProvider != null && aiProvider.isConfigured

    var pasteOpen by remember { mutableStateOf(false) }
    var checkOpen by remember { mutableStateOf(false) }
    var showConsent by remember { mutableStateOf(false) }
    var consentForRegenerate by remember { mutableStateOf(false) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf("") }
    var lastRequest by remember { mutableStateOf<LastAiRequest?>(null) }

    // 결과 카드 자동 스크롤용 상태 (이 화면은 LazyColumn 이 아니라 verticalScroll Column 이라 ScrollState 로 이동합니다)
    val scrollState = rememberScrollState()
    var resultAnchorPx by remember { mutableStateOf(-1) }
    var pendingScroll by remember { mutableStateOf(false) }
    var resultGeneration by remember { mutableStateOf(0) }
    var seenAi by remember { mutableStateOf(aiResult) }
    var seenOffline by remember { mutableStateOf(offlineResult) }

    val hasInput = incomingImage != null || input.isNotBlank()

    // 새 결과(AI/오프라인)가 도착하면 결과 카드 위치를 다시 재고 자동 스크롤을 예약합니다.
    LaunchedEffect(aiResult, offlineResult) {
        val aiChanged = aiResult != null && aiResult !== seenAi
        val offChanged = offlineResult != null && offlineResult !== seenOffline
        seenAi = aiResult
        seenOffline = offlineResult
        if (aiChanged || offChanged) {
            resultAnchorPx = -1
            resultGeneration += 1
            pendingScroll = true
        }
        if (aiChanged) {
            // AI 분석 완료 — 맑은 2음 상승 차임 + 가벼운 미세 진동 (새 결과가 도착했을 때 한 번만)
            SfxPlayer.playAiComplete(context)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(pendingScroll, resultAnchorPx) {
        if (pendingScroll && resultAnchorPx >= 0) {
            // 스크롤이 끝난 뒤에 예약을 풉니다. (먼저 풀면 키가 바뀌며 이 효과가 취소되어 스크롤이 끊깁니다)
            scrollState.animateScrollTo(resultAnchorPx)
            pendingScroll = false
        }
    }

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

    /**
     * AI 분석 실행. [request] 가 있으면 '다시 뽑기'로, 이 화면에서만 기억한 직전 요청을 그대로 다시 보냅니다.
     * 새 캡처·문장은 보낸 직후 화면에서 즉시 지웁니다(휘발 처리).
     */
    fun runAi(request: LastAiRequest? = null) {
        if (aiBusy) return
        val provider = aiProvider ?: return
        if (request == null && incomingImage == null && input.isBlank()) {
            Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
            return
        }
        val usedText = request?.text ?: input
        val usedImage = if (request == null) incomingImage else null
        val isRetry = request != null
        scope.launch {
            aiBusy = true
            aiError = ""
            try {
                var base64: String? = request?.imageBase64
                if (request == null && usedImage != null) {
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
                    // '다시 뽑기'용으로만 이 화면 메모리에 기억합니다. 저장하지 않으며 화면을 떠나면 사라집니다.
                    lastRequest = LastAiRequest(text = usedText, imageBase64 = base64)
                    onOfflineResult(null)
                    onAiResult(res)
                    if (!isRetry) {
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
            onDismissRequest = {
                showConsent = false
                consentForRegenerate = false
            },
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
                    if (consentForRegenerate) {
                        consentForRegenerate = false
                        runAi(lastRequest)
                    } else {
                        runAi()
                    }
                }) { Text(t.consentConfirm, color = Gold, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showConsent = false
                    consentForRegenerate = false
                }) { Text(t.cancel, color = TextMuted) }
            }
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AppHeader(
            t = t,
            langLabel = langLabel,
            onLanguageClick = onLanguageClick,
            sfxEnabled = sfxEnabled,
            sfxDesc = if (sfxEnabled) t.sfxMuteDesc else t.sfxUnmuteDesc,
            onSfxToggle = onToggleSfx
        )

        // 분석이 끝난 뒤에는 할 일을 안내하는 옛 배너가 결과 카드와 겹치지 않도록 숨깁니다.
        if (incomingNote.isNotBlank() && aiResult == null && offlineResult == null) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                Text(incomingNote, color = Cream, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        // ── 1) 첫 화면 최상단: 큰 캡처 버튼 + 말 붙여넣기 보조 버튼 ──
        // 골드 CTA 1개 원칙: 아직 아무것도 없을 때만 '대화 캡처 올리기'가 골드입니다.
        Spacer(Modifier.height(12.dp))
        BigActionButton(
            title = t.bigCaptureTitle,
            subtitle = t.bigCaptureSub,
            primary = !hasInput,
            icon = AppIcon.Camera
        ) { onPickImage() }

        Spacer(Modifier.height(10.dp))
        BigActionButton(
            title = t.bigPasteTitle,
            subtitle = if (pasteOpen) t.bigPasteSubCollapse else t.bigPasteSub,
            primary = false,
            icon = AppIcon.Chat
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
                    ActionButton(t.btnClipboard, modifier = Modifier.weight(1f)) {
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
                Spacer(Modifier.height(6.dp))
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
        // 골드 CTA 1개 원칙: 캡처/문장이 들어온 뒤(분석 전)에는 'AI로 분석하기'만 골드입니다.
        Spacer(Modifier.height(12.dp))
        if (aiReady) {
            ActionButton(
                text = if (aiBusy) t.aiButtonBusy else t.aiButton,
                primary = hasInput,
                modifier = Modifier.fillMaxWidth(),
                enabled = !aiBusy,
                icon = AppIcon.Sparkle
            ) {
                if (!hasInput) {
                    Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
                } else {
                    consentForRegenerate = false
                    showConsent = true
                }
            }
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
        Spacer(Modifier.height(12.dp))
        ActionButton(
            text = t.btnOffline,
            primary = hasInput && !aiReady,
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcon.Bolt
        ) { runOffline() }

        if (aiError.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                Text(aiError, color = Coral, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        // ── 3) 결과 ──
        val ai = aiResult
        val off = offlineResult
        if (ai != null || off != null) {
            Spacer(Modifier.height(16.dp))
            key(resultGeneration) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            resultAnchorPx = coords.positionInParent().y.roundToInt()
                        }
                ) {
                    if (ai != null) {
                        AiResultCard(
                            ai = ai,
                            diagnosisEngine = diagnosisEngine,
                            t = t,
                            onCopy = onCopy,
                            onShare = onShare,
                            onOpenFind = onOpenFind,
                            isSaved = isAiReplySaved,
                            onToggleSave = onToggleAiSaved,
                            onRegenerate = if (aiReady && lastRequest != null) ({
                                consentForRegenerate = true
                                showConsent = true
                            }) else null
                        )
                    }
                    if (off != null) {
                        OfflineResultCard(off, t, lang, replyEngine, onCopy, onOpenFind)
                    }
                }
            }
        }

        // ── 4) 간편 체크 (접기/펼치기) ──
        // v2.3: 오프라인 진단 버튼과 구분선·여백으로 영역을 나누고, 펼친 상태의 '접기'는 가벼운 텍스트 버튼으로 낮춥니다.
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LineSoft)
        )
        Spacer(Modifier.height(12.dp))
        ActionButton(
            text = if (checkOpen) t.btnCheckOpen else t.btnCheck,
            subtle = checkOpen,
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
            Spacer(Modifier.height(12.dp))
            // v2.3 위계 분리: '온도 재기' = 골드 Primary CTA 하나, '처음부터' = 가벼운 텍스트 보조 버튼
            ActionButton(
                text = t.btnRecalc,
                primary = true,
                modifier = Modifier.fillMaxWidth()
            ) { runOffline() }
            Spacer(Modifier.height(2.dp))
            ActionButton(
                text = t.btnReset,
                subtle = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                // 처음부터: 입력·체크·결과를 비우고 → 간편 체크 패널을 접고 → 화면 맨 위로 올라갑니다.
                onInputChange("")
                onCheckedChange(emptySet())
                onOfflineResult(null)
                onAiResult(null)
                aiError = ""
                lastRequest = null
                pasteOpen = false
                pendingScroll = false
                checkOpen = false
                scope.launch { scrollState.animateScrollTo(0) }
            }
        }

        // 하단 면책 문구는 이 한 곳에만 표시합니다. (결과 카드 안의 중복 면책 문구는 정리)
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
    onOpenFind: () -> Unit,
    isSaved: (String, String) -> Boolean,
    onToggleSave: (String, String) -> Unit,
    onRegenerate: (() -> Unit)?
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
        AiReplyRow(
            tag = t.tonePlain,
            text = ai.plain,
            t = t,
            saved = isSaved("short", ai.plain),
            onCopy = onCopy,
            onShare = onShare
        ) { onToggleSave("short", ai.plain) }
        Spacer(Modifier.height(8.dp))
        AiReplyRow(
            tag = t.toneSoft,
            text = ai.soft,
            t = t,
            saved = isSaved("soft", ai.soft),
            onCopy = onCopy,
            onShare = onShare
        ) { onToggleSave("soft", ai.soft) }
        Spacer(Modifier.height(8.dp))
        AiReplyRow(
            tag = t.toneHumor,
            text = ai.humor,
            t = t,
            saved = isSaved("witty", ai.humor),
            onCopy = onCopy,
            onShare = onShare
        ) { onToggleSave("witty", ai.humor) }
        Spacer(Modifier.height(8.dp))
        Text(
            t.aiRepliesNote,
            color = TextMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }

    Spacer(Modifier.height(10.dp))
    if (onRegenerate != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                text = t.btnRegenerate,
                modifier = Modifier.weight(1f),
                icon = AppIcon.Refresh
            ) { onRegenerate() }
            MoreRepliesButton(
                text = t.btnMoreReplies,
                modifier = Modifier.weight(1f),
                onClick = onOpenFind
            )
        }
    } else {
        MoreRepliesButton(text = t.btnMoreReplies, modifier = Modifier.fillMaxWidth(), onClick = onOpenFind)
    }
}

@Composable
private fun AiReplyRow(
    tag: String,
    text: String,
    t: UiStrings,
    saved: Boolean,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onToggleSave: () -> Unit
) {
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
            MiniToggleButton(
                text = if (saved) t.aiSaved else t.aiSave,
                icon = if (saved) AppIcon.StarFilled else AppIcon.Star,
                active = saved,
                onClick = onToggleSave
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(text, color = TextMain, fontSize = 15.sp, lineHeight = 23.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniCopy(t.copy) { onCopy(text) }
            Spacer(Modifier.width(6.dp))
            MiniCopy(t.share) { onShare(text) }
        }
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
    MoreRepliesButton(text = t.btnMoreReplies, modifier = Modifier.fillMaxWidth(), onClick = onOpenFind)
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
            Row(verticalAlignment = Alignment.Top) {
                VectorIcon(AppIcon.Tips, tint = Gold, iconSize = 13.dp, modifier = Modifier.padding(top = 2.dp))
                Spacer(Modifier.width(5.dp))
                Text(tip, color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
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
    var zoomOpen by remember { mutableStateOf(false) }
    val bmp = bitmap
    if (bmp != null) {
        // 인라인 미리보기는 컴팩트하게(150dp) 줄여 바로 아래 'AI로 분석하기' 버튼이 첫 화면에 보이게 합니다.
        // 이미지를 탭하면 전체화면 확대 보기(핀치 줌·드래그·더블탭)가 열립니다.
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { zoomOpen = true }
        ) {
            Image(
                bitmap = bmp,
                contentDescription = t.previewContentDesc,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC070D1A))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VectorIcon(AppIcon.Expand, tint = Cream, iconSize = 12.dp)
                Spacer(Modifier.width(4.dp))
                Text(t.previewZoomHint, color = Cream, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (zoomOpen) {
            ZoomablePreviewDialog(
                bitmap = bmp,
                contentDescription = t.previewContentDesc,
                hint = t.zoomHint,
                closeLabel = t.close,
                onDismiss = { zoomOpen = false }
            )
        }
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

/** 캡처 미리보기 전체화면 확대 보기 — 두 손가락 핀치 줌(1~4배) + 드래그 + 더블탭(1배 ↔ 2.5배) + 우상단 닫기. */
@Composable
private fun ZoomablePreviewDialog(
    bitmap: ImageBitmap,
    contentDescription: String,
    hint: String,
    closeLabel: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xF2070D1A))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale <= 1f) {
                            Offset.Zero
                        } else {
                            Offset(offset.x + pan.x, offset.y + pan.y)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentScale = ContentScale.Fit
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC18243C))
                    .semantics { this.contentDescription = closeLabel }
                    .clickable { onDismiss() }
                    .padding(10.dp)
            ) {
                VectorIcon(AppIcon.Close, tint = Cream, iconSize = 20.dp)
            }
            Text(
                hint,
                color = TextMuted,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 24.dp)
            )
        }
    }
}

/**
 * v2.4 — 결과 화면 하단의 '답장 더 고르기' 버튼.
 * 기존 ActionButton(t.btnMoreReplies, ...) 은 라벨이 길어 작은 화면에서 2줄로 줄바꿈되며
 * 세로가 잘렸습니다. 이 버튼은 한 줄 고정(maxLines = 1 · softWrap = false · Ellipsis)과
 * 최소 높이(44dp)를 보장해 어떤 글자 크기에서도 라벨이 한 줄로 깔끔하게 보입니다.
 * 색·테두리·모서리는 기존 ActionButton(보조 버튼)과 같습니다.
 */
@Composable
private fun MoreRepliesButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(Color.Transparent)
            .border(BorderStroke(1.dp, LineSoft), shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Gold,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
