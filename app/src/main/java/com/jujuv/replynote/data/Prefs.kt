package com.jujuv.replynote.data

import android.content.Context
import com.jujuv.replynote.i18n.Langs
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * 기기 안에만 저장하는 최소 기록.
 * 저장 항목: 즐겨찾기 문구 ID 배열, 최근 진단 요약(점수·구간·배지·시각, 최대 12건), 선택한 UI 언어 코드(12개국어).
 * 대화 원문·메시지·이름은 저장하지 않습니다.
 */
@Serializable
data class DiagRecord(
    val ts: Long = 0L,
    val score: Int = 50,
    val band: Int = 0,
    val badge: String = "mid",
    val hasText: Boolean = false
)

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("reply_note_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val diagSerializer = ListSerializer(DiagRecord.serializer())

    fun favorites(): List<String> {
        val raw = sp.getString(KEY_FAV, "").orEmpty()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun toggleFavorite(id: String): List<String> {
        val cur = favorites().toMutableList()
        if (!cur.remove(id)) cur.add(0, id)
        sp.edit().putString(KEY_FAV, cur.joinToString(",")).apply()
        return cur
    }

    fun recentDiag(): List<DiagRecord> {
        val raw = sp.getString(KEY_DIAG, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString(diagSerializer, raw) }.getOrDefault(emptyList())
    }

    fun addDiag(record: DiagRecord): List<DiagRecord> {
        val next = (listOf(record) + recentDiag()).take(MAX_DIAG)
        sp.edit().putString(KEY_DIAG, json.encodeToString(diagSerializer, next)).apply()
        return next
    }

    fun clearDiag() {
        sp.edit().remove(KEY_DIAG).apply()
    }

    /**
     * UI 언어 코드(ko·en·ja·zh-CN·zh-TW·vi·th·id·es·fr·de·pt).
     * 첫 실행(저장값 없음)에는 기기 기본 로케일을 자동 매핑해 저장합니다:
     *   한국어 → ko · 지원 언어 → 해당 코드 · 그 밖의 외국어 → en.
     * 사용자가 언어를 직접 바꾸면 [setLang]이 그 값을 저장하고, 이후에는 자동 매핑을 다시 하지 않습니다.
     */
    fun lang(): String {
        val saved = sp.getString(KEY_LANG, null)
        if (saved != null) return Langs.normalize(saved)
        val auto = mapLocale(Locale.getDefault())
        sp.edit().putString(KEY_LANG, auto).apply()
        return auto
    }

    /** 수동 언어 변경 저장. 저장 후 정규화된 코드를 돌려줍니다. */
    fun setLang(code: String): String {
        val normalized = Langs.normalize(code)
        sp.edit().putString(KEY_LANG, normalized).apply()
        return normalized
    }

    companion object {
        private const val KEY_FAV = "fav_ids"
        private const val KEY_DIAG = "diag_records"
        private const val KEY_LANG = "lang_code"
        private const val MAX_DIAG = 12

        /**
         * Locale → 지원 언어 코드 자동 매핑.
         *   ko → ko · en → en · ja → ja · zh(대만·홍콩·마카오·번체) → zh-TW · zh(그 외) → zh-CN
         *   vi → vi · th → th · in/id → id · es → es · fr → fr · de → de · pt → pt
         *   그 밖의 외국어 → en
         */
        fun mapLocale(locale: Locale): String {
            val language = locale.language.lowercase(Locale.ROOT)
            val country = locale.country.uppercase(Locale.ROOT)
            val script = locale.script.lowercase(Locale.ROOT)
            return when (language) {
                "ko" -> "ko"
                "en" -> "en"
                "ja" -> "ja"
                "zh" -> if (country == "TW" || country == "HK" || country == "MO" || script == "hant") "zh-TW" else "zh-CN"
                "vi" -> "vi"
                "th" -> "th"
                "in", "id" -> "id"
                "es" -> "es"
                "fr" -> "fr"
                "de" -> "de"
                "pt" -> "pt"
                else -> Langs.FALLBACK
            }
        }
    }
}
