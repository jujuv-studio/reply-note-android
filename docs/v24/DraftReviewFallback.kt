package com.jujuv.replynote.engine

import kotlin.math.roundToInt

/**
 * v2.4 선톡 초안 검수(draft_review) — 오프라인/네트워크 오류 시 즉시 동작하는 로컬 규칙 기반 폴백.
 *
 * · 순수 Kotlin(Android API·네트워크·파일 I/O 0). 입력 초안 원문은 계산 후 보관하지 않습니다.
 * · 응답 모양은 draft_review_spec_v24.md §4 의 AI 응답 스키마와 동일하며 source = "offline".
 * · comment 문구는 draft_review_i18n_v24.json 의 fallbackComments[코드][lang] 를 그대로 넘겨주면 됩니다.
 *   (기본값은 한국어 7사유 코멘트)
 * · 참고 구현입니다 — 앱 화면 배선은 주주브이/정균님 몫이며, 이 파일만으로는 컴파일·호출되지 않습니다.
 */
data class DraftReviewResult(
    val verdict: String,          // ok | dry | risky
    val burden: Int,              // 1..5
    val burdenLevel: String,      // low | mid | high
    val ghostRisk: String,        // low | mid | high
    val ghostScore: Int,          // 0..100
    val commentCode: String,      // all_ok | too_long | many_questions | pushy | stiff | mixed_speech | no_hook
    val comment: String,
    val plain: String,
    val soft: String,
    val humor: String,
    val reasons: List<String>,
    val source: String = "offline",
    val mode: String = "review_draft"
)

object DraftReviewFallback {

    private val PUSHY_RE = Regex(
        "빨리|당장|지금\\s*당장|왜\\s*답|왜\\s*안|언제\\s*답|답장\\s*좀|답\\s*좀|봤어|읽었어|전화해|꼭|반드시|기다려|몇\\s*번"
    )
    private val STIFF_RE = Regex("합니다|습니다|하십시오|바랍니다|요청드립니다|회신|귀하|본인")
    private val POLITE_END_RE = Regex("(요|세요|습니다|입니다|까요|나요|어요|아요|해요)[\\s.?!~]*$")
    private val CASUAL_END_RE = Regex("(야|어|아|지|자|냐|니|게|래|거든|잖아|빠)[\\s.?!~]*$")
    private val HOOK_WORDS = listOf("혹시", "괜찮", "어때", "볼래", "갈래", "할래", "있어", "있으세요", "주세요", "주면", "좋겠")
    private val SOFTENER_WORDS = listOf("혹시", "편하실 때", "편할 때", "바쁘시면", "괜찮으면", "부담")
    private val SENTENCE_SPLIT = Regex("(?<=[.?!~])\\s*")

    private val KO_COMMENTS: Map<String, String> = mapOf(
        "too_long" to "조금 길어서 부담을 줄 수 있어요. 핵심만 남기고 짧게 줄여 보세요.",
        "many_questions" to "물음표가 많으면 답장하기 벅차게 느껴질 수 있어요. 질문은 하나로 줄여 보세요.",
        "pushy" to "재촉하는 듯한 표현이 있어요. 상대가 편할 때 답할 수 있게 여지를 남겨 주세요.",
        "stiff" to "어미가 다소 딱딱해요. '해요'체로 부드럽게 바꿔 보세요.",
        "mixed_speech" to "존댓말과 반말이 섞여 있어요. 한 가지 말투로 맞춰 보세요.",
        "no_hook" to "답하기 쉬운 여지가 적어요. 가벼운 질문이나 선택지를 하나 얹어 보세요.",
        "all_ok" to "부담 없이 읽히는 초안이에요. 그대로 보내도 괜찮아요."
    )

    private val REASON_PRIORITY = listOf("pushy", "many_questions", "mixed_speech", "too_long", "stiff", "no_hook")
    private val FORMAL_RELATIONS = setOf("work", "some", "family", "group", "opener")
    private val VALID_RELATIONS = setOf("work", "some", "love", "friend", "family", "group", "opener")

    fun normalizeRelation(relation: String?): String {
        val r = relation?.trim()?.lowercase().orEmpty()
        return if (r in VALID_RELATIONS) r else "friend"
    }

    /**
     * @param comments 코드→언어→문장 맵. 비우면 한국어 기본 코멘트를 씁니다.
     *                 예: draft_review_i18n_v24.json 의 fallbackComments 를 그대로 변환해 전달.
     */
    fun review(
        draft: String,
        relation: String? = null,
        lang: String = "ko",
        comments: Map<String, Map<String, String>> = emptyMap()
    ): DraftReviewResult {
        val rel = normalizeRelation(relation)
        val text = draft.trim()
        val clean = collapse(text)
        val charCount = clean.filterNot { it.isWhitespace() }.length
        val questions = clean.count { it == '?' || it == '？' }
        val sentences = clean.split(SENTENCE_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }
        val tooLong = charCount > 80 || sentences.size >= 4
        val pushyCount = PUSHY_RE.findAll(clean).count()
        val stiff = STIFF_RE.containsMatchIn(clean)
        val polite = sentences.any { POLITE_END_RE.containsMatchIn(it) }
        val casual = sentences.any { CASUAL_END_RE.containsMatchIn(it) }
        val mixed = polite && casual
        val doublePunct = clean.contains("??") || clean.contains("!!")
        val greeting = clean.contains("안녕")
        val softener = SOFTENER_WORDS.any { clean.contains(it) }
        val hasHookWord = HOOK_WORDS.any { clean.contains(it) }
        val noHook = questions == 0 && !hasHookWord

        var burdenRaw = 1.5
        if (tooLong) burdenRaw += 1.0
        if (questions >= 3) burdenRaw += 1.0 else if (questions == 2) burdenRaw += 0.5
        burdenRaw += 1.2 * minOf(pushyCount, 3)
        if (stiff) burdenRaw += 0.5
        if (mixed) burdenRaw += 1.0
        if (doublePunct) burdenRaw += 0.8
        if (greeting) burdenRaw -= 0.4
        if (softener) burdenRaw -= 0.4
        val burden = burdenRaw.coerceIn(1.0, 5.0).roundToInt().coerceIn(1, 5)
        val burdenLevel = when {
            burden <= 2 -> "low"
            burden == 3 -> "mid"
            else -> "high"
        }

        var ghost = 20
        if (questions > 0) ghost += 12 * minOf(questions, 3)
        ghost += 18 * minOf(pushyCount, 2)
        if (tooLong) ghost += 12
        if (charCount > 50) ghost += 8
        if (mixed) ghost += 8
        if (noHook) ghost += 10
        if (doublePunct) ghost += 8
        if (greeting) ghost -= 5
        if (softener) ghost -= 6
        ghost = ghost.coerceIn(0, 100)
        val ghostRisk = when {
            ghost < 35 -> "low"
            ghost < 60 -> "mid"
            else -> "high"
        }

        val verdict = when {
            (pushyCount >= 1 && burden >= 3) || burden >= 4 || ghostRisk == "high" -> "risky"
            burden == 3 || stiff || mixed || noHook || ghostRisk == "mid" -> "dry"
            else -> "ok"
        }

        val reasons = mutableListOf<String>()
        if (pushyCount > 0) reasons.add("pushy")
        if (questions >= 3) reasons.add("many_questions")
        if (mixed) reasons.add("mixed_speech")
        if (tooLong) reasons.add("too_long")
        if (stiff) reasons.add("stiff")
        if (noHook) reasons.add("no_hook")
        val commentCode = reasons.firstOrNull { it in REASON_PRIORITY } ?: "all_ok"

        val comment = comments[commentCode]?.get(lang)?.takeIf { it.isNotBlank() }
            ?: comments[commentCode]?.get("ko")
            ?: KO_COMMENTS[commentCode]
            ?: KO_COMMENTS.getValue("all_ok")

        val fixed = applySoftFixes(clean)
        val core = takeCore(fixed)
        val formal = rel in FORMAL_RELATIONS
        val softClosing = when {
            rel == "work" -> "편하실 때 말씀 주세요."
            formal -> "바쁘시면 편하실 때 답 주세요."
            else -> "시간 될 때 답 주면 돼."
        }
        val hasGreetingInCore = core.contains("안녕")
        val prefix = if (hasGreetingInCore) "" else if (formal) "안녕하세요! " else "안녕 "
        val hasClosing = core.contains("주세요") || core.contains("주셔도") || core.contains("주면 돼")
        var plain = core.ifEmpty { "안녕하세요!" }
        var soft = if (hasClosing) prefix + core else prefix + core + " " + softClosing
        val humorClosing = if (formal) {
            "답장은 편하실 때 주셔도 돼요. 저는 느긋하게 기다리는 편이에요."
        } else {
            "시간 될 때 답 주면 돼. 나는 기다리는 거 잘해."
        }
        var humor = if (core.contains("기다리는 편")) core else core + " " + humorClosing
        if (plain == soft) plain = "혹시 $plain"
        if (plain == humor) humor = "$humor (천천히요!)"
        if (soft == humor) soft = "$soft (편하실 때요!)"

        return DraftReviewResult(
            verdict = verdict,
            burden = burden,
            burdenLevel = burdenLevel,
            ghostRisk = ghostRisk,
            ghostScore = ghost,
            commentCode = commentCode,
            comment = comment,
            plain = plain,
            soft = soft,
            humor = humor,
            reasons = if (reasons.isEmpty()) listOf("all_ok") else reasons
        )
    }

    private fun collapse(s: String): String = s.trim()
        .replace(Regex("\\s+"), " ")
        .replace(Regex("\\?{2,}"), "?")
        .replace(Regex("!{2,}"), "!")

    private fun applySoftFixes(t: String): String {
        var s = t
        s = s.replace(Regex("왜\\s*답장\\s*안\\s*해\\??\\s*바빠\\??"), "바쁜가 봐")
        s = s.replace(Regex("왜\\s*답장\\s*안\\s*해\\??"), "바쁜가 봐")
        s = s.replace(Regex("왜\\s*답\\s*안\\s*해\\??"), "바쁜가 봐")
        s = s.replace(Regex("언제\\s*답해\\s*줄\\s*거야\\??"), "시간 될 때 답 주면 좋아")
        s = s.replace(Regex("지금\\s*당장|당장|빨리\\s*"), "")
        s = s.replace(Regex("답장\\s*좀"), "시간 될 때")
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    private fun takeCore(text: String, maxSentences: Int = 2, maxChars: Int = 80): String {
        val parts = text.split(SENTENCE_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }
        val sb = StringBuilder()
        var count = 0
        for (p in parts) {
            if (sb.isNotEmpty() && sb.length + 1 + p.length > maxChars) break
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(p)
            count++
            if (count >= maxSentences) break
        }
        return sb.toString().trim().trimEnd('~').trim()
    }
}
