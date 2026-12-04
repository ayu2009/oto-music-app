@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.otomusic

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.util.Calendar
import java.util.Locale

/**
 * Offline Wrapped Tracker:
 * - Initializes listening time to 76,236 minutes for 2026.
 * - Silently resets to 0 on January 1, 2027 at 12:00 AM.
 */
object WrappedTracker {
    private const val SEED_MINUTES = 76236
    private const val KEY_TOTAL_MIN = "total_listening_min"
    private const val KEY_SEED_APPLIED = "wrapped_seed_76236_applied"
    private const val KEY_RESET_YEAR = "wrapped_reset_year"

    fun ensureInitializedAndCheckReset(prefs: SharedPreferences): Int {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val savedResetYear = prefs.getInt(KEY_RESET_YEAR, 2026)

        if (currentYear >= 2027 && savedResetYear < currentYear) {
            prefs.edit()
                .putInt(KEY_TOTAL_MIN, 0)
                .putInt(KEY_RESET_YEAR, currentYear)
                .putBoolean(KEY_SEED_APPLIED, true)
                .putString("play_counts", "")
                .apply()
            return 0
        }

        if (!prefs.getBoolean(KEY_SEED_APPLIED, false)) {
            prefs.edit()
                .putInt(KEY_TOTAL_MIN, SEED_MINUTES)
                .putInt(KEY_RESET_YEAR, currentYear.coerceAtMost(2026))
                .putBoolean(KEY_SEED_APPLIED, true)
                .apply()
            return SEED_MINUTES
        }

        return prefs.getInt(KEY_TOTAL_MIN, SEED_MINUTES)
    }

    fun addOneMinute(prefs: SharedPreferences): Int {
        val current = ensureInitializedAndCheckReset(prefs)
        val updated = current + 1
        prefs.edit().putInt(KEY_TOTAL_MIN, updated).apply()
        return updated
    }
}

@Composable
fun OtoWrappedHomeBanner(state: OtoUiState) {
    val minutes = remember(state.currentScreen.value, state.totalListeningMinutes.intValue) {
        WrappedTracker.ensureInitializedAndCheckReset(state.prefs)
    }
    val year = Calendar.getInstance().get(Calendar.YEAR)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF1E0538), Color(0xFF6A1B9A), Color(0xFFD81B60))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
            .clickable {
                state.totalListeningMinutes.intValue = WrappedTracker.ensureInitializedAndCheckReset(state.prefs)
                state.currentScreen.value = "wrapped"
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFCCFF00).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = "Wrapped",
                    tint = Color(0xFFCCFF00),
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = "Oto Rewind $year",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
                Text(
                    text = "${String.format(Locale.US, "%,d", minutes)} min listened • Open your Story",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color(0xFFCCFF00)
            )
        }
    }
}

@Composable
fun OtoWrappedScreen(state: OtoUiState) {
    val context = LocalContext.current
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val totalMinutes by remember {
        mutableIntStateOf(WrappedTracker.ensureInitializedAndCheckReset(state.prefs))
    }
    val totalHours = totalMinutes / 60
    val totalDays = String.format(Locale.US, "%.1f", totalMinutes / 1440.0)
    val topSongs = remember(state.allSongs.size, state.playCounts.size) {
        val ranked = state.allSongs
            .filter { (state.playCounts[it.id] ?: 0) > 0 }
            .sortedByDescending { state.playCounts[it.id] ?: 0 }
            .take(5)
        ranked.ifEmpty { state.allSongs.take(5) }
    }
    val topArtist = remember(state.artists, state.playCounts.size) {
        state.artists.maxByOrNull { artist ->
            artist.songs.sumOf { state.playCounts[it.id] ?: 0 }
        } ?: state.artists.firstOrNull()
    }
    val totalPlays = remember(state.playCounts.size) {
        state.playCounts.values.sum().coerceAtLeast(topSongs.size)
    }

    var slideIndex by remember { mutableIntStateOf(0) }
    var cleanScreenshotMode by remember { mutableStateOf(false) }
    val totalSlides = 4

    // Distinct, high-contrast editorial palettes per slide
    val bgGradients = listOf(
        listOf(Color(0xFF0D0221), Color(0xFF3B0A64), Color(0xFF9C1458)),
        listOf(Color(0xFF031D1A), Color(0xFF004D40), Color(0xFF00695C)),
        listOf(Color(0xFF0A1128), Color(0xFF1A237E), Color(0xFF0277BD)),
        listOf(Color(0xFF0B0B10), Color(0xFF240046), Color(0xFF7B2CBF))
    )
    val accentColors = listOf(
        Color(0xFFCCFF00), // Electric Lime
        Color(0xFFFFB703), // Solar Gold
        Color(0xFF00F5D4), // Neon Mint
        Color(0xFFFF4D8D)  // Cyber Pink
    )
    val slideAccent = accentColors[slideIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgGradients[slideIndex]))
            .clickable {
                if (cleanScreenshotMode) {
                    cleanScreenshotMode = false
                } else {
                    slideIndex = (slideIndex + 1) % totalSlides
                }
            }
    ) {
        // Unique Geometric Soundwave / Aura Rings Background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                color = slideAccent.copy(alpha = 0.10f),
                radius = w * 0.55f,
                center = Offset(w * 0.88f, h * 0.16f)
            )
            drawCircle(
                color = slideAccent.copy(alpha = 0.14f),
                radius = w * 0.38f,
                center = Offset(w * 0.12f, h * 0.82f),
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = w * 0.72f,
                center = Offset(w * 0.5f, h * 0.5f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Story Progress Bars & Header
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (i in 0 until totalSlides) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (i <= slideIndex) slideAccent
                                    else Color.White.copy(alpha = 0.25f)
                                )
                        )
                    }
                }

                if (!cleanScreenshotMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { state.currentScreen.value = "main" }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.28f)
                        ) {
                            Text(
                                text = "OTO REWIND • $currentYear",
                                color = slideAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.5.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(onClick = { state.currentScreen.value = "main" }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                } else {
                    Spacer(Modifier.height(24.dp))
                }
            }

            // Center Slide Content
            AnimatedContent(
                targetState = slideIndex,
                label = "WrappedSlide",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { idx ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (idx) {
                        0 -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = slideAccent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "SOUNDWAVE MINUTES",
                                    color = slideAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.6.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = String.format(Locale.US, "%,d", totalMinutes),
                                color = Color.White,
                                fontSize = 62.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-1.5).sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "minutes in your world",
                                color = slideAccent,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(24.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.Black.copy(alpha = 0.30f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%,d", totalHours),
                                            color = Color.White,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = "HOURS",
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.Black.copy(alpha = 0.30f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = totalDays,
                                            color = Color.White,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = "NON-STOP DAYS",
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            Text(
                                text = "YOUR #1 ARTIST",
                                color = slideAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.8.sp
                            )
                            Spacer(Modifier.height(22.dp))
                            Box(
                                modifier = Modifier
                                    .size(196.dp)
                                    .clip(CircleShape)
                                    .border(4.dp, slideAccent, CircleShape)
                                    .padding(6.dp)
                            ) {
                                AsyncImage(
                                    model = topArtist?.artworkUri,
                                    contentDescription = topArtist?.name,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                            Text(
                                text = topArtist?.name ?: "Your Offline Library",
                                color = Color.White,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.Black.copy(alpha = 0.30f)
                            ) {
                                Text(
                                    text = "${topArtist?.songs?.size ?: state.allSongs.size} tracks in rotation",
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }

                        2 -> {
                            Text(
                                text = "TOP 5 OBSESSIONS",
                                color = slideAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.8.sp
                            )
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = Color.Black.copy(alpha = 0.34f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (topSongs.isEmpty()) {
                                        Text(
                                            text = "Play songs to populate your Top Tracks!",
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        topSongs.forEachIndexed { rank, song ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "0${rank + 1}",
                                                    color = slideAccent,
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.width(32.dp)
                                                )
                                                AsyncImage(
                                                    model = song.albumArtUri,
                                                    contentDescription = null,
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color.DarkGray),
                                                    contentScale = ContentScale.Crop
                                                )
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(start = 12.dp)
                                                ) {
                                                    Text(
                                                        text = song.title,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = song.artist,
                                                        color = Color.White.copy(alpha = 0.72f),
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            // Unique 9:16 Story Card Summary
                            Surface(
                                shape = RoundedCornerShape(30.dp),
                                color = Color.Black.copy(alpha = 0.42f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.5.dp, slideAccent.copy(alpha = 0.45f), RoundedCornerShape(30.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = slideAccent)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "OTO REWIND • $currentYear",
                                            color = slideAccent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.5.sp
                                        )
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = "${String.format(Locale.US, "%,d", totalMinutes)} min",
                                        color = Color.White,
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = (-1).sp
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%,d", totalHours)} hours • $totalPlays plays",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                                    Spacer(Modifier.height(16.dp))
                                    if (topArtist != null) {
                                        Text(
                                            text = "TOP ARTIST",
                                            color = slideAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.2.sp
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = topArtist.name,
                                            color = Color.White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Black,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(16.dp))
                                    }
                                    if (topSongs.isNotEmpty()) {
                                        Text(
                                            text = "TOP TRACKS",
                                            color = slideAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.2.sp
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        topSongs.take(5).forEachIndexed { i, s ->
                                            Text(
                                                text = "${i + 1}. ${s.title} — ${s.artist}",
                                                color = Color.White.copy(alpha = 0.92f),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 3.dp),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar
            if (!cleanScreenshotMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable {
                                slideIndex = 3
                                cleanScreenshotMode = true
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Story Card", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = slideAccent,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable {
                                val topList = topSongs.take(3).mapIndexed { i, s -> "${i + 1}. ${s.title}" }.joinToString("\n")
                                val shareText = "My $currentYear Oto Music Rewind:\n" +
                                    "🎧 ${String.format(Locale.US, "%,d", totalMinutes)} minutes (${String.format(Locale.US, "%,d", totalHours)} hrs)\n" +
                                    "⭐ Top Artist: ${topArtist?.name ?: "Offline Mix"}\n" +
                                    (if (topList.isNotEmpty()) "🎵 Top Tracks:\n$topList" else "")
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Oto Rewind"))
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
