package com.jujuv.replynote.engine

import com.jujuv.replynote.data.I18nReplyData
import com.jujuv.replynote.data.I18nReplyItem
import com.jujuv.replynote.data.ReplyData
import com.jujuv.replynote.data.ReplyItem
import com.jujuv.replynote.i18n.Langs

data class SituationInfo(val id: String, val label: String)

/** 화면용 폴백 카테고리 묶음 — 카테고리 라벨(해석된 언어)과 3톤 문구. */
data class I18nCategoryView(
    val id: String,
    val label: String,
    val items: List<I18nReplyItem>
)

/** 3톤(담백/부드럽게/유머) 답장 묶음. source = "offline" | "ai" */
data class ThreeToneReplies(
    val plain: String,
    val soft: String,
    val humor: String,
    val source: String
)

/**
 * AI 캡처 분석 결과 (Gemini 2.5 Flash-Lite Vision → 서버 프록시 경유).
 * plain/soft/humor: 담백·부드럽게·유머 3톤 답장, reading: 상대 메시지 해석 1~2줄,
 * temperature: 0~100 대화 온도 추정(없으면 null), source: 항상 "ai".
 */
data class AiAnalysis(
    val plain: String,
    val soft: String,
    val humor: String,
    val reading: String = "",
    val temperature: Int? = null,
    val source: String = "ai"
) {
    fun toThreeTones(): ThreeToneReplies = ThreeToneReplies(plain = plain, soft = soft, humor = humor, source = source)
}

/**
 * 선택형 AI(Gemini 2.5 Flash-Lite 등) 연동 인터페이스.
 * API 키는 앱에 넣지 않고 서버 프록시(HTTPS)를 경유합니다.
 * · generateThreeTones: 텍스트만으로 3톤 답장 생성(/reply)
 * · analyzeCapture: 대화 캡처 이미지(Base64) 또는 텍스트를 읽어 3톤 답장 + 대화 온도 생성(/analyze)
 * 사용자가 동의 팝업에서 명시적으로 동의한 경우에만 호출됩니다.
 */
interface OptionalAiReplyProvider {
    suspend fun generateThreeTones(relation: String, situation: String, incomingText: String): ThreeToneReplies?
    suspend fun analyzeCapture(imageBase64: String?, mimeType: String?, text: String?): AiAnalysis?
}

/**
 * 오프라인 답장 엔진.
 * · ko: assets/reply_data.json 의 items(한국어 120문구)를 그대로 사용
 * · en·ja·zh-TW·vi·es: assets/reply_data_i18n.json 의 언어별 오프라인 폴백 15문구(5카테고리×3톤)
 * · zh-CN·th·id·fr·de·pt 등 그 외 지원 언어: en 폴백 15문구로 자동 대체
 * · 폴백 데이터가 없으면 한국어 120문구로 안전하게 대체(앱 크래시·빈 화면 0)
 * 모든 동작은 네트워크 없이 기기 안에서 즉시 이뤄집니다.
 */
class ReplyEngine(
    val data: ReplyData,
    val i18n: I18nReplyData = I18nReplyData(),
    private val aiProvider: OptionalAiReplyProvider? = null
) {
    private val byId: Map<String, ReplyItem> = data.items.associateBy { it.id }
    private val toneLabels: Map<String, String> = data.tones.associate { it.id to it.label }
    private val i18nById: Map<String, I18nReplyItem> = i18n.items.associateBy { it.id }
    private val i18nByLang: Map<String, List<I18nReplyItem>> = i18n.items.groupBy { it.lang }
    private val categoryLabels: Map<String, Map<String, String>> =
        i18n.meta.categories.associate { it.id to it.labels }

    /** 검색용 전체 선택지(기본 120 + 톤별 추가 문구 = 480). id 순서는 원본 items 순서 그대로. */
    private val allOptions: List<ReplyItem> = data.items.flatMap { optionsOf(it) }

    fun toneLabel(toneId: String): String = toneLabels[toneId] ?: toneId

    /**
     * id로 문구를 찾습니다.
     * · 기본 문구 id(`work_schedule_short`) → 원본 그대로
     * · 추가 문구 id(`work_schedule_short#alt1`) → 대표 문구에 추가 문구 text를 입힌 사본을 돌려줍니다.
     *   (저장함 SavedScreen은 itemById()만 쓰므로 즐겨찾기한 추가 문구도 그대로 표시됩니다)
     */
    fun itemById(id: String): ReplyItem? {
        byId[id]?.let { return it }
        val sep = id.indexOf(ALT_SEP)
        if (sep <= 0) return null
        val base = byId[id.substring(0, sep)] ?: return null
        val n = id.substring(sep + ALT_SEP.length).toIntOrNull() ?: return null
        val alt = base.alternatives.getOrNull(n - 1) ?: return null
        return base.copy(id = id, text = alt)
    }

    /** 한 문구(대표 문구)와 같은 톤의 추가 문구 3개를 합쳐, 톤별 4개 선택지를 데이터 순서대로 돌려줍니다. */
    fun optionsOf(item: ReplyItem): List<ReplyItem> {
        if (item.alternatives.isEmpty()) return listOf(item)
        return listOf(item) + item.alternatives.mapIndexed { index, alt ->
            item.copy(id = altId(item.id, index + 1), text = alt)
        }
    }

    /** (관계·상황·톤)의 후보 문구 4개(대표 문구 + 추가 문구 3개). */
    fun candidates(rel: String, situation: String, tone: String): List<ReplyItem> {
        val base = find(rel, situation, tone) ?: return emptyList()
        return optionsOf(base)
    }

    /** 추가 문구의 안정적인 저장 id — 예: `love_daily_checkin_short#alt2`. (쉼표 없음: Prefs가 쉼표로 구분 저장) */
    fun altId(baseId: String, number: Int): String = "$baseId$ALT_SEP$number"

    fun relLabel(relId: String): String = data.rels.firstOrNull { it.id == relId }?.label ?: relId

    /** 관계 하나에서 등장 순서대로 상황 목록을 반환합니다. */
    fun situations(rel: String): List<SituationInfo> =
        data.items
            .filter { it.rel == rel }
            .distinctBy { it.situation }
            .map { SituationInfo(it.situation, it.label) }

    /** 관계 + 상황 + 톤으로 문구 하나를 찾고, 없으면 같은 상황의 다른 톤으로 폴백합니다. */
    fun find(rel: String, situation: String, tone: String): ReplyItem? {
        val inCell = data.items.filter { it.rel == rel && it.situation == situation }
        return inCell.firstOrNull { it.tone == tone }
            ?: inCell.firstOrNull()
            ?: data.items.firstOrNull { it.situation == situation && it.tone == tone }
            ?: data.items.firstOrNull { it.situation == situation }
    }

    /** 같은 관계·상황의 3톤(short/soft/witty) 문구 쌍을 데이터 순서대로 반환합니다. */
    fun threeTones(rel: String, situation: String): List<Pair<String, ReplyItem?>> =
        data.tones.map { t -> t.id to find(rel, situation, t.id) }

    /**
     * 답장 검색.
     * - 일반 검색어: 상황 라벨·관계 라벨·문구·태그에 포함된 문구(대표 문구 + 추가 문구 480개 전부)
     * - 초성만 입력(예: ㄱㅈ): 초성으로 변환해 검색 → 거절 문구
     */
    fun search(query: String, limit: Int = 40): List<ReplyItem> {
        val rawQuery = query.trim()
        if (rawQuery.isEmpty()) return emptyList()
        val compact = rawQuery.replace(" ", "")
        val isChoseongQuery = compact.isNotEmpty() && compact.all { it in CHOSEONG_SET }
        if (isChoseongQuery) {
            return allOptions.filter { item ->
                choseong(haystack(item)).contains(compact)
            }.take(limit)
        }
        val ql = rawQuery.lowercase()
        return allOptions.filter { item ->
            haystack(item).lowercase().contains(ql)
        }.take(limit)
    }

    private fun haystack(item: ReplyItem): String =
        (listOf(item.label, item.relLabel, item.text) + item.tags).joinToString(" ")

    /** 문구 속 빈칸([○○○])을 사용자가 넣은 값으로 바꿉니다. */
    fun fillBlank(text: String, value: String): String = text.replace(BLANK, value)

    fun hasBlank(text: String): Boolean = text.contains(BLANK)

    /** 선택형 AI가 연결돼 있고 사용자가 동의한 경우에만 AI를 시도하고, 아니면 오프라인 3톤을 돌려줍니다. */
    suspend fun suggestWithOptionalAi(
        rel: String,
        situation: String,
        incomingText: String,
        userConsentedAi: Boolean
    ): ThreeToneReplies {
        if (userConsentedAi && aiProvider != null && incomingText.isNotBlank()) {
            aiProvider.generateThreeTones(rel, situation, incomingText)?.let { return it }
        }
        return ThreeToneReplies(
            plain = find(rel, situation, "short")?.text ?: "",
            soft = find(rel, situation, "soft")?.text ?: "",
            humor = find(rel, situation, "witty")?.text ?: "",
            source = "offline"
        )
    }

    // ── 5개국어 오프라인 실전 답장 폴백(reply_data_i18n.json) ─────────────────────────

    /**
     * 실제로 사용할 폴백 언어 코드.
     *   ko → "ko"(기존 한국어 120문구) · en/ja/zh-TW/vi/es → 그 코드
     *   zh-CN·th·id·fr·de·pt 등 → meta.fallbackLang(en)
     *   폴백 데이터가 하나도 없으면 "" → 화면은 기존 한국어 120문구를 그대로 씁니다.
     */
    fun resolvedFallbackLang(lang: String?): String {
        val code = Langs.normalize(lang)
        if (code == Langs.DEFAULT) return Langs.DEFAULT
        if (i18nByLang[code].orEmpty().isNotEmpty()) return code
        val fb = i18n.meta.fallbackLang.ifBlank { Langs.FALLBACK }
        return if (i18nByLang[fb].orEmpty().isNotEmpty()) fb else ""
    }

    /** ko 가 아니면서 언어별 폴백 문구가 준비돼 있는지. false 면 기존 한국어 120문구 화면을 그대로 씁니다. */
    fun usesFallback(lang: String?): Boolean {
        val code = resolvedFallbackLang(lang)
        return code.isNotEmpty() && code != Langs.DEFAULT
    }

    /** 설정 언어에 맞는 오프라인 폴백 문구(ko 는 빈 목록 → 한국어 120문구 사용). */
    fun fallbackItems(lang: String?): List<I18nReplyItem> {
        if (!usesFallback(lang)) return emptyList()
        return i18nByLang[resolvedFallbackLang(lang)].orEmpty()
    }

    /** 폴백 카테고리 목록(라벨은 해석된 언어, 데이터 순서 유지). */
    fun fallbackCategories(lang: String?): List<I18nCategoryView> {
        if (!usesFallback(lang)) return emptyList()
        val code = resolvedFallbackLang(lang)
        val order = i18n.meta.categories.map { it.id }.ifEmpty { FALLBACK_CATEGORIES }
        return order.mapNotNull { catId ->
            val items = fallbackItemsInCategory(code, catId)
            if (items.isEmpty()) null else I18nCategoryView(catId, categoryLabel(catId, code), items)
        }
    }

    /** 한 카테고리의 3톤 문구를 short → soft → witty 순서로. */
    fun fallbackItemsInCategory(lang: String?, category: String): List<I18nReplyItem> {
        val items = fallbackItems(lang).filter { it.category == category }
        val order = i18n.meta.tones.ifEmpty { TONES }
        return items.sortedBy { item -> order.indexOf(item.tone).let { if (it < 0) Int.MAX_VALUE else it } }
    }

    /** 카테고리 라벨을 해당 언어로(없으면 en → id). */
    fun categoryLabel(category: String, lang: String?): String {
        val labels = categoryLabels[category] ?: return category
        val code = Langs.normalize(lang)
        return labels[code]
            ?: labels[i18n.meta.fallbackLang]
            ?: labels[Langs.FALLBACK]
            ?: labels.values.firstOrNull()
            ?: category
    }

    /** 저장함(즐겨찾기)용 — i18n 폴백 문구를 id 로 찾습니다. */
    fun i18nItemById(id: String): I18nReplyItem? = i18nById[id]

    /** 폴백 문구 검색(문구·팁·카테고리 라벨·톤 id). */
    fun searchFallback(lang: String?, query: String, limit: Int = 40): List<I18nReplyItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return fallbackItems(lang).filter { item ->
            val hay = listOf(categoryLabel(item.category, item.lang), item.tone, item.text, item.tip)
                .joinToString(" ").lowercase()
            hay.contains(q)
        }.take(limit)
    }

    companion object {
        const val BLANK = "[○○○]"

        /** 추가 문구 저장 id 구분자 — 예: `work_schedule_short#alt1` (Prefs가 쉼표로 구분 저장하므로 쉼표·공백 사용 금지). */
        const val ALT_SEP = "#alt"

        // 5개국어 오프라인 폴백 카테고리(순서 = reply_data_i18n.json meta.categories)
        const val CATEGORY_UNREAD = "unread_recovery"
        const val CATEGORY_DECLINE = "soft_decline"
        const val CATEGORY_WORK_THANKS = "work_thanks"
        const val CATEGORY_FRIEND = "friend_checkin"
        const val CATEGORY_FLIRT = "some_flirt"
        val FALLBACK_CATEGORIES: List<String> = listOf(
            CATEGORY_UNREAD, CATEGORY_DECLINE, CATEGORY_WORK_THANKS, CATEGORY_FRIEND, CATEGORY_FLIRT
        )
        val TONES: List<String> = listOf("short", "soft", "witty")
        val FALLBACK_LANGS: List<String> = listOf("en", "ja", "zh-TW", "vi", "es")

        /** 진단 구간(0~4) → 폴백 카테고리. 읽씹 배지일 때는 구간과 무관하게 읽씹 회복. */
        val FALLBACK_CATEGORY_BY_BAND: List<String> = listOf(
            CATEGORY_DECLINE, CATEGORY_UNREAD, CATEGORY_FRIEND, CATEGORY_FLIRT, CATEGORY_WORK_THANKS
        )

        fun fallbackCategoryFor(bandIndex: Int, badge: String): String =
            if (badge == "unread") CATEGORY_UNREAD
            else FALLBACK_CATEGORY_BY_BAND.getOrElse(bandIndex) { CATEGORY_FRIEND }

        private val CHOSEONG_INITIALS = charArrayOf(
            'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ', 'ㅅ', 'ㅆ',
            'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
        )
        private val CHOSEONG_SET: Set<Char> = CHOSEONG_INITIALS.toSet()

        /** 한글 음절을 초성으로 바꾸고, 이미 초성인 글자는 그대로 둡니다. */
        fun choseong(text: String): String = buildString {
            for (ch in text) {
                when {
                    ch in '\uAC00'..'\uD7A3' -> append(CHOSEONG_INITIALS[(ch.code - 0xAC00) / 588])
                    ch in CHOSEONG_SET -> append(ch)
                }
            }
        }
    }
}
