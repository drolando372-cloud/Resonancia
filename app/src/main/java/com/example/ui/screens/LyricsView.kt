package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.LyricLine
import com.example.audio.LyricsParser
import com.example.ui.components.GlowCard
import com.example.ui.components.PressablePill
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalResonanciaTheme

private enum class LyricsMode(val label: String) {
    VIEW("Ver"),
    EDIT("Editar"),
    SYNC("Sincronizar")
}

@Composable
fun LyricsView(
    trackTitle: String,
    lines: List<LyricLine>,
    rawText: String,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onSaveLyrics: (String) -> Unit,
    onImportLrc: () -> Unit
) {
    val theme = LocalResonanciaTheme.current
    var mode by remember { mutableStateOf(LyricsMode.VIEW) }
    var draftText by remember(rawText) { mutableStateOf(rawText) }
    val syncDraft = remember(lines) { mutableStateListOf<LyricLine>().apply { addAll(lines) } }
    var syncCursor by remember(lines) { mutableIntStateOf(0) }

    val activeIdx = remember(lines, positionMs) { LyricsParser.activeLineIndex(lines, positionMs) }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx, mode) {
        if (mode == LyricsMode.VIEW && activeIdx >= 0) {
            runCatching { listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0)) }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        // Mode switcher + import .lrc button
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LyricsMode.entries.forEach { m ->
                PressablePill(
                    label = m.label,
                    selected = mode == m,
                    onClick = { mode = m }
                )
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = onImportLrc,
                border = BorderStroke(1.dp, theme.borderColor),
                modifier = Modifier.testTag("btn_import_lrc")
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = theme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(".LRC", style = MaterialTheme.typography.labelLarge, color = theme.primary)
            }
        }

        when (mode) {
            LyricsMode.VIEW -> {
                if (lines.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        GlowCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.Lyrics, contentDescription = null, tint = theme.primary, modifier = Modifier.size(44.dp))
                                Text("Sin letra guardada", style = MaterialTheme.typography.titleLarge, color = theme.onBg)
                                Text(
                                    "Resonancia guarda las letras localmente. Importa un archivo .lrc o pega la letra en el editor.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = theme.onMuted,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = onImportLrc,
                                        colors = ButtonDefaults.buttonColors(containerColor = theme.primary)
                                    ) { Text("Cargar .lrc", color = MaterialTheme.colorScheme.onPrimary) }
                                    OutlinedButton(onClick = { mode = LyricsMode.EDIT }, border = BorderStroke(1.dp, theme.primary)) {
                                        Icon(Icons.Outlined.EditNote, contentDescription = null, tint = theme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Escribir", color = theme.primary)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(lines) { idx, line ->
                            val isCurrent = idx == activeIdx
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) theme.primary.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent,
                                border = if (isCurrent) BorderStroke(1.dp, theme.primary.copy(alpha = 0.5f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = line.timeMs != null) {
                                        line.timeMs?.let { onSeek(it) }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (line.timeMs != null) {
                                        Text(
                                            formatDuration(line.timeMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCurrent) theme.primary else theme.onMuted,
                                            modifier = Modifier.width(48.dp)
                                        )
                                    }
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = if (isCurrent) 20.sp else 16.sp,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isCurrent) theme.primary else theme.onBg.copy(alpha = 0.65f),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LyricsMode.EDIT -> {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("Pega aquí la letra o formato LRC:\n[00:12.00] Primera línea…", color = theme.onMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.primary,
                        unfocusedBorderColor = theme.borderColor,
                        focusedContainerColor = theme.surface,
                        unfocusedContainerColor = theme.surface,
                        focusedTextColor = theme.onBg,
                        unfocusedTextColor = theme.onBg
                    ),
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("lyrics_editor_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            onSaveLyrics(draftText)
                            mode = LyricsMode.VIEW
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                        modifier = Modifier.weight(1f).testTag("btn_save_lyrics")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Guardar letra", color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            LyricsMode.SYNC -> {
                if (syncDraft.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            "Primero pega o importa las frases en «Editar» para sincronizarlas con «MARCAR».",
                            style = MaterialTheme.typography.bodyLarge,
                            color = theme.onMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        "Reproduce «$trackTitle» y pulsa MARCAR cuando empiece cada línea.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onMuted,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(syncDraft) { idx, line ->
                            val isNext = idx == syncCursor
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isNext) theme.primary.copy(alpha = 0.16f) else theme.surface,
                                border = BorderStroke(1.dp, if (isNext) theme.primary else theme.borderColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth().clickable { syncCursor = idx }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        line.timeMs?.let { LyricsParser.formatTimestamp(it) } ?: "[--:--.--]",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (line.timeMs != null) theme.primary else theme.onMuted,
                                        modifier = Modifier.width(82.dp)
                                    )
                                    Text(
                                        line.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isNext) theme.onBg else theme.onMuted,
                                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                onSaveLyrics(LyricsParser.toLrc(syncDraft))
                                mode = LyricsMode.VIEW
                            },
                            border = BorderStroke(1.dp, theme.primary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Guardar LRC", color = theme.primary)
                        }
                        Button(
                            onClick = {
                                if (syncCursor in syncDraft.indices) {
                                    syncDraft[syncCursor] = syncDraft[syncCursor].copy(timeMs = positionMs)
                                    if (syncCursor < syncDraft.lastIndex) syncCursor++
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                            modifier = Modifier.weight(1f).testTag("btn_mark_lyric")
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("MARCAR", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
