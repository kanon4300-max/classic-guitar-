package com.example.classicguitar

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// コード定義（6弦〜1弦のフレット位置。-1はミュートで鳴らさない）
data class GuitarChord(
    val name: String,
    val frets: List<Int>
)

// コードと拍数（4拍＝1小節、2拍＝半小節）のペア
data class ChordStep(
    val chord: GuitarChord,
    val beats: Int = 4
)

enum class PartDynamic {
    INTRO, VERSE, BRIDGE, CHORUS, BASIC
}

data class SongPart(
    val title: String,
    val dynamic: PartDynamic,
    val steps: List<ChordStep>
)

enum class AutoStyle(val label: String) {
    ORIGINAL("原曲オート"),
    ARPEGGIO("アルペジオ"),
    STRUM("ストローク")
}

// コード辞書（オープン弦を活かした響きの良いボイシング）
val CHORD_LIB = mapOf(
    "Open"      to GuitarChord("Open",      listOf(0, 0, 0, 0, 0, 0)),
    "C"         to GuitarChord("C",         listOf(-1, 3, 2, 0, 1, 0)),
    "G"         to GuitarChord("G",         listOf(3, 2, 0, 0, 0, 3)),
    "G6"        to GuitarChord("G6",        listOf(3, 2, 0, 0, 0, 0)),
    "G7"        to GuitarChord("G7",        listOf(3, 2, 0, 0, 0, 1)),
    "Gsus4"     to GuitarChord("Gsus4",     listOf(3, 3, 0, 0, 1, 3)),
    "G7sus4"    to GuitarChord("G7sus4",    listOf(3, 3, 0, 0, 1, 1)),
    "Am"        to GuitarChord("Am",        listOf(-1, 0, 2, 2, 1, 0)),
    "Am7"       to GuitarChord("Am7",       listOf(-1, 0, 2, 0, 1, 0)),
    "Asus4"     to GuitarChord("Asus4",     listOf(-1, 0, 2, 2, 3, 0)),
    "Aadd9"     to GuitarChord("Aadd9",     listOf(-1, 0, 2, 4, 2, 0)),
    "Amadd9"    to GuitarChord("Amadd9",    listOf(-1, 0, 2, 4, 1, 0)),
    "Em"        to GuitarChord("Em",        listOf(0, 2, 2, 0, 0, 0)),
    "Em7"       to GuitarChord("Em7",       listOf(0, 2, 2, 0, 3, 0)),
    "Em7/A"     to GuitarChord("Em7/A",     listOf(-1, 0, 2, 0, 0, 0)),
    "Em7/Fmaj7" to GuitarChord("Em7/Fmaj7", listOf(1, 3, 2, 0, 3, 0)),
    "F"         to GuitarChord("F",         listOf(1, 3, 3, 2, 1, 1)),
    "Fmaj7"     to GuitarChord("Fmaj7",     listOf(1, 3, 3, 2, 1, 0)),
    "Fsus4"     to GuitarChord("Fsus4",     listOf(1, 3, 3, 3, 1, 1)),
    "D"         to GuitarChord("D",         listOf(-1, -1, 0, 2, 3, 2)),
    "Dm"        to GuitarChord("Dm",        listOf(-1, -1, 0, 2, 3, 1)),
    "Dadd9"     to GuitarChord("Dadd9",     listOf(-1, 5, 4, 2, 3, 0)),
    "D#"        to GuitarChord("D#",        listOf(-1, -1, 1, 3, 4, 3))
)

private fun step(name: String, beats: Int = 4): ChordStep =
    ChordStep(CHORD_LIB.getValue(name), beats)

// パート別の進行リスト（My Song原曲構成 ＋ 基本）
val SONG_PARTS = listOf(
    SongPart(
        title = "イントロ",
        dynamic = PartDynamic.INTRO,
        steps = listOf(
            step("Am", 2), step("Asus4", 2), step("Aadd9", 4),
            step("Em", 4), step("Am7", 4), step("G7", 4),
            step("Fmaj7", 4), step("Gsus4", 2), step("G6", 2)
        )
    ),
    SongPart(
        title = "Aメロ",
        dynamic = PartDynamic.VERSE,
        steps = listOf(
            step("Am7", 4), step("Em", 4), step("Am7", 4), step("G7", 4),
            step("Fmaj7", 4), step("G6", 4), step("Em7", 4),
            step("Amadd9", 2), step("G", 2)
        )
    ),
    SongPart(
        title = "Bメロ",
        dynamic = PartDynamic.BRIDGE,
        steps = listOf(
            step("C", 4), step("Dadd9", 4), step("C", 4), step("Em7/A", 4),
            step("Fmaj7", 4), step("G7sus4", 4), step("Am7", 4), step("Dadd9", 4),
            step("C", 2), step("D#", 2)
        )
    ),
    SongPart(
        title = "サビ",
        dynamic = PartDynamic.CHORUS,
        steps = listOf(
            step("G", 4), step("Fmaj7", 4), step("Em7", 4), step("Dadd9", 4),
            step("C", 4), step("D", 4), step("G", 4), step("Fsus4", 2), step("F", 2),
            step("G", 4), step("F", 4), step("Em7", 4), step("Dadd9", 4),
            step("C", 4), step("Dadd9", 4), step("Em7/Fmaj7", 2), step("G6", 6)
        )
    ),
    SongPart(
        title = "基本",
        dynamic = PartDynamic.BASIC,
        steps = listOf(
            step("Open"), step("C"), step("G"), step("Am"),
            step("F"), step("Dm"), step("Em"), step("D")
        )
    )
)

class MainActivity : ComponentActivity() {
    private lateinit var guitarEngine: GuitarSoundEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableFullScreen()

        guitarEngine = GuitarSoundEngine(this)

        setContent {
            GuitarScreen(
                onPluckString = { index, fret, volume ->
                    guitarEngine.playString(index, fret, volume)
                }
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableFullScreen()
        }
    }

    private fun enableFullScreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onDestroy() {
        super.onDestroy()
        guitarEngine.release()
    }
}

@Composable
fun GuitarScreen(onPluckString: (Int, Int, Float) -> Unit) {
    var selectedPartIndex by remember { mutableIntStateOf(0) } // 初期: イントロ
    var selectedStepIndex by remember { mutableIntStateOf(0) }
    var highlightedIndex by remember { mutableIntStateOf(-1) }

    // コードパネルを左側に置くか（true: 左、false: 右）
    var isChordOnLeft by remember { mutableStateOf(true) }

    // オート演奏用の状態（原曲に近い BPM 76・原曲オートを初期値に）
    var isAutoPlaying by remember { mutableStateOf(false) }
    var autoStyle by remember { mutableStateOf(AutoStyle.ORIGINAL) }
    var bpm by remember { mutableIntStateOf(76) }

    val currentPart = SONG_PARTS[selectedPartIndex]
    val safeStepIndex = selectedStepIndex.coerceIn(0, currentPart.steps.lastIndex)
    val selectedStep = currentPart.steps[safeStepIndex]
    val selectedChord = selectedStep.chord

    val latestStyle by rememberUpdatedState(autoStyle)
    val latestBpm by rememberUpdatedState(bpm)
    val latestPartIndex by rememberUpdatedState(selectedPartIndex)
    val latestStepIndex by rememberUpdatedState(safeStepIndex)

    // オート演奏ループ
    LaunchedEffect(isAutoPlaying) {
        if (!isAutoPlaying) return@LaunchedEffect

        suspend fun playStrum(
            chord: GuitarChord,
            down: Boolean,
            volume: Float,
            spreadMs: Long
        ) {
            val order = if (down) (0..5) else (5 downTo 0)
            for (s in order) {
                val fret = chord.frets[s]
                if (fret >= 0) {
                    onPluckString(s, fret, volume)
                    highlightedIndex = s
                    delay(spreadMs)
                }
            }
        }

        suspend fun runStrumPattern(
            chord: GuitarChord,
            pattern: List<Boolean?>,
            eighthMs: Long,
            downVol: Float,
            upVol: Float,
            spreadMs: Long
        ) {
            for (dir in pattern) {
                if (!isAutoPlaying) break
                val startMs = System.currentTimeMillis()
                if (dir != null) {
                    playStrum(
                        chord = chord,
                        down = dir,
                        volume = if (dir) downVol else upVol,
                        spreadMs = spreadMs
                    )
                }
                val elapsed = System.currentTimeMillis() - startMs
                delay((eighthMs - elapsed).coerceAtLeast(10L))
            }
        }

        while (isAutoPlaying) {
            val partIdx = latestPartIndex
            val stepIdx = latestStepIndex
            val part = SONG_PARTS[partIdx]
            val currentStep = part.steps[stepIdx.coerceIn(0, part.steps.lastIndex)]
            val chord = currentStep.chord
            val eighthCount = (currentStep.beats * 2).coerceAtLeast(2)
            val eighthMs = (60_000L / latestBpm.coerceIn(50, 160)) / 2L

            when (latestStyle) {
                AutoStyle.ORIGINAL -> {
                    val isLastOfPart = (stepIdx == part.steps.lastIndex)
                    when (part.dynamic) {
                        PartDynamic.INTRO -> {
                            val pat = if (eighthCount <= 4) {
                                listOf(true, null, true, false)
                            } else {
                                listOf(true, null, null, false, null, false, true, false)
                            }
                            runStrumPattern(chord, pat, eighthMs, downVol = 0.85f, upVol = 0.62f, spreadMs = 26L)
                        }
                        PartDynamic.VERSE -> {
                            val pat = if (eighthCount <= 4) {
                                listOf(true, null, true, null)
                            } else {
                                listOf(true, null, true, false, null, false, true, null)
                            }
                            runStrumPattern(chord, pat, eighthMs, downVol = 0.74f, upVol = 0.55f, spreadMs = 22L)
                        }
                        PartDynamic.BRIDGE -> {
                            if (isLastOfPart) {
                                for (i in 0 until eighthCount) {
                                    if (!isAutoPlaying) break
                                    val startMs = System.currentTimeMillis()
                                    val vol = (0.68f + 0.32f * (i + 1) / eighthCount).coerceAtMost(1.0f)
                                    playStrum(chord, down = true, volume = vol, spreadMs = 14L)
                                    val elapsed = System.currentTimeMillis() - startMs
                                    delay((eighthMs - elapsed).coerceAtLeast(10L))
                                }
                            } else {
                                val pat = if (eighthCount <= 4) {
                                    listOf(true, null, true, false)
                                } else {
                                    listOf(true, null, true, false, true, false, true, false)
                                }
                                runStrumPattern(chord, pat, eighthMs, downVol = 0.84f, upVol = 0.68f, spreadMs = 17L)
                            }
                        }
                        PartDynamic.CHORUS -> {
                            if (isLastOfPart) {
                                val startMs = System.currentTimeMillis()
                                playStrum(chord, down = true, volume = 0.96f, spreadMs = 34L)
                                val elapsed = System.currentTimeMillis() - startMs
                                delay((eighthMs * eighthCount - elapsed).coerceAtLeast(300L))
                            } else {
                                val pat = if (eighthCount <= 4) {
                                    listOf(true, null, true, false)
                                } else {
                                    listOf(true, null, true, false, null, false, true, false)
                                }
                                runStrumPattern(chord, pat, eighthMs, downVol = 1.0f, upVol = 0.80f, spreadMs = 13L)
                            }
                        }
                        PartDynamic.BASIC -> {
                            val pat = listOf(true, null, true, false, null, false, true, false)
                            runStrumPattern(chord, pat, eighthMs, downVol = 0.90f, upVol = 0.70f, spreadMs = 18L)
                        }
                    }
                }

                AutoStyle.ARPEGGIO -> {
                    val bass = chord.frets.indexOfFirst { it >= 0 }.coerceAtLeast(0)
                    val basePattern = listOf(bass, 3, 4, 3, 5, 4, 3, 4)
                    for (i in 0 until eighthCount) {
                        if (!isAutoPlaying) break
                        val targetString = basePattern[i % basePattern.size]
                        val fret = chord.frets[targetString]
                        val sIdx = if (fret >= 0) targetString else bass
                        val validFret = chord.frets[sIdx]
                        if (validFret >= 0) {
                            val vol = if (sIdx == bass) 0.98f else 0.78f
                            onPluckString(sIdx, validFret, vol)
                            highlightedIndex = sIdx
                        }
                        delay(eighthMs)
                    }
                }

                AutoStyle.STRUM -> {
                    val pat = if (eighthCount <= 4) {
                        listOf(true, null, true, false)
                    } else {
                        listOf(true, null, true, false, null, false, true, false)
                    }
                    runStrumPattern(chord, pat, eighthMs, downVol = 0.95f, upVol = 0.72f, spreadMs = 16L)
                }
            }

            if (!isAutoPlaying) break

            if (stepIdx + 1 < part.steps.size) {
                selectedStepIndex = stepIdx + 1
            } else {
                if (partIdx < 3) {
                    selectedPartIndex = partIdx + 1
                    selectedStepIndex = 0
                } else if (partIdx == 3) {
                    selectedPartIndex = 0
                    selectedStepIndex = 0
                } else {
                    selectedStepIndex = 0
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF3E2723))
    ) {
        if (isChordOnLeft) {
            ChordControlPanel(
                modifier = Modifier
                    .width(256.dp)
                    .fillMaxHeight(),
                selectedPartIndex = selectedPartIndex,
                safeStepIndex = safeStepIndex,
                currentPart = currentPart,
                selectedChord = selectedChord,
                isAutoPlaying = isAutoPlaying,
                autoStyle = autoStyle,
                bpm = bpm,
                onSelectPart = { idx ->
                    selectedPartIndex = idx
                    selectedStepIndex = 0
                    highlightedIndex = -1
                },
                onToggleAutoPlay = { isAutoPlaying = !isAutoPlaying },
                onCycleStyle = {
                    val values = AutoStyle.entries
                    autoStyle = values[(values.indexOf(autoStyle) + 1) % values.size]
                },
                onChangeBpm = { delta -> bpm = (bpm + delta).coerceIn(56, 140) },
                onSwapSide = { isChordOnLeft = !isChordOnLeft },
                onNextStep = {
                    selectedStepIndex = (safeStepIndex + 1) % currentPart.steps.size
                    highlightedIndex = -1
                },
                onSelectStep = { stepIdx ->
                    selectedStepIndex = stepIdx
                    highlightedIndex = -1
                }
            )
            GuitarStringsArea(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                selectedChord = selectedChord,
                highlightedIndex = highlightedIndex,
                isChordOnLeft = isChordOnLeft,
                onPluckString = { index, fret ->
                    onPluckString(index, fret, 1.0f)
                    highlightedIndex = index
                }
            )
        } else {
            GuitarStringsArea(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                selectedChord = selectedChord,
                highlightedIndex = highlightedIndex,
                isChordOnLeft = isChordOnLeft,
                onPluckString = { index, fret ->
                    onPluckString(index, fret, 1.0f)
                    highlightedIndex = index
                }
            )
            ChordControlPanel(
                modifier = Modifier
                    .width(256.dp)
                    .fillMaxHeight(),
                selectedPartIndex = selectedPartIndex,
                safeStepIndex = safeStepIndex,
                currentPart = currentPart,
                selectedChord = selectedChord,
                isAutoPlaying = isAutoPlaying,
                autoStyle = autoStyle,
                bpm = bpm,
                onSelectPart = { idx ->
                    selectedPartIndex = idx
                    selectedStepIndex = 0
                    highlightedIndex = -1
                },
                onToggleAutoPlay = { isAutoPlaying = !isAutoPlaying },
                onCycleStyle = {
                    val values = AutoStyle.entries
                    autoStyle = values[(values.indexOf(autoStyle) + 1) % values.size]
                },
                onChangeBpm = { delta -> bpm = (bpm + delta).coerceIn(56, 140) },
                onSwapSide = { isChordOnLeft = !isChordOnLeft },
                onNextStep = {
                    selectedStepIndex = (safeStepIndex + 1) % currentPart.steps.size
                    highlightedIndex = -1
                },
                onSelectStep = { stepIdx ->
                    selectedStepIndex = stepIdx
                    highlightedIndex = -1
                }
            )
        }
    }
}

@Composable
fun ChordControlPanel(
    modifier: Modifier,
    selectedPartIndex: Int,
    safeStepIndex: Int,
    currentPart: SongPart,
    selectedChord: GuitarChord,
    isAutoPlaying: Boolean,
    autoStyle: AutoStyle,
    bpm: Int,
    onSelectPart: (Int) -> Unit,
    onToggleAutoPlay: () -> Unit,
    onCycleStyle: () -> Unit,
    onChangeBpm: (Int) -> Unit,
    onSwapSide: () -> Unit,
    onNextStep: () -> Unit,
    onSelectStep: (Int) -> Unit
) {
    Column(
        modifier = modifier
            .background(Color(0xFF24140E))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. パート選択タブ（横スクロール対応）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SONG_PARTS.forEachIndexed { idx, part ->
                val isSelected = idx == selectedPartIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) Color(0xFFFFB300) else Color(0xFF3E2723))
                        .clickable { onSelectPart(idx) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = part.title,
                        color = if (isSelected) Color(0xFF1A0F0A) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. オート演奏コントロール行（再生/停止・奏法切替・BPM調整）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isAutoPlaying) Color(0xFFC62828) else Color(0xFF1565C0))
                    .clickable { onToggleAutoPlay() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isAutoPlaying) "■ 停止" else "▶ オート",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF4E342E))
                    .border(1.dp, Color(0xFF8D6E63), RoundedCornerShape(6.dp))
                    .clickable { onCycleStyle() }
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                Text(
                    text = autoStyle.label,
                    color = Color(0xFFFFE082),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF3E2723))
                    .clickable { onChangeBpm(-2) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text("-", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "$bpm",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF3E2723))
                    .clickable { onChangeBpm(2) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text("+", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 3. 現在のコード表示 ＋ 左右入替ボタン ＋ 手動「次へ ▶」ボタン
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${safeStepIndex + 1}/${currentPart.steps.size} ${selectedChord.name}",
                color = Color(0xFFFFD54F),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF5D4037))
                    .border(1.dp, Color(0xFFA1887F), RoundedCornerShape(6.dp))
                    .clickable { onSwapSide() }
                    .padding(horizontal = 7.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "⇄ 左右",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF2E7D32))
                    .clickable { onNextStep() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "次へ ▶",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 4. コード進行ボタン一覧（2列・縦スクロール対応）
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val indexedSteps = currentPart.steps.mapIndexed { i, s -> i to s }
            indexedSteps.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowItems.forEach { (stepIdx, item) ->
                        val isSelected = stepIdx == safeStepIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) Color(0xFFFFB300) else Color(0xFF4E342E)
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFFFF8E1) else Color(0xFF6D4C41),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectStep(stepIdx) }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${stepIdx + 1}. ${item.chord.name}",
                                color = if (isSelected) Color(0xFF1A0F0A) else Color.White,
                                fontSize = if (item.chord.name.length >= 7) 11.sp else 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun GuitarStringsArea(
    modifier: Modifier,
    selectedChord: GuitarChord,
    highlightedIndex: Int,
    isChordOnLeft: Boolean,
    onPluckString: (Int, Int) -> Unit
) {
    val stringWidths = listOf(10f, 8.5f, 7f, 5.5f, 4.5f, 3.5f)
    val currentChord by rememberUpdatedState(selectedChord)

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val spacing = size.height / 7f

                            event.changes.forEach { change ->
                                val currY = change.position.y
                                val prevY = change.previousPosition.y

                                for (i in 0 until 6) {
                                    val stringY = spacing * (i + 1)

                                    val isTapped = change.pressed && !change.previousPressed &&
                                        abs(currY - stringY) < spacing * 0.45f

                                    val isCrossed = change.pressed && change.previousPressed &&
                                        ((prevY < stringY && currY >= stringY) ||
                                         (prevY > stringY && currY <= stringY))

                                    if (isTapped || isCrossed) {
                                        val fret = currentChord.frets[i]
                                        if (fret >= 0) {
                                            onPluckString(i, fret)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val spacing = size.height / 7f

            // サウンドホールと装飾リング（左右配置に合わせて少しオフセット）
            val holeXRatio = if (isChordOnLeft) 0.52f else 0.48f
            val holeCenter = Offset(size.width * holeXRatio, size.height / 2f)
            val holeRadius = size.height * 0.36f
            drawCircle(
                color = Color(0xFF8D6E63),
                radius = holeRadius + 10f,
                center = holeCenter
            )
            drawCircle(
                color = Color(0xFF1A0F0A),
                radius = holeRadius,
                center = holeCenter
            )

            // 6本の弦を描画
            for (i in 0 until 6) {
                val y = spacing * (i + 1)
                val isMuted = selectedChord.frets[i] < 0
                val baseColor = if (i < 3) Color(0xFFD7B899) else Color(0xFFF5F5F5)

                val color = when {
                    isMuted -> baseColor.copy(alpha = 0.22f)
                    highlightedIndex == i -> Color(0xFFFFD54F)
                    else -> baseColor
                }

                drawLine(
                    color = color,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = stringWidths[i]
                )
            }
        }
    }
}

class GuitarSoundEngine(context: Context) {
    private val soundPool: SoundPool
    private val soundIds = IntArray(6)
    private val activeStreams = IntArray(6)

    // 標準チューニングの周波数 (Hz): E2, A2, D3, G3, B3, E4
    private val frequencies = doubleArrayOf(82.41, 110.00, 146.83, 196.00, 246.94, 329.63)

    // 弦ごとの減衰率（低音弦ほど長く響く）
    private val decays = doubleArrayOf(0.9978, 0.9974, 0.9970, 0.9965, 0.9958, 0.9950)

    // 弦ごとの明るさ（小さいほどナイロン弦らしく丸い音になる）
    private val brightness = doubleArrayOf(0.55, 0.52, 0.48, 0.44, 0.40, 0.36)

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(attrs)
            .build()

        frequencies.forEachIndexed { index, freq ->
            val wavFile = File(context.cacheDir, "string_v2_$index.wav")
            if (!wavFile.exists()) {
                generateClassicalGuitarWav(
                    file = wavFile,
                    freq = freq,
                    decay = decays[index],
                    bright = brightness[index],
                    seed = index + 100
                )
            }
            soundIds[index] = soundPool.load(wavFile.absolutePath, 1)
        }
    }

    fun playString(index: Int, fret: Int, volume: Float = 1.0f) {
        if (index !in 0..5 || fret < 0) return
        val soundId = soundIds[index]
        if (soundId == 0) return

        val rate = 2.0.pow(fret / 12.0).toFloat().coerceIn(0.5f, 2.0f)
        val vol = volume.coerceIn(0.1f, 1.0f)

        if (activeStreams[index] != 0) {
            soundPool.stop(activeStreams[index])
        }
        activeStreams[index] = soundPool.play(soundId, vol, vol, 1, 0, rate)
    }

    fun release() {
        soundPool.release()
    }

    // 改良版 Karplus-Strong（分数遅延＋指弾きコムフィルタ＋木製ボディ共鳴）
    private fun generateClassicalGuitarWav(
        file: File,
        freq: Double,
        decay: Double,
        bright: Double,
        seed: Int
    ) {
        val sampleRate = 44100
        val durationSec = 3.0
        val totalSamples = (sampleRate * durationSec).toInt()

        val exactPeriod = sampleRate / freq - 0.5
        val delayLen = exactPeriod.toInt().coerceAtLeast(2)
        val frac = exactPeriod - delayLen

        val rng = Random(seed)
        val rawNoise = DoubleArray(delayLen + 1) { rng.nextDouble(-1.0, 1.0) }

        val smoothNoise = DoubleArray(rawNoise.size)
        var lpState = 0.0
        for (pass in 0 until 2) {
            val src = if (pass == 0) rawNoise else smoothNoise.copyOf()
            lpState = 0.0
            for (i in src.indices) {
                lpState = lpState + bright * (src[i] - lpState)
                smoothNoise[i] = lpState
            }
        }

        val pluckOffset = (delayLen * 0.21).toInt().coerceAtLeast(1)
        val ringBuffer = DoubleArray(delayLen + 1)
        for (i in ringBuffer.indices) {
            val delayed = if (i >= pluckOffset) smoothNoise[i - pluckOffset] else 0.0
            ringBuffer[i] = smoothNoise[i] - 0.72 * delayed
        }

        val mean = ringBuffer.average()
        for (i in ringBuffer.indices) ringBuffer[i] -= mean

        val rawOut = DoubleArray(totalSamples)
        val bufSize = ringBuffer.size
        var writePtr = 0
        var prevSample = 0.0

        for (i in 0 until totalSamples) {
            val readIdx0 = (writePtr - delayLen + bufSize) % bufSize
            val readIdx1 = (readIdx0 - 1 + bufSize) % bufSize

            val delayedSample = ringBuffer[readIdx0] * (1.0 - frac) + ringBuffer[readIdx1] * frac
            val filtered = decay * (0.5 * delayedSample + 0.5 * prevSample)
            prevSample = delayedSample

            ringBuffer[writePtr] = filtered
            rawOut[i] = filtered
            writePtr = (writePtr + 1) % bufSize
        }

        val bodyAir = BiquadBandPass(sampleRate.toDouble(), 105.0, 2.8)
        val bodyTop = BiquadBandPass(sampleRate.toDouble(), 220.0, 3.2)

        val finalFloat = DoubleArray(totalSamples)
        var maxPeak = 0.0001
        val attackSamples = (sampleRate * 0.002).toInt()
        val releaseStart = (totalSamples * 0.85).toInt()

        for (i in 0 until totalSamples) {
            val s = rawOut[i]
            val body = bodyAir.process(s) * 0.42 + bodyTop.process(s) * 0.30
            var mixed = s * 0.78 + body

            if (i < attackSamples) {
                mixed *= i.toDouble() / attackSamples
            } else if (i > releaseStart) {
                val fade = (totalSamples - i).toDouble() / (totalSamples - releaseStart)
                mixed *= fade
            }

            finalFloat[i] = mixed
            val absVal = abs(mixed)
            if (absVal > maxPeak) maxPeak = absVal
        }

        val gain = 27000.0 / maxPeak
        val pcmData = ShortArray(totalSamples) { i ->
            (finalFloat[i] * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        writeWavFile(file, pcmData, sampleRate)
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }

        FileOutputStream(file).use { out ->
            out.write(header.array())
            val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            pcm.forEach { body.putShort(it) }
            out.write(body.array())
        }
    }
}

private class BiquadBandPass(sampleRate: Double, centerFreq: Double, q: Double) {
    private val b0: Double
    private val b1: Double = 0.0
    private val b2: Double
    private val a1: Double
    private val a2: Double

    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    init {
        val omega = 2.0 * PI * centerFreq / sampleRate
        val alpha = sin(omega) / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = alpha / a0
        b2 = -alpha / a0
        a1 = (-2.0 * cos(omega)) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun process(x: Double): Double {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1
        x1 = x
        y2 = y1
        y1 = y
        return y
    }
}
