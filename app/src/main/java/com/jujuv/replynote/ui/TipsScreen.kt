package com.jujuv.replynote.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jujuv.replynote.engine.ReplyEngine
import com.jujuv.replynote.i18n.UiStrings

@Composable
fun TipsScreen(
    t: UiStrings,
    langLabel: String,
    onLanguageClick: () -> Unit,
    reply: ReplyEngine,
    onCopy: (String) -> Unit
) {
    val data = reply.data
    val extra = data.temperature.extraPack

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                t.tipsTitle,
                color = Gold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            LangButton(langLabel, onLanguageClick)
        }

        SectionTitle(t.sectionChannels)
        data.channels.forEach { ch ->
            CardBox(Modifier.padding(bottom = 8.dp)) {
                Text(ch.label, color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                TipRow(t.tipLength, ch.length, TextMain)
                TipRow(t.tipTone, ch.tone, TextMain)
                TipRow(t.tipAvoid, ch.avoid, Coral)
                TipRow(t.tipSample, ch.sample, Mint)
            }
        }

        SectionTitle(t.sectionPrinciples)
        data.principles.forEach { p ->
            CardBox(Modifier.padding(bottom = 8.dp)) {
                Text(
                    "${if (p.no < 10) "0" else ""}${p.no}  ${p.title}",
                    color = Gold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                p.lines.forEach { line ->
                    Text(
                        "· $line",
                        color = TextMain,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }

        SectionTitle(t.sectionUnread)
        Text(t.unreadSubtitle, color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))

        CardBox {
            Text(t.rescheduleTitle, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(t.avoidReplyFmt.format(data.readTips.reschedule.avoid), color = Coral, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            data.readTips.reschedule.replies.forEach { rp ->
                CopyLine(toneName(rp.key, t), rp.text, t, onCopy)
                Spacer(Modifier.height(6.dp))
            }

            Spacer(Modifier.height(8.dp))
            Text(t.linkTitle, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(t.avoidPatternFmt.format(data.readTips.link.avoid), color = Coral, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(4.dp))
            Text(t.formulaFmt.format(data.readTips.link.formula), color = Cream, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text(t.bridgeTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            (data.readTips.link.bridge + extra.linkBridge).forEachIndexed { index, txt ->
                CopyLine(if (index < 3) t.nextFormal else t.nextCasual, txt, t, onCopy)
                Spacer(Modifier.height(6.dp))
            }

            Spacer(Modifier.height(8.dp))
            Text(t.cancelTitle, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            CopyLine(t.nextFormal, extra.cancelReply.formal, t, onCopy)
            Spacer(Modifier.height(6.dp))
            CopyLine(t.nextCasual, extra.cancelReply.casual, t, onCopy)
            Spacer(Modifier.height(6.dp))
            CopyLine(t.nextWarm, extra.cancelReply.warm, t, onCopy)
        }

        Spacer(Modifier.height(8.dp))
        CardBox {
            Text(t.timingTitle, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            data.readTips.timing.forEach { line ->
                Text("· $line", color = TextMain, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 3.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(t.unreadFourSteps, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            extra.unreadRules.forEachIndexed { index, line ->
                Text(
                    "${index + 1}. $line",
                    color = TextMain,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(t.neverDo, color = Coral, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            data.principles.lastOrNull()?.lines?.forEach { line ->
                Text("· $line", color = TextMain, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TipRow(label: String, value: String, valueColor: Color) {
    Row(Modifier.padding(bottom = 3.dp)) {
        Text(
            label,
            color = TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(72.dp)
        )
        Text(value, color = valueColor, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CopyLine(tag: String, text: String, t: UiStrings, onCopy: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NavyDeep)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(tag, bg = GoldDim, fg = Cream)
            Spacer(Modifier.weight(1f))
            MiniCopy(t.copy) { onCopy(text) }
        }
        Spacer(Modifier.height(4.dp))
        Text(text, color = TextMain, fontSize = 13.sp, lineHeight = 20.sp)
    }
}

private fun toneName(key: String, t: UiStrings): String = when (key) {
    "formal" -> t.nextFormal
    "casual" -> t.nextCasual
    "warm" -> t.nextWarm
    else -> key
}
