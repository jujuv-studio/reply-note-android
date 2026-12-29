package com.jujuv.replynote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.data.DiagRecord
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.UiStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SavedScreen(
    t: UiStrings,
    langLabel: String,
    onLanguageClick: () -> Unit,
    replyEngine: ReplyEngine,
    favIds: List<String>,
    records: List<DiagRecord>,
    onToggleFav: (String) -> Unit,
    onClearRecords: () -> Unit,
    onCopy: (String) -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                t.savedTitle,
                color = Gold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            LangButton(langLabel, onLanguageClick)
        }
        Text(t.savedSubtitle, color = TextMuted, fontSize = 12.sp)

        SectionTitle(t.sectionFavorites.format(favIds.size))
        if (favIds.isEmpty()) {
            Text(t.favoritesEmpty, color = TextMuted, fontSize = 13.sp)
        }
        favIds.forEach { id ->
            val item = replyEngine.itemById(id)
            val i18nItem = if (item == null) replyEngine.i18nItemById(id) else null
            if (item != null) {
                CardBox(Modifier.padding(bottom = 8.dp)) {
                    Text(
                        "${t.relLabel(item.rel, item.relLabel)} · ${item.label} · ${t.toneLabel(item.tone)}",
                        color = Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(item.text, color = TextMain, fontSize = 15.sp, lineHeight = 22.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniCopy(t.copy) { onCopy(item.text) }
                        MiniCopy(t.favRemove) { onToggleFav(item.id) }
                    }
                }
            } else if (i18nItem != null) {
                CardBox(Modifier.padding(bottom = 8.dp)) {
                    Text(
                        "${replyEngine.categoryLabel(i18nItem.category, i18nItem.lang)} · ${t.toneLabel(i18nItem.tone)}",
                        color = Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(i18nItem.text, color = TextMain, fontSize = 15.sp, lineHeight = 22.sp)
                    if (i18nItem.tip.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("💡 ${i18nItem.tip}", color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniCopy(t.copy) { onCopy(i18nItem.text) }
                        MiniCopy(t.favRemove) { onToggleFav(i18nItem.id) }
                    }
                }
            }
        }

        SectionTitle(t.sectionRecentDiag.format(records.size, 12))
        if (records.isEmpty()) {
            Text(
                t.recentEmpty,
                color = TextMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        } else {
            records.forEach { rec ->
                CardBox(Modifier.padding(bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${rec.score}°C", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            t.badgeLabel(rec.badge),
                            color = Gold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(fmtDate(rec.ts), color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (!confirmClear) {
                ActionButton(t.btnClearRecords) { confirmClear = true }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(t.btnReallyClear, primary = true) {
                        onClearRecords()
                        confirmClear = false
                    }
                    ActionButton(t.cancel) { confirmClear = false }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun fmtDate(ts: Long): String {
    val fmt = SimpleDateFormat("MM/dd HH:mm", Locale.US)
    return fmt.format(Date(ts))
}
