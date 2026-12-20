package com.example.classicguitar

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var guitarEngine: GuitarSoundEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        guitarEngine = GuitarSoundEngine(this)

        setContent {
            GuitarScreen(
                onPluckString = { index -> guitarEngine.playString(index) }
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        guitarEngine.release()
    }
}

@Composable
fun GuitarScreen(onPluckString: (Int) -> Unit) {
    // 6弦(太い・上側) 〜 1弦(細い・下側)
    val stringNames = listOf("6: E", "5: A", "4: D", "3: G", "2: B", "1: E")
    val stringWidths = listOf(10f, 8.5f, 7f, 5.5f, 4.5f, 3.5f)
    var lastPlucked by remember { mutableStateOf("弦をタップまたはスワイプして演奏") }
    var highlightedIndex by remember { mutableIntStateOf(-1) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF3E2723)) // ギターのボディ色（木目調ブラウン）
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

                                    // 1. タップした瞬間（弦の近くに触れた）
                                    val isTapped = change.pressed && !change.previousPressed &&
                                        abs(currY - stringY) < spacing * 0.45f

                                    // 2. スワイプで弦をまたいだ瞬間（ストローク）
                                    val isCrossed = change.pressed && change.previousPressed &&
                                        ((prevY < stringY && currY >= stringY) ||
                                         (prevY > stringY && currY <= stringY))

                                    if (isTapped || isCrossed) {
                                        onPluckString(i)
                                        highlightedIndex = i
                                        lastPlucked = "再生中: ${stringNames[i]}"
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val spacing = size.height / 7f

            // サウンドホール（中央の黒い丸）
            drawCircle(
                color = Color(0xFF1A0F0A),
                radius = size.height * 0.36f,
                center = Offset(size.width * 0.55f, size.height / 2f)
            )

            // 6本の弦を描画
            for (i in 0 until 6) {
                val y = spacing * (i + 1)
                val baseColor = if (i < 3) Color(0xFFD7B899) else Color(0xFFF5F5F5)
                val color = if (highlightedIndex == i) Color(0xFFFFD54F) else baseColor

                drawLine(
                    color = color,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = stringWidths[i]
                )
            }
        }

        Text(
            text = lastPlucked,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 14.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        )
    }
}

class GuitarSoundEngine(context: Context) {
    private val soundPool: SoundPool
    private val soundIds = IntArray(6)
    private val activeStreams = IntArray(6)

    // 標準チューニングの周波数 (Hz): E2, A2, D3, G3, B3, E4
    private val frequencies = doubleArrayOf(82.41, 110.00, 146.83, 196.00, 246.94, 329.63)

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(attrs)
            .build()

        // 起動時に各弦の仮ギター音源(WAV)を生成してSoundPoolへロード
        frequencies.forEachIndexed { index, freq ->
            val wavFile = File(context.cacheDir, "string_$index.wav")
            if (!wavFile.exists()) {
                generatePluckedStringWav(wavFile, freq)
            }
            soundIds[index] = soundPool.load(wavFile.absolutePath, 1)
        }
    }

    fun playString(index: Int) {
        if (index !in 0..5) return
        val soundId = soundIds[index]
        if (soundId == 0) return

        // 同じ弦が鳴っていれば止めてから新しく鳴らす（自然な響きにする制御）
        if (activeStreams[index] != 0) {
            soundPool.stop(activeStreams[index])
        }
        activeStreams[index] = soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        soundPool.release()
    }

    // Karplus-Strong法でナイロン弦に近い減衰音をWAVファイルとして生成
    private fun generatePluckedStringWav(file: File, freq: Double) {
        val sampleRate = 44100
        val durationSec = 2.0
        val totalSamples = (sampleRate * durationSec).toInt()
        val period = (sampleRate / freq).toInt().coerceAtLeast(2)

        val ringBuffer = DoubleArray(period) { Random.nextDouble(-1.0, 1.0) }
        val pcmData = ShortArray(totalSamples)
        var ptr = 0

        for (i in 0 until totalSamples) {
            val current = ringBuffer[ptr]
            val next = ringBuffer[(ptr + 1) % period]
            // ローパスフィルタで高音を丸めてナイロン弦っぽい柔らかさを出す
            ringBuffer[ptr] = 0.994 * 0.5 * (current + next)
            ptr = (ptr + 1) % period

            val sample = (current * 28000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcmData[i] = sample.toShort()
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
            putInt(16) // PCM
            putShort(1) // Linear PCM
            putShort(1) // Mono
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
