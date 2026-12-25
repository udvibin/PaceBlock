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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
                text = "Choose the animated background and mood.",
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
                AppearanceOptionPill(
                    label = "Desert Horizon",
                    selected = visualTheme == VisualTheme.DESERT_HORIZON,
                    onClick = { onSelectTheme(VisualTheme.DESERT_HORIZON) },
                    modifier = Modifier.weight(1f)
                )
                AppearanceOptionPill(
                    label = "Giedi Prime",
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
