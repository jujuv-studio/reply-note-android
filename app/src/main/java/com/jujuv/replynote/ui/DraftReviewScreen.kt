package com.jujuv.replynote.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.engine.DraftReviewFallback
import com.jujuv.replynote.engine.DraftReviewResult
import com.jujuv.replynote.engine.DraftReviewSource
import com.jujuv.replynote.i18n.UiStrings
import com.jujuv.replynote.util.SfxPlayer
import kotlinx.coroutines.launch

/** 보내는 상대 칩 8종 — `t.relLabels` 의 12개국어 라벨을 그대로 씁니다. (선톡·재연락이 기본) */
private val DRAFT_RELATIONS = listOf("opener", "friend", "some", "love", "work", "family", "group", "season")

private fun levelColor(level: String): Color = when (level) {
    "low" -> Mint
    "mid" -> Gold
    else -> Coral
}

private fun levelLabel(level: String, t: UiStrings): String = when (level) {
    "low" -> t.draftReviewLevelLow
    "mid" -> t.draftReviewLevelMid
    else -> t.draftReviewLevelHigh
}

private fun recognizerTag(lang: String): String = when (lang) {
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
 * v2.5 — `뭐라 보내지?` 탭의 화면 상태 묶음.
 * 홈 화면 밖(ReplyNoteApp)에서 remember 로 들고 있어, 탭을 잠깐 오가도 적던 초안과 결과가 그대로 남습니다.
 * 디스크에는 저장하지 않습니다(앱을 닫으면 사라짐).
 */
class DraftReviewState {
    var draft by mutableStateOf("")
    var relation by mutableStateOf("opener")
    var result by mutableStateOf<DraftReviewResult?>(null)
    var resultTick by mutableStateOf(0)
    var busy by mutableStateOf(false)
    var notice by mutableStateOf("")
    var showConsent by mutableStateOf(false)
    var pendingDraft by mutableStateOf("")
    var onlineApproved by mutableStateOf(false)
    var editingTone by mutableStateOf<String?>(null)
    var editText by mutableStateOf("")
}

/**
 * v2.5 — **`뭐라 보내지?` (보내기 전 초안 검사 / draft_review)** 탭 콘텐츠.
 *
 * 홈 화면 맨 위의 2칸 스위치(`뭐라 답하지` | `뭐라 보내지?`)에서 오른쪽 탭을 고르면
 * 이 콘텐츠가 홈의 스크롤 영역 안에 바로 그려집니다. (부모가 `verticalScroll` 을 제공)
 *
 * 사용자가 **먼저 보내려는 초안 문장**을 직접 적고(또는 말로 입력하고) 상대 관계를 고르면,
 * ① 판정 배지 ② 부담도(1~5) ③ 읽씹 위험 ④ 한 줄 코멘트 ⑤ 매끄럽게 고쳐 쓴 3톤(담백·부드럽게·유머)을
 * 즉시 보여 줍니다. 결과가 도착하면 화면이 결과 카드로 바로 전환되고 스크롤이 맨 위로 올라갑니다.
 *
 * · 3톤 카드마다 [복사] · [수정해서 다시 검사](인라인 편집 → 재검사) 버튼이 있습니다.
 * · 네트워크가 없거나 AI 주소가 없는 빌드에서는 [DraftReviewFallback] 이 100% 즉시 같은 결과를 만듭니다.
 *   AI 주소가 있으면 동의 팝업 후 온라인 훅([DraftReviewSource])을 먼저 시도하고, 실패하면 로컬 폴백으로 이어 갑니다.
 * · C. 에디토리얼 웜 크림 팔레트(아이보리 페이퍼·먹색 잉크·딥 테라코타·세이지) 위에서 동작합니다.
 * · **권한 0개**: 앱은 녹음하지 않습니다. `🎙️ 말로 입력` 은 안드로이드 표준 시스템 음성 인식 화면
 *   (`RecognizerIntent.ACTION_RECOGNIZE_SPEECH`)을 빌려 쓰는 방식이라 마이크 권한 선언이 필요 없습니다.
 *   음성 인식 앱이 없는 기기에서는 `t.draftReviewNoVoice` 안내 한 줄을 인라인으로 보여 줍니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DraftReviewScreen(
    t: UiStrings,
    lang: String,
    onlineSource: DraftReviewSource?,
    state: DraftReviewState,
    onCopy: (String) -> Unit,
    onScrollToTop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val maxChars = DraftReviewFallback.MAX_DRAFT_CHARS
    val st = state

    // 결과가 도착하면 화면이 결과 카드로 즉시 전환되고 스크롤이 맨 위로 갑니다. (부모 홈의 스크롤을 0으로)
    LaunchedEffect(st.resultTick) {
        if (st.resultTick > 0) onScrollToTop()
    }

    // 안드로이드 표준 시스템 음성 인식 화면을 불러 결과 텍스트만 받아 옵니다. (앱 자체 녹음·권한 없음)
    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (data != null) {
            val spoken = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                val merged = if (st.draft.isBlank()) spoken else st.draft.trimEnd() + " " + spoken
                st.draft = merged.take(maxChars)
                st.notice = ""
            } else {
                st.notice = t.draftReviewMicHint
            }
        }
    }

    fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognizerTag(lang))
            putExtra(RecognizerIntent.EXTRA_PROMPT, t.draftReviewVoicePrompt)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            voiceLauncher.launch(intent)
            st.notice = ""
        } catch (e: ActivityNotFoundException) {
            st.notice = t.draftReviewNoVoice
        } catch (e: Exception) {
            st.notice = t.draftReviewNoVoice
        }
    }

    fun executeReview(text: String, useOnline: Boolean) {
        if (st.busy) return
        val rel = st.relation
        val langCode = lang
        st.notice = ""
        scope.launch {
            st.busy = true
            val online = if (useOnline && onlineSource != null) {
                runCatching { onlineSource.review(text, rel, langCode) }.getOrNull()
            } else {
                null
            }
            val res = online ?: DraftReviewFallback.review(
                draft = text,
                relation = rel,
                lang = langCode,
                comments = t.draftReviewFallbackComments
            )
            st.result = res
            st.editingTone = null
            st.busy = false
            st.resultTick += 1
            SfxPlayer.playAiComplete(context)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun submitReview(text: String = st.draft) {
        if (st.busy) return
        val clean = text.trim()
        if (clean.isEmpty()) {
            st.notice = t.draftReviewEmpty
            return
        }
        if (clean.length > maxChars) {
            st.notice = t.draftReviewLimitToast
            return
        }
        if (onlineSource != null && !st.onlineApproved) {
            st.pendingDraft = clean
            st.showConsent = true
            return
        }
        executeReview(clean, useOnline = onlineSource != null && st.onlineApproved)
    }

    if (st.showConsent) {
        AlertDialog(
            onDismissRequest = {
                st.showConsent = false
                // 동의하지 않아도 흐름이 끊기지 않도록 로컬 간이 검수로 바로 이어 갑니다.
                if (st.pendingDraft.isNotBlank()) executeReview(st.pendingDraft, useOnline = false)
            },
            containerColor = NavyCard,
            titleContentColor = Gold,
            textContentColor = TextMain,
            title = { Text(t.consentTitle) },
            text = { Text(t.consentBody, fontSize = 13.sp, lineHeight = 20.sp) },
            confirmButton = {
                TextButton(onClick = {
                    st.showConsent = false
                    st.onlineApproved = true
                    if (st.pendingDraft.isNotBlank()) executeReview(st.pendingDraft, useOnline = true)
                }) { Text(t.consentConfirm, color = Gold, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    st.showConsent = false
                    if (st.pendingDraft.isNotBlank()) executeReview(st.pendingDraft, useOnline = false)
                }) { Text(t.cancel, color = TextMuted) }
            }
        )
    }

    Column(modifier.fillMaxWidth()) {
        // 탭 상단의 안내 한 줄 (진입 카피: "먼저 보낼 문장을 적거나 말하고, 부담도·말투를 3초 검사해요")
        Text(t.draftReviewIntro, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)

        if (st.notice.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                Text(st.notice, color = Coral, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        val res = st.result
        if (res == null) {
            Spacer(Modifier.height(10.dp))
            DraftInputCard(
                t = t,
                draft = st.draft,
                relation = st.relation,
                busy = st.busy,
                onDraftChange = {
                    st.draft = it
                    if (st.notice.isNotBlank()) st.notice = ""
                },
                onRelationChange = { st.relation = it },
                onLimit = { st.notice = t.draftReviewLimitToast },
                onVoice = { startVoiceInput() },
                onClear = {
                    st.draft = ""
                    st.notice = ""
                    st.editingTone = null
                },
                onSubmit = { submitReview(st.draft) }
            )
        } else {
            DraftResultSection(
                res = res,
                t = t,
                editingTone = st.editingTone,
                editText = st.editText,
                onEditTextChange = { v -> if (v.length <= maxChars) st.editText = v },
                onStartEdit = { tone, text ->
                    st.editingTone = tone
                    st.editText = text
                },
                onCancelEdit = { st.editingTone = null },
                onConfirmEdit = {
                    val edited = st.editText.trim()
                    if (edited.isNotEmpty()) {
                        st.draft = edited
                        st.editingTone = null
                        submitReview(edited)
                    }
                },
                onCopy = onCopy
            )
            Spacer(Modifier.height(16.dp))
            // 결과 아래에도 입력창을 그대로 두어 문장을 고쳐 다시 검사할 수 있게 합니다.
            DraftInputCard(
                t = t,
                draft = st.draft,
                relation = st.relation,
                busy = st.busy,
                onDraftChange = {
                    st.draft = it
                    if (st.notice.isNotBlank()) st.notice = ""
                },
                onRelationChange = { st.relation = it },
                onLimit = { st.notice = t.draftReviewLimitToast },
                onVoice = { startVoiceInput() },
                onClear = {
                    st.draft = ""
                    st.notice = ""
                    st.editingTone = null
                },
                onSubmit = { submitReview(st.draft) }
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(t.disclaimer, color = TextMuted, fontSize = 11.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftInputCard(
    t: UiStrings,
    draft: String,
    relation: String,
    busy: Boolean,
    onDraftChange: (String) -> Unit,
    onRelationChange: (String) -> Unit,
    onLimit: () -> Unit,
    onVoice: () -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit
) {
    val maxChars = DraftReviewFallback.MAX_DRAFT_CHARS
    CardBox {
        Text(t.draftReviewRelTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DRAFT_RELATIONS.forEach { id ->
                SelectChip(
                    text = t.relLabel(id),
                    selected = relation == id
                ) { onRelationChange(id) }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = { v ->
                if (v.length <= maxChars) {
                    onDraftChange(v)
                } else {
                    onDraftChange(v.take(maxChars))
                    onLimit()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(t.draftReviewPlaceholder, fontSize = 13.sp) },
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${draft.length} / $maxChars",
                color = if (draft.length >= maxChars - 50) Coral else TextMuted,
                fontSize = 11.sp
            )
            Spacer(Modifier.weight(1f))
            MiniCopy("🎙️ ${t.draftReviewVoiceBtn}") { onVoice() }
            Spacer(Modifier.width(6.dp))
            MiniCopy(t.btnClear) { onClear() }
        }
        Spacer(Modifier.height(8.dp))
        // 앱은 마이크를 켜지 않습니다 — 키보드 자체 마이크 버튼 안내 한 줄.
        Text(t.draftReviewMicHint, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
    }
    Spacer(Modifier.height(10.dp))
    ActionButton(
        text = if (busy) t.draftReviewBusy else t.draftReviewSubmit,
        primary = draft.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy,
        icon = AppIcon.Sparkle
    ) { onSubmit() }
}

@Composable
private fun DraftResultSection(
    res: DraftReviewResult,
    t: UiStrings,
    editingTone: String?,
    editText: String,
    onEditTextChange: (String) -> Unit,
    onStartEdit: (String, String) -> Unit,
    onCancelEdit: () -> Unit,
    onConfirmEdit: () -> Unit,
    onCopy: (String) -> Unit
) {
    val verdictColor = when (res.verdict) {
        "ok" -> Mint
        "risky" -> Coral
        else -> Gold
    }
    val verdictText = when (res.verdict) {
        "ok" -> t.draftReviewVerdictOk
        "risky" -> t.draftReviewVerdictRisky
        else -> t.draftReviewVerdictDry
    }
    val burdenColor = levelColor(res.burdenLevel)
    val ghostColor = levelColor(res.ghostRisk)

    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(t.draftReviewVerdict, bg = GoldDim, fg = Cream)
            Spacer(Modifier.weight(1f))
            if (res.source == "ai") {
                Pill(t.draftReviewAiNote, bg = SageTint, fg = Mint)
            } else {
                Pill(t.draftReviewOfflineNote, bg = NavyChip, fg = TextMuted)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(verdictColor.copy(alpha = 0.16f))
                .border(BorderStroke(1.dp, verdictColor), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                verdictText,
                color = verdictColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(t.draftReviewComment, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text(res.comment, color = TextMain, fontSize = 15.sp, lineHeight = 22.sp)

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.draftReviewBurden, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Pill(levelLabel(res.burdenLevel, t), bg = burdenColor.copy(alpha = 0.18f), fg = burdenColor)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 1..5) {
                val on = i <= res.burden
                Box(
                    Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (on) burdenColor else TrackWarm)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.draftReviewGhost, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Pill(levelLabel(res.ghostRisk, t), bg = ghostColor.copy(alpha = 0.18f), fg = ghostColor)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(TrackWarm)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(res.ghostScore.coerceIn(2, 100) / 100f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ghostColor)
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Text("${res.ghostScore} / 100", color = TextMuted, fontSize = 11.sp)
        }
    }

    Spacer(Modifier.height(10.dp))
    CardBox {
        Text(t.draftReviewSuggestions, color = Cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        ToneSuggestionCard(
            tag = t.tonePlain,
            text = res.plain,
            t = t,
            editing = editingTone == "plain",
            editText = editText,
            onEditTextChange = onEditTextChange,
            onStartEdit = { onStartEdit("plain", res.plain) },
            onCancelEdit = onCancelEdit,
            onConfirmEdit = onConfirmEdit,
            onCopy = onCopy
        )
        Spacer(Modifier.height(8.dp))
        ToneSuggestionCard(
            tag = t.toneSoft,
            text = res.soft,
            t = t,
            editing = editingTone == "soft",
            editText = editText,
            onEditTextChange = onEditTextChange,
            onStartEdit = { onStartEdit("soft", res.soft) },
            onCancelEdit = onCancelEdit,
            onConfirmEdit = onConfirmEdit,
            onCopy = onCopy
        )
        Spacer(Modifier.height(8.dp))
        ToneSuggestionCard(
            tag = t.toneHumor,
            text = res.humor,
            t = t,
            editing = editingTone == "humor",
            editText = editText,
            onEditTextChange = onEditTextChange,
            onStartEdit = { onStartEdit("humor", res.humor) },
            onCancelEdit = onCancelEdit,
            onConfirmEdit = onConfirmEdit,
            onCopy = onCopy
        )
    }
}

@Composable
private fun ToneSuggestionCard(
    tag: String,
    text: String,
    t: UiStrings,
    editing: Boolean,
    editText: String,
    onEditTextChange: (String) -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onConfirmEdit: () -> Unit,
    onCopy: (String) -> Unit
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
        }
        Spacer(Modifier.height(6.dp))
        Text(text, color = TextMain, fontSize = 15.sp, lineHeight = 23.sp)
        Spacer(Modifier.height(8.dp))
        if (!editing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniCopy(t.copy) { onCopy(text) }
                Spacer(Modifier.width(6.dp))
                MiniCopy("✏️ ${t.draftReviewEditAgain}") { onStartEdit() }
            }
        } else {
            OutlinedTextField(
                value = editText,
                onValueChange = onEditTextChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(t.draftReviewPlaceholder, fontSize = 13.sp) },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    text = t.draftReviewResubmit,
                    primary = false,
                    enabled = editText.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) { onConfirmEdit() }
                ActionButton(
                    text = t.cancel,
                    modifier = Modifier.weight(1f)
                ) { onCancelEdit() }
            }
        }
    }
}
