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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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

val CHORDS = listOf(
    GuitarChord("Open", listOf(0, 0, 0, 0, 0, 0)),
    GuitarChord("C",    listOf(-1, 3, 2, 0, 1, 0)),
    GuitarChord("G",    listOf(3, 2, 0, 0, 0, 3)),
    GuitarChord("Am",   listOf(-1, 0, 2, 2, 1, 0)),
    GuitarChord("F",    listOf(1, 3, 3, 2, 1, 1)),
    GuitarChord("Dm",   listOf(-1, -1, 0, 2, 3, 1)),
    GuitarChord("Em",   listOf(0, 2, 2, 0, 0, 0)),
    GuitarChord("D",    listOf(-1, -1, 0, 2, 3, 2))
)

class MainActivity : ComponentActivity() {
    private lateinit var guitarEngine: GuitarSoundEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableFullScreen()

        guitarEngine = GuitarSoundEngine(this)

        setContent {
            GuitarScreen(
                onPluckString = { index, fret ->
                    guitarEngine.playString(index, fret)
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
fun GuitarScreen(onPluckString: (Int, Int) -> Unit) {
    val stringWidths = listOf(10f, 8.5f, 7f, 5.5f, 4.5f, 3.5f)
    var selectedChord by remember { mutableStateOf(CHORDS[1]) } // 初期コード: C
    var highlightedIndex by remember { mutableIntStateOf(-1) }

    val currentChord by rememberUpdatedState(selectedChord)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF3E2723))
    ) {
        // 左側：コード選択パネル
        Column(
            modifier = Modifier
                .width(176.dp)
                .fillMaxHeight()
                .background(Color(0xFF24140E))
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CHORD: ${selectedChord.name}",
                color = Color(0xFFFFD54F),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 2.dp)
            )

            CHORDS.chunked(2).forEach { rowChords ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowChords.forEach { chord ->
                        val isSelected = chord == selectedChord
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) Color(0xFFFFB300) else Color(0xFF4E342E)
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFFFF8E1) else Color(0xFF6D4C41),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedChord = chord
                                    highlightedIndex = -1
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chord.name,
                                color = if (isSelected) Color(0xFF1A0F0A) else Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 右側：ギター弦エリア
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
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
                                                highlightedIndex = i
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                val spacing = size.height / 7f

                // サウンドホールと装飾リング
                val holeCenter = Offset(size.width * 0.52f, size.height / 2f)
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
            // 新バージョン用にファイル名を v2 に変更して再生成させる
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

    fun playString(index: Int, fret: Int) {
        if (index !in 0..5 || fret < 0) return
        val soundId = soundIds[index]
        if (soundId == 0) return

        val rate = 2.0.pow(fret / 12.0).toFloat().coerceIn(0.5f, 2.0f)

        if (activeStreams[index] != 0) {
            soundPool.stop(activeStreams[index])
        }
        activeStreams[index] = soundPool.play(soundId, 1f, 1f, 1, 0, rate)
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

        // 1. 分数遅延用の正確な周期計算（音程ズレを防ぐ）
        val exactPeriod = sampleRate / freq - 0.5
        val delayLen = exactPeriod.toInt().coerceAtLeast(2)
        val frac = exactPeriod - delayLen

        val rng = Random(seed)
        val rawNoise = DoubleArray(delayLen + 1) { rng.nextDouble(-1.0, 1.0) }

        // 2. 指弾きの柔らかい立ち上がり（初期ノイズを2回ローパスで丸める）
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

        // 3. ピッキング位置（弦の約1/5の位置で弾いた倍音特性をコムフィルタで再現）
        val pluckOffset = (delayLen * 0.21).toInt().coerceAtLeast(1)
        val ringBuffer = DoubleArray(delayLen + 1)
        for (i in ringBuffer.indices) {
            val delayed = if (i >= pluckOffset) smoothNoise[i - pluckOffset] else 0.0
            ringBuffer[i] = smoothNoise[i] - 0.72 * delayed
        }

        // 直流成分（DCオフセット）を除去
        val mean = ringBuffer.average()
        for (i in ringBuffer.indices) ringBuffer[i] -= mean

        // 4. 弦の振動をシミュレート
        val rawOut = DoubleArray(totalSamples)
        val bufSize = ringBuffer.size
        var writePtr = 0
        var prevSample = 0.0

        for (i in 0 until totalSamples) {
            val readIdx0 = (writePtr - delayLen + bufSize) % bufSize
            val readIdx1 = (readIdx0 - 1 + bufSize) % bufSize

            // 線形補間で正確な音程を作る
            val delayedSample = ringBuffer[readIdx0] * (1.0 - frac) + ringBuffer[readIdx1] * frac

            // ナイロン弦らしい減衰付きローパスフィルタ
            val filtered = decay * (0.5 * delayedSample + 0.5 * prevSample)
            prevSample = delayedSample

            ringBuffer[writePtr] = filtered
            rawOut[i] = filtered
            writePtr = (writePtr + 1) % bufSize
        }

        // 5. クラシックギターの木製ボディ共鳴（空気共鳴 105Hz ＋ トップ板共鳴 220Hz）
        val bodyAir = BiquadBandPass(sampleRate.toDouble(), 105.0, 2.8)
        val bodyTop = BiquadBandPass(sampleRate.toDouble(), 220.0, 3.2)

        val finalFloat = DoubleArray(totalSamples)
        var maxPeak = 0.0001
        val attackSamples = (sampleRate * 0.002).toInt() // 2msの極短フェードインでクリック音防止
        val releaseStart = (totalSamples * 0.85).toInt()

        for (i in 0 until totalSamples) {
            val s = rawOut[i]
            val body = bodyAir.process(s) * 0.42 + bodyTop.process(s) * 0.30
            var mixed = s * 0.78 + body

            // アタック＆末尾フェードアウト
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

        // 6. 音量を適正レベルにノーマライズして16bit PCMへ変換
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

// 木製ボディの共鳴を再現する簡易バンドパスフィルタ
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
