package com.jujuv.replynote.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.BuildConfig
import com.jujuv.replynote.ai.GeminiReplyProvider
import com.jujuv.replynote.data.I18nCategory
import com.jujuv.replynote.data.I18nReplyItem
import com.jujuv.replynote.data.Prefs
import com.jujuv.replynote.engine.AiAnalysis
import com.jujuv.replynote.engine.DiagnosisEngine
import com.jujuv.replynote.engine.DiagnosisResult
import com.jujuv.replynote.engine.DraftReviewSource
import com.jujuv.replynote.engine.OnlineDraftReviewSource
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.I18n
import com.jujuv.replynote.i18n.Langs
import com.jujuv.replynote.util.SfxPlayer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * AI 추천 답장을 '저장(★)'했을 때 저장함에 보여 주기 위한 항목.
 * 대화 원문·캡처는 저장하지 않고, 사용자가 직접 저장을 누른 AI 답장 문구만 기기에 보관합니다.
 */
@Serializable
private data class SavedAiReply(
    val id: String = "",
    val tone: String = "",
    val text: String = ""
)

/** 저장한 AI 답장 목록을 앱 전용 SharedPreferences(reply_note_ai_saved)에만 보관합니다. */
private object AiSavedStore {
    private const val PREFS_NAME = "reply_note_ai_saved"
    private const val KEY_ITEMS = "items_v1"
    private const val ID_PREFIX = "aisaved_"

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(SavedAiReply.serializer())

    fun newId(existingCount: Int): String =
        ID_PREFIX + (existingCount + 1).toString(36) + "_" + System.currentTimeMillis().toString(36)

    fun isAiSavedId(id: String): Boolean = id.startsWith(ID_PREFIX)

    fun load(context: Context): List<SavedAiReply> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
    }

    fun save(context: Context, items: List<SavedAiReply>) {
        val raw = runCatching { json.encodeToString(serializer, items) }.getOrDefault("[]")
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, raw)
            .apply()
    }

    /** 저장함(SavedScreen)이 기존 즐겨찾기와 같은 방식으로 읽을 수 있도록 i18n 문구 항목으로 바꿔 줍니다. */
    fun asI18nItems(items: List<SavedAiReply>, lang: String): List<I18nReplyItem> =
        items.map { saved ->
            I18nReplyItem(
                id = saved.id,
                lang = Langs.normalize(lang),
                category = CATEGORY_AI_SAVED,
                tone = saved.tone,
                text = saved.text,
                tip = ""
            )
        }

    const val CATEGORY_AI_SAVED = "aisaved"
}

@Composable
fun ReplyNoteApp(
    replyEngine: ReplyEngine,
    diagnosisEngine: DiagnosisEngine,
    prefs: Prefs,
    incomingText: String,
    incomingTick: Int,
    incomingImage: Uri?,
    onPickImage: (Uri) -> Unit,
    onClearImage: () -> Unit,
    onReadClipboard: () -> String,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // 효과음(소리) 켜짐/꺼짐 — SfxPlayer 의 SharedPreferences(reply_note_sfx · sfx_enabled, 기본 켜짐)에 저장됩니다.
    var sfxOn by remember { mutableStateOf(SfxPlayer.isEnabled(context)) }
    // 가벼운 미세 진동(햅틱) — 기기의 햅틱 설정을 그대로 따릅니다.
    val hapticTick: () -> Unit = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    // UI 언어(12개국어). 첫 실행엔 기기 로케일로 자동 매핑된 값이 Prefs에 저장되어 있고, 수동 변경도 Prefs에 남습니다.
    var lang by remember { mutableStateOf(prefs.lang()) }
    val t = I18n.forLang(lang)
    val langLabel = Langs.nativeName(lang)
    var langDialogOpen by remember { mutableStateOf(false) }
    val openLanguage: () -> Unit = { langDialogOpen = true }

    // AI 프록시 주소가 빌드에 들어 있으면 AI 캡처 판, 비어 있으면 오프라인 전용으로 동작합니다.
    // langProvider 는 호출 시점의 화면 언어를 돌려주어 /analyze·/reply 요청의 lang 으로 실려 갑니다.
    val aiProvider: GeminiReplyProvider? = remember {
        if (BuildConfig.AI_PROXY_BASE_URL.isNotBlank()) {
            GeminiReplyProvider(langProvider = { prefs.lang() })
        } else null
    }

    // v2.5 — 초안 검수 온라인 훅(선택). AI 주소가 있는 빌드에서만 만들고, 없거나 실패하면 로컬 폴백으로 즉시 동작합니다.
    val draftOnlineSource: DraftReviewSource? = remember {
        if (BuildConfig.AI_PROXY_BASE_URL.isNotBlank()) {
            OnlineDraftReviewSource()
        } else null
    }

    // 0 = 홈(캡처·분석) · 1 = 답장 찾기 · 2 = 채널·팁 · 3 = 저장함
    var tab by rememberSaveable { mutableStateOf(0) }
    // v2.5 — 홈 상단 2칸 스위치 상태: 0 = '뭐라 답하지'(기존 홈) · 1 = '뭐라 보내지?'(보내기 전 초안 검사)
    // 시스템 뒤로가기를 누르면 '뭐라 보내지?' → '뭐라 답하지'로 돌아옵니다.
    var homeMode by rememberSaveable { mutableStateOf(0) }
    var tempInput by rememberSaveable { mutableStateOf("") }
    var checked by remember { mutableStateOf(setOf<String>()) }
    var offlineResult by remember { mutableStateOf<DiagnosisResult?>(null) }
    var aiResult by remember { mutableStateOf<AiAnalysis?>(null) }
    var diagRecords by remember { mutableStateOf(prefs.recentDiag()) }
    var favIds by remember { mutableStateOf(prefs.favorites()) }
    var incomingNote by remember { mutableStateOf("") }
    // 사용자가 '저장(★)'을 누른 AI 추천 답장 목록(기기 안에만 보관).
    var aiSaved by remember { mutableStateOf(AiSavedStore.load(context)) }
    // v2.5.1 — AI 결과 아래 'AI 대화창'의 이 대화 기록(현재 세션 RAM). 디스크·서버 저장 없음.
    // [지우기]/[새로 분석], 다른 캡처·새 텍스트로 교체, 앱 프로세스 종료 시 함께 사라집니다.
    val refinementHistory = remember { mutableStateListOf<RefinementTurn>() }

    // Android Photo Picker: 저장소 전체 읽기 권한 없이 사용자가 고른 이미지 1장만 받습니다.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickImage(uri)
    }

    LaunchedEffect(incomingTick) {
        if (incomingTick > 0) {
            if (incomingImage != null) {
                incomingNote = t.incomingImageNote
                tab = 0
                homeMode = 0
                // v2.5.1 — 다른 캡처로 교체되면 이전 결과·AI 대화 기록을 정리합니다.
                aiResult = null
                offlineResult = null
                refinementHistory.clear()
            } else if (incomingText.isNotBlank()) {
                tempInput = incomingText
                incomingNote = t.incomingTextNote
                tab = 0
                homeMode = 0
                // v2.5.1 — 새 텍스트로 교체되면 이전 결과·AI 대화 기록을 정리합니다.
                aiResult = null
                offlineResult = null
                refinementHistory.clear()
            }
        }
    }

    val copyAndToast: (String) -> Unit = { text ->
        onCopy(text)
        Toast.makeText(context, t.copiedToast, Toast.LENGTH_SHORT).show()
        SfxPlayer.playCopy(context) // 가벼운 "톡!" 효과음
        hapticTick()
    }

    // 헤더의 소리/음소거 토글 — SharedPreferences 에 저장하고, 켤 때는 확인용으로 짧은 톤을 한 번 들려줍니다.
    val toggleSfx: () -> Unit = {
        val next = SfxPlayer.toggle(context)
        sfxOn = next
        if (next) SfxPlayer.playSave(context)
        hapticTick()
    }

    // 답장 찾기 · 저장함의 ☆ 저장 토글 — 저장할 때만 작은 반짝임 효과음, 해제는 미세 진동만.
    val toggleFav: (String) -> Unit = { id ->
        val wasFav = id in favIds
        favIds = prefs.toggleFavorite(id)
        if (!wasFav) SfxPlayer.playSave(context)
        hapticTick()
    }

    // AI 추천 답장 '저장(★)' 토글 — 기존 즐겨찾기(favIds)와 같은 목록을 쓰고, 문구는 AiSavedStore에 보관합니다.
    val toggleAiSave: (String, String) -> Unit = { tone, text ->
        val existing = aiSaved.firstOrNull { it.tone == tone && it.text == text }
        val id = existing?.id ?: AiSavedStore.newId(aiSaved.size)
        val wasSaved = id in favIds
        if (existing == null) {
            val next = aiSaved + SavedAiReply(id = id, tone = tone, text = text)
            aiSaved = next
            AiSavedStore.save(context, next)
        }
        favIds = prefs.toggleFavorite(id)
        if (!wasSaved) SfxPlayer.playSave(context) // ★ 저장 — 작은 반짝임 3음
        hapticTick()
    }

    val isAiReplySaved: (String, String) -> Boolean = { tone, text ->
        aiSaved.any { it.tone == tone && it.text == text && it.id in favIds }
    }

    // 저장함에는 기존 즐겨찾기(120문구·폴백 문구)와 함께 저장한 AI 답장도 같은 카드 모양으로 보이도록
    // 저장한 AI 답장을 i18n 문구 항목으로 덧붙인 ReplyEngine을 씁니다. (SavedScreen.kt 수정 없이 동작)
    val savedEngine: ReplyEngine = remember(replyEngine, aiSaved, lang) {
        if (aiSaved.isEmpty()) {
            replyEngine
        } else {
            val base = replyEngine.i18n
            val categoryLabels = I18n.all.mapValues { it.value.aiSavedCategory }
            val meta = base.meta.copy(
                categories = base.meta.categories.filter { it.id != AiSavedStore.CATEGORY_AI_SAVED } +
                    I18nCategory(id = AiSavedStore.CATEGORY_AI_SAVED, labels = categoryLabels)
            )
            val items = base.items.filter { !AiSavedStore.isAiSavedId(it.id) } +
                AiSavedStore.asI18nItems(aiSaved, lang)
            ReplyEngine(data = replyEngine.data, i18n = base.copy(meta = meta, items = items))
        }
    }

    if (langDialogOpen) {
        LanguageDialog(
            t = t,
            currentLang = lang,
            onPick = { code ->
                lang = prefs.setLang(code)
                langDialogOpen = false
            },
            onDismiss = { langDialogOpen = false }
        )
    }

    // v2.5 — '뭐라 보내지?' 탭 화면 상태(적던 초안·결과). 탭을 오가도 유지되며 디스크에는 저장하지 않습니다.
    val draftReviewState = remember { DraftReviewState() }

    // v2.5 — '뭐라 보내지?' 탭에서 시스템 뒤로가기를 누르면 '뭐라 답하지' 홈으로 돌아갑니다.
    BackHandler(enabled = homeMode == 1) { homeMode = 0 }

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            NavigationBar(containerColor = NavyCard, tonalElevation = 0.dp) {
                val tabs = listOf(
                    AppIcon.Home to t.tabHome,
                    AppIcon.Chat to t.tabFind,
                    AppIcon.Tips to t.tabTips,
                    AppIcon.Star to t.tabSaved
                )
                tabs.forEachIndexed { index, item ->
                    val selected = tab == index
                    val tint = if (selected) Gold else TextMuted
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            tab = index
                            homeMode = 0
                        },
                        icon = {
                            VectorIcon(
                                icon = if (selected && item.first == AppIcon.Star) AppIcon.StarFilled else item.first,
                                tint = tint,
                                iconSize = 22.dp
                            )
                        },
                        label = { Text(item.second, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Gold,
                            selectedTextColor = Gold,
                            indicatorColor = GoldDim,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    ) { inner ->
        Box(
            Modifier
                .padding(inner)
                .fillMaxSize()
                .background(Navy)
        ) {
            when (tab) {
                0 -> HomeScreen(
                    t = t,
                    lang = lang,
                    langLabel = langLabel,
                    onLanguageClick = openLanguage,
                    diagnosisEngine = diagnosisEngine,
                    replyEngine = replyEngine,
                    aiProvider = aiProvider,
                    input = tempInput,
                    onInputChange = { tempInput = it },
                    checked = checked,
                    onCheckedChange = { checked = it },
                    offlineResult = offlineResult,
                    onOfflineResult = { offlineResult = it },
                    aiResult = aiResult,
                    onAiResult = { aiResult = it },
                    incomingImage = incomingImage,
                    incomingNote = incomingNote,
                    onPickImage = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onClearImage = onClearImage,
                    onReadClipboard = onReadClipboard,
                    onCopy = copyAndToast,
                    onShare = onShare,
                    onSaveDiag = { rec -> diagRecords = prefs.addDiag(rec) },
                    onOpenFind = { tab = 1 },
                    isAiReplySaved = isAiReplySaved,
                    onToggleAiSaved = toggleAiSave,
                    sfxEnabled = sfxOn,
                    onToggleSfx = toggleSfx,
                    homeMode = homeMode,
                    onHomeModeChange = { homeMode = it },
                    draftOnlineSource = draftOnlineSource,
                    draftReviewState = draftReviewState,
                    refinementHistory = refinementHistory,
                    onIncomingNoteClear = { incomingNote = "" }
                )
                1 -> FindScreen(
                    t = t,
                    lang = lang,
                    langLabel = langLabel,
                    onLanguageClick = openLanguage,
                    engine = replyEngine,
                    favIds = favIds,
                    onToggleFav = toggleFav,
                    onCopy = copyAndToast,
                    onShare = onShare
                )
                2 -> TipsScreen(
                    t = t,
                    langLabel = langLabel,
                    onLanguageClick = openLanguage,
                    reply = replyEngine,
                    onCopy = copyAndToast
                )
                else -> SavedScreen(
                    t = t,
                    langLabel = langLabel,
                    onLanguageClick = openLanguage,
                    replyEngine = savedEngine,
                    favIds = favIds,
                    records = diagRecords,
                    onToggleFav = toggleFav,
                    onClearRecords = {
                        prefs.clearDiag()
                        diagRecords = emptyList()
                    },
                    onCopy = copyAndToast
                )
            }
        }
    }
}
