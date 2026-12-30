package com.jujuv.replynote.engine

import com.jujuv.replynote.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * v2.5 — 초안 검수 결과를 가져오는 소스 인터페이스.
 * AI(온라인 Worker)든 오프라인 폴백([DraftReviewFallback])이든 같은 [DraftReviewResult] 모양으로 돌려줍니다.
 */
interface DraftReviewSource {
    /** null 을 돌려주면 화면이 [DraftReviewFallback] 으로 즉시 폴백합니다. */
    suspend fun review(draft: String, relation: String, lang: String): DraftReviewResult?
}

/**
 * 온라인 Worker `POST /analyze { mode:"review_draft", draft, relation, lang }` 호출 훅.
 *
 * · `BuildConfig.AI_PROXY_BASE_URL` 이 비어 있는 오프라인 빌드면 아무 요청도 하지 않고 null → 로컬 폴백.
 * · 타임아웃은 명세 권장값 4초. HTTP 오류·파싱 실패·3톤 중 빈 값이면 null → 로컬 폴백.
 * · 보내는 내용은 초안 문장 + 관계 코드 + 언어 코드뿐입니다. (이미지·연락처·개인 식별 정보 없음)
 * · 호출은 화면의 동의 팝업에서 사용자가 동의한 뒤에만 일어납니다.
 */
class OnlineDraftReviewSource(
    private val baseUrl: String = BuildConfig.AI_PROXY_BASE_URL,
    private val timeoutMs: Int = 4_000
) : DraftReviewSource {

    val isConfigured: Boolean get() = baseUrl.isNotBlank()

    override suspend fun review(draft: String, relation: String, lang: String): DraftReviewResult? {
        if (!isConfigured) return null
        val clean = draft.trim()
        if (clean.isEmpty() || clean.length > DraftReviewFallback.MAX_DRAFT_CHARS) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject()
                    .put("mode", "review_draft")
                    .put("draft", clean)
                    .put("relation", DraftReviewFallback.normalizeRelation(relation))
                    .put("lang", lang)
                val obj = postJson("/analyze", payload) ?: return@runCatching null
                parse(obj)
            }.getOrNull()
        }
    }

    private fun postJson(path: String, payload: JSONObject): JSONObject? {
        val url = URL(baseUrl.trimEnd('/') + path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            val code = conn.responseCode
            if (code !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private val REASON_CODES = setOf("too_long", "many_questions", "pushy", "stiff", "mixed_speech", "no_hook", "all_ok")

        /**
         * Worker 응답(`mode:"review_draft"`)을 앱 공통 [DraftReviewResult] 로 정규화합니다.
         * 명세의 `normalizeReviewDraft` 와 같은 규칙: burden 기준으로 burden_level 재계산, 값 clamp,
         * 3톤(plain/soft/humor) 중 하나라도 비면 null(→ 로컬 폴백), comment 가 비어도 null.
         */
        fun parse(obj: JSONObject?): DraftReviewResult? {
            if (obj == null) return null
            val s = obj.optJSONObject("suggestions") ?: return null
            val plain = s.optString("plain").trim()
            val soft = s.optString("soft").trim()
            val humor = s.optString("humor").trim()
            if (plain.isEmpty() || soft.isEmpty() || humor.isEmpty()) return null

            val verdict = when (val v = obj.optString("verdict").trim()) {
                "ok", "dry", "risky" -> v
                else -> "dry"
            }
            val burden = obj.optInt("burden", 3).coerceIn(1, 5)
            val burdenLevel = when {
                burden <= 2 -> "low"
                burden == 3 -> "mid"
                else -> "high"
            }
            val ghostRisk = when (val g = obj.optString("ghost_risk").trim()) {
                "low", "mid", "high" -> g
                else -> if (burden >= 4) "high" else if (burden == 3) "mid" else "low"
            }
            val rawScore = obj.optInt("ghost_score", -1)
            val ghostScore = (if (rawScore in 0..100) rawScore else when (ghostRisk) {
                "high" -> 75
                "mid" -> 50
                else -> 25
            }).coerceIn(0, 100)

            val reasons = mutableListOf<String>()
            val arr = obj.optJSONArray("reasons")
            if (arr != null) {
                val n = minOf(arr.length(), 5)
                for (i in 0 until n) {
                    val r = arr.optString(i).trim()
                    if (r.isNotEmpty()) reasons.add(r)
                }
            }
            val code = reasons.firstOrNull { it in REASON_CODES } ?: "all_ok"
            val comment = obj.optString("comment").trim().take(200)
            if (comment.isEmpty()) return null

            return DraftReviewResult(
                verdict = verdict,
                burden = burden,
                burdenLevel = burdenLevel,
                ghostRisk = ghostRisk,
                ghostScore = ghostScore,
                commentCode = code,
                comment = comment,
                plain = plain,
                soft = soft,
                humor = humor,
                reasons = if (reasons.isEmpty()) listOf("all_ok") else reasons,
                source = "ai",
                mode = "review_draft"
            )
        }
    }
}
