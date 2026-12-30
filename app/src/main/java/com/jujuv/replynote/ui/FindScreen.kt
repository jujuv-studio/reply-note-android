package com.jujuv.replynote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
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
 * · ko: 기존 한국어 120문구(관계·상황·3톤·초성 검색·[○○○] 빈칸) + 톤별 추가 문구 3개 = 톤마다 4개 선택지
 *   선택한 톤(담백 / 부드럽게 / 유머) 아래에 후보 카드 4개를 한눈에 펼쳐 보여 주고,
 *   카드마다 복사·공유·저장(★)을 따로 쓸 수 있습니다.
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
    // 빈칸([○○○])이 있는 후보를 빈칸 그대로 복사하려고 '한 번 더' 누른 카드의 id
    var rawCopyArmedId by remember { mutableStateOf<String?>(null) }

    val situations = remember(curRel) { engine.situations(curRel) }
    LaunchedEffect(curRel) {
        if (situations.none { it.id == curSit }) {
            curSit = situations.firstOrNull()?.id ?: ""
        }
    }
    val current: ReplyItem? = remember(curRel, curSit, curTone) {
        if (curSit.isBlank()) null else engine.find(curRel, curSit, curTone)
    }
    // 선택한 톤의 후보 4개(대표 문구 + 추가 문구 3개)
    val candidates: List<ReplyItem> = remember(current) {
        if (current == null) emptyList() else engine.optionsOf(current)
    }
    val anyBlank = candidates.any { it.text.contains(ReplyEngine.BLANK) }
    val results = remember(query) { engine.search(query) }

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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${t.relLabel(item.rel, item.relLabel)} · ${item.label} · ${t.toneLabel(item.tone)}",
                            color = Gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        MiniCopy(if (item.id in favIds) t.favOn else t.favOff) { onToggleFav(item.id) }
                    }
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
                            val hasBlank = item.text.contains(ReplyEngine.BLANK)
                            val out =
                                if (hasBlank && v.isNotEmpty()) engine.fillBlank(item.text, v) else item.text
                            val ready = !hasBlank || v.isNotEmpty() || rawCopyArmedId == item.id
                            if (!ready) {
                                rawCopyArmedId = item.id
                            } else {
                                rawCopyArmedId = null
                                onCopy(out)
                            }
                        }
                        MiniCopy(t.btnOpenReply) {
                            curRel = item.rel
                            curSit = item.situation
                            curTone = item.tone
                            query = ""
                            rawCopyArmedId = null
                        }
                    }
                    if (item.text.contains(ReplyEngine.BLANK) && blank.trim().isEmpty() && rawCopyArmedId == item.id) {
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
                        rawCopyArmedId = null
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
                        rawCopyArmedId = null
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            if (current != null) {
                // 상황 · 톤 선택 + 빈칸 입력(선택한 톤의 후보 중 빈칸이 있을 때만 펼침)
                CardBox {
                    Text(
                        "${t.relLabel(current.rel, current.relLabel)} · ${current.label}",
                        color = Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        engine.data.tones.forEach { tone ->
                            SelectChip(t.toneLabel(tone.id), curTone == tone.id) {
                                curTone = tone.id
                                rawCopyArmedId = null
                            }
                        }
                    }
                    if (anyBlank) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = blank,
                            onValueChange = {
                                blank = it
                                rawCopyArmedId = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(t.blankFieldPlaceholder, fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // 톤 하나에 후보 카드 4개 — 세로로 모두 펼쳐 한눈에 비교하고, 카드마다 복사·공유·저장
                candidates.forEachIndexed { index, option ->
                    Spacer(Modifier.height(10.dp))
                    val hasBlank = option.text.contains(ReplyEngine.BLANK)
                    val armed = hasBlank && blank.trim().isEmpty() && rawCopyArmedId == option.id
                    CandidateCard(
                        t = t,
                        engine = engine,
                        option = option,
                        number = index + 1,
                        fav = option.id in favIds,
                        blankValue = blank.trim(),
                        armed = armed,
                        onToggleFav = { onToggleFav(option.id) },
                        onCopy = {
                            val v = blank.trim()
                            if (hasBlank && v.isEmpty() && rawCopyArmedId != option.id) {
                                rawCopyArmedId = option.id
                            } else {
                                rawCopyArmedId = null
                                val out =
                                    if (hasBlank && v.isNotEmpty()) engine.fillBlank(option.text, v) else option.text
                                onCopy(out)
                            }
                        },
                        onShare = {
                            val v = blank.trim()
                            val out =
                                if (hasBlank && v.isNotEmpty()) engine.fillBlank(option.text, v) else option.text
                            onShare(out)
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                // 시즌 인사말 카드 4종(크리스마스·신정·설날·감사) — 이미지 카드로 공유 (v2.3)
                GreetingCardEntryButton(modifier = Modifier.padding(top = 2.dp))
                Spacer(Modifier.height(12.dp))
                ShareGuideCard(t)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** 후보 카드 한 장 — 번호 배지 + 톤 이름 + ★ 저장 / 문구 본문 / 복사·공유 버튼. */
@Composable
private fun CandidateCard(
    t: UiStrings,
    engine: ReplyEngine,
    option: ReplyItem,
    number: Int,
    fav: Boolean,
    blankValue: String,
    armed: Boolean,
    onToggleFav: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (number == 1) Gold else NavyChip)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    "$number",
                    color = if (number == 1) Navy else TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                t.toneLabel(option.tone),
                color = Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            MiniCopy(if (fav) t.favOn else t.favOff) { onToggleFav() }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = engine.fillBlank(option.text, blankValue.ifEmpty { t.blankDefault }),
            color = TextMain,
            fontSize = 17.sp,
            lineHeight = 26.sp
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(t.copy, primary = number == 1) { onCopy() }
            ActionButton(t.share) { onShare() }
        }
        if (armed) {
            Spacer(Modifier.height(8.dp))
            Text(
                t.blankHint,
                color = Cream,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

/**
 * '공유하기로 바로 열기' 안내 — 기본은 1줄 제목만 접혀 있고, 제목을 누르면 본문이 펼쳐집니다.
 * (제목 줄 오른쪽의 ▸/▾ 로 펼침 상태를 알 수 있어 별도 문자열 없이 12개국어 그대로 동작)
 */
@Composable
private fun ShareGuideCard(t: UiStrings) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    CardBox {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                t.shareGuideTitle,
                color = Cream,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(if (expanded) "▾" else "▸", color = Gold, fontSize = 14.sp)
        }
        if (expanded) {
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
            ShareGuideCard(t)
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
