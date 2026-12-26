package com.example.music

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiRoundedRectangle

@Composable
fun AlbumArtwork(
    bitmap: Bitmap?,
    seedColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    iconSize: Dp = 40.dp,
) {
    val shape = remember(cornerRadius) { MochiRoundedRectangle(cornerRadius) }
    val darkTone = remember(seedColor) { lerp(seedColor, Color(0xFF0E1012), 0.62f) }
    val glowTone = remember(seedColor) { lerp(seedColor, Color.White, 0.16f) }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(glowTone.copy(alpha = 0.85f), darkTone),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.68f)
                    .clip(MochiExpressiveShapes.Cookie7Sided)
                    .background(Color.White.copy(alpha = 0.08f)),
            )
            MochiLucideIcon(
                name = "disc-3",
                size = iconSize,
                tint = Color.White.copy(alpha = 0.82f),
            )
        }
    }
}

@Composable
fun FluidGradientBackground(
    primaryAccent: Color,
    secondaryAccent: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedPrimary by animateColorAsState(
        targetValue = primaryAccent,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "fluidPrimary",
    )
    val animatedSecondary by animateColorAsState(
        targetValue = secondaryAccent,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "fluidSecondary",
    )
    val reduceMotion = mochiReduceMotion()
    var drift by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, reduceMotion) {
        if (!isPlaying || reduceMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    drift = (drift + dt * 0.24f) % (2f * PI.toFloat())
                }
                lastNanos = now
            }
        }
    }

    Box(
        modifier = modifier.drawBehind {
            val deepBase = lerp(animatedPrimary, Color(0xFF0A0B0E), 0.78f)
            drawRect(deepBase)

            val w = size.width
            val h = size.height
            val orb1 = Offset(
                x = w * (0.24f + 0.12f * cos(drift)),
                y = h * (0.20f + 0.08f * sin(drift)),
            )
            val orb2 = Offset(
                x = w * (0.80f - 0.10f * sin(drift * 0.8f)),
                y = h * (0.50f + 0.10f * cos(drift * 0.7f)),
            )
            val orb3 = Offset(
                x = w * (0.35f + 0.10f * sin(drift * 1.1f)),
                y = h * (0.86f - 0.06f * cos(drift)),
            )

            drawRect(
                Brush.radialGradient(
                    colors = listOf(animatedPrimary.copy(alpha = 0.70f), Color.Transparent),
                    center = orb1,
                    radius = w * 0.95f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(animatedSecondary.copy(alpha = 0.55f), Color.Transparent),
                    center = orb2,
                    radius = w * 0.90f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(
                        lerp(animatedPrimary, animatedSecondary, 0.5f).copy(alpha = 0.42f),
                        Color.Transparent,
                    ),
                    center = orb3,
                    radius = w * 0.85f,
                ),
            )
            // Keep upper lyrics and lower controls legible regardless of cover brightness.
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.24f),
                        Color.Black.copy(alpha = 0.14f),
                        Color.Black.copy(alpha = 0.36f),
                    ),
                ),
            )
        },
    )
}

@Composable
fun VinylDisc(
    bitmap: Bitmap?,
    seedColor: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = mochiReduceMotion()
    var angle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, reduceMotion) {
        if (!isPlaying || reduceMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    angle = (angle + dt * 26f) % 360f
                }
                lastNanos = now
            }
        }
    }

    val discColor = remember(seedColor) { lerp(seedColor, Color(0xFF141518), 0.52f) }
    val rimColor = remember(seedColor) { lerp(seedColor, Color.White, 0.28f) }

    Box(
        modifier = modifier.graphicsLayer { rotationZ = angle },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(discColor, Color.Black, 0.2f),
                        discColor,
                        lerp(discColor, Color.Black, 0.45f),
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            // Specular highlight sweep across the colored vinyl surface.
            drawCircle(
                brush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.12f to rimColor.copy(alpha = 0.24f),
                    0.24f to Color.Transparent,
                    0.62f to rimColor.copy(alpha = 0.18f),
                    0.74f to Color.Transparent,
                    1.00f to Color.Transparent,
                    center = center,
                ),
                radius = radius * 0.98f,
                center = center,
            )
            val grooveCount = 7
            for (i in 1..grooveCount) {
                val r = radius * (0.48f + i * 0.068f)
                drawCircle(
                    color = Color.White.copy(alpha = if (i % 2 == 0) 0.10f else 0.05f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            drawCircle(
                color = rimColor.copy(alpha = 0.25f),
                radius = radius - 1.dp.toPx(),
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize(0.42f)
                .clip(CircleShape)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            AlbumArtwork(
                bitmap = bitmap,
                seedColor = seedColor,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 120.dp,
                iconSize = 28.dp,
            )
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0E1012)),
            )
        }
    }
}

@Composable
fun WavyPlayerSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    isPlaying: Boolean,
    activeColor: Color,
    trackColor: Color,
    thumbColor: Color,
    modifier: Modifier = Modifier,
) {
    val cleanValue = value.coerceIn(0f, 1f)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val reduceMotion = mochiReduceMotion()
    var dragging by remember { mutableStateOf(false) }
    var phase by remember { mutableFloatStateOf(0f) }

    val waveScale by animateFloatAsState(
        targetValue = if (isPlaying && !reduceMotion && !dragging) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "waveScale",
    )
    val thumbHeightScale by animateFloatAsState(
        targetValue = if (dragging) 1.24f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "thumbScale",
    )

    LaunchedEffect(isPlaying, reduceMotion, dragging) {
        if (!isPlaying || reduceMotion || dragging) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    phase = (phase + dt * 5.2f) % (2f * PI.toFloat())
                }
                lastNanos = now
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(cleanValue, 0f..1f)
                setProgress { target ->
                    latestOnValueChange(target.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestOnValueChange(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestOnValueChange(fraction)
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestOnValueChange(fraction)
                    },
                )
            },
    ) {
        val strokePx = 3.5.dp.toPx()
        val ampPx = 3.2.dp.toPx() * waveScale
        val wavelengthPx = 24.dp.toPx()
        val thumbW = (if (dragging) 5.dp else 4.dp).toPx()
        val thumbH = 20.dp.toPx() * thumbHeightScale
        val gapPx = 5.dp.toPx()
        val centerY = size.height / 2f

        val minX = thumbW / 2f
        val maxX = (size.width - thumbW / 2f).coerceAtLeast(minX)
        val thumbX = minX + (maxX - minX) * cleanValue

        // Inactive straight track on the right of the thumb.
        val inactiveStart = thumbX + thumbW / 2f + gapPx
        if (inactiveStart < maxX) {
            drawLine(
                color = trackColor,
                start = Offset(inactiveStart, centerY),
                end = Offset(maxX, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        // Active wavy sine track on the left of the thumb.
        val activeEnd = thumbX - thumbW / 2f - gapPx
        if (activeEnd > minX) {
            val activeLen = activeEnd - minX
            val path = Path()
            val steps = (activeLen / 3f).toInt().coerceIn(8, 180)
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = minX + activeLen * t
                // Taper wave ends smoothly so start and thumb junction stay anchored to centerY.
                val edgeEnvelope = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                val y = centerY + sin((x / wavelengthPx) * 2f * PI.toFloat() - phase) * ampPx * edgeEnvelope
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }

        // Signature M3E vertical pill thumb.
        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(thumbX - thumbW / 2f, centerY - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
        )
    }
}
