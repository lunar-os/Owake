package com.owake.alarm.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.input.CouiHapticFeedback
import com.itos.coui.input.performCouiHapticFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.switch.Switch
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.Alarm
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.MissionType
import com.owake.alarm.data.VisualEffectsLevel
import com.owake.alarm.ui.theme.LocalVisualEffectsLevel
import com.owake.alarm.ui.theme.OwakeColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlarmCard(
    alarm: Alarm,
    is24Hour: Boolean,
    editMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = CouiTheme.isDark
    val pageColors = CouiPageDefaults.themeColors()
    val visualEffects = LocalVisualEffectsLevel.current
    val effectsEnabled = visualEffects != VisualEffectsLevel.OFF
    val fullEffects = visualEffects == VisualEffectsLevel.FULL
    val view = LocalView.current
    val density = LocalDensity.current

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Elastic follow-finger stretch & squash — zero coroutine churn, zero recompositions (read in graphicsLayer)!
    var targetStretchX by remember { mutableFloatStateOf(1f) }
    var targetStretchY by remember { mutableFloatStateOf(1f) }
    var targetOffsetX by remember { mutableFloatStateOf(0f) }
    var targetOffsetY by remember { mutableFloatStateOf(0f) }
    val elasticSpring = remember { spring<Float>(dampingRatio = 0.58f, stiffness = 440f) }
    val stretchXState = animateFloatAsState(targetStretchX, elasticSpring, label = "card_sx")
    val stretchYState = animateFloatAsState(targetStretchY, elasticSpring, label = "card_sy")
    val dragOffsetXState = animateFloatAsState(targetOffsetX, elasticSpring, label = "card_ox")
    val dragOffsetYState = animateFloatAsState(targetOffsetY, elasticSpring, label = "card_oy")
    val maxDragPx = with(density) { 5.5.dp.toPx() }

    val elasticModifier = if (effectsEnabled) {
        Modifier.pointerInput(fullEffects) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val startPos = down.position
                targetStretchX = if (fullEffects) 1.012f else 1.006f
                targetStretchY = if (fullEffects) 0.988f else 0.994f
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val active = event.changes.firstOrNull { it.id == down.id }
                        if (active == null || !active.pressed) break
                        val dx = active.position.x - startPos.x
                        val dy = active.position.y - startPos.y
                        val clampedX = (sign(dx) * sqrt(abs(dx)) * 0.5f).coerceIn(-maxDragPx, maxDragPx)
                        val clampedY = (sign(dy) * sqrt(abs(dy)) * 0.4f).coerceIn(-maxDragPx * 0.7f, maxDragPx * 0.7f)
                        targetOffsetX = clampedX
                        targetOffsetY = clampedY
                        if (fullEffects) {
                            targetStretchX = 1.010f + (abs(clampedX) / maxDragPx) * 0.022f
                            targetStretchY = 0.990f + (abs(clampedY) / maxDragPx) * 0.020f
                        }
                    }
                } finally {
                    targetStretchX = 1f
                    targetStretchY = 1f
                    targetOffsetX = 0f
                    targetOffsetY = 0f
                }
            }
        }
    } else {
        Modifier
    }

    // Authentic ColorOS 17 finger-tracking spotlight (API 33+, Full effects only, zero idle GPU cost)
    val spotlightPair = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && fullEffects) {
        rememberCouiSpotlight(
            interactive = true,
            preset = SpotlightPreset.OpaqueMedium1,
            dark = dark,
        )
    } else null

    // Read inside draw phase (ZERO recompositions while press highlight animates!)
    val rimGlowAlphaState = animateFloatAsState(
        targetValue = when {
            !effectsEnabled -> 0f
            isPressed -> if (dark) 0.44f else 0.34f
            alarm.enabled -> if (dark) 0.22f else 0.14f
            else -> if (dark) 0.11f else 0.07f
        },
        animationSpec = tween(160),
        label = "card_rim_glow",
    )

    val (timeText, amPmText) = remember(alarm.hour, alarm.minute, is24Hour) {
        MissionLogic.formatTimeParts(alarm.hour, alarm.minute, is24Hour)
    }

    val activeTextColor = if (dark) OwakeColors.DarkTextPrimary else OwakeColors.LightTextPrimary
    val mutedTextColor = if (dark) OwakeColors.DarkTextDisabled else OwakeColors.LightTextDisabled
    val subtitleActiveColor = if (dark) OwakeColors.DarkTextSecondary else OwakeColors.LightTextSecondary

    val timeColor by animateColorAsState(
        targetValue = if (alarm.enabled) activeTextColor else mutedTextColor,
        animationSpec = tween(180),
        label = "alarm_time_color",
    )
    val subColor by animateColorAsState(
        targetValue = if (alarm.enabled) subtitleActiveColor else mutedTextColor,
        animationSpec = tween(180),
        label = "alarm_sub_color",
    )

    val scheduleText = remember(alarm.repeatDays, alarm.label) {
        buildString {
            append(MissionLogic.formatRepeatDays(alarm.repeatDays))
            if (alarm.label.isNotBlank()) {
                append(" · ")
                append(alarm.label.trim())
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
                scaleX = stretchXState.value
                scaleY = stretchYState.value
                translationX = dragOffsetXState.value
                translationY = dragOffsetYState.value
            }
            .clip(OwakeShapes.Card)
            .background(pageColors.card)
            .then(spotlightPair?.first ?: Modifier)
            .drawWithContent {
                drawContent()
                spotlightPair?.second?.invoke(this)
                // Native ColorOS 17 vertical top-to-bottom specular contour rim (drawn in draw phase = 0 recompositions)
                val alpha = rimGlowAlphaState.value
                if (alpha > 0.005f) {
                    val topColor = if (dark) {
                        Color.White.copy(alpha = alpha)
                    } else {
                        Color.White.copy(alpha = (alpha * 2.6f).coerceAtMost(0.92f))
                    }
                    val midColor = if (dark) {
                        Color.White.copy(alpha = alpha * 0.08f)
                    } else {
                        Color.Black.copy(alpha = alpha * 0.14f)
                    }
                    val bottomColor = if (dark) {
                        Color.White.copy(alpha = alpha * 0.52f)
                    } else {
                        Color.Black.copy(alpha = alpha * 0.36f)
                    }
                    val outline = OwakeShapes.Card.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        brush = Brush.verticalGradient(
                            0.0f to topColor,
                            0.36f to midColor,
                            0.64f to midColor,
                            1.0f to bottomColor,
                        ),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }
            .then(elasticModifier)
            .couiButtonFeedback(dark = dark, interactionSource = interactionSource, enabled = true, list = true)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .defaultMinSize(minHeight = 88.dp)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.offset(x = (-1.5).dp),
                ) {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontSize = 34.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.6).sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both,
                            ),
                        ),
                        color = timeColor,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                    if (amPmText != null) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = amPmText,
                            style = TextStyle(
                                fontSize = 14.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.2.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                            ),
                            color = subColor,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                }

                Spacer(Modifier.height(7.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = scheduleText,
                        style = TextStyle(
                            fontSize = 13.5.sp,
                            lineHeight = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both,
                            ),
                        ),
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .offset(y = (-0.5).dp),
                    )
                    if (alarm.missions.isNotEmpty()) {
                        InlineMissionBadge(
                            missions = alarm.missions,
                            scanItemName = alarm.scanItemName,
                            enabled = alarm.enabled,
                            dark = dark,
                        )
                    }
                }
            }

            Spacer(Modifier.width(14.dp))

            // Sequential non-overlapping Switch <-> Checkbox morph with zero clipping
            Box(
                modifier = Modifier.width(56.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                AnimatedContent(
                    targetState = editMode,
                    transitionSpec = {
                        ((fadeIn(tween(160, delayMillis = 55)) +
                            scaleIn(spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium), initialScale = 0.78f)) togetherWith
                            (fadeOut(tween(65)) + scaleOut(tween(75), targetScale = 0.80f)))
                            .using(SizeTransform(clip = false))
                    },
                    contentAlignment = Alignment.CenterEnd,
                    label = "edit_mode_control_morph",
                ) { isEditing ->
                    if (isEditing) {
                        Checkbox(
                            checked = selected,
                            enabled = true,
                        )
                    } else {
                        Switch(
                            checked = alarm.enabled,
                            onCheckedChange = { checked ->
                                view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                                onToggleEnabled(checked)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineMissionBadge(
    missions: Set<MissionType>,
    scanItemName: String?,
    enabled: Boolean,
    dark: Boolean,
) {
    val accent = CouiTheme.colorScheme.controlAccent
    val ordered = remember(missions) {
        listOf(MissionType.QR_CODE, MissionType.SCAN_ITEM, MissionType.MAKE_BED)
            .filter { it in missions }
    }
    val (icon, label) = if (ordered.size > 1) {
        Icons.Outlined.Shuffle to ordered.joinToString(" · ") { MissionLogic.missionShortLabel(it) }
    } else {
        val only = ordered.first()
        missionIcon(only) to when (only) {
            MissionType.QR_CODE -> "QR"
            MissionType.SCAN_ITEM -> scanItemName?.take(14) ?: "Item"
            MissionType.MAKE_BED -> "Make bed"
        }
    }

    val tint = if (enabled) accent else if (dark) Color(0x66FFFFFF) else Color(0x55000000)
    val bg = if (enabled) {
        accent.copy(alpha = if (dark) 0.16f else 0.14f)
    } else {
        if (dark) Color(0x14FFFFFF) else Color(0x0D000000)
    }

    Row(
        modifier = Modifier
            .clip(CouiCapsuleShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = label,
            style = TextStyle(
                fontSize = 11.5.sp,
                lineHeight = 11.5.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun missionIcon(type: MissionType): ImageVector = when (type) {
    MissionType.QR_CODE -> OwakeIcons.QrCode
    MissionType.SCAN_ITEM -> OwakeIcons.RecogniseObject
    MissionType.MAKE_BED -> Icons.Outlined.Bed
}
