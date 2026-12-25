package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PerformanceFallbackSettings
import com.example.data.model.PerformanceGlobalSettings
import com.example.data.model.Song
import com.example.domain.SongNormalization
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MerriweatherFontFamily
import com.example.ui.theme.SongBinderTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LyricsRenderBlock(
    song: Song,
    globalSettings: PerformanceGlobalSettings,
    fallbackSettings: PerformanceFallbackSettings,
    overrideFontSize: Int? = null,
    overrideLayoutMode: String? = null,
    overrideFontFamily: String? = null,
    modifier: Modifier = Modifier
) {
    val p = SongBinderTheme.palette
    val fontSize = overrideFontSize ?: song.metadata.fontSize ?: fallbackSettings.fontSize
    val layoutMode = overrideLayoutMode ?: song.metadata.layoutMode ?: fallbackSettings.layoutMode
    val fontKey = overrideFontFamily ?: song.metadata.fontFamily ?: fallbackSettings.fontFamily
    val fontFamily = when (fontKey) {
        "serif" -> MerriweatherFontFamily
        "mono" -> JetBrainsMonoFontFamily
        else -> InterFontFamily
    }
    val textAlign = if (globalSettings.textAlign == "left") TextAlign.Start else TextAlign.Center
    val align = if (globalSettings.textAlign == "left") Alignment.Start else Alignment.CenterHorizontally
    val lineHeightSp = (fontSize * globalSettings.lineHeight).sp
    val sectionSpacingDp = (fontSize * globalSettings.sectionSpacing * 0.45f).dp
    val isBold = globalSettings.isBold

    val cleanLines = remember(song.lyrics) {
        if (song.lyrics.isBlank()) emptyList()
        else song.lyrics.split("\n").map { SongNormalization.cleanLineOfNotes(it) }
    }
    val sectionNotesList = remember(song.lyrics) {
        SongNormalization.parsePerformanceNotesBySection(song.lyrics)
    }
    val firstLyricalSection = remember(cleanLines) {
        SongNormalization.findFirstLyricalSection(cleanLines)
    }
    val firstLyricalIdx = remember(cleanLines, firstLyricalSection) {
        if (firstLyricalSection == null) -1 else cleanLines.indexOfFirst { it.trim() == firstLyricalSection }
    }

    val generalNotes = song.metadata.performanceNotes?.takeIf { it.isNotBlank() }
        ?: song.metadata.productionNotes?.takeIf { it.isNotBlank() }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        if (globalSettings.showPerformanceNotes && (generalNotes != null || sectionNotesList.isNotEmpty())) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.bgSecondary.copy(alpha = 0.85f))
                    .border(1.dp, p.border, RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "PERFORMANCE MAP",
                        color = p.textPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = p.border)
                Spacer(Modifier.height(10.dp))

                if (generalNotes != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.bgTertiary)
                            .padding(12.dp)
                    ) {
                        Column {
                            Text(
                                text = "GENERAL NOTES",
                                color = p.textMuted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "\"$generalNotes\"",
                                color = p.textSecondary,
                                fontSize = 13.sp,
                                fontStyle = FontStyle.Italic
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (sectionNotesList.isNotEmpty()) {
                    Text(
                        text = "ARRANGEMENT & SECTION NOTES",
                        color = p.textMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    sectionNotesList.forEach { sec ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            SectionLabelBadge(label = sec.sectionName)
                            Spacer(Modifier.height(4.dp))
                            if (sec.notes.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    sec.notes.forEach { note ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(p.bgTertiary)
                                                .border(1.dp, p.border, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(note, color = p.textSecondary, fontSize = 11.sp)
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "No notes",
                                    color = p.textMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (song.lyrics.isBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 80.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "NO LYRICS AVAILABLE",
                    color = p.textMuted,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Add lyrics in the song editor to perform.",
                    color = p.textSecondary,
                    fontSize = 13.sp
                )
            }
        } else if (layoutMode == "split") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = align) {
                    Text(
                        text = "LYRICS LEFT",
                        color = p.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    cleanLines.forEachIndexed { idx, line ->
                        if (idx % 2 == 0) {
                            LyricLineItem(
                                rawLine = line,
                                lineIndex = idx,
                                firstLyricalIdx = firstLyricalIdx,
                                fontSize = fontSize,
                                lineHeightSp = lineHeightSp,
                                sectionSpacingDp = sectionSpacingDp,
                                fontFamily = fontFamily,
                                textAlign = textAlign,
                                isBold = isBold
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = align) {
                    Text(
                        text = "LYRICS RIGHT",
                        color = p.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    cleanLines.forEachIndexed { idx, line ->
                        if (idx % 2 != 0) {
                            LyricLineItem(
                                rawLine = line,
                                lineIndex = idx,
                                firstLyricalIdx = firstLyricalIdx,
                                fontSize = fontSize,
                                lineHeightSp = lineHeightSp,
                                sectionSpacingDp = sectionSpacingDp,
                                fontFamily = fontFamily,
                                textAlign = textAlign,
                                isBold = isBold
                            )
                        }
                    }
                }
            }
        } else {
            cleanLines.forEachIndexed { idx, line ->
                LyricLineItem(
                    rawLine = line,
                    lineIndex = idx,
                    firstLyricalIdx = firstLyricalIdx,
                    fontSize = fontSize,
                    lineHeightSp = lineHeightSp,
                    sectionSpacingDp = sectionSpacingDp,
                    fontFamily = fontFamily,
                    textAlign = textAlign,
                    isBold = isBold
                )
            }
        }
    }
}

@Composable
private fun LyricLineItem(
    rawLine: String,
    lineIndex: Int,
    firstLyricalIdx: Int,
    fontSize: Int,
    lineHeightSp: androidx.compose.ui.unit.TextUnit,
    sectionSpacingDp: androidx.compose.ui.unit.Dp,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    textAlign: TextAlign,
    isBold: Boolean
) {
    val p = SongBinderTheme.palette
    val trimmed = rawLine.trim()
    val cleanedLabel = SongNormalization.cleanSectionLabel(rawLine)
    val isSection = cleanedLabel != null
    val isRawBracketed = trimmed.startsWith("[") && trimmed.endsWith("]")
    val shouldHideProductionNote = isRawBracketed && !isSection && firstLyricalIdx != -1 && lineIndex < firstLyricalIdx

    if (shouldHideProductionNote) return
    if (trimmed.isEmpty()) {
        Spacer(Modifier.height((fontSize * 0.5f).dp))
        return
    }

    if (isSection) {
        Box(
            modifier = Modifier
                .padding(top = sectionSpacingDp, bottom = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(p.accent.copy(alpha = 0.10f))
                .border(1.dp, p.accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = cleanedLabel!!.uppercase(),
                color = p.accent,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = (fontSize * 0.72f).coerceIn(11f, 26f).sp,
                letterSpacing = 2.sp,
                textAlign = textAlign
            )
        }
    } else {
        Text(
            text = rawLine,
            color = p.textPrimary,
            fontFamily = fontFamily,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
            fontSize = fontSize.sp,
            lineHeight = lineHeightSp,
            textAlign = textAlign,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        )
    }
}
