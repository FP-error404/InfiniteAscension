package com.infiniteascension.game.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infiniteascension.core.domain.hero.HeroStatus
import com.infiniteascension.game.interior.GameButton
import com.infiniteascension.game.world.Area
import com.infiniteascension.game.world.WorldAssets

internal val Gold = Color(0xFFF0C979)
internal val Health = Color(0xFFE0647A)
internal val Good = Color(0xFF8BD8BF)

/** A rectangle of one game bitmap, scaled with nearest neighbour so pixels stay crisp. */
@Composable
internal fun PixelImage(assets: WorldAssets, asset: String, src: Area, modifier: Modifier) {
    val image = remember(assets, asset) { assets.bitmap(asset).asImageBitmap() }
    Canvas(modifier) {
        // The largest size that fits while keeping the picture's shape.
        val scale = minOf(size.width / src.w, size.height / src.h)
        val width = (src.w * scale).toInt()
        val height = (src.h * scale).toInt()
        drawImage(
            image = image,
            srcOffset = IntOffset(src.x, src.y),
            srcSize = IntSize(src.w, src.h),
            dstOffset = IntOffset((size.width.toInt() - width) / 2, (size.height.toInt() - height) / 2),
            dstSize = IntSize(width, height),
            filterQuality = FilterQuality.None
        )
    }
}

/** hp, exp, gold, attack, defense, speed, equipment, victory, defeat, lock, material, blade, charm. */
@Composable
internal fun PixelIcon(assets: WorldAssets, name: String, size: Dp = 16.dp) {
    val sprite = assets.manifest.sprite("ui_icons", name)
    PixelImage(assets, sprite.asset, sprite.src, Modifier.size(size))
}

/** The Hero's face, cut from the same sprite that stands in the world. */
@Composable
internal fun HeroPortrait(assets: WorldAssets, size: Dp) {
    PixelImage(assets, assets.manifest.hero.asset, Area(4, 3, 14, 14), Modifier.size(size))
}

/** floor01, expedition, training_locked or training_open. */
@Composable
internal fun MissionArt(assets: WorldAssets, name: String, modifier: Modifier) {
    val sprite = assets.manifest.sprite("mission_art", name)
    PixelImage(assets, sprite.asset, sprite.src, modifier.aspectRatio(sprite.src.w / sprite.src.h.toFloat()))
}

/** A bar that glides to its new value. */
@Composable
internal fun StatBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 7.dp) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(350), label = "bar")
    Surface(modifier.height(height), color = Color(0xFF0C0C14), shape = RoundedCornerShape(3.dp)) {
        Box(Modifier.padding(1.dp)) {
            Surface(Modifier.fillMaxHeight().fillMaxWidth(shown), color = color, shape = RoundedCornerShape(2.dp)) {}
        }
    }
}

@Composable
internal fun StatLine(assets: WorldAssets, icon: String, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        PixelIcon(assets, icon, 14.dp)
        Text(label, color = Muted, fontSize = 10.sp)
        Text(value, color = PrimaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

internal val HeroStatus.label: String
    get() = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
internal fun StatusChip(status: HeroStatus) {
    val color = when (status) {
        HeroStatus.IDLE -> Good
        HeroStatus.DEPLOYED, HeroStatus.TRAINING -> Accent
        HeroStatus.RECOVERING -> Gold
        HeroStatus.INJURED, HeroStatus.CRITICAL, HeroStatus.FALLEN -> Health
    }
    Chip(status.label, color)
}

@Composable
internal fun Chip(label: String, color: Color) {
    Surface(color = color.copy(alpha = 0.18f), shape = RoundedCornerShape(5.dp)) {
        Text(
            label,
            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun GameCard(modifier: Modifier = Modifier, color: Color = Panel, content: @Composable () -> Unit) {
    Surface(modifier = modifier, color = color, shape = RoundedCornerShape(10.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { content() }
    }
}

/** Content that fades in when it first appears. */
@Composable
internal fun FadeIn(key: Any, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val alpha = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { alpha.animateTo(1f, tween(220)) }
    Box(modifier.graphicsLayer { this.alpha = alpha.value }) { content() }
}

/** A full screen page with a BACK button. It swallows every touch, so nothing below reacts. */
@Composable
internal fun GameScreen(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    Surface(Modifier.fillMaxSize(), color = Background) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GameButton("BACK", Modifier, onClick = onBack)
                Text(
                    title, Modifier.weight(1f),
                    color = PrimaryText, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp
                )
                trailing()
            }
            content()
        }
    }
}
