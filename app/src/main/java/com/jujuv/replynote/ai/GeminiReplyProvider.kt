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
 *   POST {base}/analyze  { mode:"image"|"text", mimeType, imageBase64, text, lang }
 *        → 200 { plain, soft, humor, reading, temperature, source:"ai" }
 *   POST {base}/reply    { relation, situation, incomingText, lang }
 *        → 200 { plain, soft, humor, source:"ai" }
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
    ): AiAnalysis? {
        if (!isConfigured) return null
        if (imageBase64.isNullOrBlank() && text.isNullOrBlank()) return null
        val payload = JSONObject().apply {
            put("mode", if (!imageBase64.isNullOrBlank()) "image" else "text")
            if (!imageBase64.isNullOrBlank()) {
                put("imageBase64", imageBase64)
                put("mimeType", mimeType ?: "image/jpeg")
            }
            if (!text.isNullOrBlank()) put("text", text)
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
