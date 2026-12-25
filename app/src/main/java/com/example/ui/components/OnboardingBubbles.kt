package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalFolioPalette

enum class TourTarget {
    OPEN_PDF_FAB,
    RECENT_DOC_AREA,
    ROW_ACTIONS,
    TOP_BAR_TOOLS
}

private data class TourStepSpec(
    val target: TourTarget,
    val title: String,
    val body: String,
    val showActionPreview: Boolean = false
)

@Composable
fun OnboardingBubbles(
    targets: Map<TourTarget, Rect>,
    onComplete: () -> Unit
) {
    BackHandler(onBack = onComplete)

    val palette = LocalFolioPalette.current
    val density = LocalDensity.current

    val steps = listOf(
        TourStepSpec(
            target = TourTarget.OPEN_PDF_FAB,
            title = stringResource(R.string.onboarding_step1_title),
            body = stringResource(R.string.onboarding_step1_body)
        ),
        TourStepSpec(
            target = TourTarget.RECENT_DOC_AREA,
            title = stringResource(R.string.onboarding_step2_title),
            body = stringResource(R.string.onboarding_step2_body)
        ),
        TourStepSpec(
            target = TourTarget.ROW_ACTIONS,
            title = stringResource(R.string.onboarding_step3_title),
            body = stringResource(R.string.onboarding_step3_body),
            showActionPreview = true
        ),
        TourStepSpec(
            target = TourTarget.TOP_BAR_TOOLS,
            title = stringResource(R.string.onboarding_step4_title),
            body = stringResource(R.string.onboarding_step4_body)
        )
    )

    var index by remember { mutableIntStateOf(0) }
    val step = steps[index]
    val isLast = index == steps.lastIndex

    val rawTargetRect = targets[step.target]
        ?: if (step.target == TourTarget.ROW_ACTIONS) targets[TourTarget.RECENT_DOC_AREA] else null

    val padPx = with(density) { 8.dp.toPx() }
    val desiredRect = rawTargetRect?.let {
        Rect(
            left = (it.left - padPx).coerceAtLeast(0f),
            top = (it.top - padPx).coerceAtLeast(0f),
            right = it.right + padPx,
            bottom = it.bottom + padPx
        )
    } ?: Rect.Zero

    val animatedRect by animateRectAsState(
        targetValue = desiredRect,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "spotlight_rect"
    )

    val pulseTransition = rememberInfiniteTransition(label = "spotlight_pulse")
    val pulseProgress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val floatY by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )

    var overlayOriginY by remember { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayOriginY = coords.positionInRoot().y.toInt()
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                if (isLast) onComplete() else index++
            }
            .testTag("onboarding_overlay")
    ) {
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val hasSpot = !animatedRect.isEmpty && animatedRect.width > 4f && animatedRect.height > 4f
        val targetCenterY = if (hasSpot) animatedRect.center.y - overlayOriginY else screenHeightPx * 0.5f
        val placeCardAbove = hasSpot && targetCenterY > screenHeightPx * 0.52f

        // Dimmed scrim with transparent rounded spotlight cutout + pulsing accent highlight
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.62f))
            if (hasSpot) {
                val topLeft = Offset(animatedRect.left, animatedRect.top - overlayOriginY)
                val rectSize = Size(animatedRect.width, animatedRect.height)
                val corner = 18.dp.toPx()

                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = CornerRadius(corner, corner),
                    blendMode = BlendMode.Clear
                )

                val expansion = (2.dp + 4.dp * pulseProgress).toPx()
                drawRoundRect(
                    color = palette.accent.copy(alpha = 0.35f + 0.45f * (1f - pulseProgress)),
                    topLeft = Offset(topLeft.x - expansion, topLeft.y - expansion),
                    size = Size(rectSize.width + expansion * 2f, rectSize.height + expansion * 2f),
                    cornerRadius = CornerRadius(corner + expansion, corner + expansion),
                    style = Stroke(width = 2.5.dp.toPx())
                )

                drawRoundRect(
                    color = palette.accent,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        if (hasSpot) {
            val badgeX = with(density) {
                (animatedRect.center.x - 16.dp.toPx())
                    .coerceIn(12.dp.toPx(), (maxWidth.toPx() - 44.dp.toPx()).coerceAtLeast(12.dp.toPx()))
                    .toInt()
            }
            val badgeY = with(density) {
                val rawY = if (placeCardAbove) {
                    animatedRect.top - overlayOriginY - 36.dp.toPx()
                } else {
                    animatedRect.bottom - overlayOriginY + 8.dp.toPx()
                }
                rawY.coerceIn(16.dp.toPx(), (maxHeight.toPx() - 48.dp.toPx()).coerceAtLeast(16.dp.toPx())).toInt()
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(badgeX, badgeY) }
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.TouchApp,
                    contentDescription = null,
                    tint = palette.canvas,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        val cardAlignment = when {
            !hasSpot -> Alignment.Center
            placeCardAbove -> Alignment.TopCenter
            else -> Alignment.BottomCenter
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = cardAlignment
        ) {
            val extraTopPadding = if (!placeCardAbove && hasSpot) {
                with(density) {
                    ((animatedRect.bottom - overlayOriginY) - 24.dp.toPx())
                        .coerceIn(0f, screenHeightPx * 0.42f)
                        .toDp()
                }
            } else 0.dp

            val extraBottomPadding = if (placeCardAbove && hasSpot) {
                with(density) {
                    ((screenHeightPx - (animatedRect.top - overlayOriginY)) + 12.dp.toPx())
                        .coerceIn(0f, screenHeightPx * 0.35f)
                        .toDp()
                }
            } else 0.dp

            Surface(
                modifier = Modifier
                    .padding(top = extraTopPadding, bottom = extraBottomPadding)
                    .widthIn(max = 460.dp)
                    .offset(y = floatY.dp)
                    .clickable(
                        enabled = false,
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {},
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                shadowElevation = 14.dp,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.32f))
            ) {
                AnimatedContent(
                    targetState = index,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "tour_card_content"
                ) { activeIndex ->
                    val activeStep = steps[activeIndex]
                    val activeIsLast = activeIndex == steps.lastIndex
                    Column(
                        modifier = Modifier.padding(
                            start = 18.dp,
                            end = 8.dp,
                            top = 12.dp,
                            bottom = 16.dp
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = stringResource(
                                            R.string.onboarding_step_counter,
                                            activeIndex + 1,
                                            steps.size
                                        ),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent
                                    )
                                    Text(
                                        text = activeStep.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink
                                    )
                                }
                            }
                            IconButton(
                                onClick = onComplete,
                                modifier = Modifier.testTag("onboarding_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = palette.inkMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = activeStep.body,
                            fontSize = 13.sp,
                            color = palette.inkMuted,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(end = 12.dp)
                        )

                        if (activeStep.showActionPreview) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 12.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceSubtle)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ActionLegendItem(
                                    icon = Icons.Outlined.CheckCircle,
                                    label = stringResource(R.string.status_processed)
                                )
                                ActionLegendItem(
                                    icon = Icons.Outlined.MoreVert,
                                    label = stringResource(R.string.action_more_options)
                                )
                                ActionLegendItem(
                                    icon = Icons.Outlined.Folder,
                                    label = stringResource(R.string.action_folder)
                                )
                                ActionLegendItem(
                                    icon = Icons.Outlined.Delete,
                                    label = stringResource(R.string.action_delete)
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 12.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                steps.indices.forEach { i ->
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(if (i == activeIndex) 18.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (i == activeIndex) palette.accent
                                                else palette.inkMuted.copy(alpha = 0.3f)
                                            )
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!activeIsLast) {
                                    TextButton(
                                        onClick = onComplete,
                                        modifier = Modifier.testTag("onboarding_skip_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_skip),
                                            color = palette.inkMuted,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                Button(
                                    onClick = { if (activeIsLast) onComplete() else index++ },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.canvas
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier.testTag("onboarding_next_button")
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (activeIsLast) R.string.action_start else R.string.action_next
                                        ),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionLegendItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    val palette = LocalFolioPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = palette.ink
        )
    }
}
