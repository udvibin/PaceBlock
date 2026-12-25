package com.paceblock.app.ui.dune

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paceblock.app.model.ThemeMode
import com.paceblock.app.model.VisualTheme
import com.paceblock.app.ui.aura.AuraPrimaryPillButton
import com.paceblock.app.ui.theme.AuraSerifFamily
import com.paceblock.app.ui.theme.LocalDunePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun DuneStarAddIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 19.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val sw = 1.45f * minOf(sx, sy)
        val path = Path().apply {
            moveTo(12f * sx, 3f * sy)
            lineTo(13.8f * sx, 10.2f * sy)
            lineTo(21f * sx, 12f * sy)
            lineTo(13.8f * sx, 13.8f * sy)
            lineTo(12f * sx, 21f * sy)
            lineTo(10.2f * sx, 13.8f * sy)
            lineTo(3f * sx, 12f * sy)
            lineTo(10.2f * sx, 10.2f * sy)
            close()
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = sw,
                cap = StrokeCap.Square,
                join = StrokeJoin.Miter
            )
        )
    }
}

@Composable
fun DuneCloseIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val scale = minOf(sx, sy)
        val sw = 1.45f * scale
        drawLine(
            color = tint,
            start = Offset(6f * sx, 6f * sy),
            end = Offset(18f * sx, 18f * sy),
            strokeWidth = sw,
            cap = StrokeCap.Square
        )
        drawLine(
            color = tint,
            start = Offset(18f * sx, 6f * sy),
            end = Offset(6f * sx, 18f * sy),
            strokeWidth = sw,
            cap = StrokeCap.Square
        )
        drawCircle(
            color = tint,
            radius = 1.15f * scale,
            center = Offset(12f * sx, 12f * sy)
        )
    }
}

@Composable
fun DuneTwoMoonsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 24f
        val sy = this.size.height / 24f
        val scale = minOf(sx, sy)
        val sw = 1.45f * scale
        drawCircle(
            color = tint,
            radius = 3.4f * scale,
            center = Offset(8f * sx, 12f * sy),
            style = Stroke(width = sw)
        )
        drawCircle(
            color = tint,
            radius = 2.2f * scale,
            center = Offset(16.5f * sx, 12f * sy)
        )
    }
}

private data class EmblemMote(
    val x0: Float,
    val y0: Float,
    val vx: Float,
    val vy: Float,
    val waveAmp: Float,
    val waveFreq: Float,
    val phase: Float,
    val colorSpeed: Float,
    val isWhite: Boolean,
    val radiusScale: Float
)

private fun buildEmblemMotes(seed: Int, count: Int, isArrakis: Boolean, isLight: Boolean): List<EmblemMote> {
    val rng = Random(seed)
    return List(count) {
        EmblemMote(
            x0 = rng.nextFloat(),
            y0 = rng.nextFloat(),
            vx = if (isArrakis) 0.14f + rng.nextFloat() * 0.22f else -0.04f + rng.nextFloat() * 0.08f,
            vy = if (isArrakis) -0.015f + rng.nextFloat() * 0.03f else -0.055f - rng.nextFloat() * 0.065f,
            waveAmp = 0.016f + rng.nextFloat() * 0.022f,
            waveFreq = 1.8f + rng.nextFloat() * 2.4f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            colorSpeed = 1.1f + rng.nextFloat() * 2.0f,
            isWhite = rng.nextFloat() > if (isLight) 0.56f else 0.30f,
            radiusScale = 0.9f + rng.nextFloat() * 0.55f
        )
    }
}

private fun roundedTriEmblemPath(
    cx: Float,
    cy: Float,
    rc: Float,
    cr: Float,
    inverted: Boolean = false
): Path {
    val s32 = 0.8660254f
    val sign = if (inverted) -1f else 1f
    val v0x = cx
    val v0y = cy - sign * rc
    val v1x = cx + s32 * rc
    val v1y = cy + sign * 0.5f * rc
    val v2x = cx - s32 * rc
    val v2y = cy + sign * 0.5f * rc

    val samples = 56
    val pts = ArrayList<Offset>(samples + 1)
    for (i in 0..samples) {
        val u = i.toFloat() / samples.toFloat()
        pts.add(sampleRoundedEquilateral(v0x, v0y, v1x, v1y, v2x, v2y, cr, inverted, u))
    }
    return Path().apply {
        moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
            lineTo(pts[i].x, pts[i].y)
        }
        close()
    }
}

private fun sampleRoundedEquilateral(
    v0x: Float, v0y: Float,
    v1x: Float, v1y: Float,
    v2x: Float, v2y: Float,
    cr: Float,
    inverted: Boolean,
    uRaw: Float
): Offset {
    val s32 = 0.8660254f
    val rc = hypot(v1x - v0x, v1y - v0y) / 1.7320508f
    val edgeLen = 1.7320508f * rc
    val arcLen = (2f * PI.toFloat() / 3f) * cr
    val halfA = arcLen * 0.5f
    val total = 3f * edgeLen + 3f * arcLen
    var d = ((uRaw % 1f) + 1f) % 1f * total

    val pi = PI.toFloat()
    val sign = if (inverted) -1f else 1f
    val startBase = if (inverted) pi / 2f else -pi / 2f
    val sweepDir = if (inverted) -1f else 1f

    if (d <= halfA) {
        val a = startBase + sweepDir * (d / halfA) * (pi / 3f)
        return Offset(v0x + cos(a) * cr, v0y + sin(a) * cr)
    }
    d -= halfA
    if (d <= edgeLen) {
        val f = d / edgeLen
        val a = startBase + sweepDir * (pi / 3f)
        return Offset(
            v0x + (v1x - v0x) * f + cos(a) * cr,
            v0y + (v1y - v0y) * f + sin(a) * cr
        )
    }
    d -= edgeLen
    if (d <= arcLen) {
        val a = startBase + sweepDir * (pi / 3f + (d / arcLen) * (2f * pi / 3f))
        return Offset(v1x + cos(a) * cr, v1y + sin(a) * cr)
    }
    d -= arcLen
    if (d <= edgeLen) {
        val f = d / edgeLen
        val ny = if (inverted) -cr else cr
        return Offset(v1x + (v2x - v1x) * f, v1y + (v2y - v1y) * f + ny)
    }
    d -= edgeLen
    if (d <= arcLen) {
        val a = startBase + sweepDir * (pi + (d / arcLen) * (2f * pi / 3f))
        return Offset(v2x + cos(a) * cr, v2y + sin(a) * cr)
    }
    d -= arcLen
    if (d <= edgeLen) {
        val f = d / edgeLen
        val nx = -s32 * cr
        val ny = -0.5f * sign * cr
        return Offset(v2x + (v0x - v2x) * f + nx, v2y + (v0y - v2y) * f + ny)
    }
    d -= edgeLen
    val f = (d / halfA).coerceIn(0f, 1f)
    val a = startBase + sweepDir * (5f * pi / 3f + f * (pi / 3f))
    return Offset(v0x + cos(a) * cr, v0y + sin(a) * cr)
}

private fun sampleRoundedTriProgressPath(
    cx: Float,
    cy: Float,
    rc: Float,
    cr: Float,
    fraction: Float
): Pair<Path, Offset> {
    val s32 = 0.8660254f
    val v0x = cx
    val v0y = cy - rc
    val v1x = cx + s32 * rc
    val v1y = cy + 0.5f * rc
    val v2x = cx - s32 * rc
    val v2y = cy + 0.5f * rc
    val steps = 48
    val path = Path()
    var last = Offset(cx, cy - rc - cr)
    for (i in 0..steps) {
        val pt = sampleRoundedEquilateral(
            v0x, v0y, v1x, v1y, v2x, v2y, cr, inverted = false,
            uRaw = (i.toFloat() / steps.toFloat()) * fraction
        )
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
        last = pt
    }
    return path to last
}

/**
 * Live 60fps in-app animated Dune emblem matching PaceBlock's finalized adaptive icons:
 * - Desert Horizon: Arrakis A2xA3 segmented worm-armor ring + breaching Shai-Hulud + flowing reddish-orange spice.
 * - Giedi Prime: Centered G3 rounded-triangle colosseum + draining pit trace + drifting B/W infrared dots.
 */
@Composable
fun DuneAnimatedEmblem(
    visualTheme: VisualTheme,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val isArrakis = visualTheme == VisualTheme.DESERT_HORIZON
    val motes = remember(isArrakis, isLight) {
        buildEmblemMotes(
            seed = if (isArrakis) 411 else 822,
            count = if (isArrakis) 18 else 16,
            isArrakis = isArrakis,
            isLight = isLight
        )
    }
    var simTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    simTime += dt
                }
                lastNs = frameNs
            }
        }
    }

    val shape = RoundedCornerShape(11.dp)
    Canvas(
        modifier = modifier
            .size(size)
            .clip(shape)
    ) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h) / 72f // map [18..90] launcher mask crop cleanly onto emblem bounds!
        val ox = -18f * s
        val oy = -18f * s

        if (isArrakis) {
            val bgTop = if (isLight) Color(0xFFEFE0C6) else Color(0xFF0E0704)
            val bgBot = if (isLight) Color(0xFFCC8F4F) else Color(0xFF291207)
            val track = if (isLight) Color(0x331C1108) else Color(0x2EF6ECDA)
            val ringBody = if (isLight) Color(0xFF2A1408) else Color(0xFF160904)
            val ringHi = if (isLight) Color(0xFFC26629) else Color(0xFFE86A22)
            val tickCol = if (isLight) Color(0xFFE84A0C) else Color(0xFFFF6B1A)
            val wormBody = if (isLight) Color(0xFF241107) else Color(0xFF120703)
            val sun0 = if (isLight) Color(0xFFFFF4D8) else Color(0xFFFFF0CC)
            val sun1 = if (isLight) Color(0xFFFFCE84) else Color(0xFFFFB85E)
            val dune = if (isLight) Color(0xFF70310F) else Color(0xFF140804)

            drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgBot)))

            val cx = 54f * s + ox
            val cy = 54f * s + oy
            val rRing = 27.5f * s
            val rDisc = 22.8f * s

            drawCircle(color = track, radius = rRing, center = Offset(cx, cy), style = Stroke(width = 1.6f * s))
            drawArc(
                color = ringBody,
                startAngle = -90f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(cx - rRing, cy - rRing),
                size = Size(rRing * 2f, rRing * 2f),
                style = Stroke(width = 5.0f * s, cap = StrokeCap.Round)
            )
            // Segmented worm-armor ticks
            for (i in 1 until 16) {
                val a = -PI.toFloat() / 2f + (i / 16f) * (1.5f * PI.toFloat())
                val p1 = Offset(cx + cos(a) * (rRing - 2.3f * s), cy + sin(a) * (rRing - 2.3f * s))
                val p2 = Offset(cx + cos(a) * (rRing + 2.3f * s), cy + sin(a) * (rRing + 2.3f * s))
                drawLine(color = ringHi.copy(alpha = 0.8f), start = p1, end = p2, strokeWidth = 1.0f * s)
            }
            // Zenith tick
            drawLine(
                color = tickCol,
                start = Offset(cx, cy - rRing - 5.2f * s),
                end = Offset(cx, cy - rRing - 0.8f * s),
                strokeWidth = 2.2f * s,
                cap = StrokeCap.Round
            )

            // Inner clipped solar + breaching worm + velvet dune scene
            val discClip = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        cx - rDisc, cy - rDisc, cx + rDisc, cy + rDisc
                    )
                )
            }
            clipPath(discClip) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(sun0, sun1, Color(0x88E85A14)),
                        center = Offset(cx, cy - 3f * s),
                        radius = 18.5f * s
                    ),
                    radius = 18.5f * s,
                    center = Offset(cx, cy - 3f * s)
                )
                val worm = Path().apply {
                    moveTo(31f * s + ox, 67f * s + oy)
                    cubicTo(
                        33f * s + ox, 45f * s + oy,
                        47f * s + ox, 34f * s + oy,
                        63f * s + ox, 39f * s + oy
                    )
                    cubicTo(
                        69f * s + ox, 41f * s + oy,
                        71f * s + ox, 47f * s + oy,
                        66f * s + ox, 51f * s + oy
                    )
                    cubicTo(
                        58f * s + ox, 57f * s + oy,
                        50f * s + ox, 53f * s + oy,
                        45f * s + ox, 68f * s + oy
                    )
                    close()
                }
                drawPath(worm, color = wormBody)
                drawCircle(color = Color(0xFFFF6B1A), radius = 2.8f * s, center = Offset(66f * s + ox, 45f * s + oy))
                drawCircle(color = Color(0xFF120602), radius = 1.4f * s, center = Offset(66f * s + ox, 45f * s + oy))

                val dunePath = Path().apply {
                    moveTo(26f * s + ox, 67f * s + oy)
                    quadraticTo(54f * s + ox, 56f * s + oy, 82f * s + ox, 68f * s + oy)
                    lineTo(82f * s + ox, 84f * s + oy)
                    lineTo(26f * s + ox, 84f * s + oy)
                    close()
                }
                drawPath(dunePath, color = dune)
            }

            // Leading maw eyelet at 9 o'clock
            val eyeCenter = Offset(cx - rRing, cy)
            drawCircle(color = ringBody, radius = 4.1f * s, center = eyeCenter)
            drawCircle(color = Color(0xFFFF6B1A), radius = 4.1f * s, center = eyeCenter, style = Stroke(width = 1.3f * s))
            drawCircle(color = Color(0xFFFF6B1A), radius = 2.0f * s, center = eyeCenter)
            drawCircle(color = Color(0xFF0B0401), radius = 0.9f * s, center = eyeCenter)

            // Live flowing reddish-orange spice specks (strictly zero white!)
            val ramp0 = Color(0xFF6E1B06)
            val ramp1 = Color(0xFFB5330A)
            val ramp2 = Color(0xFFE84A0C)
            val ramp3 = Color(0xFFFF6B1A)
            val speckPx = maxOf(1.dp.toPx(), 1.3f)
            for (m in motes) {
                val px = ((m.x0 + simTime * m.vx) % 1f + 1f) % 1f
                val pyBase = ((m.y0 + simTime * m.vy) % 1f + 1f) % 1f
                val py = ((pyBase + sin(simTime * m.waveFreq + m.phase + px * 5f) * m.waveAmp) % 1f + 1f) % 1f
                val cyc = 0.5f + 0.5f * sin(simTime * m.colorSpeed + m.phase)
                val col = when {
                    cyc < 0.34f -> lerp(ramp0, ramp1, cyc / 0.34f)
                    cyc < 0.72f -> lerp(ramp1, ramp2, (cyc - 0.34f) / 0.38f)
                    else -> lerp(ramp2, ramp3, (cyc - 0.72f) / 0.28f)
                }
                drawRect(
                    color = col.copy(alpha = 0.45f + 0.55f * cyc),
                    topLeft = Offset(px * w, py * h),
                    size = Size(speckPx, speckPx)
                )
            }
        } else {
            val bgTop = if (isLight) Color(0xFFEAE8E0) else Color(0xFF060607)
            val bgBot = if (isLight) Color(0xFFD6D3C9) else Color(0xFF09090B)
            val tOutFill = if (isLight) Color(0xFFDCD9D1) else Color(0xFF242428)
            val tOutRim = if (isLight) Color(0xFFFFFFFF) else Color(0xFFC4C1B5)
            val tMidFill = if (isLight) Color(0xFFBEBBB2) else Color(0xFF161619)
            val tMidRim = if (isLight) Color(0xFF141416) else Color(0xFF807E77)

            drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgBot)))

            val cx = 54f * s + ox
            val cy = 56.8f * s + oy
            val tOut = roundedTriEmblemPath(cx, cy, 22.0f * s, 10.6f * s)
            val tMid = roundedTriEmblemPath(cx, cy, 17.5f * s, 8.7f * s)
            val pit = roundedTriEmblemPath(cx, cy, 13.8f * s, 7.2f * s)
            val (pitArc, pitTip) = sampleRoundedTriProgressPath(cx, cy, 13.8f * s, 7.2f * s, 0.74f)
            val coreOut = roundedTriEmblemPath(cx, cy, 6.8f * s, 1.4f * s, inverted = true)
            val coreIn = roundedTriEmblemPath(cx, cy, 2.9f * s, 0.6f * s, inverted = true)

            drawPath(tOut, color = tOutFill)
            drawPath(tOut, color = tOutRim, style = Stroke(width = 1.7f * s))
            drawPath(tMid, color = tMidFill)
            drawPath(tMid, color = tMidRim, style = Stroke(width = 1.3f * s))
            drawPath(pit, color = Color(0xFF050506))
            drawPath(pit, color = Color(0x38F2F0EB), style = Stroke(width = 1.1f * s))
            drawPath(pitArc, color = Color.White, style = Stroke(width = 2.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color = Color.White, radius = 2.4f * s, center = pitTip)
            drawPath(coreOut, color = Color(0xFFF6F4EF))
            drawPath(coreIn, color = Color(0xFF050506))
            drawCircle(color = Color(0xFFF6F4EF), radius = 1.2f * s, center = Offset(cx, cy))

            // Live drifting monochrome black & white infrared dots
            for (m in motes) {
                val px = ((m.x0 + simTime * m.vx) % 1f + 1f) % 1f
                val py = ((m.y0 + simTime * m.vy) % 1f + 1f) % 1f
                val centerDist = hypot(px - 0.5f, py - 0.54f)
                val useWhite = if (centerDist < 0.17f) true else m.isWhite
                val cyc = 0.45f + 0.55f * (0.5f + 0.5f * sin(simTime * m.colorSpeed + m.phase))
                drawCircle(
                    color = if (useWhite) Color.White.copy(alpha = cyc) else Color(0xFF08080A).copy(alpha = cyc * 0.9f),
                    radius = (0.95f * m.radiusScale).dp.toPx().coerceAtLeast(1f),
                    center = Offset(px * w, py * h)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(
    visualTheme: VisualTheme,
    themeMode: ThemeMode,
    onSelectTheme: (VisualTheme) -> Unit,
    onSelectMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalDunePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetBackground,
        contentColor = palette.textPrimary,
        scrimColor = palette.scrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = palette.borderStrong)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Appearance",
                fontFamily = AuraSerifFamily,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Normal,
                fontSize = 30.sp,
                lineHeight = 34.sp,
                color = palette.textPrimary
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "World",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Live animated preview · launcher icon updates when you exit.",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppearanceWorldCard(
                    label = "Desert Horizon",
                    visualTheme = VisualTheme.DESERT_HORIZON,
                    isLight = palette.isLight,
                    selected = visualTheme == VisualTheme.DESERT_HORIZON,
                    onClick = { onSelectTheme(VisualTheme.DESERT_HORIZON) },
                    modifier = Modifier.weight(1f)
                )
                AppearanceWorldCard(
                    label = "Giedi Prime",
                    visualTheme = VisualTheme.GIEDI_PRIME,
                    isLight = palette.isLight,
                    selected = visualTheme == VisualTheme.GIEDI_PRIME,
                    onClick = { onSelectTheme(VisualTheme.GIEDI_PRIME) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Mode",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Match your phone or lock light or dark.",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppearanceOptionPill(
                    label = "Light",
                    selected = themeMode == ThemeMode.LIGHT,
                    onClick = { onSelectMode(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                AppearanceOptionPill(
                    label = "Dark",
                    selected = themeMode == ThemeMode.DARK,
                    onClick = { onSelectMode(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
                AppearanceOptionPill(
                    label = "Auto",
                    selected = themeMode == ThemeMode.SYSTEM,
                    onClick = { onSelectMode(ThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            AuraPrimaryPillButton(
                text = "Done",
                onClick = onDismiss,
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AppearanceWorldCard(
    label: String,
    visualTheme: VisualTheme,
    isLight: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    val containerColor = if (selected) palette.accent else palette.surface
    val contentColor = if (selected) palette.onAccent else palette.textPrimary
    val borderColor = if (selected) palette.accent else palette.borderStrong

    Surface(
        onClick = onClick,
        modifier = modifier.height(68.dp),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DuneAnimatedEmblem(
                visualTheme = visualTheme,
                isLight = isLight,
                size = 40.dp
            )
            Text(
                text = label,
                fontFamily = FontFamily.SansSerif,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppearanceOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    val containerColor = if (selected) palette.accent else palette.surface
    val contentColor = if (selected) palette.onAccent else palette.textPrimary
    val borderColor = if (selected) palette.accent else palette.borderStrong

    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = FontFamily.SansSerif,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
