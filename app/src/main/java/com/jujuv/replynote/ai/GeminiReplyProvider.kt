package com.jujuv.replynote.ai

import com.jujuv.replynote.BuildConfig
import com.jujuv.replynote.engine.AiAnalysis
import com.jujuv.replynote.engine.OptionalAiReplyProvider
import com.jujuv.replynote.engine.ThreeToneReplies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * [진짜 AI 캡처 판] Gemini Flash-Lite(Vision) 프록시 어댑터.
 *
 *  - 앱에는 API 키를 절대 넣지 않습니다. 앱은 BuildConfig.AI_PROXY_BASE_URL(서버리스 프록시 주소)만 알고,
 *    프록시(proxy/worker.js · Cloudflare Workers 무료 티어)가 GEMINI_API_KEY를 시크릿으로 보관합니다.
 *    (워커 기본 모델 gemini-3.5-flash-lite · 폴백 gemini-3.1-flash-lite — 모델 이름도 앱이 아니라 워커 환경변수가 정합니다.)
 *  - 주소가 비어 있으면(기본 빌드) 어떤 네트워크 요청도 하지 않고 null을 돌려주며,
 *    화면은 자동으로 오프라인 모드(reply_data.json 120문구 + DiagnosisEngine)로 동작합니다.
 *  - 호출은 사용자가 동의 팝업에서 '동의하고 분석'을 누른 뒤에만 일어납니다.
 *  - 요청 본문의 lang(12개국어 코드)은 지금 화면 언어이며, 워커가 그 언어로 요약·답장 3안·추천 이유를 생성합니다.
 *
 * 엔드포인트 계약(worker.js 와 1:1):
 *   POST {base}/analyze  { mode:"image"|"text", mimeType, imageBase64, text, lang, refinement? }
 *        → 200 { plain, soft, humor, reading, temperature, source:"ai" }
 *   POST {base}/reply    { relation, situation, incomingText, lang }
 *        → 200 { plain, soft, humor, source:"ai" }
 *
 * v2.5.1 — `refinement` (선택, 1필드): 'AI 대화창'에서 보낸 칩/한 줄 피드백(예: "더 짧게 · 이번 주는
 *   어렵다고 돌려 말해 줘"). 있으면 같은 캡처/원문으로 답장 3톤을 다시 씁니다. 서버는 저장하지 않습니다.
 */
class GeminiReplyProvider(
    private val baseUrl: String = BuildConfig.AI_PROXY_BASE_URL,
    private val langProvider: () -> String = { "ko" }
) : OptionalAiReplyProvider {

    /** 프록시 주소가 설정된 빌드인지. false면 AI 버튼을 숨기고 오프라인으로만 동작합니다. */
    val isConfigured: Boolean get() = baseUrl.isNotBlank()

    override suspend fun generateThreeTones(
        relation: String,
        situation: String,
        incomingText: String
    ): ThreeToneReplies? {
        if (!isConfigured) return null
        val payload = JSONObject()
            .put("relation", relation)
            .put("situation", situation)
            .put("incomingText", incomingText)
            .put("lang", langProvider())
        val obj = postJson("/reply", payload) ?: return null
        val plain = obj.optString("plain")
        val soft = obj.optString("soft")
        val humor = obj.optString("humor")
        if (plain.isBlank() || soft.isBlank() || humor.isBlank()) return null
        return ThreeToneReplies(plain = plain, soft = soft, humor = humor, source = "ai")
    }

    override suspend fun analyzeCapture(
        imageBase64: String?,
        mimeType: String?,
        text: String?
    ): AiAnalysis? = analyzeCapture(imageBase64, mimeType, text, null)

    /**
     * v2.5.1 — [refinementNote] 를 함께 보내면 'AI 대화창'의 피드백을 반영한 답장을 다시 받습니다.
     *  · 요청 본문에 `refinement` 필드 1개를 추가로 보냅니다 (새 worker.js 가 그대로 읽음).
     *  · 하위 호환: 기존 Worker(refinement 미지원)에서도 텍스트 모드는 반영되도록 text 끝에
     *    `[사용자 수정 요청]` 보조 문구를 덧붙여 보냅니다. (이미지 캡처 모드는 worker.js 재배포 필요 — README 참고)
     */
    suspend fun analyzeCapture(
        imageBase64: String?,
        mimeType: String?,
        text: String?,
        refinementNote: String?
    ): AiAnalysis? {
        if (!isConfigured) return null
        val note = refinementNote?.trim().orEmpty().take(300)
        if (imageBase64.isNullOrBlank() && text.isNullOrBlank() && note.isBlank()) return null
        val payload = JSONObject().apply {
            put("mode", if (!imageBase64.isNullOrBlank()) "image" else "text")
            if (!imageBase64.isNullOrBlank()) {
                put("imageBase64", imageBase64)
                put("mimeType", mimeType ?: "image/jpeg")
            }
            val baseText = text.orEmpty().trim()
            if (baseText.isNotBlank() || note.isNotBlank()) {
                // 하위 호환 보조 문구: 기존 Worker 는 text 를 그대로 프롬프트에 넣으므로 수정 요청이 그대로 전달됩니다.
                put(
                    "text",
                    when {
                        note.isBlank() -> baseText
                        baseText.isBlank() -> "[사용자 수정 요청]\n$note"
                        else -> "$baseText\n\n[사용자 수정 요청]\n$note"
                    }
                )
            }
            if (note.isNotBlank()) put("refinement", note)
            put("lang", langProvider())
        }
        val obj = postJson("/analyze", payload) ?: return null
        val plain = obj.optString("plain")
        val soft = obj.optString("soft")
        val humor = obj.optString("humor")
        if (plain.isBlank() || soft.isBlank() || humor.isBlank()) return null
        val temperature = if (obj.has("temperature") && !obj.isNull("temperature")) {
            obj.optInt("temperature", -1).takeIf { it in 0..100 }
        } else null
        return AiAnalysis(
            plain = plain,
            soft = soft,
            humor = humor,
            reading = obj.optString("reading"),
            temperature = temperature,
            source = "ai"
        )
    }

    private suspend fun postJson(path: String, payload: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(baseUrl.trimEnd('/') + path)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val bodyText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            JSONObject(bodyText)
        }.getOrNull()
    }
}
