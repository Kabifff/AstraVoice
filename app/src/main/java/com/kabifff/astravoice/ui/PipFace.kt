package com.kabifff.astravoice.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.kabifff.astravoice.VoiceDiagnostics
import com.kabifff.astravoice.VoiceSettings
import com.kabifff.astravoice.features.PipMood
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private val Helmet = Color(0xFFA78BFA)
private val Visor = Color(0xFF0C1233)
private val Cyan = Color(0xFF67E8F9)
private val Amber = Color(0xFFFBBF24)

/** Pip, drawn from the app icon's own shapes. Moves only while something is happening and this screen is visible. */
@Composable
fun PipFace(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val live by VoiceDiagnostics.snapshot.collectAsState()
    var mood by remember { mutableStateOf(live.mood) }
    LaunchedEffect(live.mood, live.reply) {
        mood = live.mood
        if (live.mood == PipMood.HAPPY) { delay(3_000); mood = PipMood.LISTENING }
    }
    val still = remember { VoiceSettings.still(context) || Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    PipPicture(mood, still, modifier)
}

@Composable
fun PipPicture(mood: PipMood, still: Boolean, modifier: Modifier = Modifier) {
    val beat = remember { Animatable(0f) }
    LaunchedEffect(mood, still) {
        beat.snapTo(0f)
        val period = when (mood) { PipMood.LISTENING -> 3_200; PipMood.THINKING -> 1_400; PipMood.SPEAKING -> 900; PipMood.WAKE -> 900; else -> 0 }
        if (!still && period > 0) beat.animateTo(1f, infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Restart))
    }
    val droop by animateFloatAsState(if (mood == PipMood.SLEEPING || mood == PipMood.PAUSED) 1f else 0f, tween(if (still) 0 else 400), label = "droop")
    Canvas(modifier.semantics { contentDescription = mood.description; role = Role.Image }) {
        val unit = size.minDimension / 108f
        scale(unit, unit, Offset.Zero) { pip(mood, if (still) .25f else beat.value, droop) }
    }
}

/** Draws in the icon's 108 by 108 space. [t] runs from 0 to 1 once per beat. */
private fun DrawScope.pip(mood: PipMood, t: Float, droop: Float) {
    val wave = sin(t * 2 * PI).toFloat()
    val light = when (mood) { PipMood.TROUBLE -> Amber; PipMood.OFFLINE, PipMood.SLEEPING, PipMood.PAUSED -> Cyan.copy(alpha = .45f); else -> Cyan }
    helmet(20f, 12f, 68f, 88f, 34f, Helmet)
    helmet(25f, 20f, 58f, 68f, 27f, Visor)
    face(mood, t, wave, light)
    translate(top = droop * 4f) {
        rotate(if (mood == PipMood.THINKING) t * 360f else 0f, Offset(54f, 24f)) {
            scale(1f + when (mood) { PipMood.LISTENING -> .07f * wave; PipMood.WAKE -> .2f * wave; PipMood.HAPPY -> .2f; else -> -.15f * droop }, pivot = Offset(54f, 24f)) { star(light) }
        }
    }
}

private fun DrawScope.helmet(left: Float, top: Float, width: Float, height: Float, radius: Float, color: Color) =
    drawRoundRect(color, Offset(left, top), Size(width, height), androidx.compose.ui.geometry.CornerRadius(radius, radius))

private fun DrawScope.star(color: Color) = drawPath(Path().apply {
    moveTo(54f, 7f); lineTo(58f, 20f); lineTo(71f, 24f); lineTo(58f, 28f); lineTo(54f, 41f); lineTo(50f, 28f); lineTo(37f, 24f); lineTo(50f, 20f); close()
}, color)

private fun DrawScope.face(mood: PipMood, t: Float, wave: Float, color: Color) {
    val line = Stroke(4f, cap = StrokeCap.Round)
    fun eyes(draw: (Float) -> Unit) { draw(43f); draw(65f) }
    fun arc(x: Float, y: Float, w: Float, h: Float, from: Float, sweep: Float) = drawArc(color, from, sweep, false, Offset(x - w / 2, y), Size(w, h), style = line)
    when (mood) {
        PipMood.SLEEPING, PipMood.PAUSED, PipMood.OFFLINE -> eyes { drawLine(color, Offset(it - 6, 55f), Offset(it + 6, 55f), 4f, StrokeCap.Round) }
        PipMood.TROUBLE -> { drawLine(color, Offset(37f, 55f), Offset(49f, 50f), 4f, StrokeCap.Round); drawLine(color, Offset(71f, 55f), Offset(59f, 50f), 4f, StrokeCap.Round) }
        PipMood.WAKE -> eyes { drawCircle(color, 6f, Offset(it, 53f)) }
        PipMood.THINKING -> eyes { drawCircle(color, 4f, Offset(it + 3f * wave, 50f)) }
        // A short blink once a beat.
        PipMood.LISTENING, PipMood.SPEAKING -> if (t > .94f) eyes { drawLine(color, Offset(it - 6, 54f), Offset(it + 6, 54f), 4f, StrokeCap.Round) } else eyes { arc(it, 49f, 14f, 12f, 200f, 140f) }
        PipMood.HAPPY -> eyes { arc(it, 48f, 15f, 15f, 190f, 160f) }
    }
    when (mood) {
        PipMood.SPEAKING -> { val h = 4f + 8f * kotlin.math.abs(wave); drawOval(color, Offset(48f, 72f - h / 2), Size(12f, h)) }
        PipMood.HAPPY -> arc(54f, 62f, 20f, 14f, 20f, 140f)
        PipMood.TROUBLE -> arc(54f, 70f, 14f, 10f, 200f, 140f)
        PipMood.WAKE -> drawCircle(color, 3.5f, Offset(54f, 71f))
        PipMood.THINKING -> repeat(3) { i -> drawCircle(color.copy(alpha = if ((t * 3).toInt() == i) 1f else .35f), 2.5f, Offset(46f + 8 * i, 71f)) }
        PipMood.OFFLINE -> drawLine(color, Offset(49f, 71f), Offset(59f, 71f), 3f, StrokeCap.Round)
        else -> Unit
    }
}
