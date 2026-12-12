package app.tochka

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

private const val N = 38
private const val TURN_MS = 30_000f

/** Обложка из точек: яркость пикселя задаёт размер точки. Диск можно крутить пальцем. */
@Composable
fun DotDisc(p: Player, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val track = p.current ?: return
    val dots by produceState(FloatArray(N * N), track.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val art = context.contentResolver.loadThumbnail(track.uri, android.util.Size(300, 300), null)
                val small = Bitmap.createScaledBitmap(art.copy(Bitmap.Config.ARGB_8888, false), N, N, true)
                FloatArray(N * N) {
                    val c = small.getPixel(it % N, it / N)
                    (android.graphics.Color.red(c) * .3f + android.graphics.Color.green(c) * .59f +
                        android.graphics.Color.blue(c) * .11f) / 255f
                }
            }.getOrElse {
                // Нет обложки: у каждого трека свой узор из волн
                val seed = 3 + (track.title.hashCode() and 7)
                FloatArray(N * N) {
                    val x = it % N - N / 2f
                    val y = it / N - N / 2f
                    .5f + .5f * sin(hypot(x, y) * .6f + atan2(y, x) * seed)
                }
            }
        }
    }
    Canvas(modifier.aspectRatio(1f).pointerInput(track.uri) {
        var last = 0f
        var target = 0f
        var tick = 0
        fun angle(o: Offset) = Math.toDegrees(
            atan2(o.y - size.height / 2f, o.x - size.width / 2f).toDouble()
        ).toFloat()
        detectDragGestures(
            onDragStart = { last = angle(it); target = p.position.toFloat(); p.scrubbing = true },
            onDragEnd = { p.seek(target.toInt()); p.scrubbing = false },
            onDragCancel = { p.scrubbing = false }
        ) { change, _ ->
            val now = angle(change.position)
            val delta = (now - last + 540f) % 360f - 180f
            last = now
            target = (target + delta / 360f * TURN_MS).coerceIn(0f, track.length.toFloat())
            p.position = target.toInt()
            val step = (target / TURN_MS * 24).toInt()
            if (step != tick) { tick = step; view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
        }
    }) {
        val r = size.minDimension / 2
        val disc = r * .88f
        val cell = disc * 2 / N
        rotate(p.position / TURN_MS * 360f) {
            for (i in 0 until N * N) {
                val at = Offset(center.x - disc + (i % N + .5f) * cell, center.y - disc + (i / N + .5f) * cell)
                val d = (at - center).getDistance()
                if (d < disc && d > disc * .13f)
                    drawCircle(Color.White, cell * (.07f + .41f * dots[i]), at)
            }
        }
        // Внешнее кольцо показывает, сколько трека прошло
        val done = p.position.toFloat() / track.length.coerceAtLeast(1)
        for (i in 0 until 72) {
            val a = (i / 72f * 2 * PI - PI / 2).toFloat()
            val on = i / 72f <= done
            drawCircle(
                if (on) Color.White else Color(0xFF333333), r * if (on) .016f else .010f,
                center + Offset(cos(a), sin(a)) * (r * .96f)
            )
        }
    }
}

private val DIGITS =
    listOf("111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
        "111100111001111", "111100111101111", "111001001001001", "111101111101111", "111101111001111")

/** Время точечными цифрами */
@Composable
fun DotTime(ms: Int, modifier: Modifier = Modifier) {
    val text = "%d:%02d".format(ms / 60000, ms / 1000 % 60)
    Canvas(modifier.height(40.dp).width((text.length * 32).dp)) {
        val s = size.height / 5
        var x = s / 2
        for (ch in text) {
            if (ch == ':') {
                listOf(1, 3).forEach { drawCircle(Color.White, s * .36f, Offset(x, (it + .5f) * s)) }
                x += s * 2
            } else {
                DIGITS[ch - '0'].forEachIndexed { i, bit ->
                    drawCircle(
                        if (bit == '1') Color.White else Color(0xFF222222), s * .36f,
                        Offset(x + i % 3 * s, (i / 3 + .5f) * s)
                    )
                }
                x += s * 4
            }
        }
    }
}
