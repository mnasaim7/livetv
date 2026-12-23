package com.nx.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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

/** Card jo TV remote se focus hone par laal border aur thora bara dikhata hai. */
@Composable
fun FocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    color: Color = Panel,
    selected: Boolean = false,
    zoom: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) BrandRed.copy(alpha = 0.22f) else color,
        interactionSource = interaction,
        modifier = modifier
            .scale(if (focused && zoom) 1.04f else 1f)
            .border(
                width = if (focused) 2.dp else if (selected) 1.dp else 0.dp,
                color = if (focused) Color.White else if (selected) BrandRed else Color.Transparent,
                shape = shape,
            ),
    ) {
        Box(content = content)
    }
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, size: Dp = 44.dp, tint: Color = Color.White, onClick: () -> Unit) {
    FocusCard(onClick = onClick, shape = RoundedCornerShape(50), color = Color.Transparent, modifier = Modifier.size(size)) {
        Icon(icon, desc, tint = tint, modifier = Modifier.align(Alignment.Center).size(size * 0.55f))
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(DarkBg).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconBtn(NxIcons.Back, "Back", onClick = onBack) else Spacer(Modifier.width(8.dp))
        Text(
            title, Modifier.weight(1f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

@Composable
fun Loading(text: String = "Load ho raha hai...") {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = BrandRed)
        Spacer(Modifier.height(12.dp))
        Text(text, color = TextDim)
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

@Composable
fun RedButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, outlined: Boolean = false, onClick: () -> Unit) {
    FocusCard(
        onClick = onClick, modifier = modifier.height(46.dp), shape = RoundedCornerShape(8.dp),
        color = if (outlined) Panel2 else BrandRed, zoom = false,
    ) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Logo / poster; na ho to naam ka pehla harf. */
@Composable
fun Poster(url: String, name: String, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop) {
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Panel2), contentAlignment = Alignment.Center) {
        Text(
            name.trim().take(1).uppercase(), color = BrandRed, fontSize = 28.sp, fontWeight = FontWeight.Bold,
        )
        if (url.isNotBlank()) {
            AsyncImage(model = url, contentDescription = name, contentScale = contentScale, modifier = Modifier.fillMaxSize())
        }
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
