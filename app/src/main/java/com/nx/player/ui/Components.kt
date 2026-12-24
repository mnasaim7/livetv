package com.nx.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Glass card. TV remote se focus hone par gradient border aur thora bara.
 */
@Composable
fun FocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    color: Color = Glass,
    selected: Boolean = false,
    zoom: Boolean = true,
    outlined: Boolean = color != Color.Transparent,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderMod = when {
        focused -> Modifier.border(2.dp, AccentBrush, shape)
        selected -> Modifier.border(1.dp, Accent, shape)
        outlined -> Modifier.border(1.dp, GlassBorder, shape)
        else -> Modifier
    }
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) Accent.copy(alpha = 0.20f) else if (focused && color == Color.Transparent) GlassStrong else color,
        contentColor = Color.White,
        interactionSource = interaction,
        modifier = modifier.scale(if (focused && zoom) 1.05f else 1f).clip(shape).then(borderMod),
    ) {
        Box(content = content)
    }
}

/** Static glass panel (no click). */
@Composable
fun GlassBox(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(20.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(shape).background(Glass).border(1.dp, GlassBorder, shape),
        content = content,
    )
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, size: Dp = 44.dp, tint: Color = Color.White, onClick: () -> Unit) {
    FocusCard(onClick = onClick, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(size)) {
        Icon(icon, desc, tint = tint, modifier = Modifier.align(Alignment.Center).size(size * 0.52f))
    }
}

/** Gol glass icon button (header ke liye). */
@Composable
fun GlassIcon(icon: ImageVector, desc: String, size: Dp = 42.dp, onClick: () -> Unit) {
    FocusCard(onClick = onClick, shape = CircleShape, color = Glass, modifier = Modifier.size(size)) {
        Icon(icon, desc, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(size * 0.5f))
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) GlassIcon(NxIcons.Back, "Back", onClick = onBack) else Spacer(Modifier.width(4.dp))
        Text(
            title, Modifier.weight(1f).padding(horizontal = 12.dp),
            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun Loading(text: String = "Loading...") {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Accent, strokeWidth = 3.dp)
        Spacer(Modifier.height(14.dp))
        Text(text, color = TextDim, textAlign = TextAlign.Center)
    }
}

@Composable
fun Message(text: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, color = TextDim, textAlign = TextAlign.Center)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            RedButton(actionText, onClick = onAction)
        }
    }
}

/** Gradient button (outlined = glass). */
@Composable
fun RedButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, outlined: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    FocusCard(
        onClick = onClick, modifier = modifier.height(48.dp), shape = shape,
        color = if (outlined) Glass else Color.Transparent, outlined = outlined, zoom = false,
    ) {
        if (!outlined) Box(Modifier.matchParentSize().background(AccentBrush))
        Row(Modifier.align(Alignment.Center).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** Poora gol (pill) chhota button, jaise "See all" / "Shuffle". */
@Composable
fun PillButton(text: String, leading: ImageVector? = null, trailing: ImageVector? = null, onClick: () -> Unit) {
    FocusCard(onClick = onClick, shape = CircleShape, zoom = false, modifier = Modifier.height(34.dp)) {
        Row(
            Modifier.align(Alignment.Center).padding(start = if (leading != null) 10.dp else 14.dp, end = if (trailing != null) 8.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) { Icon(leading, null, tint = Color.White, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(5.dp)) }
            Text(text, fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Medium)
            if (trailing != null) Icon(trailing, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    FocusCard(onClick = onClick, shape = shape, color = if (selected) Color.Transparent else Glass, outlined = !selected, zoom = false) {
        if (selected) Box(Modifier.matchParentSize().background(AccentBrush))
        Text(
            text, Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            color = if (selected) Color.White else Color(0xFFD5DAE6), fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** Gradient wala chhota tag (e.g. "LIVE", rating). */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier, brush: Brush = AccentBrush) {
    Text(
        text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(brush).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** Logo / poster; na ho to naam ka pehla harf. */
@Composable
fun Poster(url: String, name: String, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop, corner: Dp = 12.dp) {
    Box(modifier.clip(RoundedCornerShape(corner)).background(GlassStrong), contentAlignment = Alignment.Center) {
        Text(
            name.trim().take(1).uppercase(), color = Accent, fontSize = 26.sp, fontWeight = FontWeight.Black,
        )
        if (url.isNotBlank()) {
            AsyncImage(model = url, contentDescription = name, contentScale = contentScale, modifier = Modifier.fillMaxSize())
        }
    }
}

/** NX logo mark (gradient square + play). */
@Composable
fun LogoMark(size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(AccentBrush),
        contentAlignment = Alignment.Center,
    ) { Icon(NxIcons.Play, null, tint = Color.White, modifier = Modifier.size(size * 0.66f)) }
}

@Composable
fun Logo(size: Int = 30) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LogoMark((size * 1.4).dp)
        Spacer(Modifier.width(10.dp))
        Text("NX", fontSize = size.sp, fontWeight = FontWeight.Black, color = Color.White)
        Text(" Player", fontSize = size.sp, fontWeight = FontWeight.Light, color = Color.White)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(2.dp)).background(AccentBrush))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun formatDate(epochSec: Long?): String {
    if (epochSec == null || epochSec <= 0) return "Unlimited"
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochSec * 1000))
}

fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

fun clockTime(epochSec: Long): String = SimpleDateFormat("hh:mm a", Locale.US).format(Date(epochSec * 1000))
