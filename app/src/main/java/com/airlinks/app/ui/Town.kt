package com.airlinks.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.airlinks.app.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

val Night = Color(0xFF0A2467)
private val Far = Color(0xFF1746AE); private val Mid = Color(0xFF0D3389); private val Near = Color(0xFF082463)
private val Lamp = Color(0xFFFFC861); private val Pane = Color(0xFFBBD5FF); private val Steel = Color(0xFFDCE9FF)

/** Our town in the evening with the network tower. [px] is where the tower stands, [base] the ground line, both as a part of the size; stars stay out of [clear]. */
@Composable fun Town(m: Modifier, base: Float, big: Float, px: Float = .5f, clear: ClosedFloatingPointRange<Float> = 0f..0f) = Box(m.clipToBounds()) {
    val top = { h: Float -> h * base - 182 * big }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) { scale(density, Offset.Zero) { town(size.width / density, size.height / density, size.height / density * base, big, px, clear) } }
    val t = rememberInfiniteTransition(label = "s"); val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "v")
    Canvas(Modifier.fillMaxSize()) { scale(density, Offset.Zero) {
        val k = (big / .86f).coerceIn(.6f, 1.2f).let { if (size.height / density < 700 && base > .8f) min(it, .85f) else it }; val c = Offset(size.width / density * px, top(size.height / density) - 22 * k)
        for (i in 0..2) { val r = (16 + 13 * i) * k; val x = ((v - i * .13f + 1f) % 1f); val a = .35f + .65f * (1f - min(1f, kotlin.math.abs(x - .35f) / .35f))
            for (s in listOf(-48f, 132f)) drawArc(Color.White.copy(alpha = a), s, 96f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(3.6f * k, cap = StrokeCap.Round)) }
        drawCircle(Lamp, 4.6f * k, c)
    } }
}

private fun DrawScope.town(w: Float, h: Float, base: Float, big: Float, px: Float, clear: ClosedFloatingPointRange<Float>) {
    val r = Random(11); fun u(a: Float, b: Float) = a + (b - a) * r.nextFloat()
    drawRect(Brush.verticalGradient(0f to Night, .55f to Color(0xFF1650CF), 1f to Color(0xFF5E9BFF), endY = h), size = Size(w, h))
    repeat((22 * (w * h) / (390 * 360)).toInt().coerceAtMost(110)) { val x = u(6f, w - 6); val y = u(8f, h * .55f); val a = u(.25f, .7f); val s = u(.8f, 1.4f); if (y / h !in clear) drawCircle(Color.White.copy(alpha = a), s, Offset(x, y)) }
    fun box(x: Float, y: Float, bw: Float, bh: Float, c: Color, rad: Float = 0f) = drawRoundRect(c, Offset(x, y), Size(bw, bh), CornerRadius(rad))
    fun row(y: Float, lo: Float, hi: Float, c: Color, lamp: Color, lit: Float, tank: Boolean) {
        var x = -12f
        while (x < w) {
            val bw = u(38f, 66f) * big; val t = y - u(lo, hi) * big
            box(x, t, bw + .6f, h - t + 2, c); box(x - 1.5f, t - 3, bw + 3, 4f, c)
            if (tank && r.nextFloat() < .55f && bw > 32) { val q = x + u(6f, bw - 22); box(q, t - 15, 15f, 11f, c, 3f); box(q + 2, t - 6, 2f, 5f, c); box(q + 11, t - 6, 2f, 5f, c) }      // water tank
            var k = t + 11
            while (k < y - 6) { var q = x + 8; while (q < x + bw - 10) { if (r.nextFloat() < lit) box(q, k, 6.5f, 8.5f, if (r.nextFloat() < .75f) lamp else Pane, 1.2f); q += 13.5f }; k += 17 }
            x += bw
        }
    }
    row(base - 16, 38f, 74f, Far, Color(0xFF8FB6FF), .28f, false)
    val tx = w * px; val top = base - 182 * big; val end = base + 8; val n = 9; val k = (big / .86f).coerceIn(.6f, 1.2f).let { if (h < 700 && base / h > .8f) min(it, .85f) else it }
    val L = List(n + 1) { i -> val a = i / n.toFloat(); (3 + (25 * big - 3) * a.pow(1.25f)) to (top + (end - top) * a) }
    for (sg in listOf(-1f, 1f)) listOf(70f to 8f, 130f to 8f, 205f to 4f).forEach { (dx, dy) ->      // cables to the houses
        val ex = tx + sg * dx * big; val ey = base + dy * big
        drawPath(Path().apply { moveTo(tx, top + 52 * k); quadraticTo((tx + ex) / 2, ey - 30 * big, ex, ey) }, Color(0xFFA9CBFF).copy(alpha = .8f), style = Stroke(1.2f))
    }
    for (i in 0 until n) { val (a, y) = L[i]; val (b, z) = L[i + 1]
        for (s in listOf(-1f, 1f)) { drawLine(Steel, Offset(tx + s * a, y), Offset(tx + s * b, z), 2.4f * k, StrokeCap.Round); drawLine(Steel.copy(alpha = .75f), Offset(tx + s * a, y), Offset(tx - s * b, z), 1.1f * k) } }
    drawLine(Steel, Offset(tx, top), Offset(tx, top - 20 * k), 2.4f * k, StrokeCap.Round)
    for (y in listOf(14f, 34f)) for (s in listOf(-1f, 1f)) box(tx + s * 11 * k - 3 * k, top + y * k, 6 * k, 15 * k, Color.White, 2f)
    row(base + 14, 34f, 66f, Mid, Lamp, .5f, true)
    val rest = h - base
    if (rest > 100) row(h + 4, (rest - 54) / big, (rest - 26) / big, Near, Color(0xFFFFD98F), .42f, true) else row(base + 52, 26f, 50f, Near, Color(0xFFFFD98F), .42f, true)
}

/** First screen after the app opens: the town, our name and what is being loaded */
@Composable fun Opening(text: String, m: Modifier = Modifier) = BoxWithConstraints(m.fillMaxSize().background(Night)) {
    val w = maxWidth.value; val h = maxHeight.value; val wide = w > h * 1.15f
    val big = if (wide) (h / 844 * 2f).coerceIn(.7f, 1.9f) else min(h / 844, w / 300).coerceIn(.45f, 1.7f) * if (h < 480) 1.05f else if (h < 700) 1.22f else 1.45f; val lw = (if (wide) w * .38f else if (h < 480) w * .56f else w * .7f).coerceAtMost(420f)
    Town(Modifier.fillMaxSize(), .848f, big, if (wide) .76f else .5f, if (wide) .2f..(.6f) else .14f..(.42f))
    Column(Modifier.width(if (wide) (w * .56f).dp else maxWidth).padding(top = (h * if (wide) .22f else if (h < 700) .13f else .166f).dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.logo), "Airlink Network", Modifier.width(lw.dp))
        if (text.isNotEmpty()) {
            Spacer(Modifier.height((h * .066f).coerceIn(18f, 70f).dp))
            val t = rememberInfiniteTransition(label = "l"); val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing)), label = "v")
            Canvas(Modifier.size(148.dp, 4.dp).clip(CircleShape)) { drawRect(Color.White.copy(alpha = .25f)); val b = size.width * .62f; drawRoundRect(Color.White, Offset(-b + (size.width + b) * v, 0f), Size(b, size.height), CornerRadius(size.height)) }
            Spacer(Modifier.height(14.dp)); T(text, size = 14, w = 600, color = Color(0xFFE4EEFF))
        }
    }
}

/** The picture at the top of the login screen: name on the left, tower on the right */
@Composable fun LoginTop(h: Float) = BoxWithConstraints(Modifier.fillMaxWidth().height(h.dp).background(Night)) {
    val w = maxWidth.value; val wide = w > h * 2.2f; val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value; val lw = min(w * .53f, 330f) * max(.7f, min(1f, h / 260))
    Town(Modifier.fillMaxSize(), .754f, h / 350 * .86f, if (wide) .74f else .8f, .1f..(.38f))
    Image(painterResource(R.drawable.logo), "Airlink Network", Modifier.padding(start = (if (wide) w * .12f else w * .065f).dp, top = max(bar + 12, h * .177f).dp).width(lw.dp))
}
