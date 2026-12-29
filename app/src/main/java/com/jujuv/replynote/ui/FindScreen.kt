package com.jujuv.replynote.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.data.I18nReplyItem
import com.jujuv.replynote.data.ReplyItem
import com.jujuv.replynote.engine.I18nCategoryView
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.UiStrings

/**
 * 답장 찾기.
 * · ko: 기존 한국어 120문구(관계·상황·3톤·초성 검색·[○○○] 빈칸) 그대로
 * · en·ja·zh-TW·vi·es(그 외 지원 언어는 en 폴백): reply_data_i18n.json 의 언어별 오프라인 폴백
 *   5개 카테고리 × 3톤(15문구)을 카테고리 칩·검색·즐겨찾기로 보여 줍니다.
 */
@Composable
fun FindScreen(
    t: UiStrings,
    lang: String,
    langLabel: String,
    onLanguageClick: () -> Unit,
    engine: ReplyEngine,
    favIds: List<String>,
    onToggleFav: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    val fallbackCategories = remember(lang) { engine.fallbackCategories(lang) }
    if (fallbackCategories.isNotEmpty()) {
        FindFallbackScreen(
            t = t,
            lang = lang,
            langLabel = langLabel,
            onLanguageClick = onLanguageClick,
            engine = engine,
            categories = fallbackCategories,
            favIds = favIds,
            onToggleFav = onToggleFav,
            onCopy = onCopy,
            onShare = onShare
        )
        return
    }

    var curRel by rememberSaveable { mutableStateOf(engine.data.rels.firstOrNull()?.id ?: "work") }
    var curSit by rememberSaveable { mutableStateOf("") }
    var curTone by rememberSaveable { mutableStateOf(engine.data.tones.firstOrNull()?.id ?: "short") }
    var query by rememberSaveable { mutableStateOf("") }
    var blank by rememberSaveable { mutableStateOf("") }
    var rawCopyArmed by remember { mutableStateOf(false) }

    val situations = remember(curRel) { engine.situations(curRel) }
    LaunchedEffect(curRel) {
        if (situations.none { it.id == curSit }) {
            curSit = situations.firstOrNull()?.id ?: ""
        }
    }
    val current: ReplyItem? = remember(curRel, curSit, curTone) {
        if (curSit.isBlank()) null else engine.find(curRel, curSit, curTone)
    }
    val results = remember(query) { engine.search(query) }
    val hasBlank = current?.text?.contains(ReplyEngine.BLANK) == true

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AppHeader(t = t, langLabel = langLabel, onLanguageClick = onLanguageClick)

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(t.searchPlaceholder, fontSize = 14.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
        )

        if (query.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(t.searchCount.format(results.size), color = TextMuted, fontSize = 12.sp)
            if (results.isEmpty()) {
                Text(
                    t.searchEmpty,
                    color = TextMain,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            results.forEach { item ->
                Spacer(Modifier.height(8.dp))
                CardBox {
                    Text(
                        "${t.relLabel(item.rel, item.relLabel)} · ${item.label} · ${t.toneLabel(item.tone)}",
                        color = Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        engine.fillBlank(item.text, blank.trim().ifEmpty { t.blankDefault }),
                        color = TextMain,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniCopy(t.copy) {
                            val v = blank.trim()
                            val out = if (item.text.contains(ReplyEngine.BLANK) && v.isNotEmpty()) {
                                engine.fillBlank(item.text, v)
                            } else item.text
                            val ready = !item.text.contains(ReplyEngine.BLANK) || v.isNotEmpty() || rawCopyArmed
                            if (!ready) {
                                rawCopyArmed = true
                            } else {
                                rawCopyArmed = false
                                onCopy(out)
                            }
                        }
                        MiniCopy(t.btnOpenReply) {
                            curRel = item.rel
                            curSit = item.situation
                            curTone = item.tone
                            query = ""
                            rawCopyArmed = false
                        }
                    }
                    if (item.text.contains(ReplyEngine.BLANK) && blank.trim().isEmpty() && rawCopyArmed) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            t.blankHint,
                            color = Cream,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                engine.data.rels.forEach { rel ->
                    SelectChip(t.relLabel(rel.id, rel.label), curRel == rel.id) {
                        curRel = rel.id
                        rawCopyArmed = false
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                situations.forEach { sit ->
                    SelectChip(sit.label, curSit == sit.id) {
                        curSit = sit.id
                        rawCopyArmed = false
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            if (current != null) {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${t.relLabel(current.rel, current.relLabel)} · ${current.label}",
                            color = Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        MiniCopy(if (current.id in favIds) t.favOn else t.favOff) { onToggleFav(current.id) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        engine.data.tones.forEach { tone ->
                            SelectChip(t.toneLabel(tone.id), curTone == tone.id) {
                                curTone = tone.id
                                rawCopyArmed = false
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = engine.fillBlank(current.text, blank.trim().ifEmpty { t.blankDefault }),
                        color = TextMain,
                        fontSize = 18.sp,
                        lineHeight = 28.sp
                    )
                    if (hasBlank) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = blank,
                            onValueChange = {
                                blank = it
                                rawCopyArmed = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(t.blankFieldPlaceholder, fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton(t.copy, primary = true) {
                            val v = blank.trim()
                            if (hasBlank && v.isEmpty() && !rawCopyArmed) {
                                rawCopyArmed = true
                            } else {
                                rawCopyArmed = false
                                val out = if (hasBlank && v.isNotEmpty()) engine.fillBlank(current.text, v) else current.text
                                onCopy(out)
                            }
                        }
                        ActionButton(t.share) {
                            val v = blank.trim()
                            val out = if (hasBlank && v.isNotEmpty()) engine.fillBlank(current.text, v) else current.text
                            onShare(out)
                        }
                    }
                    if (hasBlank && blank.trim().isEmpty() && rawCopyArmed) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            t.blankHint,
                            color = Cream,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                CardBox {
                    Text(t.shareGuideTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t.shareGuideBody,
                        color = TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FindFallbackScreen(
    t: UiStrings,
    lang: String,
    langLabel: String,
    onLanguageClick: () -> Unit,
    engine: ReplyEngine,
    categories: List<I18nCategoryView>,
    favIds: List<String>,
    onToggleFav: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    var curCat by rememberSaveable(lang) { mutableStateOf(categories.firstOrNull()?.id ?: "") }
    var query by rememberSaveable(lang) { mutableStateOf("") }
    val results = remember(query, lang) { engine.searchFallback(lang, query) }
    val currentCat = categories.firstOrNull { it.id == curCat } ?: categories.firstOrNull()
    val items = currentCat?.items.orEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AppHeader(t = t, langLabel = langLabel, onLanguageClick = onLanguageClick)

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(t.searchPlaceholder, fontSize = 14.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
        )

        if (query.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(t.searchCount.format(results.size), color = TextMuted, fontSize = 12.sp)
            if (results.isEmpty()) {
                Text(
                    t.searchEmpty,
                    color = TextMain,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            results.forEach { item ->
                Spacer(Modifier.height(8.dp))
                FallbackReplyCard(t, engine, item, item.id in favIds, onToggleFav, onCopy, onShare)
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    SelectChip(cat.label, currentCat?.id == cat.id) { curCat = cat.id }
                }
            }
            items.forEach { item ->
                Spacer(Modifier.height(8.dp))
                FallbackReplyCard(t, engine, item, item.id in favIds, onToggleFav, onCopy, onShare)
            }
            Spacer(Modifier.height(12.dp))
            CardBox {
                Text(t.shareGuideTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    t.shareGuideBody,
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FallbackReplyCard(
    t: UiStrings,
    engine: ReplyEngine,
    item: I18nReplyItem,
    fav: Boolean,
    onToggleFav: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${engine.categoryLabel(item.category, item.lang)} · ${t.toneLabel(item.tone)}",
                color = Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            MiniCopy(if (fav) t.favOn else t.favOff) { onToggleFav(item.id) }
        }
        Spacer(Modifier.height(6.dp))
        Text(item.text, color = TextMain, fontSize = 16.sp, lineHeight = 24.sp)
        if (item.tip.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text("💡 ${item.tip}", color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniCopy(t.copy) { onCopy(item.text) }
            MiniCopy(t.share) { onShare(item.text) }
        }
    }
}
