package com.jujuv.replynote

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jujuv.replynote.data.Prefs
import com.jujuv.replynote.data.ReplyRepository
import com.jujuv.replynote.engine.DiagnosisEngine
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.I18n
import com.jujuv.replynote.ui.ReplyNoteApp
import com.jujuv.replynote.ui.ReplyNoteTheme

/**
 * 단일 액티비티 — 첫 화면(홈) 최상단의 [📸 대화 캡처 올리기] 버튼에서 시작합니다.
 *  - 다른 앱의 '공유하기'(ACTION_SEND: text/plain, image/… MIME) 수신 → 홈으로 바로 진입
 *  - 시스템 Photo Picker로 대화 캡처 이미지 1장 선택 (저장소 권한 없음)
 *  - '클립보드 붙여넣기' 버튼을 눌렀을 때만 클립보드 1회 읽기 (백그라운드 상시 감시 없음)
 *  - 런타임(위험) 권한 0개: 매니페스트에는 일반 권한 INTERNET 1개만 선언(AI 프록시 호출용)
 *  - AI 전송은 홈의 동의 팝업에서 '동의하고 분석'을 누른 경우에만 일어나며, 전송 직후 캡처 URI 상태를 비웁니다
 */
class MainActivity : ComponentActivity() {

    private var sharedText by mutableStateOf("")
    private var sharedImageUri by mutableStateOf<Uri?>(null)
    private var shareTick by mutableStateOf(0)

    private lateinit var repository: ReplyRepository
    private lateinit var replyEngine: ReplyEngine
    private lateinit var diagnosisEngine: DiagnosisEngine
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = ReplyRepository.fromAssets(this)
        replyEngine = ReplyEngine(repository.data, repository.i18n)
        diagnosisEngine = DiagnosisEngine(repository.data.temperature)
        prefs = Prefs(this)

        handleIncomingIntent(intent)

        setContent {
            ReplyNoteTheme {
                ReplyNoteApp(
                    replyEngine = replyEngine,
                    diagnosisEngine = diagnosisEngine,
                    prefs = prefs,
                    incomingText = sharedText,
                    incomingTick = shareTick,
                    incomingImage = sharedImageUri,
                    onPickImage = { uri ->
                        sharedImageUri = uri
                        shareTick++
                    },
                    onClearImage = { sharedImageUri = null },
                    onReadClipboard = { readClipboardOnce() },
                    onCopy = { text -> copyToClipboard(text) },
                    onShare = { text -> shareText(text) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val type = intent.type
        when {
            type == "text/plain" -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
                if (text.isNotEmpty()) {
                    sharedText = text
                    sharedImageUri = null
                    shareTick++
                }
            }
            type != null && type.startsWith("image/") -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) {
                    sharedImageUri = uri
                    sharedText = ""
                    shareTick++
                }
            }
        }
    }

    /** 사용자가 '클립보드 붙여넣기' 버튼을 누른 그 순간에만 호출됩니다. */
    private fun readClipboardOnce(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(this).toString().trim()
    }

    private fun copyToClipboard(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("reply", text))
    }

    private fun shareText(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooserTitle = try { I18n.forLang(prefs.lang()).shareChooserTitle } catch (_e: Exception) { "" }
        runCatching { startActivity(Intent.createChooser(send, chooserTitle)) }
    }
}
