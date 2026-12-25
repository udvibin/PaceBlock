package com.paceblock.app.ui.aura

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paceblock.app.ui.theme.EditorialMicroStyle
import com.paceblock.app.ui.theme.LocalDunePalette

/**
 * Palette-backed canvas with a single smooth, restrained radial/vertical edge glow
 * anchored at the bottom (or top when [glowAtBottom] is false).
 */
@Composable
fun AuraCanvas(
    glowColor: Color = LocalDunePalette.current.accent,
    glowAlpha: Float = 0.34f,
    glowAtBottom: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDunePalette.current
    val animatedGlow by animateColorAsState(
        targetValue = glowColor,
        animationSpec = tween(durationMillis = 550),
        label = "auraCanvasGlowColor"
    )
    val animatedAlpha by animateFloatAsState(
        targetValue = glowAlpha.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550),
        label = "auraCanvasGlowAlpha"
    )

    Box(
        modifier = modifier.background(palette.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f || animatedAlpha <= 0.001f) return@Canvas

            val edgeCenter = if (glowAtBottom) {
                Offset(x = w * 0.5f, y = h * 1.04f)
            } else {
                Offset(x = w * 0.5f, y = -h * 0.04f)
            }
            val radius = maxOf(w * 0.98f, h * 0.62f)

            drawRect(
                brush = Brush.radialGradient(
                    0.0f to animatedGlow.copy(alpha = animatedAlpha),
                    0.45f to animatedGlow.copy(alpha = animatedAlpha * 0.42f),
                    0.82f to animatedGlow.copy(alpha = animatedAlpha * 0.08f),
                    1.0f to Color.Transparent,
                    center = edgeCenter,
                    radius = radius
                ),
                size = size
            )

            val verticalBrush = if (glowAtBottom) {
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.52f to Color.Transparent,
                    1.0f to animatedGlow.copy(alpha = animatedAlpha * 0.28f)
                )
            } else {
                Brush.verticalGradient(
                    0.0f to animatedGlow.copy(alpha = animatedAlpha * 0.28f),
                    0.48f to Color.Transparent,
                    1.0f to Color.Transparent
                )
            }
            drawRect(brush = verticalBrush, size = size)
        }
        content()
    }
}

/**
 * Flat palette-aware surface card with a crisp 1.dp hairline border.
 */
@Composable
fun AuraSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    containerColor: Color = LocalDunePalette.current.surface,
    borderColor: Color = LocalDunePalette.current.border,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val border = remember(borderColor) { BorderStroke(1.dp, borderColor) }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border
        ) {
            Column(content = content)
        }
    }
}

/**
 * Floating 40.dp translucent circular icon button backed by [LocalDunePalette].
 */
@Composable
fun AuraCircleIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    activeTint: Color = LocalDunePalette.current.textPrimary,
    iconContent: @Composable (Color) -> Unit
) {
    val palette = LocalDunePalette.current
    val containerColor = if (active) palette.surfaceElevated else palette.iconButtonBg
    val borderColor = if (active) palette.borderStrong else palette.iconButtonBorder
    val iconTint = if (active) activeTint else palette.iconButtonTint

    Surface(
        onClick = onClick,
        modifier = modifier
            .size(40.dp)
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            },
        shape = CircleShape,
        color = containerColor,
        contentColor = iconTint,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            iconContent(iconTint)
        }
    }
}

/**
 * Floating 40.dp translucent circular icon button using a Material [ImageVector].
 */
@Composable
fun AuraCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    activeTint: Color = LocalDunePalette.current.textPrimary
) {
    AuraCircleIconButton(
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        active = active,
        activeTint = activeTint
    ) { tint ->
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Sleek 52.dp height full-pill primary CTA styled from [LocalDunePalette].
 */
@Composable
fun AuraPrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = LocalDunePalette.current.accent,
    contentColor: Color = LocalDunePalette.current.onAccent,
    enabled: Boolean = true
) {
    val palette = LocalDunePalette.current
    val resolvedContainer = if (enabled) containerColor else palette.surfaceVariant
    val resolvedContent = if (enabled) contentColor else palette.textMuted

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(50),
        color = resolvedContainer,
        contentColor = resolvedContent
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedContent,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
                color = resolvedContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Razor-thin 2.dp horizontal progress bar backed by [LocalDunePalette].
 * Renders segmented rounded bars up to 20 phases, or a single continuous track beyond 20.
 */
@Composable
fun AuraHairlineProgressBar(
    totalSegments: Int,
    currentIndex: Int,
    currentProgress: Float,
    activeColor: Color = LocalDunePalette.current.progressActive,
    modifier: Modifier = Modifier,
    trackColor: Color = LocalDunePalette.current.progressTrack
) {
    if (totalSegments <= 0) return

    val safeProgress = currentProgress.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        val h = size.height
        val corner = CornerRadius(h / 2f, h / 2f)

        if (totalSegments > 20) {
            drawRoundRect(
                color = trackColor,
                topLeft = Offset.Zero,
                size = Size(size.width, h),
                cornerRadius = corner
            )
            val totalCompleted = when {
                currentIndex >= totalSegments -> totalSegments.toFloat()
                currentIndex < 0 -> 0f
                else -> (currentIndex + safeProgress).coerceIn(0f, totalSegments.toFloat())
            }
            val fraction = (totalCompleted / totalSegments.toFloat()).coerceIn(0f, 1f)
            if (fraction > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width * fraction, h),
                    cornerRadius = corner
                )
            }
        } else {
            val gapPx = 3.dp.toPx()
            val totalGap = gapPx * (totalSegments - 1)
            val segWidth = ((size.width - totalGap) / totalSegments).coerceAtLeast(1f)

            for (i in 0 until totalSegments) {
                val left = i * (segWidth + gapPx)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(segWidth, h),
                    cornerRadius = corner
                )
                val fill = when {
                    i < currentIndex -> 1f
                    i == currentIndex -> safeProgress
                    else -> 0f
                }
                if (fill > 0f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(left, 0f),
                        size = Size(segWidth * fill, h),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}

/**
 * Restrained metadata caption using [EditorialMicroStyle]. Renders [text] exactly as passed.
 */
@Composable
fun EditorialLabel(
    text: String,
    color: Color = LocalDunePalette.current.textMuted,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = EditorialMicroStyle,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
