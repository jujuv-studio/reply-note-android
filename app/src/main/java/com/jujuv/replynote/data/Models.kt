package com.jujuv.replynote.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * assets/reply_data.json(또는 레거시 이름 replies_120.json) 스키마와 1:1 대응하는 모델입니다.
 * JSON 키: meta / rels / tones / items / channels / temperature / principles / readTips
 * 모든 키는 @SerialName 또는 동일한 프로퍼티 이름으로 정확히 매핑됩니다.
 */
@Serializable
data class ReplyData(
    val meta: Meta = Meta(),
    val rels: List<Rel> = emptyList(),
    val tones: List<Tone> = emptyList(),
    val items: List<ReplyItem> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val temperature: Temperature = Temperature(),
    val principles: List<Principle> = emptyList(),
    val readTips: ReadTips = ReadTips()
)

@Serializable
data class Meta(
    val appName: String = "",
    val title: String = "",
    val subtitle: String = "",
    val counts: Counts = Counts()
)

@Serializable
data class Counts(
    val master: Int = 0,
    val group: Int = 0,
    val season: Int = 0,
    /** 기본 문구 수(기존 120). */
    val total: Int = 0,
    /** 톤별 추가 문구 수(alternatives 개수, 3이면 톤별 4개). */
    val alternativesPerTone: Int = 0,
    /** 추가 문구까지 합친 전체 문구 수(기본 120 + 추가 360 = 480). */
    val expanded: Int = 0
)

@Serializable
data class Rel(
    val id: String = "",
    val label: String = ""
)

@Serializable
data class Tone(
    val id: String = "",
    val label: String = ""
)

@Serializable
data class ReplyItem(
    val id: String = "",
    val rel: String = "",
    val relLabel: String = "",
    val situation: String = "",
    val label: String = "",
    val tone: String = "",
    val tags: List<String> = emptyList(),
    /** 대표 문구(기존 120문구 그대로). */
    val text: String = "",
    val season: Boolean = false,
    /**
     * 같은 (관계·상황·톤)의 추가 선택지 3개 — 기본 text와 합쳐 톤별 4개 후보.
     * 즐겨찾기 id는 엔진이 `"${id}#alt1"` 처럼 만들어 쓰고, itemById()가 다시 해석합니다.
     * 기존 120문구만 있는 JSON(alternatives 키 없음)도 빈 목록으로 안전하게 읽힙니다.
     */
    val alternatives: List<String> = emptyList()
)

@Serializable
data class Channel(
    val id: String = "",
    val label: String = "",
    val length: String = "",
    val tone: String = "",
    val avoid: String = "",
    val sample: String = ""
)

@Serializable
data class Temperature(
    val disclaimer: String = "",
    @SerialName("base_score")
    val baseScore: Int = 50,
    @SerialName("score_clamp")
    val scoreClamp: List<Int> = listOf(0, 100),
    val checklist: List<CheckItem> = emptyList(),
    @SerialName("text_rules")
    val textRules: TextRules = TextRules(),
    val bands: List<Band> = emptyList(),
    @SerialName("extra_pack")
    val extraPack: ExtraPack = ExtraPack()
)

@Serializable
data class CheckItem(
    val id: String = "",
    val label: String = "",
    val weight: Int = 0
)

@Serializable
data class TextRules(
    val note: String = "",
    val formula: String = "",
    val metrics: List<Metric> = emptyList()
)

@Serializable
data class Metric(
    val id: String = "",
    val rule: String = ""
)

@Serializable
data class Band(
    val range: String = "",
    val label: String = "",
    @SerialName("view_hint")
    val viewHint: String = "",
    val avoid: String = "",
    @SerialName("next_reply")
    val nextReply: NextReply = NextReply()
)

@Serializable
data class NextReply(
    val formal: String = "",
    val casual: String = "",
    val warm: String = ""
)

@Serializable
data class ExtraPack(
    @SerialName("cancel_reply")
    val cancelReply: NextReply = NextReply(),
    @SerialName("link_bridge")
    val linkBridge: List<String> = emptyList(),
    @SerialName("unread_rules")
    val unreadRules: List<String> = emptyList()
)

@Serializable
data class Principle(
    val no: Int = 0,
    val title: String = "",
    val lines: List<String> = emptyList()
)

@Serializable
data class ReadTips(
    val reschedule: RescheduleTip = RescheduleTip(),
    val link: LinkTip = LinkTip(),
    val timing: List<String> = emptyList()
)

@Serializable
data class RescheduleTip(
    val avoid: String = "",
    val replies: List<KeyText> = emptyList()
)

@Serializable
data class KeyText(
    val key: String = "",
    val text: String = ""
)

@Serializable
data class LinkTip(
    val avoid: String = "",
    val formula: String = "",
    val bridge: List<String> = emptyList()
)

/**
 * assets/reply_data_i18n.json — 핵심 5개국어(en·ja·zh-TW·vi·es) 오프라인 실전 답장 폴백 스키마.
 *   items 75개 = 5개국어 × 5개 카테고리 × 3톤(short/soft/witty)
 *   각 항목: id · lang · category · tone · text · tip
 *   파일이 없거나 일부가 비어 있어도 앱은 기존 한국어 120문구로 안전하게 폴백합니다.
 */
@Serializable
data class I18nReplyData(
    val meta: I18nMeta = I18nMeta(),
    val items: List<I18nReplyItem> = emptyList()
)

@Serializable
data class I18nMeta(
    val appName: String = "",
    val version: Int = 1,
    val langs: List<String> = emptyList(),
    val fallbackLang: String = "en",
    val tones: List<String> = listOf("short", "soft", "witty"),
    val categories: List<I18nCategory> = emptyList(),
    val counts: I18nCounts = I18nCounts()
)

@Serializable
data class I18nCounts(
    val perLang: Int = 0,
    val perCategory: Int = 0,
    val total: Int = 0
)

@Serializable
data class I18nCategory(
    val id: String = "",
    val labels: Map<String, String> = emptyMap()
)

@Serializable
data class I18nReplyItem(
    val id: String = "",
    val lang: String = "",
    val category: String = "",
    val tone: String = "",
    val text: String = "",
    val tip: String = ""
)
