package com.jujuv.replynote.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jujuv.replynote.ai.GeminiReplyProvider
import com.jujuv.replynote.data.DiagRecord
import com.jujuv.replynote.engine.AiAnalysis
import com.jujuv.replynote.engine.DiagnosisEngine
import com.jujuv.replynote.engine.DiagnosisResult
import com.jujuv.replynote.engine.DraftReviewSource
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
    val imageBase64: String?,
    val refinement: String? = null
)

/**
 * v2.5.1 — AI 결과 아래 'AI 대화창'의 한 차례 기록(내가 보낸 피드백 말풍선 + AI 응답/요약 말풍선).
 * 현재 세션의 화면 메모리(RAM)에만 보관하며, [지우기]·[새로 분석] 또는 앱 종료 시
 * 캡처·원문과 함께 즉시 사라집니다. 디스크·서버 저장 없음.
 */
data class RefinementTurn(
    val id: Long,
    val feedback: String,
    val status: String = STATUS_SENDING,
    val temperature: Int? = null,
    val summary: String = ""
) {
    companion object {
        const val STATUS_SENDING = "sending"
        const val STATUS_DONE = "done"
        const val STATUS_FAILED = "failed"
    }
}

/** AI 대화창에서 한 번에 고를 수 있는 빠른 수정 칩 5종(다중 선택 토글). */
private val REFINE_CHIPS = listOf("shorter", "softer", "firmer", "wittier", "tone")

/** AI 대화창 한 줄 피드백 최대 길이. */
private const val MAX_REFINE_CHARS = 200

/** 오프라인 계산/서버 전송 없이 화면 언어만으로 칩 라벨을 고릅니다. */
private fun refineChipLabel(id: String, t: UiStrings): String = when (id) {
    "shorter" -> t.aiRefineChipShorter
    "softer" -> t.aiRefineChipSofter
    "firmer" -> t.aiRefineChipFirmer
    "wittier" -> t.aiRefineChipWittier
    else -> t.aiRefineChipTone
}

/** '🎙️ 말로 입력' — 앱 언어에 맞는 시스템 음성 인식 로케일. (앱 자체 녹음 권한 없음) */
private fun feedbackRecognizerTag(lang: String): String = when (lang) {
    "ko" -> "ko-KR"
    "en" -> "en-US"
    "ja" -> "ja-JP"
    "zh-CN" -> "zh-CN"
    "zh-TW" -> "zh-TW"
    "vi" -> "vi-VN"
    "th" -> "th-TH"
    "id" -> "id-ID"
    "es" -> "es-ES"
    "fr" -> "fr-FR"
    "de" -> "de-DE"
    "pt" -> "pt-PT"
    else -> "en-US"
}

/**
 * 첫 화면(홈).
 * v2.5.2 — 최상단에 [ + ] 사진 첨부 · 글 입력 · [ 🎙️ ] 마이크 · [ 분석하기 ] 를 한 카드에 담은 통합 입력창(UnifiedComposerCard) 하나만 둡니다. (관계 칩·상황 칩 같은 메뉴 벽 없음)
 * 모든 UI 문구는 [UiStrings] t 로 들어와 12개국어로 표시됩니다.
 * 아이콘은 시스템 이모지 대신 [VectorIcon] 단색 벡터로 통일했고, 골드(주요) 버튼은 한 화면에 1개만 둡니다.
 *
 * 흐름
 *  1) 통합 입력창의 [ + ] 로 캡처 이미지 선택(권한 없는 Photo Picker) 또는 공유(ACTION_SEND image/… MIME) → 카드 상단 미리보기(탭하면 전체화면 확대·핀치 줌) · [ 🎙️ ] 로 말을 입력해 텍스트에 이어 붙임
 *  2) [분석하기] → 동의 팝업 → 기기에서 보내기 좋게 최적화한 이미지/문장(둘 다 가능)을 안전한 분석 서버로 전송 → 3톤 답장 + 대화 온도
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
    onToggleSfx: () -> Unit,
    homeMode: Int,
    onHomeModeChange: (Int) -> Unit,
    draftOnlineSource: DraftReviewSource?,
    draftReviewState: DraftReviewState,
    refinementHistory: MutableList<RefinementTurn>,
    onIncomingNoteClear: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rules = diagnosisEngine.rules
    val aiReady = aiProvider != null && aiProvider.isConfigured

    var checkOpen by remember { mutableStateOf(false) }
    var showConsent by remember { mutableStateOf(false) }
    var consentForRegenerate by remember { mutableStateOf(false) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf("") }
    var lastRequest by remember { mutableStateOf<LastAiRequest?>(null) }

    // v2.5.1 — AI 대화창(피드백 재요청) 입력 상태. 모두 화면 RAM 에만 있습니다. (디스크 저장 없음)
    var refineChips by remember { mutableStateOf(setOf<String>()) }
    var refineText by remember { mutableStateOf("") }
    var refineError by remember { mutableStateOf("") }
    var consentRefineNote by remember { mutableStateOf<String?>(null) }
    var sessionGeneration by remember { mutableStateOf(0) }

    // 결과 카드 자동 스크롤용 상태 (이 화면은 LazyColumn 이 아니라 verticalScroll Column 이라 ScrollState 로 이동합니다)
    val scrollState = rememberScrollState()
    var resultAnchorPx by remember { mutableStateOf(-1) }
    var pendingScroll by remember { mutableStateOf(false) }
    var resultGeneration by remember { mutableStateOf(0) }
    var seenAi by remember { mutableStateOf(aiResult) }
    var seenOffline by remember { mutableStateOf(offlineResult) }

    // v2.5.2 — 입력창이 통합 카드 안에 항상 보이므로 '말 붙여넣기' 펼침 상태(pasteOpen)는 없어졌습니다.

    // v2.5.1 — 탭을 옮기는 등으로 도중에 끊긴 '보내는 중' 대화 기록이 남아 있으면 실패로 정리합니다.
    LaunchedEffect(Unit) {
        for (i in refinementHistory.indices) {
            if (refinementHistory[i].status == RefinementTurn.STATUS_SENDING) {
                refinementHistory[i] = refinementHistory[i].copy(status = RefinementTurn.STATUS_FAILED)
            }
        }
    }

    // v2.5.1 — '🎙️ 말로 입력': 안드로이드 표준 시스템 음성 인식 화면(RecognizerIntent)만 빌려 씁니다.
    // 앱은 녹음하지 않으며 녹음 권한 선언도 없습니다. (v2.5 '뭐라 보내지?' 음성 입력과 같은 방식)
    val refineVoiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (data != null) {
            val spoken = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                val merged = if (refineText.isBlank()) spoken else refineText.trimEnd() + " " + spoken
                refineText = merged.take(MAX_REFINE_CHARS)
                refineError = ""
            }
        }
    }

    fun startRefineVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, feedbackRecognizerTag(lang))
            putExtra(RecognizerIntent.EXTRA_PROMPT, t.aiRefineVoicePrompt)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            refineVoiceLauncher.launch(intent)
            refineError = ""
        } catch (e: ActivityNotFoundException) {
            refineError = t.draftReviewNoVoice
        } catch (e: Exception) {
            refineError = t.draftReviewNoVoice
        }
    }

    // v2.5.2 — 통합 입력창 [ 🎙️ ]: AI 대화창·초안 검수와 같은 안드로이드 표준 시스템 음성 인식(RecognizerIntent)만 빌려 씁니다.
    // 앱은 녹음하지 않으며 녹음 권한 선언도 없습니다. 인식된 말은 통합 입력창의 원문(input) 끝에 이어 붙입니다.
    val composerVoiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (data != null) {
            val spoken = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                val merged = if (input.isBlank()) spoken else input.trimEnd() + " " + spoken
                onInputChange(merged)
            }
        }
    }

    fun startComposerVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, feedbackRecognizerTag(lang))
            putExtra(RecognizerIntent.EXTRA_PROMPT, t.unifiedVoicePrompt)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            composerVoiceLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, t.draftReviewNoVoice, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, t.draftReviewNoVoice, Toast.LENGTH_LONG).show()
        }
    }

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

    // v2.5 — '뭐라 답하지' ↔ '뭐라 보내지?' 스위치를 바꾸면 스크롤을 맨 위로 되돌립니다.
    LaunchedEffect(homeMode) {
        scrollState.scrollTo(0)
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
        // v2.5.1 — 계산 후에도 붙여넣은 원문·체크리스트는 화면에 그대로 둡니다.
        // 사용자가 [지우기]/[새로 분석]을 누르거나 앱을 닫을 때만 사라집니다. (디스크 저장 없음)
    }

    /** AI 대화창 기록의 한 차례 상태만 바꿉니다. (화면 메모리 리스트만 갱신 · 디스크 저장 없음) */
    fun markTurn(turnId: Long?, status: String, temperature: Int? = null, summary: String? = null) {
        if (turnId == null) return
        val idx = refinementHistory.indexOfFirst { it.id == turnId }
        if (idx < 0) return
        val old = refinementHistory[idx]
        refinementHistory[idx] = old.copy(
            status = status,
            temperature = temperature ?: old.temperature,
            summary = summary ?: old.summary
        )
    }

    /**
     * v2.5.1 — 분석 응답이 도착하면 이전(v2.5)에는 캡처·원문을 화면에서 자동으로 비웠지만(버그),
     * 이제는 화면에 그대로 남겨 둡니다. 지워지는 시점은 사용자가 [지우기]/[새로 분석]을 누를 때,
     * 다른 캡처·새 텍스트로 교체될 때, 앱 프로세스가 종료될 때뿐입니다. (디스크 저장 없음 · 서버도 미저장)
     */
    fun performAiAnalysis(
        provider: GeminiReplyProvider,
        usedText: String,
        usedImage: Uri?,
        cachedBase64: String?,
        refinementNote: String?,
        saveDiag: Boolean,
        freshAnalysis: Boolean,
        turnId: Long? = null
    ) {
        val generationAtStart = sessionGeneration
        scope.launch {
            aiBusy = true
            aiError = ""
            try {
                var base64: String? = cachedBase64
                if (base64 == null && usedImage != null) {
                    val bytes = withContext(Dispatchers.IO) { CaptureEncoder.encodeJpeg(context, usedImage) }
                    if (bytes == null) {
                        aiError = t.errImageRead
                        markTurn(turnId, RefinementTurn.STATUS_FAILED)
                        return@launch
                    }
                    base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
                val res = provider.analyzeCapture(
                    imageBase64 = base64,
                    mimeType = if (base64 != null) "image/jpeg" else null,
                    text = usedText.ifBlank { null },
                    refinementNote = refinementNote
                )
                if (generationAtStart != sessionGeneration) {
                    // 응답을 기다리는 사이 [지우기]/[새로 분석]으로 세션이 비워졌으면 결과를 버립니다.
                    return@launch
                }
                if (res != null) {
                    // '다시 뽑기'용으로만 이 화면 메모리에 기억합니다. 저장하지 않으며 화면을 떠나면 사라집니다.
                    lastRequest = LastAiRequest(text = usedText, imageBase64 = base64, refinement = refinementNote)
                    onOfflineResult(null)
                    onAiResult(res)
                    if (turnId != null) {
                        markTurn(
                            turnId,
                            RefinementTurn.STATUS_DONE,
                            temperature = res.temperature,
                            summary = res.reading.trim().take(160)
                        )
                    }
                    if (freshAnalysis) {
                        // 새 분석이면 이전 AI 대화창 기록은 정리하고 새 대화를 시작합니다.
                        refineChips = emptySet()
                        refineText = ""
                        refineError = ""
                        refinementHistory.clear()
                    }
                    val temp = res.temperature
                    if (saveDiag && temp != null) {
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
                    markTurn(turnId, RefinementTurn.STATUS_FAILED)
                }
            } finally {
                aiBusy = false
            }
        }
    }

    /**
     * AI 분석 실행. [request] 가 있으면 '다시 뽑기'로, 이 화면에서만 기억한 직전 요청을 그대로 다시 보냅니다.
     * v2.5.1 — 전송 직후에도 캡처·원문을 화면에서 지우지 않습니다. (결과를 보는 동안 계속 유지)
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
        performAiAnalysis(
            provider = provider,
            usedText = usedText,
            usedImage = usedImage,
            cachedBase64 = request?.imageBase64,
            refinementNote = request?.refinement,
            saveDiag = !isRetry,
            freshAnalysis = !isRetry
        )
    }

    /** AI 대화창 입력칸의 칩 + 한 줄 피드백을 하나의 수정 요청 문장으로 합칩니다. */
    fun buildRefineNote(): String {
        val picked = REFINE_CHIPS.filter { it in refineChips }.map { refineChipLabel(it, t) }
        val typed = refineText.trim()
        val parts = buildList {
            if (picked.isNotEmpty()) add(picked.joinToString(", "))
            if (typed.isNotBlank()) add(typed)
        }
        return parts.joinToString(" · ").take(300)
    }

    /**
     * v2.5.1 — 'AI 대화창'에서 보낸 피드백으로 다시 답장받기.
     * 화면에 남아 있는 같은 캡처/붙여넣은 원문(없으면 직전 요청)을 다시 보내며,
     * 선택 칩·한 줄 피드백을 [refinementNote]로 합쳐 AI 분석 콜백에 전달합니다.
     */
    fun runRefine(note: String) {
        if (aiBusy) return
        val provider = aiProvider ?: return
        val fromScreen = incomingImage != null || input.isNotBlank()
        val prev = lastRequest
        if (!fromScreen && prev == null) {
            Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
            return
        }
        val usedText = if (fromScreen) input else prev?.text.orEmpty()
        val usedImage = if (fromScreen) incomingImage else null
        val cachedBase64 = if (!fromScreen) prev?.imageBase64 else null
        if (usedImage == null && usedText.isBlank() && cachedBase64 == null) {
            Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
            return
        }
        val turnId = System.currentTimeMillis()
        refinementHistory.add(RefinementTurn(id = turnId, feedback = note, status = RefinementTurn.STATUS_SENDING))
        // 채팅처럼 보낸 즉시 입력칸을 비웁니다. (보낸 말은 위 말풍선에 그대로 남습니다)
        refineChips = emptySet()
        refineText = ""
        refineError = ""
        performAiAnalysis(
            provider = provider,
            usedText = usedText,
            usedImage = usedImage,
            cachedBase64 = cachedBase64,
            refinementNote = note,
            saveDiag = false,
            freshAnalysis = false,
            turnId = turnId
        )
    }

    /** 대화창 [전송] — 칩·한 줄 피드백이 비면 안내만 하고, 있으면 동의 팝업 뒤 같은 캡처/원문으로 재요청합니다. */
    fun submitRefine() {
        if (aiBusy) return
        if (aiProvider == null) return
        val note = buildRefineNote()
        if (note.isBlank()) {
            Toast.makeText(context, t.aiRefineNeedInput, Toast.LENGTH_SHORT).show()
            return
        }
        if (incomingImage == null && input.isBlank() && lastRequest == null) {
            Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
            return
        }
        consentForRegenerate = false
        consentRefineNote = note
        showConsent = true
    }

    /**
     * v2.5.1 — 사용자가 [지우기]/[새로 분석]/[처음부터]를 직접 눌렀을 때만 실행합니다.
     * 캡처·붙여넣은 원문·체크리스트·결과·AI 대화창 기록을 화면 RAM 에서 모두 함께 지웁니다.
     * (디스크·서버 저장은 원래부터 0건)
     */
    fun clearAllRetained(scrollTop: Boolean) {
        sessionGeneration += 1
        onInputChange("")
        onCheckedChange(emptySet())
        onClearImage()
        onOfflineResult(null)
        onAiResult(null)
        aiError = ""
        lastRequest = null
        refineChips = emptySet()
        refineText = ""
        refineError = ""
        refinementHistory.clear()
        onIncomingNoteClear()
        if (scrollTop) {
            scope.launch { scrollState.animateScrollTo(0) }
        }
    }

    /** 캡처 미리보기의 [선택 해제] — 캡처와 그 캡처로 만든 결과·대화 기록만 정리하고 붙여넣은 원문은 남깁니다. */
    fun clearCaptureOnly() {
        sessionGeneration += 1
        onClearImage()
        onOfflineResult(null)
        onAiResult(null)
        lastRequest = null
        refineChips = emptySet()
        refineText = ""
        refineError = ""
        refinementHistory.clear()
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = {
                showConsent = false
                consentForRegenerate = false
                consentRefineNote = null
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
                    val note = consentRefineNote
                    consentRefineNote = null
                    if (note != null) {
                        runRefine(note)
                    } else if (consentForRegenerate) {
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
                    consentRefineNote = null
                }) { Text(t.cancel, color = TextMuted) }
            }
        )
    }

    Column(
        Modifier
            .fillMaxSize()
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

        // ── v2.5: 뭐라 답하지 | 뭐라 보내지? — 첫 화면 맨 위 2칸 나란히 스위치 ──
        // 왼쪽: 기존 홈(캡처·붙여넣기·AI 분석·오프라인 진단·간편 체크) / 오른쪽: 보내기 전 초안 검사(DraftReviewScreen)
        Spacer(Modifier.height(12.dp))
        HomeModeSwitch(
            replyLabel = t.appName,
            sendLabel = t.draftReviewTitle,
            sendSelected = homeMode == 1,
            onSelectReply = {
                if (homeMode != 0) {
                    onHomeModeChange(0)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            onSelectSend = {
                if (homeMode != 1) {
                    onHomeModeChange(1)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        )

        // 헤더와 스위치는 상단에 고정되고, 아래 내용만 이 스크롤 영역 안에서 바뀝니다.
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState)
        ) {
            if (homeMode == 1) {
                DraftReviewScreen(
                    t = t,
                    lang = lang,
                    onlineSource = draftOnlineSource,
                    state = draftReviewState,
                    onCopy = onCopy,
                    onScrollToTop = {
                        scope.launch { scrollState.animateScrollTo(0) }
                    }
                )
            } else {

            // ── 1) v2.5.2 통합 입력창 — [ + ] 사진 첨부 · 글 입력 · [ 🎙️ ] 마이크 · [ 분석하기 ] ──
            // v2.5.1 의 큰 [대화 캡처 올리기] 버튼 카드 + [말 붙여넣기] 접이식 카드를 우리 대화창 스타일의 단일 입력 카드로 합쳤습니다.
            // 사진만 · 글만 · 또는 '둘 다' 한 번에 넣고 [분석하기] 로 보낼 수 있습니다. (결과가 나와도 사진·원문은 카드에 그대로 유지)
            Spacer(Modifier.height(12.dp))
            UnifiedComposerCard(
                t = t,
                input = input,
                onInputChange = onInputChange,
                incomingImage = incomingImage,
                onPickImage = onPickImage,
                onClearImage = { clearCaptureOnly() },
                onVoice = { startComposerVoiceInput() },
                onClearAll = { clearAllRetained(scrollTop = false) },
                busy = aiBusy,
                aiReady = aiReady,
                onAnalyze = {
                    if (!aiBusy) {
                        if (!hasInput) {
                            Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
                        } else {
                            consentForRegenerate = false
                            consentRefineNote = null
                            showConsent = true
                        }
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            // 프라이버시 1줄 안내 — 캡처·원문은 화면에만 남고 서버엔 저장되지 않습니다.
            Text(
                t.unifiedPrivacyNote,
                color = TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )

            // ── 2) 보조 영역 — 오프라인 진단 · (AI 미설정 빌드 안내) ──
            if (!aiReady) {
                Spacer(Modifier.height(10.dp))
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
            Spacer(Modifier.height(10.dp))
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
                                isSaved = isAiReplySaved,
                                onToggleSave = onToggleAiSaved
                            )
                        }
                        if (off != null) {
                            OfflineResultCard(off, t, lang, replyEngine, onCopy, onOpenFind)
                        }
                    }
                }
                if (ai != null) {
                    Spacer(Modifier.height(10.dp))
                    // v2.5.1 — 결과 카드 바로 아래 실제 대화창(말풍선 스레드 + 빠른 칩 + 1줄 입력바 · 🎙️ · 전송)
                    AiChatSection(
                        t = t,
                        busy = aiBusy,
                        chips = refineChips,
                        feedback = refineText,
                        notice = refineError,
                        history = refinementHistory,
                        onToggleChip = { id ->
                            refineChips = if (id in refineChips) refineChips - id else refineChips + id
                        },
                        onFeedbackChange = { v ->
                            refineText = if (v.length <= MAX_REFINE_CHARS) v else v.take(MAX_REFINE_CHARS)
                            if (refineError.isNotBlank()) refineError = ""
                        },
                        onVoice = { startRefineVoiceInput() },
                        onSend = { submitRefine() },
                        onRegenerate = if (aiReady && lastRequest != null) ({
                            consentForRegenerate = true
                            consentRefineNote = null
                            showConsent = true
                        }) else null,
                        onOpenFind = onOpenFind
                    )
                }
                Spacer(Modifier.height(10.dp))
                // v2.5.1 — [지우기]/[새로 분석]을 누를 때만 캡처·원문·대화 기록이 함께 지워집니다.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(t.btnClear, modifier = Modifier.weight(1f)) { clearAllRetained(scrollTop = false) }
                    ActionButton(t.btnNewAnalysis, modifier = Modifier.weight(1f), icon = AppIcon.Camera) {
                        clearAllRetained(scrollTop = true)
                    }
                }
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
                    ActionButton(t.btnRecalc, modifier = Modifier.weight(1f)) { runOffline() }
                    ActionButton(t.btnReset, modifier = Modifier.weight(1f)) {
                        clearAllRetained(scrollTop = false)
                    }
                }
            }

            // 하단 면책 문구는 이 한 곳에만 표시합니다. (결과 카드 안의 중복 면책 문구는 정리)
            Spacer(Modifier.height(12.dp))
            Text(t.disclaimer, color = TextMuted, fontSize = 11.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * v2.5.2 — `뭐라 답하지` 홈의 **통합 입력 카드(UnifiedComposerCard)**.
 * 기존의 큰 `대화 캡처 올리기` 버튼 + 별도 `말 붙여넣기` 접이식 카드를 우리 대화창 스타일의 단일 입력 카드로 합쳤습니다.
 *
 * 구성 (C. 에디토리얼 웜 크림: 카드 `#FDFBF7` · 테두리 `#E2DACD` · 포인트 `#C05C3E`):
 *  1) 첨부 영역 (사진이 있을 때만 카드 상단) — 캡처 썸네일(탭 → 전체화면 핀치 줌·더블탭 확대) + 작은 × 해제 버튼
 *     · 분석 결과가 나와도 그대로 유지됩니다.
 *  2) 멀티라인 입력창 — "캡처를 올리거나 말을 적어 주세요 (둘 다 OK)" · 입력한 원문도 결과를 보는 동안 그대로 유지됩니다.
 *  3) 하단 1줄 액션 바 — [ + ] 사진 선택기(권한 없는 Photo Picker) · [ 🎙️ ] 시스템 음성 인식(앱 녹음 권한 0) · [ 분석하기 ] 테라코타 Primary
 *     · [분석하기] 는 사진만 · 글만 · 또는 '둘 다' 를 한 번에 runAi() 로 보냅니다.
 */
@Composable
private fun UnifiedComposerCard(
    t: UiStrings,
    input: String,
    onInputChange: (String) -> Unit,
    incomingImage: Uri?,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onVoice: () -> Unit,
    onClearAll: () -> Unit,
    busy: Boolean,
    aiReady: Boolean,
    onAnalyze: () -> Unit
) {
    val canAnalyze = incomingImage != null || input.isNotBlank()
    val roundShape = RoundedCornerShape(50)
    val clearTrailing: (@Composable () -> Unit)? = if (input.isNotBlank()) {
        {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(roundShape)
                    .background(NavyChip)
                    .border(BorderStroke(1.dp, LineSoft), roundShape)
                    .semantics { contentDescription = t.btnClear }
                    .clickable { onClearAll() },
                contentAlignment = Alignment.Center
            ) {
                VectorIcon(AppIcon.Close, tint = TextMuted, iconSize = 12.dp)
            }
        }
    } else {
        null
    }

    CardBox {
        // ── 1) 첨부 영역 — 사진이 있을 때만 카드 상단에 표시하고, 분석 결과가 나와도 그대로 유지합니다. ──
        if (incomingImage != null) {
            Box(Modifier.fillMaxWidth()) {
                SharedImagePreview(incomingImage, t)
                // 작은 × 해제 버튼 — 캡처와 그 캡처로 만든 결과·대화 기록만 정리합니다. (입력한 원문은 유지)
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(30.dp)
                        .clip(roundShape)
                        .background(Color(0xE6FDFBF7))
                        .border(BorderStroke(1.dp, WarmBorder), roundShape)
                        .semantics { contentDescription = t.previewClear }
                        .clickable { onClearImage() },
                    contentAlignment = Alignment.Center
                ) {
                    VectorIcon(AppIcon.Close, tint = Cream, iconSize = 14.dp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        // ── 2) 멀티라인 입력창 — 사진과 글을 함께 넣어도 됩니다. ──
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    t.unifiedComposerPlaceholder,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            trailingIcon = clearTrailing,
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(8.dp))

        // ── 3) 하단 1줄 액션 바 (우리 대화창 스타일!) — [ + ] · [ 🎙️ ] · [ 분석하기 ] ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // [ + ] 사진 추가 — 기존 사진 선택기(Photo Picker · 권한 없음) 실행. 글을 적는 중에도 함께 첨부할 수 있습니다.
            Box(
                Modifier
                    .size(44.dp)
                    .clip(roundShape)
                    .background(NavyChip)
                    .border(BorderStroke(1.dp, LineSoft), roundShape)
                    .semantics { contentDescription = t.unifiedAddPhoto }
                    .clickable(enabled = !busy) { onPickImage() },
                contentAlignment = Alignment.Center
            ) {
                PlusGlyph(tint = Cream, glyphSize = 18.dp)
            }
            // [ 🎙️ ] 말로 입력 — 안드로이드 표준 시스템 음성 인식만 빌려 씁니다. (앱 자체 녹음·권한 0개)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(roundShape)
                    .background(NavyChip)
                    .border(BorderStroke(1.dp, LineSoft), roundShape)
                    .semantics { contentDescription = t.unifiedVoiceBtn }
                    .clickable(enabled = !busy) { onVoice() },
                contentAlignment = Alignment.Center
            ) {
                Text("🎙️", fontSize = 18.sp)
            }
            Spacer(Modifier.weight(1f))
            if (aiReady) {
                // [ 분석하기 ] — 테라코타 Primary. 사진·글 중 하나 또는 '둘 다' 를 runAi() 로 보냅니다.
                val active = canAnalyze && !busy
                Box(
                    Modifier
                        .height(44.dp)
                        .clip(roundShape)
                        .background(if (active) Gold else GoldDim)
                        .border(BorderStroke(1.dp, if (active) Gold else LineSoft), roundShape)
                        .semantics { contentDescription = t.unifiedAnalyzeBtn }
                        .clickable(enabled = !busy) { onAnalyze() }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (busy) t.unifiedAnalyzeBusy else t.unifiedAnalyzeBtn,
                        color = if (active) WarmCard else Taupe,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** 통합 입력창 [ + ] 버튼의 플러스 글리프 — 단색 벡터(선 끝 둥글게). */
@Composable
private fun PlusGlyph(tint: Color, glyphSize: Dp) {
    Canvas(modifier = Modifier.size(glyphSize)) {
        val w = size.width
        val h = size.height
        val sw = minOf(w, h) * 0.13f
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.18f),
            end = Offset(w * 0.50f, h * 0.82f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.18f, h * 0.50f),
            end = Offset(w * 0.82f, h * 0.50f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun AiResultCard(
    ai: AiAnalysis,
    diagnosisEngine: DiagnosisEngine,
    t: UiStrings,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    isSaved: (String, String) -> Boolean,
    onToggleSave: (String, String) -> Unit
) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(t.pillAiAnalysis, bg = SageTint, fg = Mint)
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
}

/**
 * v2.5.1 — 결과 카드 바로 아래의 **AI 대화창**.
 * 실제 메신저처럼 내 말풍선(오른쪽)과 AI 응답/요약 말풍선(왼쪽)이 위로 쌓이고,
 * 맨 아래 1줄 입력바에 [🎙️] 마이크(시스템 음성 인식 · 앱 녹음/권한 0)와 [전송] 버튼이 있습니다.
 * 입력바 바로 위에는 빠른 수정 칩 5종(더 짧게·더 부드럽게·더 단호하게·더 센스있게·말투 바꾸기)이
 * 작고 깔끔하게 놓입니다. 보낸 메시지는 화면 RAM([history])에만 남고 디스크·서버에 저장되지 않습니다.
 * 기존 [다시 뽑기]·[답장 더 고르기]는 대화창 아래 보조 줄로 유지합니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatSection(
    t: UiStrings,
    busy: Boolean,
    chips: Set<String>,
    feedback: String,
    notice: String,
    history: List<RefinementTurn>,
    onToggleChip: (String) -> Unit,
    onFeedbackChange: (String) -> Unit,
    onVoice: () -> Unit,
    onSend: () -> Unit,
    onRegenerate: (() -> Unit)?,
    onOpenFind: () -> Unit
) {
    val canSend = chips.isNotEmpty() || feedback.isNotBlank()
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.aiChatTitle, color = Cream, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Pill(t.pillAiAnalysis, bg = SageTint, fg = Mint)
        }
        Spacer(Modifier.height(2.dp))
        Text(t.aiRefineTitle, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

        Spacer(Modifier.height(10.dp))
        // ── 미니 채팅 스레드: 내 말풍선(오른쪽) → AI 말풍선(왼쪽) 차례대로 ──
        if (history.isEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                AiChatBubble(main = t.aiChatIntro, detail = "")
            }
        } else {
            history.forEach { turn ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    UserChatBubble(turn.feedback)
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    when (turn.status) {
                        RefinementTurn.STATUS_SENDING -> AiChatBubble(main = t.aiRefineBusy, detail = "")
                        RefinementTurn.STATUS_DONE -> {
                            val temp = turn.temperature
                            val head = if (temp != null) "${t.aiRefineDone} · ${temp}°C" else t.aiRefineDone
                            AiChatBubble(main = head, detail = turn.summary)
                        }
                        else -> AiChatBubble(main = t.aiRefineFailed, detail = "", urgent = true)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(t.aiRefineHint, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(6.dp))
        // ── 빠른 수정 칩 5종(다중 선택 토글) — 입력바 바로 위에 작게 ──
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            REFINE_CHIPS.forEach { id ->
                RefineChip(
                    text = refineChipLabel(id, t),
                    selected = id in chips
                ) { onToggleChip(id) }
            }
        }
        Spacer(Modifier.height(8.dp))
        // ── 1줄 채팅 입력바 + [🎙️] 마이크 + [전송] ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = feedback,
                onValueChange = onFeedbackChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        t.aiRefinePlaceholder,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(22.dp)
            )
            val circle = RoundedCornerShape(50)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(circle)
                    .background(NavyChip)
                    .border(BorderStroke(1.dp, LineSoft), circle)
                    .semantics { contentDescription = t.aiRefineVoiceBtn }
                    .clickable { onVoice() },
                contentAlignment = Alignment.Center
            ) {
                Text("🎙️", fontSize = 18.sp)
            }
            Box(
                Modifier
                    .height(44.dp)
                    .clip(circle)
                    .background(if (canSend && !busy) Gold else GoldDim)
                    .border(BorderStroke(1.dp, if (canSend && !busy) Gold else LineSoft), circle)
                    .semantics { contentDescription = t.aiRefineSubmit }
                    .clickable(enabled = !busy) { onSend() }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = t.aiChatSend,
                    color = if (canSend && !busy) WarmCard else Taupe,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        if (notice.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(notice, color = Coral, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(t.aiRefineMemoryNote, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
    }

    Spacer(Modifier.height(8.dp))
    // 보조 링크 — 기존 [다시 뽑기] · [답장 더 고르기](1줄 고정 MoreRepliesButton)는 대화창 아래로.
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

/** 내가 보낸 피드백 말풍선(오른쪽, 테라코타 틴트). */
@Composable
private fun UserChatBubble(text: String) {
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    Box(
        Modifier
            .widthIn(max = 270.dp)
            .clip(shape)
            .background(TerracottaTint)
            .border(BorderStroke(1.dp, WarmBorder), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text, color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

/** AI의 응답/요약 말풍선(왼쪽, 웜 화이트 안쪽 면). */
@Composable
private fun AiChatBubble(main: String, detail: String, urgent: Boolean = false) {
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    Column(
        Modifier
            .widthIn(max = 270.dp)
            .clip(shape)
            .background(NavyDeep)
            .border(BorderStroke(1.dp, LineSoft), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            main,
            color = if (urgent) Coral else TextMain,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 19.sp
        )
        if (detail.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(detail, color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}

/** 입력바 바로 위의 작은 빠른 수정 칩(웜 크림). */
@Composable
private fun RefineChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) Gold else NavyChip)
            .border(BorderStroke(1.dp, if (selected) Gold else LineSoft), shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (selected) WarmCard else ChipText,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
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
                .background(TrackWarm)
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
                    .background(Color(0xCCFDFBF7))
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
                .background(Color(0xF2F5F1EA))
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
                    .background(Color(0xCCEFEAE1))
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
 * v2.5 — 첫 화면 맨 위의 2칸 나란히 스위치: `뭐라 답하지` | `뭐라 보내지?`.
 * C. 에디토리얼 웜 크림 세그먼트: 트랙 `#EEE9E0` · 활성 탭 `#221E1B`(먹색) 채움 + `#FDFBF7` 글씨 ·
 * 비활성 탭 투명 + `#786E63`(웜 토프) 글씨. 50:50 동일 폭 · 최소 높이 48dp · 탭 글씨만 연성체(YeonSung).
 * 좁은 화면·긴 번역에서도 한 줄(maxLines = 1 · softWrap = false)로 유지합니다.
 */
@Composable
private fun HomeModeSwitch(
    replyLabel: String,
    sendLabel: String,
    sendSelected: Boolean,
    onSelectReply: () -> Unit,
    onSelectSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SegmentTrack)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HomeModeTab(
            text = replyLabel,
            selected = !sendSelected,
            modifier = Modifier.weight(1f),
            onClick = onSelectReply
        )
        HomeModeTab(
            text = sendLabel,
            selected = sendSelected,
            modifier = Modifier.weight(1f),
            onClick = onSelectSend
        )
    }
}

@Composable
private fun HomeModeTab(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) Ink else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) WarmCard else Taupe,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = YeonSungDisplay,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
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
