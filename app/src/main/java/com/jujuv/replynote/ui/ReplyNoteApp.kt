package com.jujuv.replynote.ui

import android.net.Uri
import android.widget.Toast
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.BuildConfig
import com.jujuv.replynote.ai.GeminiReplyProvider
import com.jujuv.replynote.data.Prefs
import com.jujuv.replynote.engine.AiAnalysis
import com.jujuv.replynote.engine.DiagnosisEngine
import com.jujuv.replynote.engine.DiagnosisResult
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.I18n
import com.jujuv.replynote.i18n.Langs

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

    // 0 = 홈(📸 캡처·분석) · 1 = 답장 찾기 · 2 = 채널·팁 · 3 = 저장함
    var tab by rememberSaveable { mutableStateOf(0) }
    var tempInput by rememberSaveable { mutableStateOf("") }
    var checked by remember { mutableStateOf(setOf<String>()) }
    var offlineResult by remember { mutableStateOf<DiagnosisResult?>(null) }
    var aiResult by remember { mutableStateOf<AiAnalysis?>(null) }
    var diagRecords by remember { mutableStateOf(prefs.recentDiag()) }
    var favIds by remember { mutableStateOf(prefs.favorites()) }
    var incomingNote by remember { mutableStateOf("") }

    // Android Photo Picker: 저장소 전체 읽기 권한 없이 사용자가 고른 이미지 1장만 받습니다.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickImage(uri)
    }

    LaunchedEffect(incomingTick) {
        if (incomingTick > 0) {
            if (incomingImage != null) {
                incomingNote = t.incomingImageNote
                tab = 0
            } else if (incomingText.isNotBlank()) {
                tempInput = incomingText
                incomingNote = t.incomingTextNote
                tab = 0
            }
        }
    }

    val copyAndToast: (String) -> Unit = { text ->
        onCopy(text)
        Toast.makeText(context, t.copiedToast, Toast.LENGTH_SHORT).show()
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

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            NavigationBar(containerColor = NavyCard, tonalElevation = 0.dp) {
                val tabs = listOf(
                    "📸" to t.tabHome,
                    "💬" to t.tabFind,
                    "📌" to t.tabTips,
                    "★" to t.tabSaved
                )
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Text(item.first, fontSize = 16.sp) },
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
                    onOpenFind = { tab = 1 }
                )
                1 -> FindScreen(
                    t = t,
                    lang = lang,
                    langLabel = langLabel,
                    onLanguageClick = openLanguage,
                    engine = replyEngine,
                    favIds = favIds,
                    onToggleFav = { id -> favIds = prefs.toggleFavorite(id) },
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
                    replyEngine = replyEngine,
                    favIds = favIds,
                    records = diagRecords,
                    onToggleFav = { id -> favIds = prefs.toggleFavorite(id) },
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
