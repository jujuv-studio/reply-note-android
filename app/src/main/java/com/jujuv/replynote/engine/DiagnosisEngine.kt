package com.jujuv.replynote.engine

import com.jujuv.replynote.data.Band
import com.jujuv.replynote.data.Temperature
import com.jujuv.replynote.i18n.I18n
import com.jujuv.replynote.i18n.UiStrings
import kotlin.math.roundToInt

/** 대화 원문에서 뽑아낸 계산 지표(화면의 '계산 요약'에 쓰임). 원문 자체는 보관하지 않습니다. */
data class DiagMetrics(
    val lines: Int = 0,
    val avg: Int = 0,
    val shortPct: Int = 0,
    val qPct: Int = 0,
    val urlPct: Int = 0,
    val pos: Int = 0,
    val cold: Int = 0,
    val textScore: Int = 0,
    val hasText: Boolean = false
)

/** badge: warm(따뜻함) | mid(보통) | cold(식음) | unread(안 읽음) */
data class DiagnosisResult(
    val score: Int,
    val bandIndex: Int,
    val band: Band,
    val badge: String,
    val metrics: DiagMetrics,
    val hints: List<String>,
    val disclaimer: String,
    /** 오프라인 다음 한 마디 3선에 쓸 언어별 폴백 카테고리(ReplyEngine.fallbackCategoryFor 결과) */
    val fallbackCategory: String = ""
)

/**
 * 대화 온도·관계 진단 엔진 — 웹(토스) 버전 app.js 의 computeTemp() 와 같은 규칙·가중치를 그대로 옮긴 로컬 계산기입니다.
 *   temp = clamp(0, 100, base_score + Σ checklist.weight + text_rule_score)
 * 규칙 수치는 assets/reply_data.json 의 temperature(체크리스트 8항목·구간 5개·텍스트 규칙 7개)에서 읽습니다.
 * 모든 계산은 기기 안에서만 이뤄지며 원문은 계산 직후 화면에서 지워집니다.
 * 안내 문구(관찰 포인트·체크 라벨·면책)는 [UiStrings]로 들어온 화면 언어(12개국어)로 출력합니다.
 */
class DiagnosisEngine(val rules: Temperature) {

    fun compute(
        rawText: String,
        checkedIds: Set<String>,
        t: UiStrings = I18n.forLang("ko")
    ): DiagnosisResult {
        var score = rules.baseScore
        for (item in rules.checklist) {
            if (item.id in checkedIds) score += item.weight
        }

        val raw = rawText
        val lines = raw.split(Regex("\\r?\\n")).map { it.trim() }.filter { it.isNotEmpty() }
        var metrics = DiagMetrics(lines = lines.size, hasText = lines.isNotEmpty())
        val hints = mutableListOf<String>()

        for (item in rules.checklist) {
            if (item.id in checkedIds) {
                val sign = if (item.weight >= 0) "+" else "-"
                hints.add(t.hintCheck.format(t.checklistLabel(item.id), sign, kotlin.math.abs(item.weight)))
            }
        }

        if (lines.isNotEmpty()) {
            var totalLen = 0
            var shortN = 0
            var qN = 0
            var urlN = 0
            val shortTokens = listOf("ㅇㅋ", "네", "응", "알겠어", "ㄱㅅ", "ㄴㄴ")
            val urlRe = Regex("(https?://|www\\.|\\.kr\\b|\\.com\\b)", RegexOption.IGNORE_CASE)
            val normRe = Regex("[\\s.!?~,]+")

            for (ln in lines) {
                totalLen += ln.length
                val norm = ln.replace(normRe, "")
                if (norm in shortTokens) shortN++
                if (ln.contains('?')) qN++
                if (urlRe.containsMatchIn(ln)) urlN++
            }

            val avg = totalLen.toDouble() / lines.size
            metrics = metrics.copy(
                avg = avg.roundToInt(),
                shortPct = ((shortN.toDouble() / lines.size) * 100).roundToInt(),
                qPct = ((qN.toDouble() / lines.size) * 100).roundToInt(),
                urlPct = ((urlN.toDouble() / lines.size) * 100).roundToInt()
            )

            var textScore = 0

            // 1) avg_len — 메시지당 평균 글자 수 >= 25자: +6 / <= 6자: -10
            if (avg >= 25) {
                textScore += 6
                hints.add(t.hintAvgLong)
            } else if (avg <= 6) {
                textScore -= 10
                hints.add(t.hintAvgShort)
            }

            // 2) short_reply_ratio — 단답 비율 >= 50%: -12 / >= 30%: -6
            val shortRatio = shortN.toDouble() / lines.size
            if (shortRatio >= 0.5) {
                textScore -= 12
                hints.add(t.hintShortHalf)
            } else if (shortRatio >= 0.3) {
                textScore -= 6
                hints.add(t.hintShortSome)
            }

            // 3) question_ratio — 물음표 포함 비율 >= 25%: +10 / >= 10%: +5 / 0회: -4
            val qRatio = qN.toDouble() / lines.size
            if (qRatio >= 0.25) {
                textScore += 10
                hints.add(t.hintQMany)
            } else if (qRatio >= 0.10) {
                textScore += 5
                hints.add(t.hintQSome)
            } else if (qN == 0) {
                textScore -= 4
                hints.add(t.hintQNone)
            }

            // 4) url_ratio — 링크 포함 줄 비중 >= 40%: -16 / >= 20%: -8
            val urlRatio = urlN.toDouble() / lines.size
            if (urlRatio >= 0.4) {
                textScore -= 16
                hints.add(t.hintUrlHigh)
            } else if (urlRatio >= 0.2) {
                textScore -= 8
                hints.add(t.hintUrlSome)
            }

            // 5) positive_kw — 1회당 +3 (최대 +15)
            val posKeywords = listOf("고마워", "감사", "좋아", "덕분", "반가워", "미안", "죄송", "천천히")
            var posHits = 0
            for (kw in posKeywords) posHits += countOccurrences(raw, kw)
            metrics = metrics.copy(pos = posHits)
            textScore += minOf(15, posHits * 3)
            if (posHits > 0) hints.add(t.hintPos.format(posHits))

            // 6) cold_kw — 1회당 -5 (최대 -15)
            val coldKeywords = listOf("바빠서", "나중에", "패스", "부담", "연락처", "광고", "그만")
            var coldHits = 0
            for (kw in coldKeywords) coldHits += countOccurrences(raw, kw)
            metrics = metrics.copy(cold = coldHits)
            textScore += maxOf(-15, coldHits * -5)
            if (coldHits > 0) hints.add(t.hintCold.format(coldHits))

            // 7) no_greeting_with_url — 첫 줄이 URL이거나 인사어 없이 링크만 있으면 -8
            val greetRe = Regex("(안녕|잘\\s?지내|오랜만)")
            if (urlN > 0 && (urlRe.containsMatchIn(lines[0]) || !greetRe.containsMatchIn(raw))) {
                textScore -= 8
                hints.add(t.hintNoGreeting)
            }

            metrics = metrics.copy(textScore = textScore)
            score += textScore
        }

        val low = rules.scoreClamp.getOrElse(0) { 0 }
        val high = rules.scoreClamp.getOrElse(1) { 100 }
        score = score.coerceIn(low, high)

        val bandIdx = bandIndexOf(score)

        val badge = when {
            "unread_persist" in checkedIds -> "unread"
            score >= 70 -> "warm"
            score >= 50 -> "mid"
            else -> "cold"
        }

        val band = rules.bands.getOrElse(bandIdx) { Band() }
        return DiagnosisResult(
            score = score,
            bandIndex = bandIdx,
            band = band,
            badge = badge,
            metrics = metrics,
            hints = hints,
            disclaimer = t.disclaimer,
            fallbackCategory = ReplyEngine.fallbackCategoryFor(bandIdx, badge)
        )
    }

    /** 0~100 점수를 temperature.bands 의 구간 인덱스로 바꿉니다. (AI가 준 온도를 같은 5구간 라벨로 보여 줄 때도 사용) */
    fun bandIndexOf(score: Int): Int {
        for ((index, band) in rules.bands.withIndex()) {
            val parts = band.range.split("-")
            val from = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: continue
            val to = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: continue
            if (score in from..to) return index
        }
        return 0
    }

    private fun countOccurrences(text: String, sub: String): Int {
        if (sub.isEmpty()) return 0
        var count = 0
        var idx = text.indexOf(sub)
        while (idx >= 0) {
            count++
            idx = text.indexOf(sub, idx + sub.length)
        }
        return count
    }
}
