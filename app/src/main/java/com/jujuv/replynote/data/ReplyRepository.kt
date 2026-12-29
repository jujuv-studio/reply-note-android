package com.jujuv.replynote.data

import android.content.Context
import kotlinx.serialization.json.Json

/**
 * assets 를 읽어 ReplyData(한국어 120문구)와 I18nReplyData(5개국어 오프라인 폴백 75문구)로 역직렬화합니다.
 * (네트워크 호출 없음)
 *
 * · reply_data.json       — ko 포함 모든 화면의 기본 데이터(한국어 120문구, 원본 그대로)
 * · reply_data_i18n.json  — en·ja·zh-TW·vi·es 오프라인 폴백(5개 카테고리 × 3톤). 파일이 없거나
 *                           일부가 깨져 있어도 앱은 크래시 없이 빈 i18n 데이터 → 기존 한국어 120문구로 폴백합니다.
 */
class ReplyRepository private constructor(val data: ReplyData, val i18n: I18nReplyData) {

    companion object {
        const val ASSET_NAME = "reply_data.json"
        const val I18N_ASSET_NAME = "reply_data_i18n.json"

        private val json = Json { ignoreUnknownKeys = true }

        fun fromAssets(context: Context): ReplyRepository {
            val raw = readAsset(context, ASSET_NAME)
            val i18nRaw = runCatching { readAsset(context, I18N_ASSET_NAME) }.getOrNull()
            return ReplyRepository(
                json.decodeFromString(ReplyData.serializer(), raw),
                decodeI18n(i18nRaw)
            )
        }

        fun fromJson(raw: String, i18nRaw: String? = null): ReplyRepository =
            ReplyRepository(
                json.decodeFromString(ReplyData.serializer(), raw),
                decodeI18n(i18nRaw)
            )

        private fun readAsset(context: Context, name: String): String =
            context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

        /** 폴백 JSON 이 없거나 형식이 어긋나면 빈 데이터로 대체 — 앱 크래시·빈 화면 0. */
        private fun decodeI18n(raw: String?): I18nReplyData {
            if (raw.isNullOrBlank()) return I18nReplyData()
            return runCatching { json.decodeFromString(I18nReplyData.serializer(), raw) }
                .getOrDefault(I18nReplyData())
        }
    }
}
