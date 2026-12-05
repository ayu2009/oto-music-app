package com.example.otomusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/* ------------------------------------------------------------------ */
/*  Duplicate finder                                                   */
/* ------------------------------------------------------------------ */

private val nonAlnum = Regex("[^\\p{L}\\p{N}]+")

private fun normKey(text: String): String =
    text.lowercase(Locale.ROOT).replace(nonAlnum, "")

/**
 * Groups songs that are very likely the same track: same title + same artist
 * (ignoring case and punctuation) and a length within 3 seconds.
 * Remixes / live versions usually differ in title or length, so they stay apart.
 * The biggest file of each group is listed first.
 */
fun findDuplicateGroups(songs: List<Song>): List<List<Song>> {
    val byKey = songs.groupBy { normKey(it.title) + "|" + normKey(it.artist) }
    val result = ArrayList<List<Song>>()
    for ((key, list) in byKey) {
        if (list.size < 2 || key.startsWith("|")) continue
        val sorted = list.sortedBy { it.duration }
        var current = mutableListOf(sorted.first())
        for (i in 1 until sorted.size) {
            val s = sorted[i]
            if (s.duration - current.last().duration <= 3000L) {
                current.add(s)
            } else {
                if (current.size > 1) result.add(current)
                current = mutableListOf(s)
            }
        }
        if (current.size > 1) result.add(current)
    }
    return result
        .map { group -> group.sortedByDescending { it.sizeBytes } }
        .sortedByDescending { it.size }
}

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "size unknown"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 100) String.format(Locale.US, "%.0f MB", mb) else String.format(Locale.US, "%.1f MB", mb)
}

@Composable
fun OtoDuplicatesScreen(state: OtoUiState) {
    val songs = state.visibleSongs
    val groups = remember(songs) { findDuplicateGroups(songs) }
    var pendingDelete by remember { mutableStateOf<Song?>(null) }

    val extraCopies = groups.sumOf { it.size - 1 }
    val reclaimable = groups.sumOf { g -> g.drop(1).sumOf { it.sizeBytes } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(state.backgroundColor),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { state.currentScreen.value = "main" }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = state.textPrimary)
                }
                Text(
                    "Duplicate finder",
                    color = state.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (groups.isEmpty()) {
                    "Looking at ${songs.size} songs: same title, same artist and nearly the same length."
                } else {
                    "$extraCopies extra ${if (extraCopies == 1) "copy" else "copies"} in ${groups.size} " +
                        "${if (groups.size == 1) "song" else "songs"} · about ${formatMb(reclaimable)} could be freed"
                },
                color = state.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
            )
        }

        if (groups.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = state.accentColor.value,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "No duplicates found",
                            color = state.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Your library looks clean.",
                            color = state.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        items(groups) { group ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = state.surfaceColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        group.first().title,
                        color = state.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        group.first().artist,
                        color = state.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    group.forEachIndexed { index, song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        song.folderName,
                                        color = state.textPrimary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (index == 0) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = state.accentColor.value.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                "Largest",
                                                color = state.accentColor.value,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "${song.formatLabel} · ${formatMb(song.sizeBytes)}",
                                    color = state.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { pendingDelete = song }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete this copy",
                                    tint = state.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { song ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = state.surfaceColor,
            titleContentColor = state.textPrimary,
            textContentColor = state.textSecondary,
            title = { Text("Delete this copy?") },
            text = {
                Text(
                    "\"${song.title}\" in ${song.folderName} will leave your library, " +
                        "and the file is deleted when Android allows it."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.deleteSongPermanently(song)
                    pendingDelete = null
                }) { Text("Delete", color = state.accentColor.value) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = state.textSecondary)
                }
            }
        )
    }
}

/* ------------------------------------------------------------------ */
/*  Equalizer screen (the search-bar equalizer button had no screen)    */
/* ------------------------------------------------------------------ */

private val eqBandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")

private val eqPresets = listOf(
    "Normal" to listOf(0f, 0f, 0f, 0f, 0f),
    "Bass" to listOf(0.7f, 0.45f, 0f, -0.1f, -0.1f),
    "Vocal" to listOf(-0.25f, 0f, 0.45f, 0.35f, 0f),
    "Treble" to listOf(-0.1f, -0.1f, 0f, 0.5f, 0.7f)
)

private fun saveEqBands(state: OtoUiState) {
    state.savePrefString("eq_bands_csv", state.eqBands.joinToString(","))
}

@Composable
fun OtoEqualizerScreen(state: OtoUiState, onApply: () -> Unit) {
    val accent = state.accentColor.value
    val sliderColors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(state.backgroundColor)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { state.currentScreen.value = "main" }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = state.textPrimary)
            }
            Text("Equalizer", color = state.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))

        SettingsSwitchCard(
            title = "Equalizer",
            subtitle = "Shape the sound. Uses Android's built-in audio effects, fully offline.",
            checked = state.eqEnabled.value,
            state = state
        ) { on ->
            state.eqEnabled.value = on
            state.savePrefBoolean("eq_enabled", on)
            onApply()
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            eqPresets.forEach { (name, values) ->
                val active = state.eqPreset.value == name
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (active) accent else state.surfaceColor,
                    modifier = Modifier.clickable {
                        values.forEachIndexed { i, v -> state.eqBands[i] = v }
                        state.eqPreset.value = name
                        state.savePrefString("eq_preset", name)
                        saveEqBands(state)
                        onApply()
                    }
                ) {
                    Text(
                        name,
                        color = if (active) Color(0xFF1C1B1F) else state.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = state.surfaceColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                eqBandLabels.forEachIndexed { i, label ->
                    if (i < state.eqBands.size) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                color = state.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.width(64.dp)
                            )
                            Slider(
                                value = state.eqBands[i],
                                onValueChange = {
                                    state.eqBands[i] = it
                                    state.eqPreset.value = "Custom"
                                    onApply()
                                },
                                onValueChangeFinished = {
                                    state.savePrefString("eq_preset", "Custom")
                                    saveEqBands(state)
                                },
                                valueRange = -1f..1f,
                                enabled = state.eqEnabled.value,
                                colors = sliderColors,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = state.surfaceColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Bass boost", color = state.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${(state.bassBoostStrength.floatValue * 100).toInt()}%",
                    color = state.textSecondary,
                    fontSize = 12.sp
                )
                Slider(
                    value = state.bassBoostStrength.floatValue,
                    onValueChange = {
                        state.bassBoostStrength.floatValue = it
                        onApply()
                    },
                    onValueChangeFinished = {
                        state.prefs.edit().putFloat("bass_boost", state.bassBoostStrength.floatValue).apply()
                    },
                    valueRange = 0f..1f,
                    enabled = state.eqEnabled.value,
                    colors = sliderColors
                )
            }
        }
    }
}
