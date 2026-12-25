package com.paceblock.app.ui.dune

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.paceblock.app.diagnostics.DiagnosticsBridge
import com.paceblock.app.model.VisualTheme
import com.paceblock.app.ui.theme.LocalDunePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

enum class DuneStage {
    HOME,
    WORK,
    REST,
    MANUAL
}

private const val SPICE_COUNT = 340
private const val SQRT3_OVER_2 = 0.8660254f
private val SQRT3 = sqrt(3f)

private const val TRI_CX = 0.5f
private const val TRI_CY_FROM_TOP = 0.505f
private const val TRI_R_CORE_RATIO = 0.305f
private const val TRI_CORNER_R_RATIO = 0.145f
private const val TRI_TIER_SPAN_RATIO = 0.115f
private const val TRI_HEIGHT_SCALE = 0.56f

private val SPICE_DARK_RAMP = arrayOf(
    Color(0xFF6E1B06),
    Color(0xFFB5330A),
    Color(0xFFE84A0C),
    Color(0xFFFF6B1A)
)

private val SPICE_LIGHT_RAMP = arrayOf(
    Color(0xFF701A04),
    Color(0xFFB02C06),
    Color(0xFFE24208),
    Color(0xFFFF6212)
)

private val BURST_SPOTS = arrayOf(
    0.22f to 0.20f,
    0.78f to 0.22f,
    0.28f to 0.82f,
    0.74f to 0.78f,
    0.50f to 0.14f,
    0.52f to 0.86f
)

private class SpiceParticle(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vyBase: Float,
    val waveAmp: Float,
    val waveFreq: Float,
    val phase: Float,
    val colorPhase: Float,
    val colorSpeed: Float,
    val layer: Float
)

private class InkBurst(
    var x: Float,
    var y: Float,
    var age: Float,
    var strength: Float
)

private fun createDeterministicSpice(): Array<SpiceParticle> {
    var seed = 7331L
    fun rand(): Float {
        seed = (seed * 16807L) % 2147483647L
        return (seed - 1L).toFloat() / 2147483646f
    }

    return Array(SPICE_COUNT) {
        val layer = rand()
        SpiceParticle(
            x = rand(),
            y = rand(),
            vx = 0.04f + layer * 0.14f + rand() * 0.055f,
            vyBase = -0.006f + rand() * 0.012f,
            waveAmp = 0.005f + rand() * 0.016f,
            waveFreq = 1.4f + rand() * 2.5f,
            phase = rand() * (PI.toFloat() * 2f),
            colorPhase = rand() * (PI.toFloat() * 2f),
            colorSpeed = 0.8f + rand() * 2.0f,
            layer = layer
        )
    }
}

private fun createInitialBursts(): Array<InkBurst> = arrayOf(
    InkBurst(x = 0.28f, y = 0.24f, age = 0.20f, strength = 1.0f),
    InkBurst(x = 0.74f, y = 0.78f, age = 0.55f, strength = 1.0f),
    InkBurst(x = 0.45f, y = 0.14f, age = 0.85f, strength = 0.9f)
)

private fun DuneStage.toShaderState(): Float = when (this) {
    DuneStage.HOME -> 0f
    DuneStage.WORK -> 1f
    DuneStage.REST -> 2f
    DuneStage.MANUAL -> 3f
}

// AGSL Fragment Shader: Desert Horizon (Clean 3-Range Velvet Dunes + Subtle Sand Grain)
private const val DESERT_AGSL_SRC = """
uniform float2 uRes;
uniform float uTime;
uniform float uProgress;
uniform float uIsLight;
uniform float uState;
uniform float uMotion;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float morphDune(float x, float t, float seedOff, float baseY, float amp, float freq) {
    float morphA = 1.0 + 0.16 * sin(t * 0.68 + seedOff * 1.9);
    float morphSkew = 0.16 + 0.10 * cos(t * 0.50 + seedOff * 1.3);
    float u = x * freq + t * 0.52 + seedOff;
    float w1 = sin(u);
    float w2 = sin(u * 2.0 - 0.65 + t * 0.18) * morphSkew;
    float w3 = cos(u * 0.55 + seedOff * 1.3) * 0.34;
    return baseY + (w1 + w2 + w3) * amp * morphA;
}

float sandGrain(float2 uv, float layerSeed, float t) {
    float2 px = uv * uRes;
    float fine = hash21(floor(px * 0.90) + layerSeed * 19.0) - 0.5;
    float med = vnoise(float2(uv.x * 48.0 + t * 0.16, uv.y * 62.0) + layerSeed * 7.1) - 0.5;
    return fine * 0.055 + med * 0.045;
}

half4 main(float2 fragCoord) {
    float2 safeRes = float2(max(uRes.x, 1.0), max(uRes.y, 1.0));
    float2 uv = float2(fragCoord.x / safeRes.x, 1.0 - fragCoord.y / safeRes.y);
    float aspect = safeRes.x / safeRes.y;

    float isHome = step(uState, 0.5);
    float isRest = step(1.5, uState) * step(uState, 2.5);
    float isManual = step(2.5, uState);
    float speedMult = mix(1.0, 0.42, isRest);
    speedMult = mix(speedMult, 0.62, isHome);
    speedMult = mix(speedMult, 0.55, isManual);
    float t = uTime * 0.13 * speedMult * uMotion;

    float sunX = mix(0.20 + uProgress * 0.60, 0.50 + sin(uTime * 0.18) * 0.05, isHome);
    float sunY = mix(0.34 + sin(uProgress * 3.14159265) * 0.14, 0.28 + sin(uTime * 0.32) * 0.018, isHome);
    sunY = mix(sunY, 0.33 + sin(uProgress * 3.14159265) * 0.06, isRest);
    sunY = mix(sunY, 0.35 + sin(uTime * 0.85) * 0.014, isManual);
    float2 sunPos = float2(sunX, sunY);
    float sunDir = clamp((sunX - 0.5) * 2.0, -1.0, 1.0);

    float3 skyTop = mix(float3(0.05, 0.035, 0.025), float3(0.93, 0.86, 0.74), uIsLight);
    float3 skyMid = mix(float3(0.16, 0.08, 0.035), float3(0.90, 0.74, 0.53), uIsLight);
    float3 skyBot = mix(float3(0.38, 0.17, 0.065), float3(0.84, 0.62, 0.38), uIsLight);
    float3 restSkyTop = mix(float3(0.04, 0.045, 0.06), float3(0.88, 0.85, 0.80), uIsLight);
    float3 restSkyBot = mix(float3(0.18, 0.14, 0.11), float3(0.75, 0.67, 0.58), uIsLight);
    skyTop = mix(skyTop, restSkyTop, isRest);
    skyBot = mix(skyBot, restSkyBot, isRest);

    float3 col = mix(skyBot, skyMid, smoothstep(0.20, 0.58, uv.y));
    col = mix(col, skyTop, smoothstep(0.52, 1.0, uv.y));

    float2 dp = (uv - sunPos) * float2(aspect, 1.0);
    float d = length(dp);
    float3 sunGlowCol = mix(float3(0.96, 0.50, 0.16), float3(1.0, 0.83, 0.52), uIsLight);
    float3 sunCoreCol = mix(float3(1.0, 0.86, 0.64), float3(1.0, 0.98, 0.91), uIsLight);
    float glowDecay = mix(3.2, 4.4, isRest);
    float glowStrength = mix(0.60, 0.36, isRest);
    col += sunGlowCol * exp(-d * glowDecay) * glowStrength;
    float disc = 1.0 - smoothstep(0.070, 0.086, d);
    float discAlpha = mix(mix(0.94, 0.72, isHome), 0.65, isRest);
    col = mix(col, sunCoreCol, disc * discAlpha);

    float lift = isHome * -0.055;
    float eps = 0.008;

    float h1 = morphDune(uv.x, t * 0.42, 0.4, 0.35 + lift, 0.036, 3.8);
    float h1n = morphDune(uv.x + eps, t * 0.42, 0.4, 0.35 + lift, 0.036, 3.8);
    float slope1 = (h1n - h1) / eps;
    float sunSign1 = mix(1.0, -1.0, step(0.0, sunDir));
    float light1 = smoothstep(-0.28, 0.30, -slope1 * sunSign1 + 0.10);
    float3 d1Lit = mix(float3(0.46, 0.22, 0.09), float3(0.84, 0.63, 0.40), uIsLight);
    float3 d1Shd = mix(float3(0.18, 0.085, 0.038), float3(0.66, 0.44, 0.25), uIsLight);
    float3 d1Col = mix(d1Shd, d1Lit, light1) + sandGrain(uv, 1.0, t * 0.42) * 0.45;
    float h1Fade = smoothstep(h1 - 0.14, h1, uv.y);
    d1Col = mix(d1Col, mix(skyBot, sunGlowCol, 0.16), h1Fade * 0.34);
    float m1 = 1.0 - smoothstep(h1 - 0.0028, h1 + 0.0028, uv.y);
    col = mix(col, d1Col, m1);

    float h2 = morphDune(uv.x, t * 0.72, 2.35, 0.25 + lift, 0.048, 3.15);
    float h2n = morphDune(uv.x + eps, t * 0.72, 2.35, 0.25 + lift, 0.048, 3.15);
    float slope2 = (h2n - h2) / eps;
    float light2 = smoothstep(-0.32, 0.28, slope2 * (sunDir * 0.6 + 0.4) * -1.0 + 0.08);
    float3 d2Lit = mix(float3(0.56, 0.26, 0.095), float3(0.79, 0.49, 0.23), uIsLight);
    float3 d2Shd = mix(float3(0.12, 0.052, 0.022), float3(0.47, 0.24, 0.11), uIsLight);
    float3 d2Col = mix(d2Shd, d2Lit, light2) + sandGrain(uv, 2.0, t * 0.72) * mix(0.65, 0.85, uIsLight);
    d2Col *= smoothstep(-0.08, h2 + 0.02, uv.y) * 0.42 + 0.58;
    float m2 = 1.0 - smoothstep(h2 - 0.0024, h2 + 0.0024, uv.y);
    col = mix(col, d2Col, m2);

    float h3 = morphDune(uv.x, t * 1.05, 4.6, 0.135 + lift * 0.7, 0.038, 2.55);
    float h3n = morphDune(uv.x + eps, t * 1.05, 4.6, 0.135 + lift * 0.7, 0.038, 2.55);
    float slope3 = (h3n - h3) / eps;
    float light3 = smoothstep(-0.34, 0.26, slope3 * -0.9 + 0.02);
    float3 d3Lit = mix(float3(0.36, 0.15, 0.055), float3(0.56, 0.28, 0.12), uIsLight);
    float3 d3Shd = mix(float3(0.05, 0.022, 0.010), float3(0.24, 0.11, 0.05), uIsLight);
    float3 d3Col = mix(d3Shd, d3Lit, light3) + sandGrain(uv, 3.0, t * 1.05) * mix(0.85, 1.15, uIsLight);
    d3Col *= smoothstep(-0.04, h3 + 0.04, uv.y) * 0.45 + 0.55;
    float m3 = 1.0 - smoothstep(h3 - 0.0024, h3 + 0.0024, uv.y);
    col = mix(col, d3Col, m3);

    float2 fragUp = float2(fragCoord.x, safeRes.y - fragCoord.y);
    col += (hash21(fragUp + fract(uTime) * 60.0) - 0.5) * 0.020;
    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

// AGSL Fragment Shader: Giedi Prime (Fluid Ink + Rounded-Triangle Brutalist Colosseum)
private const val GIEDI_AGSL_SRC = """
uniform float2 uRes;
uniform float uTime;
uniform float uIsLight;
uniform float uState;
uniform float uMotion;
uniform float4 uBurst0;
uniform float4 uBurst1;
uniform float4 uBurst2;

float hash21(float2 p) {
    p = fract(p * float2(127.1, 311.7));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    float2x2 rot = float2x2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        v += a * vnoise(p);
        p = rot * p * 2.03;
        a *= 0.5;
    }
    return v;
}

float sdTriangle(float2 p, float2 p0, float2 p1, float2 p2) {
    float2 e0 = p1 - p0;
    float2 e1 = p2 - p1;
    float2 e2 = p0 - p2;
    float2 v0 = p - p0;
    float2 v1 = p - p1;
    float2 v2 = p - p2;
    float2 pq0 = v0 - e0 * clamp(dot(v0, e0) / dot(e0, e0), 0.0, 1.0);
    float2 pq1 = v1 - e1 * clamp(dot(v1, e1) / dot(e1, e1), 0.0, 1.0);
    float2 pq2 = v2 - e2 * clamp(dot(v2, e2) / dot(e2, e2), 0.0, 1.0);
    float s = sign(e0.x * e2.y - e0.y * e2.x);
    float2 d0 = float2(dot(pq0, pq0), s * (v0.x * e0.y - v0.y * e0.x));
    float2 d1 = float2(dot(pq1, pq1), s * (v1.x * e1.y - v1.y * e1.x));
    float2 d2 = float2(dot(pq2, pq2), s * (v2.x * e2.y - v2.y * e2.x));
    float2 d = min(min(d0, d1), d2);
    return -sqrt(max(0.0, d.x)) * sign(d.y);
}

float burstInfluence(float2 uv, float aspect, float4 burst) {
    if (burst.w <= 0.001) return 0.0;
    float2 d = (uv - burst.xy) * float2(aspect, 1.0);
    float r = length(d);
    float age = clamp(burst.z, 0.0, 1.0);
    float radius = 0.06 + age * 0.42;
    float env = smoothstep(0.0, 0.14, age) * pow(max(0.0001, 1.0 - age), 1.35);
    float g = (r - radius * 0.45) / (0.14 + age * 0.22);
    return exp(-g * g) * env * burst.w;
}

half4 main(float2 fragCoord) {
    float2 safeRes = float2(max(uRes.x, 1.0), max(uRes.y, 1.0));
    float2 uv = float2(fragCoord.x / safeRes.x, 1.0 - fragCoord.y / safeRes.y);
    float aspect = safeRes.x / safeRes.y;

    float isHome = step(uState, 0.5);
    float isRest = step(1.5, uState) * step(uState, 2.5);
    float speedMult = mix(1.0, 0.34, isRest);
    speedMult = mix(speedMult, 0.65, isHome);
    float t = uTime * 0.14 * speedMult * uMotion;

    float2 p = (uv - 0.5) * float2(aspect * 2.4, 2.4);

    float2 q = float2(
        fbm(p + float2(0.0, t * 0.65)),
        fbm(p + float2(4.2, -t * 0.48))
    );
    float2 r = float2(
        fbm(p + 2.35 * q + float2(1.7, 9.2) + 0.32 * t),
        fbm(p + 2.15 * q + float2(8.3, 2.8) - 0.26 * t)
    );
    float fluid = fbm(p + 2.1 * r);

    float bSum = burstInfluence(uv, aspect, uBurst0)
               + burstInfluence(uv, aspect, uBurst1)
               + burstInfluence(uv, aspect, uBurst2);
    float inkDensity = smoothstep(0.28, 0.78, fluid + bSum * 0.38);
    float ridge = smoothstep(0.42, 0.62, length(r)) * 0.35;

    float homeMask = 1.0 - smoothstep(0.04, 0.50, uv.y);
    homeMask = max(homeMask, smoothstep(0.76, 1.0, uv.y) * 0.18);
    float compMask = mix(1.0, homeMask, isHome);

    float scaleDim = min(aspect, 0.56);
    float2 pPx = uv * float2(aspect, 1.0);
    float2 cPx = float2(0.5 * aspect, 1.0 - 0.505);
    float Rc = 0.305 * scaleDim;
    float Cr = 0.145 * scaleDim;
    float2 v0 = cPx + float2(0.0, Rc);
    float2 v1 = cPx + float2(0.8660254 * Rc, -0.5 * Rc);
    float2 v2 = cPx + float2(-0.8660254 * Rc, -0.5 * Rc);
    float dArena = sdTriangle(pPx, v0, v1, v2) - Cr;

    float3 col;
    if (uIsLight > 0.5) {
        float3 sky = mix(float3(0.94, 0.93, 0.90), float3(0.84, 0.82, 0.78), uv.y * 0.6);
        float3 inkCol = float3(0.035, 0.035, 0.04);
        float3 midSmoke = float3(0.32, 0.31, 0.29);
        float lightPlumeMask = smoothstep(0.46, 0.84, fluid + bSum * 0.22);
        float topClean = 1.0 - smoothstep(0.82, 0.98, uv.y) * 0.68;
        float3 plume = mix(midSmoke, inkCol, smoothstep(0.35, 0.90, inkDensity + ridge * 0.4));
        float alpha = clamp((lightPlumeMask * mix(0.66, 0.36, isRest) + bSum * 0.22) * compMask * topClean, 0.0, 0.82);
        col = mix(sky, plume, alpha);
    } else {
        float3 baseVoid = float3(0.024, 0.024, 0.028);
        float distCenter = length(pPx - cPx);
        float softHalo = exp(-distCenter * mix(1.65, 1.9, isHome)) * mix(0.28, 0.16, isRest);
        float3 brightMist = float3(0.86, 0.85, 0.82);
        float3 deepInk = float3(0.02, 0.02, 0.025);
        float vein = smoothstep(0.32, 0.72, inkDensity) * (1.0 - smoothstep(0.58, 0.98, inkDensity + 0.08 * ridge));
        float flare = clamp(bSum * 0.72, 0.0, 1.0);
        col = baseVoid + float3(softHalo * (1.0 - isHome * 0.65));
        float smokeAmt = clamp((vein * 0.64 + flare * 0.65) * compMask, 0.0, 1.0);
        col = mix(col, brightMist, smokeAmt * mix(0.80, 0.45, isRest));
        float coreCarve = smoothstep(0.56, 0.86, fluid) * compMask * mix(0.88, 0.4, isRest);
        col = mix(col, deepInk, coreCarve);
    }

    if (isHome < 0.5) {
        float tierSpan = 0.115 * scaleDim;
        float outFrac = clamp(dArena / tierSpan, 0.0, 1.0);

        float outGlow = exp(-max(0.0, dArena) * 14.0) * mix(0.34, 0.14, uIsLight);
        if (uIsLight > 0.5) {
            col = mix(col, float3(0.03), outGlow);
        } else {
            col += float3(0.93, 0.92, 0.89) * outGlow;
        }

        float tierCoord = dArena / (tierSpan / 5.0);
        float stepIdx = floor(tierCoord);
        float stepFrac = fract(tierCoord);

        float treadLit = smoothstep(0.04, 0.28, stepFrac) * (1.0 - smoothstep(0.68, 0.96, stepFrac));
        float riserShd = smoothstep(0.76, 1.0, stepFrac);
        float lipCatch = 1.0 - smoothstep(0.0, 0.14, stepFrac);

        float2 rel = pPx - cPx;
        float ang = atan(rel.y, rel.x);
        float sA = abs(sin(ang * 18.0));
        float sA2 = sA * sA;
        float aisles = sA2 * sA2 * sA2;
        float vomitoria = smoothstep(0.90, 0.97, cos(3.0 * (ang - 1.5707963)));

        float tierLift = 1.0 - clamp(stepIdx / 5.0, 0.0, 1.0) * 0.42;

        float3 basaltBase = mix(float3(0.095, 0.095, 0.105), float3(0.72, 0.71, 0.68), uIsLight);
        float3 basaltTread = mix(float3(0.24, 0.235, 0.225), float3(0.86, 0.85, 0.82), uIsLight);
        float3 basaltRiser = mix(float3(0.016, 0.016, 0.020), float3(0.14, 0.14, 0.15), uIsLight);
        float3 lipCol = mix(float3(0.74, 0.72, 0.68), float3(0.96, 0.95, 0.92), uIsLight);

        float3 stone = mix(basaltBase, basaltTread, treadLit * tierLift);
        stone = mix(stone, basaltRiser, riserShd * 0.92);
        stone = mix(stone, lipCol, lipCatch * (0.42 * tierLift + 0.12));

        stone *= mix(1.0, 0.62, aisles * 0.55);
        float3 vomitoriaCol = mix(float3(0.012, 0.012, 0.015), float3(0.10, 0.10, 0.11), uIsLight);
        stone = mix(stone, vomitoriaCol, vomitoria * 0.88);
        stone += (hash21(floor(pPx * safeRes.y * 0.65)) - 0.5) * 0.032;

        float bowlMask = (1.0 - smoothstep(0.004, tierSpan, dArena)) * smoothstep(0.0, 0.004, dArena);
        float smokeDrift = 1.0 - smoothstep(0.55, 0.92, fluid) * 0.45 * outFrac;
        col = mix(col, stone, bowlMask * smokeDrift * mix(0.96, 0.82, isRest));

        float innerMask = 1.0 - smoothstep(-0.0022, 0.0022, dArena);
        float3 pitFloor = float3(0.019, 0.019, 0.023);
        float wallShadow = smoothstep(-0.022, 0.0, dArena);
        pitFloor = mix(pitFloor, float3(0.008, 0.008, 0.010), wallShadow * 0.75);
        float innerBevel = 1.0 - smoothstep(0.0, 0.0018, abs(dArena + 0.015));
        pitFloor += float3(0.90, 0.89, 0.86) * innerBevel * 0.07;

        col = mix(col, pitFloor, innerMask);
    }

    float2 fragUp = float2(fragCoord.x, safeRes.y - fragCoord.y);
    col += (hash21(fragUp + fract(uTime * 12.0) * 120.0) - 0.5) * 0.055;
    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AgslHolder(source: String) {
    val shader: RuntimeShader = RuntimeShader(source)
    val brush: ShaderBrush = ShaderBrush(shader)
}

private data class ShaderInitResult(
    val holder: Any?,
    val mode: String,
    val error: String? = null
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createAgslResult(source: String): ShaderInitResult = try {
    ShaderInitResult(holder = AgslHolder(source), mode = "AGSL GPU", error = null)
} catch (t: Throwable) {
    ShaderInitResult(
        holder = null,
        mode = "Canvas",
        error = "${t.javaClass.simpleName}: ${t.message}"
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawDesertAgsl(
    holder: AgslHolder,
    w: Float,
    h: Float,
    t: Float,
    progress: Float,
    isLight: Float,
    stateFloat: Float,
    motionScale: Float
) {
    holder.shader.setFloatUniform("uRes", w, h)
    holder.shader.setFloatUniform("uTime", t)
    holder.shader.setFloatUniform("uProgress", progress)
    holder.shader.setFloatUniform("uIsLight", isLight)
    holder.shader.setFloatUniform("uState", stateFloat)
    holder.shader.setFloatUniform("uMotion", motionScale)
    drawRect(brush = holder.brush, size = size)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawGiediAgsl(
    holder: AgslHolder,
    w: Float,
    h: Float,
    t: Float,
    isLight: Float,
    stateFloat: Float,
    motionScale: Float,
    bursts: Array<InkBurst>
) {
    holder.shader.setFloatUniform("uRes", w, h)
    holder.shader.setFloatUniform("uTime", t)
    holder.shader.setFloatUniform("uIsLight", isLight)
    holder.shader.setFloatUniform("uState", stateFloat)
    holder.shader.setFloatUniform("uMotion", motionScale)
    holder.shader.setFloatUniform(
        "uBurst0",
        bursts[0].x,
        bursts[0].y,
        bursts[0].age.coerceAtMost(1f),
        bursts[0].strength
    )
    holder.shader.setFloatUniform(
        "uBurst1",
        bursts[1].x,
        bursts[1].y,
        bursts[1].age.coerceAtMost(1f),
        bursts[1].strength
    )
    holder.shader.setFloatUniform(
        "uBurst2",
        bursts[2].x,
        bursts[2].y,
        bursts[2].age.coerceAtMost(1f),
        bursts[2].strength
    )
    drawRect(brush = holder.brush, size = size)
}

@Composable
fun DuneBackground(
    visualTheme: VisualTheme,
    isLight: Boolean,
    stage: DuneStage,
    progress: Float,
    isPaused: Boolean,
    surgeTrigger: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDunePalette.current
    val safeProgress = progress.coerceIn(0f, 1f)
    val motionScale = 1.0f

    val spiceParticles = remember { createDeterministicSpice() }
    val bursts = remember { createInitialBursts() }
    val burstCursorRef = remember { intArrayOf(0) }
    val lastSurgeRef = remember { intArrayOf(surgeTrigger) }

    var simTime by remember { mutableFloatStateOf(0f) }
    var frameStep by remember { mutableIntStateOf(0) }

    val desertShaderResult = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            createAgslResult(DESERT_AGSL_SRC)
        } else {
            ShaderInitResult(holder = null, mode = "Canvas", error = null)
        }
    }
    val giediShaderResult = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            createAgslResult(GIEDI_AGSL_SRC)
        } else {
            ShaderInitResult(holder = null, mode = "Canvas", error = null)
        }
    }
    val desertShader: Any? = desertShaderResult.holder
    val giediShader: Any? = giediShaderResult.holder

    val activeShaderResult = if (visualTheme == VisualTheme.DESERT_HORIZON) {
        desertShaderResult
    } else {
        giediShaderResult
    }
    LaunchedEffect(visualTheme, activeShaderResult.mode, activeShaderResult.error) {
        DiagnosticsBridge.recorder?.recordShaderState(
            mode = activeShaderResult.mode,
            error = activeShaderResult.error
        )
    }

    val triPath = remember { Path() }
    val dunePath = remember { Path() }

    LaunchedEffect(surgeTrigger, visualTheme) {
        if (surgeTrigger != lastSurgeRef[0]) {
            lastSurgeRef[0] = surgeTrigger
            if (visualTheme == VisualTheme.GIEDI_PRIME) {
                var oldest = bursts[0]
                for (i in 1 until bursts.size) {
                    if (bursts[i].age > oldest.age) oldest = bursts[i]
                }
                val idx = burstCursorRef[0]++ % BURST_SPOTS.size
                val (sx, sy) = BURST_SPOTS[idx]
                oldest.x = sx
                oldest.y = 1.0f - sy
                oldest.age = 0.0f
                oldest.strength = 1.25f
                frameStep++
            }
        }
    }

    LaunchedEffect(isPaused, visualTheme, stage) {
        if (isPaused) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                    return@withFrameNanos
                }
                val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                simTime += dt
                if (!isPaused && dt > 0f) {
                    DiagnosticsBridge.recorder?.recordFrameSample(dt * 1000f)
                }

                when (visualTheme) {
                    VisualTheme.DESERT_HORIZON -> {
                        val speed = when (stage) {
                            DuneStage.REST -> 0.38f
                            DuneStage.HOME -> 0.62f
                            else -> 1.0f
                        } * motionScale
                        for (s in spiceParticles) {
                            s.x += s.vx * dt * speed
                            if (s.x > 1.02f) s.x = -0.02f
                            var ny = (s.y + s.vyBase * dt * speed) % 1.0f
                            if (ny < 0f) ny += 1.0f
                            s.y = ny
                        }
                    }

                    VisualTheme.GIEDI_PRIME -> {
                        val rate = when (stage) {
                            DuneStage.REST -> 0.07f
                            DuneStage.HOME -> 0.14f
                            else -> 0.22f
                        }
                        for (i in bursts.indices) {
                            val b = bursts[i]
                            b.age += dt * rate * motionScale
                            if (b.age > 1.05f && stage != DuneStage.REST) {
                                val idx = burstCursorRef[0]++ % BURST_SPOTS.size
                                val (sx, sy) = BURST_SPOTS[idx]
                                b.x = sx
                                b.y = if (stage == DuneStage.HOME) {
                                    0.12f + (i % 2) * 0.14f
                                } else {
                                    1.0f - sy
                                }
                                b.age = 0.0f
                                b.strength = if (stage == DuneStage.HOME) 0.95f else 1.1f
                            }
                        }
                    }
                }
                frameStep++
            }
        }
    }

    Box(
        modifier = modifier
            .background(palette.background)
            .clipToBounds()
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameStep + simTime inside DrawScope so paused frames stay static with zero burn
            @Suppress("UNUSED_VARIABLE")
            val tick = frameStep
            val t = simTime
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val stateFloat = stage.toShaderState()
            val lightFloat = if (isLight) 1f else 0f

            if (visualTheme == VisualTheme.DESERT_HORIZON) {
                val renderedAgsl = if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    desertShader != null
                ) {
                    drawDesertAgsl(
                        holder = desertShader as AgslHolder,
                        w = w,
                        h = h,
                        t = t,
                        progress = safeProgress,
                        isLight = lightFloat,
                        stateFloat = stateFloat,
                        motionScale = motionScale
                    )
                    true
                } else {
                    false
                }

                if (!renderedAgsl) {
                    drawDesertFallback(
                        isLight = isLight,
                        stage = stage,
                        progress = safeProgress,
                        t = t,
                        dunePath = dunePath
                    )
                }

                drawSpiceOverlay(
                    particles = spiceParticles,
                    isLight = isLight,
                    stage = stage,
                    t = t
                )
            } else {
                val renderedAgsl = if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    giediShader != null
                ) {
                    drawGiediAgsl(
                        holder = giediShader as AgslHolder,
                        w = w,
                        h = h,
                        t = t,
                        isLight = lightFloat,
                        stateFloat = stateFloat,
                        motionScale = motionScale,
                        bursts = bursts
                    )
                    true
                } else {
                    false
                }

                if (!renderedAgsl) {
                    drawGiediFallback(
                        isLight = isLight,
                        stage = stage,
                        t = t,
                        triPath = triPath
                    )
                }

                if (stage != DuneStage.HOME) {
                    drawGiediArenaOverlay(
                        stage = stage,
                        progress = safeProgress,
                        t = t,
                        motionScale = motionScale,
                        triPath = triPath
                    )
                }
            }
        }

        content()
    }
}

private fun DrawScope.drawDesertFallback(
    isLight: Boolean,
    stage: DuneStage,
    progress: Float,
    t: Float,
    dunePath: Path
) {
    val w = size.width
    val h = size.height
    val isHome = stage == DuneStage.HOME
    val isRest = stage == DuneStage.REST

    val skyTop = when {
        isRest && isLight -> Color(0xFFE0D9CC)
        isRest -> Color(0xFF0A0B0F)
        isLight -> Color(0xFFEDD9BC)
        else -> Color(0xFF0D0906)
    }
    val skyMid = if (isLight) Color(0xFFE6BD87) else Color(0xFF291409)
    val skyBot = when {
        isRest && isLight -> Color(0xFFBFAB94)
        isRest -> Color(0xFF2E241C)
        isLight -> Color(0xFFD69E61)
        else -> Color(0xFF612B11)
    }
    drawRect(
        brush = Brush.verticalGradient(
            0f to skyTop,
            0.48f to skyMid,
            1f to skyBot
        ),
        size = size
    )

    val sunX = if (isHome) w * (0.5f + sin(t * 0.18f) * 0.04f) else w * (0.20f + progress * 0.60f)
    val sunYNorm = when {
        isHome -> 0.28f + sin(t * 0.32f) * 0.018f
        isRest -> 0.33f + sin(progress * PI.toFloat()) * 0.06f
        stage == DuneStage.MANUAL -> 0.35f + sin(t * 0.85f) * 0.014f
        else -> 0.34f + sin(progress * PI.toFloat()) * 0.14f
    }
    val sunY = h * (1f - sunYNorm)
    val sunCenter = Offset(sunX, sunY)
    val sunGlowCol = if (isLight) Color(0xFFFFD485) else Color(0xFFF58029)
    val sunCoreCol = if (isLight) Color(0xFFFFFAE8) else Color(0xFFFFDBA3)
    val glowAlpha = if (isRest) 0.36f else 0.58f
    val discAlpha = when {
        isRest -> 0.65f
        isHome -> 0.72f
        else -> 0.94f
    }

    drawCircle(
        brush = Brush.radialGradient(
            0f to sunGlowCol.copy(alpha = glowAlpha),
            0.45f to sunGlowCol.copy(alpha = glowAlpha * 0.25f),
            1f to Color.Transparent,
            center = sunCenter,
            radius = h * 0.34f
        ),
        radius = h * 0.34f,
        center = sunCenter
    )
    drawCircle(
        color = sunCoreCol.copy(alpha = discAlpha),
        radius = h * 0.074f,
        center = sunCenter
    )

    val lift = if (isHome) 0.055f else 0f
    val drift = sin(t * 0.08f) * 0.015f

    // Layer 1: Distant hazy dune
    drawFallbackDune(
        path = dunePath,
        yLeft = h * (0.63f + lift + drift),
        c1y = h * (0.58f + lift),
        c2y = h * (0.68f + lift),
        yRight = h * (0.62f + lift - drift),
        topColor = if (isLight) Color(0xFFD6A166) else Color(0xFF753817),
        bottomColor = if (isLight) Color(0xFFA87040) else Color(0xFF2E160A)
    )
    // Layer 2: Midground sweeping dune
    drawFallbackDune(
        path = dunePath,
        yLeft = h * (0.74f + lift - drift),
        c1y = h * (0.79f + lift),
        c2y = h * (0.67f + lift),
        yRight = h * (0.73f + lift + drift),
        topColor = if (isLight) Color(0xFFC97D3B) else Color(0xFF8F4218),
        bottomColor = if (isLight) Color(0xFF783D1C) else Color(0xFF1F0D06)
    )
    // Layer 3: Foreground sand swell
    drawFallbackDune(
        path = dunePath,
        yLeft = h * (0.85f + lift * 0.7f),
        c1y = h * (0.80f + lift * 0.7f),
        c2y = h * (0.90f + lift * 0.7f),
        yRight = h * (0.84f + lift * 0.7f),
        topColor = if (isLight) Color(0xFF8F471F) else Color(0xFF5C260E),
        bottomColor = if (isLight) Color(0xFF3D1C0D) else Color(0xFF0D0603)
    )
}

private fun DrawScope.drawFallbackDune(
    path: Path,
    yLeft: Float,
    c1y: Float,
    c2y: Float,
    yRight: Float,
    topColor: Color,
    bottomColor: Color
) {
    val w = size.width
    val h = size.height
    path.reset()
    path.moveTo(0f, h)
    path.lineTo(0f, yLeft)
    path.cubicTo(w * 0.33f, c1y, w * 0.67f, c2y, w, yRight)
    path.lineTo(w, h)
    path.close()
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(topColor, bottomColor),
            startY = minOf(yLeft, c1y, c2y, yRight),
            endY = h
        )
    )
}

private fun DrawScope.drawSpiceOverlay(
    particles: Array<SpiceParticle>,
    isLight: Boolean,
    stage: DuneStage,
    t: Float
) {
    val w = size.width
    val h = size.height
    val ramp = if (isLight) SPICE_LIGHT_RAMP else SPICE_DARK_RAMP
    val stageAlpha = when (stage) {
        DuneStage.REST -> 0.62f
        DuneStage.HOME -> 0.80f
        else -> 1.0f
    }
    val dotPx = maxOf(1f, 1.dp.toPx())
    val dotSize = Size(dotPx, dotPx)

    for (i in particles.indices) {
        val s = particles[i]
        val wave = sin(t * s.waveFreq + s.phase + s.x * 5.0f) * s.waveAmp
        var py = (s.y + wave) % 1.0f
        if (py < 0f) py += 1.0f

        val cyc = 0.5f + 0.5f * sin(t * s.colorSpeed + s.colorPhase)
        val baseColor = when {
            cyc < 0.34f -> lerp(ramp[0], ramp[1], cyc / 0.34f)
            cyc < 0.72f -> lerp(ramp[1], ramp[2], (cyc - 0.34f) / 0.38f)
            else -> lerp(ramp[2], ramp[3], (cyc - 0.72f) / 0.28f)
        }
        val alpha = (0.34f + 0.66f * cyc) * (0.45f + 0.55f * s.layer) * stageAlpha
        drawRect(
            color = baseColor.copy(alpha = alpha.coerceIn(0f, 1f)),
            topLeft = Offset(round(s.x * w), round(py * h)),
            size = dotSize
        )
    }
}

private fun DrawScope.drawGiediFallback(
    isLight: Boolean,
    stage: DuneStage,
    t: Float,
    triPath: Path
) {
    val w = size.width
    val h = size.height
    val isHome = stage == DuneStage.HOME

    if (isLight) {
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFFEBE8E0),
                1f to Color(0xFFCBC7BD)
            ),
            size = size
        )
    } else {
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFF060607),
                0.5f to Color(0xFF0F0F12),
                1f to Color(0xFF060607)
            ),
            size = size
        )
    }

    val drift = sin(t * 0.22f) * w * 0.05f
    val plumeColor = if (isLight) Color(0xFF141416) else Color(0xFFDCDAD4)
    val plumeAlpha = if (isHome) 0.14f else 0.18f
    drawCircle(
        brush = Brush.radialGradient(
            0f to plumeColor.copy(alpha = plumeAlpha),
            1f to Color.Transparent,
            center = Offset(w * 0.5f + drift, if (isHome) h * 0.88f else h * 0.5f),
            radius = maxOf(w, h) * 0.55f
        ),
        radius = maxOf(w, h) * 0.55f,
        center = Offset(w * 0.5f + drift, if (isHome) h * 0.88f else h * 0.5f)
    )

    if (!isHome) {
        val baseDim = minOf(w, h * TRI_HEIGHT_SCALE)
        val cx = w * TRI_CX
        val cy = h * TRI_CY_FROM_TOP
        val rc = TRI_R_CORE_RATIO * baseDim
        val cr = TRI_CORNER_R_RATIO * baseDim
        val tierSpan = TRI_TIER_SPAN_RATIO * baseDim

        for (tier in 5 downTo 1) {
            val offsetR = cr + (tierSpan / 5f) * tier
            buildRoundedTriPath(triPath, cx, cy, rc, offsetR, steps = 96)
            val shade = if (isLight) {
                lerp(Color(0xFF3E3D3B), Color(0xFF1E1E20), tier / 5f)
            } else {
                lerp(Color(0xFF2E2D2B), Color(0xFF121215), tier / 5f)
            }
            drawPath(path = triPath, color = shade.copy(alpha = 0.72f))
        }

        // Inner sunken pitch-black pit
        buildRoundedTriPath(triPath, cx, cy, rc, cr, steps = 96)
        drawPath(path = triPath, color = Color(0xFF050506))
    }
}

private fun sampleRoundedTriPerimeter(
    cx: Float,
    cy: Float,
    rc: Float,
    cr: Float,
    u: Float
): Offset {
    val v0x = cx
    val v0y = cy - rc
    val v1x = cx + SQRT3_OVER_2 * rc
    val v1y = cy + 0.5f * rc
    val v2x = cx - SQRT3_OVER_2 * rc
    val v2y = cy + 0.5f * rc

    val l = SQRT3 * rc
    val aLen = (2f * PI.toFloat() / 3f) * cr
    val halfA = aLen * 0.5f
    val total = 3f * l + 3f * aLen

    var d = (((u % 1f) + 1f) % 1f) * total

    // 1. Right half of top arc around v0: -pi/2 -> -pi/6
    if (d <= halfA) {
        val a = -PI.toFloat() / 2f + (d / halfA) * (PI.toFloat() / 3f)
        return Offset(v0x + cos(a) * cr, v0y + sin(a) * cr)
    }
    d -= halfA

    // 2. Right straight wall: v0 -> v1 offset by outward normal (sqrt(3)/2, -0.5)
    if (d <= l) {
        val f = d / l
        val nx = SQRT3_OVER_2 * cr
        val ny = -0.5f * cr
        return Offset(v0x + (v1x - v0x) * f + nx, v0y + (v1y - v0y) * f + ny)
    }
    d -= l

    // 3. Bottom-right arc around v1: -pi/6 -> +pi/2
    if (d <= aLen) {
        val a = -PI.toFloat() / 6f + (d / aLen) * (2f * PI.toFloat() / 3f)
        return Offset(v1x + cos(a) * cr, v1y + sin(a) * cr)
    }
    d -= aLen

    // 4. Bottom straight wall: v1 -> v2 offset by outward normal (0, 1)
    if (d <= l) {
        val f = d / l
        return Offset(v1x + (v2x - v1x) * f, v1y + (v2y - v1y) * f + cr)
    }
    d -= l

    // 5. Bottom-left arc around v2: +pi/2 -> 7*pi/6
    if (d <= aLen) {
        val a = PI.toFloat() / 2f + (d / aLen) * (2f * PI.toFloat() / 3f)
        return Offset(v2x + cos(a) * cr, v2y + sin(a) * cr)
    }
    d -= aLen

    // 6. Left straight wall: v2 -> v0 offset by outward normal (-sqrt(3)/2, -0.5)
    if (d <= l) {
        val f = d / l
        val nx = -SQRT3_OVER_2 * cr
        val ny = -0.5f * cr
        return Offset(v2x + (v0x - v2x) * f + nx, v2y + (v0y - v2y) * f + ny)
    }
    d -= l

    // 7. Left half of top arc around v0: 7*pi/6 -> 3*pi/2
    val f = (d / halfA).coerceAtMost(1f)
    val a = (7f * PI.toFloat()) / 6f + f * (PI.toFloat() / 3f)
    return Offset(v0x + cos(a) * cr, v0y + sin(a) * cr)
}

private fun buildRoundedTriPath(
    path: Path,
    cx: Float,
    cy: Float,
    rc: Float,
    cr: Float,
    steps: Int = 144
) {
    path.reset()
    for (i in 0..steps) {
        val p = sampleRoundedTriPerimeter(cx, cy, rc, cr, i.toFloat() / steps.toFloat())
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
}

private fun DrawScope.drawGiediArenaOverlay(
    stage: DuneStage,
    progress: Float,
    t: Float,
    motionScale: Float,
    triPath: Path
) {
    val w = size.width
    val h = size.height
    val isRest = stage == DuneStage.REST
    val isManual = stage == DuneStage.MANUAL

    val baseDim = minOf(w, h * TRI_HEIGHT_SCALE)
    val cx = w * TRI_CX
    val cy = h * TRI_CY_FROM_TOP
    val rc = TRI_R_CORE_RATIO * baseDim
    val cr = TRI_CORNER_R_RATIO * baseDim

    buildRoundedTriPath(triPath, cx, cy, rc, cr, steps = 144)
    drawPath(
        path = triPath,
        color = Color(0x33F2F0EB),
        style = Stroke(
            width = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    val traceStroke = Stroke(
        width = (if (isRest) 1.8.dp else 2.4.dp).toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    if (isManual) {
        val startU = (t * 0.14f * motionScale) % 1.0f
        val lenU = 0.22f
        val steps = 40
        triPath.reset()
        for (i in 0..steps) {
            val p = sampleRoundedTriPerimeter(cx, cy, rc, cr, startU + (i.toFloat() / steps) * lenU)
            if (i == 0) triPath.moveTo(p.x, p.y) else triPath.lineTo(p.x, p.y)
        }
        drawPath(
            path = triPath,
            color = Color.White,
            style = traceStroke
        )
    } else {
        val rem = (1.0f - progress).coerceAtLeast(0f)
        if (rem > 0.002f) {
            val steps = 120
            triPath.reset()
            for (i in 0..steps) {
                val p = sampleRoundedTriPerimeter(cx, cy, rc, cr, (i.toFloat() / steps) * rem)
                if (i == 0) triPath.moveTo(p.x, p.y) else triPath.lineTo(p.x, p.y)
            }
            drawPath(
                path = triPath,
                color = Color.White,
                style = traceStroke
            )

            val tip = sampleRoundedTriPerimeter(cx, cy, rc, cr, rem)
            drawCircle(
                color = Color.White,
                radius = 2.8.dp.toPx(),
                center = tip
            )
        }
    }
}
