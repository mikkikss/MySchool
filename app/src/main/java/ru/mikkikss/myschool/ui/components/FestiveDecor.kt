package ru.mikkikss.myschool.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mikkikss.myschool.ui.MainTab
import ru.mikkikss.myschool.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val FestiveGoldCore = Color(0xFFFFD166)
private val FestiveGoldDeep = Color(0xFFF5B731)
private val FestiveIce = Color(0xFF7CC4FF)
private val FestivePine = Color(0xFF4ADE80)
private val FestiveCoral = Color(0xFFF87171)

private data class SnowFlakeParticle(
    val xFrac: Float,
    val yOffset: Float,
    val speedFracPerSec: Float,
    val radiusDp: Float,
    val driftAmpDp: Float,
    val driftFreq: Float,
    val phase: Float,
    val alpha: Float,
)

private data class CrystalAnchor(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val rotSpeedDegPerSec: Float,
    val startDeg: Float,
)

@Composable
fun WinterAtmosphereLayer(
    snowEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val baseColor = if (isDark) Color.White else Color(0xFF6B9BE0)
    val crystalAlpha = if (isDark) 0.055f else 0.085f

    val crystals = remember {
        listOf(
            CrystalAnchor(0.06f, 0.07f, 64f, 2.2f, 12f),
            CrystalAnchor(0.95f, 0.14f, 52f, -1.8f, 38f),
            CrystalAnchor(0.04f, 0.52f, 44f, 1.5f, 24f),
            CrystalAnchor(0.93f, 0.80f, 70f, -2.0f, 8f),
        )
    }

    val particles = remember {
        val rng = Random(2027)
        List(28) {
            SnowFlakeParticle(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speedFracPerSec = 0.022f + rng.nextFloat() * 0.040f,
                radiusDp = 1.2f + rng.nextFloat() * 1.9f,
                driftAmpDp = 6f + rng.nextFloat() * 12f,
                driftFreq = 0.35f + rng.nextFloat() * 0.65f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.10f + rng.nextFloat() * 0.20f,
            )
        }
    }

    var elapsedSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(snowEnabled) {
        if (!snowEnabled) {
            elapsedSec = 0f
            return@LaunchedEffect
        }
        val startNs = withFrameNanos { it }
        while (true) {
            withFrameNanos { nowNs ->
                elapsedSec = (nowNs - startNs) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier) {
        val t = elapsedSec
        val strokeW = 1.3.dp.toPx()

        for (c in crystals) {
            val cx = size.width * c.xFrac
            val cy = size.height * c.yFrac
            val r = c.radiusDp.dp.toPx()
            val angleDeg = c.startDeg + (if (snowEnabled) t * c.rotSpeedDegPerSec else 0f)
            drawSnowflakeOutline(
                center = Offset(cx, cy),
                radius = r,
                rotationDeg = angleDeg,
                color = baseColor.copy(alpha = crystalAlpha),
                strokeWidth = strokeW,
            )
        }

        if (snowEnabled) {
            val alphaBoost = if (isDark) 1f else 1.35f
            for (p in particles) {
                val yNorm = (p.yOffset + t * p.speedFracPerSec) % 1f
                val y = yNorm * (size.height + 24.dp.toPx()) - 12.dp.toPx()
                val drift = sin(t * p.driftFreq + p.phase) * p.driftAmpDp.dp.toPx()
                val x = (p.xFrac * size.width + drift).coerceIn(-12f, size.width + 12f)
                drawCircle(
                    color = baseColor.copy(alpha = (p.alpha * alphaBoost).coerceAtMost(0.38f)),
                    radius = p.radiusDp.dp.toPx(),
                    center = Offset(x, y),
                )
            }
        }
    }
}

private fun DrawScope.drawSnowflakeOutline(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color,
    strokeWidth: Float,
) {
    val radBase = rotationDeg * (PI.toFloat() / 180f)
    for (i in 0 until 6) {
        val angle = radBase + i * (PI.toFloat() / 3f)
        val dx = cos(angle)
        val dy = sin(angle)
        val tip = Offset(center.x + dx * radius, center.y + dy * radius)
        drawLine(color = color, start = center, end = tip, strokeWidth = strokeWidth, cap = StrokeCap.Round)

        val branchOrigin = Offset(center.x + dx * radius * 0.65f, center.y + dy * radius * 0.65f)
        val branchLen = radius * 0.28f
        val leftAngle = angle - PI.toFloat() / 4f
        val rightAngle = angle + PI.toFloat() / 4f
        drawLine(
            color = color,
            start = branchOrigin,
            end = Offset(branchOrigin.x + cos(leftAngle) * branchLen, branchOrigin.y + sin(leftAngle) * branchLen),
            strokeWidth = strokeWidth * 0.85f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = branchOrigin,
            end = Offset(branchOrigin.x + cos(rightAngle) * branchLen, branchOrigin.y + sin(rightAngle) * branchLen),
            strokeWidth = strokeWidth * 0.85f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun FestiveGarlandStrip(
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val wireColor = (if (isDark) Color.White else Color(0xFF4B5563)).copy(alpha = 0.22f)
    val bulbColors = remember {
        listOf(
            FestiveGoldCore,
            FestiveIce,
            FestivePine,
            FestiveCoral,
            FestiveGoldCore,
            FestiveIce,
            FestiveCoral,
            FestivePine,
            FestiveGoldCore,
        )
    }
    val infinite = rememberInfiniteTransition(label = "festive_garland")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "garland_phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp),
    ) {
        val w = size.width
        val h = size.height
        val yEdge = 2.dp.toPx()
        val ySag = h - 3.dp.toPx()
        val midX = w / 2f

        val wirePath = Path().apply {
            moveTo(0f, yEdge)
            quadraticTo(midX, ySag + 3.dp.toPx(), w, yEdge)
        }
        drawPath(
            path = wirePath,
            color = wireColor,
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )

        val count = bulbColors.size
        val coreR = 2.4.dp.toPx()
        val glowR = 6.dp.toPx()
        for (i in 0 until count) {
            val u = (i + 0.5f) / count
            val oneMinusU = 1f - u
            // Quadratic Bezier point along the sagging wire
            val x = oneMinusU * oneMinusU * 0f + 2f * oneMinusU * u * midX + u * u * w
            val y = oneMinusU * oneMinusU * yEdge + 2f * oneMinusU * u * (ySag + 3.dp.toPx()) + u * u * yEdge + 1.5.dp.toPx()
            val twinkle = 0.55f + 0.45f * sin(phase + i * 0.9f)
            val c = bulbColors[i]
            drawCircle(
                color = c.copy(alpha = 0.22f * twinkle),
                radius = glowR,
                center = Offset(x, y),
            )
            drawCircle(
                color = c.copy(alpha = 0.72f + 0.28f * twinkle),
                radius = coreR,
                center = Offset(x, y),
            )
        }
    }
}

@Composable
fun FestiveTabIcon(
    tab: MainTab,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val activeAccent = FestiveGoldDeep
    val activeFill = FestiveGoldCore.copy(alpha = 0.22f)
    val strokeColor = if (selected) activeAccent else tint

    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.7.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (tab) {
            MainTab.SCHEDULE -> {
                // New Year Bell
                val bell = Path().apply {
                    moveTo(w * 0.50f, h * 0.19f)
                    cubicTo(w * 0.28f, h * 0.19f, w * 0.24f, h * 0.45f, w * 0.20f, h * 0.66f)
                    lineTo(w * 0.15f, h * 0.73f)
                    lineTo(w * 0.85f, h * 0.73f)
                    lineTo(w * 0.80f, h * 0.66f)
                    cubicTo(w * 0.76f, h * 0.45f, w * 0.72f, h * 0.19f, w * 0.50f, h * 0.19f)
                    close()
                }
                if (selected) {
                    drawPath(bell, color = activeAccent.copy(alpha = 0.85f))
                }
                drawPath(bell, color = strokeColor, style = stroke)
                // Top ring
                drawCircle(
                    color = strokeColor,
                    radius = w * 0.06f,
                    center = Offset(w * 0.50f, h * 0.13f),
                    style = stroke,
                )
                // Clapper
                drawArc(
                    color = strokeColor,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.40f, h * 0.70f),
                    size = Size(w * 0.20f, h * 0.17f),
                    style = stroke,
                )
            }

            MainTab.MARKS -> {
                // Festive 4-point sparkle star
                val star = Path().apply {
                    moveTo(w * 0.48f, h * 0.12f)
                    quadraticTo(w * 0.52f, h * 0.46f, w * 0.84f, h * 0.50f)
                    quadraticTo(w * 0.52f, h * 0.54f, w * 0.48f, h * 0.88f)
                    quadraticTo(w * 0.44f, h * 0.54f, w * 0.12f, h * 0.50f)
                    quadraticTo(w * 0.44f, h * 0.46f, w * 0.48f, h * 0.12f)
                    close()
                }
                if (selected) {
                    drawPath(star, color = activeAccent.copy(alpha = 0.88f))
                }
                drawPath(star, color = strokeColor, style = stroke)
                // Two tiny sparkle dots
                drawCircle(color = strokeColor, radius = 1.4.dp.toPx(), center = Offset(w * 0.80f, h * 0.22f))
                drawCircle(color = strokeColor, radius = 1.1.dp.toPx(), center = Offset(w * 0.20f, h * 0.78f))
            }

            MainTab.HOMEWORKS -> {
                // Christmas bauble ornament
                val ballCenter = Offset(w * 0.50f, h * 0.58f)
                val ballR = w * 0.30f
                if (selected) {
                    drawCircle(color = activeFill, radius = ballR, center = ballCenter)
                }
                drawCircle(color = strokeColor, radius = ballR, center = ballCenter, style = stroke)
                // Decorative gentle wave across center
                val stripe = Path().apply {
                    moveTo(w * 0.22f, h * 0.57f)
                    quadraticTo(w * 0.36f, h * 0.48f, w * 0.50f, h * 0.57f)
                    quadraticTo(w * 0.64f, h * 0.66f, w * 0.78f, h * 0.57f)
                }
                drawPath(stripe, color = strokeColor, style = stroke)
                // Ornament cap
                drawRoundRect(
                    color = if (selected) activeAccent else Color.Transparent,
                    topLeft = Offset(w * 0.40f, h * 0.20f),
                    size = Size(w * 0.20f, h * 0.10f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(w * 0.40f, h * 0.20f),
                    size = Size(w * 0.20f, h * 0.10f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = stroke,
                )
                // Top hanging loop
                drawCircle(
                    color = strokeColor,
                    radius = w * 0.06f,
                    center = Offset(w * 0.50f, h * 0.13f),
                    style = stroke,
                )
            }

            MainTab.SCHOOL -> {
                // Gift box with ribbon & bow
                if (selected) {
                    drawRoundRect(
                        color = activeFill,
                        topLeft = Offset(w * 0.18f, h * 0.42f),
                        size = Size(w * 0.64f, h * 0.42f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                }
                // Box body
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(w * 0.18f, h * 0.42f),
                    size = Size(w * 0.64f, h * 0.42f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = stroke,
                )
                // Box lid
                drawRoundRect(
                    color = if (selected) activeFill else Color.Transparent,
                    topLeft = Offset(w * 0.13f, h * 0.29f),
                    size = Size(w * 0.74f, h * 0.14f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(w * 0.13f, h * 0.29f),
                    size = Size(w * 0.74f, h * 0.14f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = stroke,
                )
                // Vertical ribbon
                drawLine(strokeColor, Offset(w * 0.50f, h * 0.29f), Offset(w * 0.50f, h * 0.84f), strokeWidth = sw, cap = StrokeCap.Round)
                // Bow loops
                val bowLeft = Path().apply {
                    moveTo(w * 0.50f, h * 0.29f)
                    cubicTo(w * 0.34f, h * 0.12f, w * 0.24f, h * 0.24f, w * 0.40f, h * 0.29f)
                }
                val bowRight = Path().apply {
                    moveTo(w * 0.50f, h * 0.29f)
                    cubicTo(w * 0.66f, h * 0.12f, w * 0.76f, h * 0.24f, w * 0.60f, h * 0.29f)
                }
                drawPath(bowLeft, color = strokeColor, style = stroke)
                drawPath(bowRight, color = strokeColor, style = stroke)
            }

            MainTab.PROFILE -> {
                // Warm cocoa mug with steam
                val cup = Path().apply {
                    moveTo(w * 0.18f, h * 0.40f)
                    lineTo(w * 0.68f, h * 0.40f)
                    lineTo(w * 0.66f, h * 0.74f)
                    quadraticTo(w * 0.65f, h * 0.85f, w * 0.52f, h * 0.85f)
                    lineTo(w * 0.34f, h * 0.85f)
                    quadraticTo(w * 0.21f, h * 0.85f, w * 0.20f, h * 0.74f)
                    close()
                }
                if (selected) {
                    drawPath(cup, color = activeFill)
                }
                drawPath(cup, color = strokeColor, style = stroke)
                // Handle
                val handle = Path().apply {
                    moveTo(w * 0.68f, h * 0.47f)
                    cubicTo(w * 0.88f, h * 0.47f, w * 0.88f, h * 0.73f, w * 0.67f, h * 0.73f)
                }
                drawPath(handle, color = strokeColor, style = stroke)
                // Soft steam curves
                val steam1 = Path().apply {
                    moveTo(w * 0.35f, h * 0.31f)
                    quadraticTo(w * 0.30f, h * 0.22f, w * 0.36f, h * 0.14f)
                }
                val steam2 = Path().apply {
                    moveTo(w * 0.52f, h * 0.31f)
                    quadraticTo(w * 0.47f, h * 0.22f, w * 0.53f, h * 0.14f)
                }
                drawPath(steam1, color = strokeColor, style = stroke)
                drawPath(steam2, color = strokeColor, style = stroke)
            }
        }
    }
}

@Composable
fun FestiveGreetingCard(
    title: String,
    subtitle: String,
    onFireworks: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Palette.Gold.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Palette.Gold.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AcUnit,
                    contentDescription = null,
                    tint = FestiveGoldCore,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Palette.Gold.copy(alpha = 0.18f),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onFireworks),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = FestiveGoldCore,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "Салют",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = FestiveGoldCore,
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Скрыть",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private data class Spark(
    val angleRad: Float,
    val speed: Float,
    val radiusDp: Float,
    val color: Color,
)

private data class Burst(
    val xFrac: Float,
    val yFrac: Float,
    val delaySec: Float,
    val sparks: List<Spark>,
)

@Composable
fun FireworksOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier,
) {
    if (triggerKey <= 0) return

    val bursts = remember(triggerKey) {
        val rng = Random(triggerKey * 97 + 2027)
        val palette = listOf(FestiveGoldCore, FestiveIce, FestiveCoral, FestivePine)
        val anchors = listOf(
            Triple(0.24f, 0.22f, 0.00f),
            Triple(0.76f, 0.26f, 0.32f),
            Triple(0.50f, 0.16f, 0.68f),
            Triple(0.32f, 0.34f, 1.02f),
        )
        anchors.mapIndexed { idx, (xf, yf, delay) ->
            val mainColor = palette[idx % palette.size]
            val sparks = List(26) { sIdx ->
                val baseAngle = (sIdx.toFloat() / 26f) * 2f * PI.toFloat()
                Spark(
                    angleRad = baseAngle + (rng.nextFloat() - 0.5f) * 0.18f,
                    speed = 65f + rng.nextFloat() * 85f,
                    radiusDp = 1.8f + rng.nextFloat() * 2.0f,
                    color = if (sIdx % 3 == 0) FestiveGoldCore else mainColor,
                )
            }
            Burst(xf, yf, delay, sparks)
        }
    }

    var animSec by remember(triggerKey) { mutableFloatStateOf(0f) }
    LaunchedEffect(triggerKey) {
        val startNs = withFrameNanos { it }
        while (true) {
            val sec = withFrameNanos { nowNs -> (nowNs - startNs) / 1_000_000_000f }
            animSec = sec
            if (sec >= 2.65f) break
        }
    }

    if (animSec >= 2.65f) return

    Canvas(modifier = modifier) {
        val gravity = 64.dp.toPx()
        for (burst in bursts) {
            val localT = animSec - burst.delaySec
            if (localT <= 0f || localT > 1.55f) continue
            val norm = (localT / 1.55f).coerceIn(0f, 1f)
            val alpha = (1f - norm * norm).coerceIn(0f, 1f)
            val drag = 1f - 0.35f * norm
            val originX = size.width * burst.xFrac
            val originY = size.height * burst.yFrac

            for (s in burst.sparks) {
                val dist = s.speed.dp.toPx() * localT * drag
                val x = originX + cos(s.angleRad) * dist
                val y = originY + sin(s.angleRad) * dist + 0.5f * gravity * localT * localT
                drawCircle(
                    color = s.color.copy(alpha = alpha * 0.30f),
                    radius = (s.radiusDp * 2.1f).dp.toPx(),
                    center = Offset(x, y),
                )
                drawCircle(
                    color = s.color.copy(alpha = alpha),
                    radius = s.radiusDp.dp.toPx(),
                    center = Offset(x, y),
                )
            }
        }
    }
}
