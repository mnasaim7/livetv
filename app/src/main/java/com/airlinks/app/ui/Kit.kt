@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
package com.airlinks.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.airlinks.app.R

/* ---------- colours ---------- */
class Pal(val bg: Color, val card: Color, val sink: Color, val line: Color, val ink: Color, val mut: Color, val brand: Color, val btx: Color, val soft: Color,
          val ok: Color, val okb: Color, val warn: Color, val wb: Color, val bad: Color, val bb: Color, val hero: Brush, val dark: Boolean)
private fun c(h: Long) = Color(0xFF000000 or h)
val LightPal = Pal(c(0xEDF2FA), c(0xFFFFFF), c(0xE3EAF5), c(0xD9E1EE), c(0x0D1930), c(0x50607B), c(0x1557E0), c(0x1149C4), c(0xDFEAFF), c(0x0A7547), c(0xD6F4E4), c(0x8A4B00), c(0xFFEACA), c(0xB91C34), c(0xFFE0E4),
    Brush.linearGradient(listOf(c(0x2F78FF), c(0x1557E0), c(0x0C3DAE))), false)
val DarkPal = Pal(c(0x080E1A), c(0x131D30), c(0x1B2840), c(0x26344E), c(0xEEF3FC), c(0xA6B4CE), c(0x2B6CFF), c(0x92BBFF), c(0x1A3363), c(0x66E3A7), c(0x103A2B), c(0xFFCA78), c(0x3E2B0C), c(0xFF99A7), c(0x471A26),
    Brush.linearGradient(listOf(c(0x2B6CFF), c(0x1648B8), c(0x0D2E7E))), true)
val LocalPal = staticCompositionLocalOf { LightPal }
val pal: Pal @Composable @ReadOnlyComposable get() = LocalPal.current
val GreenBrush = Brush.verticalGradient(listOf(c(0x12925A), c(0x087043)))
val RedBrush = Brush.verticalGradient(listOf(c(0xD93850), c(0xB01E36)))

val Manrope = FontFamily(Font(R.font.manrope_500, FontWeight.Medium), Font(R.font.manrope_600, FontWeight.SemiBold), Font(R.font.manrope_700, FontWeight.Bold), Font(R.font.manrope_800, FontWeight.ExtraBold))

@Composable fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val p = if (dark) DarkPal else LightPal
    val cs = if (dark) darkColorScheme(primary = p.brand, onPrimary = Color.White, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink, surfaceContainerLow = p.card, surfaceContainerHigh = p.card, surfaceContainerHighest = p.sink, surfaceVariant = p.sink, onSurfaceVariant = p.mut, outline = p.line, error = p.bad)
    else lightColorScheme(primary = p.brand, onPrimary = Color.White, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink, surfaceContainerLow = p.card, surfaceContainerHigh = p.card, surfaceContainerHighest = p.sink, surfaceVariant = p.sink, onSurfaceVariant = p.mut, outline = p.line, error = p.bad)
    CompositionLocalProvider(LocalPal provides p) {
        MaterialTheme(colorScheme = cs) {
            CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp, color = p.ink, fontFeatureSettings = "tnum"), LocalContentColor provides p.ink, content = content)
        }
    }
}

/* ---------- text ---------- */
@Composable fun T(s: String, m: Modifier = Modifier, size: Int = 15, w: Int = 500, color: Color = Color.Unspecified, max: Int = Int.MAX_VALUE, align: TextAlign? = null, tight: Boolean = size >= 20) =
    Text(s, m, color = color.takeOrElse { LocalContentColor.current }, fontSize = size.sp, fontWeight = FontWeight(w), lineHeight = (size * if (tight) 1.2f else 1.4f).sp, letterSpacing = if (size >= 20) (-0.025).em else 0.em, maxLines = max, overflow = TextOverflow.Ellipsis, textAlign = align)
/** One line that gets smaller instead of being cut */
@Composable fun Fit(s: String, size: Int, w: Int, color: Color, m: Modifier = Modifier, min: Float = 9f) {
    val d = LocalDensity.current; val wd = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    var k by remember(s, d.fontScale, wd) { mutableFloatStateOf(size.toFloat()) }
    Text(s, m.padding(horizontal = 3.dp), color, k.sp, fontWeight = FontWeight(w), lineHeight = (k * 1.35f).sp, maxLines = 1, softWrap = false, onTextLayout = { if (it.hasVisualOverflow && k * d.fontScale > min) k -= .5f })
}
/** Height of the bottom menu, so that lists can scroll behind it and still end above it */
val LocalBottom = compositionLocalOf { 0.dp }
@Composable fun endPad(): Dp = LocalBottom.current + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
@Composable fun Sub(s: String, m: Modifier = Modifier, max: Int = Int.MAX_VALUE, color: Color = pal.mut, align: TextAlign? = null) = T(s, m, 13, 500, color, max, align)
@Composable fun H2(s: String, m: Modifier = Modifier) = T(s, m.padding(start = 2.dp, top = 6.dp).semantics { heading() }, 17, 800)

/* ---------- icons (same drawings as the panel) ---------- */
private fun ci(x: Double, y: Double, r: Double) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"
private fun rr(x: Double, y: Double, w: Double, h: Double, r: Double) = "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"
private val PATHS = mapOf(
    "home" to "M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-5v-6h-4v6H5a1 1 0 0 1-1-1z",
    "users" to ci(9.0, 8.0, 4.0) + "M2 21c0-4 3-6 7-6s7 2 7 6M17 4a4 4 0 0 1 0 8M22 21c0-3-2-5-4-5.5",
    "user" to ci(12.0, 8.0, 4.0) + "M4 21a8 8 0 0 1 16 0",
    "cash" to rr(2.0, 6.0, 20.0, 12.0, 3.0) + ci(12.0, 12.0, 2.5),
    "onu" to rr(3.0, 13.0, 18.0, 7.0, 2.0) + "M7 16.5h.01M11 16.5h.01M8.5 9.5a5 5 0 0 1 7 0M5.5 6.5a9 9 0 0 1 13 0",
    "router" to rr(3.0, 4.0, 18.0, 7.0, 2.0) + rr(3.0, 13.0, 18.0, 7.0, 2.0) + "M7 7.5h.01M7 16.5h.01",
    "more" to "M4 7h16M4 12h16M4 17h16",
    "bell" to "M18 8.5a6 6 0 0 0-12 0c0 6.5-2.5 8-2.5 8h17s-2.5-1.500-2.5-8M10 20.5a2.3 2.3 0 0 0 4 0",
    "clock" to ci(12.0, 12.0, 9.0) + "M12 7v5l3 2",
    "plus" to ci(9.0, 8.0, 4.0) + "M2 21a7 7 0 0 1 14 0M19 8v6M16 11h6",
    "add" to "M12 5v14M5 12h14",
    "renew" to "M21 12a9 9 0 1 1-2.64-6.36M21 4v5h-5",
    "undo" to "M3 12a9 9 0 1 0 2.64-6.36M3 4v5h5",
    "bill" to "M6 3h12v18l-3-2-3 2-3-2-3 2zM9.5 8h5M9.5 12h5",
    "next" to "M9 5l7 7-7 7", "back" to "M15 5l-7 7 7 7", "down" to "M12 5v14M6 13l6 6 6-6", "up" to "M12 19V5M6 11l6-6 6 6", "x" to "M6 6l12 12M18 6L6 18", "drop" to "M6 9l6 6 6-6",
    "search" to ci(11.0, 11.0, 7.0) + "M21 21l-4.3-4.3",
    "finger" to "M6 11a6 6 0 0 1 12 0v2c0 2 .3 3.5.8 5M9 20c-.7-2-1-4-1-6.5V11a4 4 0 0 1 8 0v2.5c0 2.5.4 4.5 1 6M12 11v3c0 2.5.4 4.8 1.2 7M4.5 16c.3 1 .4 1.5.8 2.5",
    "phone" to "M5 3h4l2 5-2.5 1.5a12 12 0 0 0 6 6L16 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 5a2 2 0 0 1 2-2z",
    "chat" to "M4 20l1.3-4A8.5 8.5 0 1 1 8.5 19z", "dots" to "M12 5h.01M12 12h.01M12 19h.01",
    "print" to "M6 9V3h12v6M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2M6 14h12v7H6z",
    "check" to "M5 12.5l4.5 4.5L19 7", "del" to "M9 5h11a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H9l-6-7zM12 9.5l5 5M17 9.5l-5 5",
    "eye" to "M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z" + ci(12.0, 12.0, 3.0), "eyeoff" to "M3 3l18 18M10 5.2A9.7 9.7 0 0 1 12 5c6 0 10 7 10 7a17 17 0 0 1-3 3.6M6.200 6.500A17 17 0 0 0 2 12s4 7 10 7a9.500 9.500 0 0 0 4.500-1.200M10 10a3 3 0 0 0 4 4",
    "edit" to "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z", "note" to "M4 4h16v12H9l-5 4z", "off" to ci(12.0, 12.0, 9.0) + "M5.6 5.6l12.8 12.8",
    "gear" to "M4 7h10M18 7h2M4 17h2M10 17h10" + ci(16.0, 7.0, 2.0) + ci(8.0, 17.0, 2.0), "out" to "M15 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4M10 16l-4-4 4-4M6 12h10",
    "globe" to ci(12.0, 12.0, 9.0) + "M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18", "lock" to rr(4.0, 11.0, 16.0, 10.0, 2.0) + "M8 11V7a4 4 0 0 1 8 0v4", "share" to "M12 15V3M7.5 7.500L12 3l4.500 4.500M5 12v8h14v-8", "alert" to "M12 9v4M12 17h.01M10.3 3.9L1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z",
    "date" to rr(3.0, 5.0, 18.0, 16.0, 2.0) + "M3 10h18M8 3v4M16 3v4",
    "moon" to "M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z", "msg" to rr(3.0, 5.0, 18.0, 14.0, 2.0) + "M3 7l9 7 9-7", "pin" to "M12 21s-7-6.2-7-12a7 7 0 0 1 14 0c0 5.8-7 12-7 12z" + ci(12.0, 9.0, 2.5),
)
private val cache = HashMap<String, ImageVector>()
fun ico(n: String): ImageVector = cache.getOrPut(n) {
    ImageVector.Builder(n, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(PATHS[n] ?: PATHS["dots"]!!), stroke = SolidColor(Color.Black), strokeLineWidth = if (n == "dots") 3.2f else 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
}
@Composable fun Ic(n: String, m: Modifier = Modifier, size: Dp = 22.dp, tint: Color = LocalContentColor.current, desc: String? = null) = Icon(ico(n), desc, m.size(size), tint)

/* ---------- surfaces ---------- */
@Composable fun Modifier.lift(shape: Shape, e: Dp = 5.dp): Modifier = if (pal.dark) this else shadow(e, shape, ambientColor = Color(0x5512264E), spotColor = Color(0x5512264E))
@Composable fun Card(m: Modifier = Modifier, r: Dp = 24.dp, color: Color = pal.card, onClick: (() -> Unit)? = null, pad: PaddingValues = PaddingValues(0.dp), content: @Composable ColumnScope.() -> Unit) {
    val s = RoundedCornerShape(r)
    Column(m.fillMaxWidth().lift(s).clip(s).background(color).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(pad), content = content)
}
@Composable fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))

/** tone: 0 blue, 1 green, 2 amber, 3 red, 4 plain */
@Composable fun toneBg(t: Int) = when (t) { 1 -> pal.okb; 2 -> pal.wb; 3 -> pal.bb; 4 -> pal.sink; else -> pal.soft }
@Composable fun toneFg(t: Int) = when (t) { 1 -> pal.ok; 2 -> pal.warn; 3 -> pal.bad; 4 -> pal.mut; else -> pal.btx }
@Composable fun Tag(s: String, tone: Int, m: Modifier = Modifier, icon: String? = null) = Row(m.clip(CircleShape).background(toneBg(tone)).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    if (icon != null) Ic(icon, size = 15.dp, tint = toneFg(tone)); T(s, size = 13, w = 700, color = toneFg(tone), max = 1)
}
@Composable fun Badge(text: String = "", icon: String = "", tone: Int = 0, size: Dp = 44.dp, dot: Boolean? = null) = Box(Modifier.size(size)) {
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(size * .34f)).background(toneBg(tone)), Alignment.Center) { if (icon.isNotEmpty()) Ic(icon, tint = toneFg(tone), size = size * .5f) else Text(text, color = toneFg(tone), fontWeight = FontWeight.ExtraBold, fontSize = with(LocalDensity.current) { (size * .33f).toSp() }) }
    if (dot != null) Box(Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp).size(15.dp).clip(CircleShape).background(pal.card).padding(3.dp).clip(CircleShape).background(if (dot) Color(0xFF16A34A) else Color(0xFF8895AD)))
}
private val LocalDensity get() = androidx.compose.ui.platform.LocalDensity

@Composable fun Item(title: String, sub: String = "", icon: String = "", text: String = "", tone: Int = 0, dot: Boolean? = null, onClick: (() -> Unit)? = null, subMax: Int = 2, titleColor: Color = Color.Unspecified, arrow: Boolean = false, end: (@Composable ColumnScope.() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 11.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        if (icon.isNotEmpty() || text.isNotEmpty()) Badge(text, icon, tone, dot = dot)
        Column(Modifier.weight(1f)) { T(title, w = 700, max = 2, color = titleColor); if (sub.isNotEmpty()) Sub(sub, max = subMax) }
        if (end != null) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp), content = end)
        if (arrow) Ic("next", tint = pal.mut, size = 20.dp)
    }
}

/* ---------- controls ---------- */
@Composable fun Btn(s: String, m: Modifier = Modifier, icon: String? = null, tone: Int = 0, busy: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val sh = RoundedCornerShape(18.dp); val solid = tone in listOf(0, 1, 3)
    val br = when (tone) { 1 -> GreenBrush; 3 -> RedBrush; 0 -> pal.hero; else -> SolidColor(pal.card) }
    val fg = if (solid) Color.White else pal.ink
    Row(m.fillMaxWidth().alpha(if (enabled || busy) 1f else .5f).lift(sh, 4.dp).clip(sh).background(br).clickable(enabled && !busy, role = Role.Button, onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), fg, 2.5.dp) else if (icon != null) Ic(icon, tint = fg)
        T(s, size = 16, w = 800, color = fg, max = 2, align = TextAlign.Center)
    }
}
@Composable fun IcoBtn(n: String, desc: String, m: Modifier = Modifier, dot: Boolean = false, hero: Boolean = false, size: Dp = 46.dp, onClick: () -> Unit) {
    val s = RoundedCornerShape(size * .35f)
    Box(m.size(size)) {
        Box(Modifier.fillMaxSize().lift(s).clip(s).then(if (hero) Modifier.background(pal.hero) else Modifier.background(pal.card)).clickable(role = Role.Button, onClickLabel = desc, onClick = onClick).semantics { contentDescription = desc }, Alignment.Center) { Ic(n, tint = if (hero) Color.White else pal.ink) }
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(11.dp).clip(CircleShape).background(pal.card).padding(2.dp).clip(CircleShape).background(Color(0xFFE11D48)))
    }
}
@Composable fun Seg(opts: List<Pair<String, String>>, sel: String, m: Modifier = Modifier, on: (String) -> Unit) = Row(m.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(pal.sink).padding(4.dp), Arrangement.spacedBy(4.dp)) {
    opts.forEach { (k, t) ->
        val a = k == sel; val s = RoundedCornerShape(14.dp)
        Box(Modifier.weight(1f).then(if (a) Modifier.lift(s, 3.dp) else Modifier).clip(s).background(if (a) pal.card else Color.Transparent).clickable(role = Role.Tab) { on(k) }.heightIn(min = 44.dp).padding(horizontal = 4.dp, vertical = 8.dp), Alignment.Center) { Fit(t, 14, 700, if (a) pal.btx else pal.mut) }
    }
}
@Composable fun Chip(s: String, on: Boolean, onClick: () -> Unit) = Box(Modifier.clip(CircleShape).background(if (on) pal.ink else pal.card).clickable(role = Role.Tab, onClick = onClick).heightIn(min = 42.dp).padding(horizontal = 16.dp), Alignment.Center) { T(s, size = 14, w = 700, color = if (on) pal.bg else pal.ink, max = 1) }

@Composable fun Toggle(title: String, sub: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().clickable(enabled, role = Role.Switch) { onChange(!on) }.heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { T(title, w = 700); if (sub.isNotEmpty()) Sub(sub) }
    Switch(on, null, enabled = enabled, colors = SwitchDefaults.colors(checkedTrackColor = pal.brand, checkedThumbColor = Color.White, uncheckedTrackColor = pal.sink, uncheckedThumbColor = pal.mut, uncheckedBorderColor = pal.line))
}
@Composable fun Field(label: String, v: String, m: Modifier = Modifier, hint: String = "", note: String = "", kb: KeyboardType = KeyboardType.Text, last: Boolean = false, vt: VisualTransformation = VisualTransformation.None, lines: Int = 1, prefix: String = "", trail: (@Composable () -> Unit)? = null, bad: Boolean = false, onDone: () -> Unit = {}, lead: String = "", on: (String) -> Unit) = Column(m.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
    T(label, size = 14, w = 700)
    val st = LocalTextStyle.current.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = pal.ink)
    OutlinedTextField(v, on, Modifier.fillMaxWidth().semantics { contentDescription = label }, textStyle = st, singleLine = lines == 1, minLines = lines, isError = bad, visualTransformation = vt, placeholder = if (hint.isEmpty()) null else { { T(hint, size = 15, color = pal.mut, max = 1) } }, prefix = if (prefix.isEmpty()) null else { { T(prefix, size = 16, w = 600, color = pal.mut) } }, trailingIcon = trail, leadingIcon = if (lead.isEmpty()) null else { { Ic(lead, tint = pal.btx) } },
        keyboardOptions = KeyboardOptions(keyboardType = kb, imeAction = if (last) ImeAction.Done else ImeAction.Next, autoCorrectEnabled = kb == KeyboardType.Text), keyboardActions = KeyboardActions(onDone = { onDone(); defaultKeyboardAction(ImeAction.Done) }), shape = RoundedCornerShape(17.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = pal.card, unfocusedContainerColor = pal.card, errorContainerColor = pal.card, unfocusedBorderColor = pal.line, focusedBorderColor = pal.brand, cursorColor = pal.brand))
    if (note.isNotEmpty()) Sub(note)
}
/** A field that opens a list */
@Composable fun <X> Pick(label: String, shown: String, opts: List<X>, name: (X) -> String, m: Modifier = Modifier, on: (X) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(m.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        T(label, size = 14, w = 700); val s = RoundedCornerShape(17.dp)
        Row(Modifier.fillMaxWidth().clip(s).background(pal.card).border(1.dp, pal.line, s).clickable(role = Role.DropdownList) { open = true }.heightIn(min = 56.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { T(shown, Modifier.weight(1f), 16, 600, max = 1); Ic("drop", tint = pal.mut, size = 20.dp) }
    }
    if (open) Sheet(label, { open = false }) { Card { opts.forEachIndexed { i, o -> if (i > 0) Line(); Row(Modifier.fillMaxWidth().clickable { open = false; on(o) }.heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { T(name(o), Modifier.weight(1f), 16, 600); if (name(o) == shown) Ic("check", tint = pal.brand) } } } }
}

/* ---------- page parts ---------- */
@Composable fun Bar(title: String, sub: String = "", onBack: (() -> Unit)? = null, end: @Composable RowScope.() -> Unit = {}) = Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    if (onBack != null) IcoBtn("back", "Back", onClick = onBack)
    Column(Modifier.weight(1f)) {
        if (onBack == null && sub.isNotEmpty()) Sub(sub, max = 1)
        T(title, Modifier.semantics { heading() }, if (onBack == null) 25 else 21, 800, max = 1)
        if (onBack != null && sub.isNotEmpty()) Sub(sub, max = 1)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = end)
}
/** Scrolling page, centred and limited in width on tablets */
@Composable fun Page(bottom: (@Composable ColumnScope.() -> Unit)? = null, wide: Dp = 640.dp, pull: (() -> Unit)? = null, busy: Boolean = false, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    val body: @Composable () -> Unit = { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = wide).fillMaxWidth().padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 26.dp + if (bottom == null) endPad() else 0.dp), Arrangement.spacedBy(14.dp), content = content) } }
    if (pull != null) Pull(busy, pull, Modifier.weight(1f)) { body() } else Box(Modifier.weight(1f)) { body() }
    if (bottom != null) Column(Modifier.fillMaxWidth().background(pal.bg).padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = wide - 40.dp), content = bottom) }
}
@Composable fun Pull(busy: Boolean, on: () -> Unit, m: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val st = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(busy, on, m, st, indicator = { androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(st, busy, Modifier.align(Alignment.TopCenter), containerColor = pal.card, color = pal.brand) }, content = content)
}
@Composable fun Sheet(title: String, onClose: () -> Unit, sub: String = "", content: @Composable ColumnScope.() -> Unit) = ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(true), containerColor = pal.bg, contentColor = pal.ink, shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), dragHandle = { Box(Modifier.padding(top = 12.dp, bottom = 6.dp).size(42.dp, 5.dp).clip(CircleShape).background(pal.line)) }) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 22.dp), Arrangement.spacedBy(14.dp)) {
        Column { T(title, Modifier.semantics { heading() }, 21, 800); if (sub.isNotEmpty()) Sub(sub) }
        content()
    }
}
@Composable fun Notice(s: String, tone: Int, icon: String = "alert", action: String = "", on: () -> Unit = {}) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(toneBg(tone)).then(if (action.isNotEmpty()) Modifier.clickable(onClick = on) else Modifier).padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Ic(icon, tint = toneFg(tone)); T(s, Modifier.weight(1f), 14, 600, toneFg(tone)); if (action.isNotEmpty()) T(action, size = 14, w = 800, color = toneFg(tone))
}
@Composable fun Err(s: String) { if (s.isNotEmpty()) Notice(s, 3) }
@Composable fun Empty(t: String, s: String) = Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) { T(t, size = 16, w = 800, align = TextAlign.Center); Sub(s, align = TextAlign.Center) }
/** Two columns, or one when the text is set very large */
@Composable fun Facts(l: List<Pair<String, String>>) = FlowRow(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.4f) 1 else 2, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    l.forEach { (k, v) -> Column(Modifier.weight(1f).padding(vertical = 9.dp)) { Sub(k); T(v.ifEmpty { "—" }, w = 700) } }
    if (l.size % 2 == 1 && LocalDensity.current.fontScale <= 1.4f) Spacer(Modifier.weight(1f))
}
/** The Wi-Fi signal loading sign */
@Composable fun Wifi(text: String = "", tint: Color = pal.brand, size: Dp = 74.dp) {
    val t = rememberInfiniteTransition(label = "w"); val v by t.animateFloat(0f, 4f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "v")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width; val c = Offset(w / 2, w * .8f)
            drawCircle(tint, w * .065f, c)
            for (i in 1..3) { val r = w * (.08f + i * .155f); drawArc(tint.copy(alpha = if (v >= i) 1f else .2f), -135f, 90f, false, Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(w * .085f, cap = StrokeCap.Round)) }
        }
        if (text.isNotEmpty()) Sub(text, align = TextAlign.Center)
    }
}
@Composable fun Loading(text: String = "Loading") = Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { Wifi(text) }
