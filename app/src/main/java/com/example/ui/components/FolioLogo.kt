package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalFolioPalette
import com.example.ui.theme.LogoAccentBlue
import com.example.ui.theme.LogoBackSheet
import com.example.ui.theme.LogoCardBg
import com.example.ui.theme.LogoFrontSheet
import com.example.ui.theme.LogoLinePrimary
import com.example.ui.theme.LogoLineSecondary
import kotlinx.coroutines.delay

@Composable
fun FolioLogo(
    modifier: Modifier = Modifier,
    progress: Float = 1f
) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 512f
        drawRoundRect(
            color = LogoCardBg,
            size = Size(512f * s, 512f * s),
            cornerRadius = CornerRadius(118f * s)
        )
        drawRoundRect(
            color = LogoBackSheet,
            topLeft = Offset(148f * s, 84f * s),
            size = Size(240f * s, 312f * s),
            cornerRadius = CornerRadius(28f * s)
        )
        drawRoundRect(
            color = LogoAccentBlue.copy(alpha = 0.32f),
            topLeft = Offset(148f * s, 84f * s),
            size = Size(240f * s, 312f * s),
            cornerRadius = CornerRadius(28f * s),
            style = Stroke(10f * s)
        )

        val front = Path().apply {
            moveTo(152f * s, 108f * s)
            lineTo(304f * s, 108f * s)
            lineTo(372f * s, 176f * s)
            lineTo(372f * s, 392f * s)
            lineTo(344f * s, 420f * s)
            lineTo(152f * s, 420f * s)
            lineTo(124f * s, 392f * s)
            lineTo(124f * s, 136f * s)
            close()
        }
        drawPath(front, LogoFrontSheet)
        drawPath(front, LogoAccentBlue, style = Stroke(16f * s, join = StrokeJoin.Round))
        drawPath(
            path = Path().apply {
                moveTo(300f * s, 110f * s)
                lineTo(300f * s, 180f * s)
                lineTo(370f * s, 180f * s)
            },
            color = LogoAccentBlue,
            style = Stroke(14f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        fun seg(a: Float, b: Float) = ((progress - a) / (b - a)).coerceIn(0f, 1f)
        val p1 = seg(0.15f, 0.55f)
        val p2 = seg(0.30f, 0.70f)
        val p3 = seg(0.45f, 0.85f)
        val p4 = seg(0.60f, 1.0f)

        if (p1 > 0f) {
            drawLine(
                color = LogoLinePrimary,
                start = Offset(174f * s, 218f * s),
                end = Offset((174f + 114f * p1) * s, 218f * s),
                strokeWidth = 20f * s,
                cap = StrokeCap.Round
            )
        }
        if (p2 > 0f) {
            drawLine(
                color = LogoLineSecondary,
                start = Offset(174f * s, 268f * s),
                end = Offset((174f + 148f * p2) * s, 268f * s),
                strokeWidth = 18f * s,
                cap = StrokeCap.Round
            )
        }
        if (p3 > 0f) {
            drawLine(
                color = LogoLineSecondary,
                start = Offset(174f * s, 318f * s),
                end = Offset((174f + 128f * p3) * s, 318f * s),
                strokeWidth = 18f * s,
                cap = StrokeCap.Round
            )
        }
        if (p4 > 0f) {
            drawLine(
                color = LogoAccentBlue,
                start = Offset(174f * s, 368f * s),
                end = Offset((174f + 72f * p4) * s, 368f * s),
                strokeWidth = 20f * s,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun WelcomeSplash(onComplete: () -> Unit) {
    val palette = LocalFolioPalette.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 1050, easing = FastOutSlowInEasing))
        delay(220)
        onComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onComplete
            )
            .testTag("welcome_splash"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FolioLogo(
                modifier = Modifier
                    .size(88.dp)
                    .scale(0.88f + 0.12f * progress.value)
                    .alpha(progress.value.coerceAtLeast(0.15f)),
                progress = progress.value
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.app_brand_short),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = palette.ink
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.ink.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.value)
                        .height(3.dp)
                        .background(palette.accent)
                )
            }
        }
    }
}
