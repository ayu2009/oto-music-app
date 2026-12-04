@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.otomusic

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import [invalid URL]verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * - Automatically resets to 0 on January 1, 2027 at 12:00 AM (and each New Year thereafter).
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
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF4A148C), Color(0xFF880E4F), Color(0xFFE65100))
                )
            )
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
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Wrapped",
                    tint = Color(0xFFFFD54F),
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = "Your $year Oto Wrapped",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
                Text(
                    text = "${String.format([invalid URL], "%,d", minutes)} minutes listened • Tap to view Story",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.White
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
    val topSongs = remember(state.allSongs.size, state.playCounts.size) {
        val ranked = state.allSongs
            .filter { (state.playCounts[[invalid URL]] ?: 0) > 0 }
            .sortedByDescending { state.playCounts[[invalid URL]] ?: 0 }
            .take(5)
        ranked.ifEmpty { state.allSongs.take(5) }
    }
    val topArtist = remember(state.artists, state.playCounts.size) {
        state.artists.maxByOrNull { artist ->
            artist.songs.sumOf { state.playCounts[[invalid URL]] ?: 0 }
        } ?: state.artists.firstOrNull()
    }
    val totalPlays = remember(state.playCounts.size) {
        state.playCounts.values.sum().coerceAtLeast(topSongs.size)
    }

    var slideIndex by remember { mutableIntStateOf(0) }
    var cleanScreenshotMode by remember { mutableStateOf(false) }
    val totalSlides = 4

    val gradients = listOf(
        listOf(Color(0xFF1A0033), Color(0xFF4A148C), Color(0xFFAD1457)),
        listOf(Color(0xFF00251A), Color(0xFF00695C), Color(0xFF1B5E20)),
        listOf(Color(0xFF1A237E), Color(0xFF283593), Color(0xFF0277BD)),
        listOf(Color(0xFF121212), Color(0xFF311B92), Color(0xFF880E4F))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(gradients[slideIndex]))
            .clickable {
                if (cleanScreenshotMode) {
                    cleanScreenshotMode = false
                } else {
                    slideIndex = (slideIndex + 1) % totalSlides
                }
            }
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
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
                                    if (i <= slideIndex) Color.White
                                    else Color.White.copy(alpha = 0.28f)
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
                        Text(
                            text = "OTO WRAPPED $currentYear",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        IconButton(onClick = { state.currentScreen.value = "main" }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                } else {
                    Spacer(Modifier.height(24.dp))
                }
            }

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
                            Text(
                                text = "YOU LISTENED FOR",
                                color = Color(0xFFFFD54F),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = String.format([invalid URL], "%,d", totalMinutes),
                                color = Color.White,
                                fontSize = 58.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "minutes",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(20.dp))
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Black.copy(alpha = 0.28f)
                            ) {
                                Text(
                                    text = "That's $totalHours hours of pure offline music.\nResets Jan 1, 2027 at 12:00 AM.",
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                                )
                            }
                        }

                        1 -> {
                            Text(
                                text = "YOUR TOP ARTIST",
                                color = Color(0xFF80CBC4),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp
                            )
                            Spacer(Modifier.height(20.dp))
                            AsyncImage(
                                model = topArtist?.artworkUri,
                                contentDescription = topArtist?.name,
                                modifier = Modifier
                                    .size(180.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(20.dp))
                            Text(
                                text = topArtist?.name ?: "Your Offline Library",
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${topArtist?.songs?.size ?: state.allSongs.size} tracks in your collection",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 14.sp
                            )
                        }

                        2 -> {
                            Text(
                                text = "YOUR TOP TRACKS",
                                color = Color(0xFF90CAF9),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp
                            )
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color.Black.copy(alpha = 0.28f),
                                modifier = Modifier.fillMaxWidth()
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
                                                    text = "${rank + 1}",
                                                    color = Color(0xFFFFD54F),
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.width(26.dp)
                                                )
                                                AsyncImage(
                                                    model = song.albumArtUri,
                                                    contentDescription = null,
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(8.dp))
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
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = Color.Black.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFFFFD54F))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "OTO WRAPPED • $currentYear",
                                            color = Color(0xFFFFD54F),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.4.sp
                                        )
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = "${String.format([invalid URL], "%,d", totalMinutes)} min",
                                        color = Color.White,
                                        fontSize = 42.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "$totalHours hours • $totalPlays plays",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 13.sp
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    if (topArtist != null) {
                                        Text(
                                            text = "TOP ARTIST",
                                            color = Color.White.copy(alpha = 0.65f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = [invalid URL],
                                            color = Color.White,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(14.dp))
                                    }
                                    if (topSongs.isNotEmpty()) {
                                        Text(
                                            text = "TOP SONGS",
                                            color = Color.White.copy(alpha = 0.65f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        topSongs.take(5).forEachIndexed { i, s ->
                                            Text(
                                                text = "${i + 1}. ${s.title} — ${s.artist}",
                                                color = Color.White.copy(alpha = 0.92f),
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 2.dp),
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

            if (!cleanScreenshotMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clickable {
                                slideIndex = 3
                                cleanScreenshotMode = true
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Clean Story View", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clickable {
                                val topList = topSongs.take(3).mapIndexed { i, s -> "${i + 1}. ${s.title}" }.joinToString("\n")
                                val shareText = "My $currentYear Oto Music Wrapped:\n" +
                                    "🎧 ${String.format([invalid URL], "%,d", totalMinutes)} minutes ($totalHours hrs)\n" +
                                    "⭐ Top Artist: ${topArtist?.name ?: "Offline Mix"}\n" +
                                    (if ([invalid URL]NotEmpty()) "🎵 Top Songs:\n$topList" else "")
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Oto Wrapped"))
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
