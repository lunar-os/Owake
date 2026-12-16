package com.owake.alarm.ui.mission

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icons.CouiIcons
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.ActiveMissionPlan
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.MissionType
import com.owake.alarm.ui.components.OwakeIcons
import com.owake.alarm.vision.VisionEngineStatus
import kotlinx.coroutines.delay
import java.time.LocalTime

@Composable
fun RingingScreen(
    plan: ActiveMissionPlan,
    visionStatus: VisionEngineStatus,
    failsafeEnabled: Boolean,
    onStartMission: () -> Unit,
    onDismissDirect: () -> Unit,
    onSnooze: () -> Unit,
    onOpenFailsafe: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val accent = CouiTheme.colorScheme.controlAccent

    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1_000L)
        }
    }

    val (timeText, amPmText) = MissionLogic.formatTimeParts(now.hour, now.minute, is24Hour)
    val canSnooze = plan.snoozeEnabled && plan.snoozeCount < plan.maxSnoozes

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Subtle ColorOS 17 luminous ambient orb backdrop (static GPU gradient, zero battery waste)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0B0F), Color(0xFF000000)),
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.24f),
                    radius = size.width * 0.85f,
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.24f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.86f),
                    radius = size.width * 0.65f,
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.5f, size.height * 0.86f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Only shown during manual "Test alarm now" previews; real alarms have no bypass!
            if (plan.isTestRun) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "End test",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xCCFFFFFF),
                        modifier = Modifier
                            .clip(CouiCapsuleShape)
                            .background(Color(0x8828282C))
                            .border(1.dp, Color(0x33FFFFFF), CouiCapsuleShape)
                            .clickable(onClick = onDismissDirect)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            } else {
                Spacer(Modifier.height(24.dp))
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = plan.alarmLabel.ifBlank { "Owake Alarm" },
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xB8FFFFFF),
            )

            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = timeText,
                    fontSize = 76.sp,
                    lineHeight = 82.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-2).sp,
                    color = Color.White,
                )
                if (amPmText != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = amPmText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color(0x99FFFFFF),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            // Frosted mission brief card with luminous 1px specular rim
            if (plan.missionType != null) {
                val (mIcon, mTitle, mSubtitle) = when (plan.missionType) {
                    MissionType.QR_CODE -> Triple(
                        OwakeIcons.QrCode,
                        "Scan QR Code",
                        "Scan ${plan.targetQrLabel ?: "your registered QR code"} to stop the alarm",
                    )
                    MissionType.SCAN_ITEM -> Triple(
                        OwakeIcons.RecogniseObject,
                        "Scan: ${plan.targetItemName ?: "Item"}",
                        "Find this object and photograph it with your camera",
                    )
                    MissionType.MAKE_BED -> Triple(
                        Icons.Outlined.Bed,
                        "Make Your Bed",
                        "Tidy your blankets & pillows, then snap a quick photo",
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CouiShape(26.dp, 3f))
                        .background(Color(0x991E1E22))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0x45FFFFFF), Color(0x14FFFFFF), Color(0x30FFFFFF)),
                            ),
                            shape = CouiShape(26.dp, 3f),
                        )
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (plan.wasRandomized) {
                            Row(
                                modifier = Modifier
                                    .clip(CouiCapsuleShape)
                                    .background(accent.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shuffle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Randomly chosen mission",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        Icon(
                            imageVector = mIcon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = mTitle,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = mSubtitle,
                            fontSize = 14.sp,
                            color = Color(0xA6FFFFFF),
                            textAlign = TextAlign.Center,
                        )

                        // Show local AI pre-warm readiness pill for vision missions
                        if (plan.missionType == MissionType.MAKE_BED || plan.missionType == MissionType.SCAN_ITEM) {
                            Spacer(Modifier.height(12.dp))
                            val (statusText, statusColor) = when (visionStatus) {
                                is VisionEngineStatus.Ready -> "Local vision ready (${visionStatus.backendLabel})" to Color(0xFF4ADE80)
                                is VisionEngineStatus.Warming -> "Pre-warming ${visionStatus.modelName}..." to Color(0xB8FFFFFF)
                                is VisionEngineStatus.Error -> visionStatus.message to Color(0xFFFF8A80)
                                VisionEngineStatus.Idle -> "Offline vision standby" to Color(0x88FFFFFF)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (visionStatus is VisionEngineStatus.Ready) {
                                        Icons.Outlined.CheckCircle
                                    } else {
                                        CouiIcons.Outlined.WandSpark
                                    },
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = statusText,
                                    fontSize = 12.sp,
                                    color = statusColor,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Primary luminous CTA
            CouiButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                onClick = if (plan.missionType != null) onStartMission else onDismissDirect,
                style = CouiButtonStyle.Primary,
            ) {
                if (plan.missionType != null) {
                    Icon(
                        imageVector = CouiIcons.Outlined.Camera,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Start Mission",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    Text(
                        text = "Dismiss Alarm",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (canSnooze) {
                Spacer(Modifier.height(14.dp))
                val snoozeSource = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(CouiCapsuleShape)
                        .background(Color(0xB3222226))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(listOf(Color(0x38FFFFFF), Color(0x14FFFFFF))),
                            shape = CouiCapsuleShape,
                        )
                        .couiButtonFeedback(dark = true, interactionSource = snoozeSource, enabled = true)
                        .clickable(snoozeSource, indication = null, onClick = onSnooze),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Snooze,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Snooze · ${plan.snoozeMinutes} min (${plan.maxSnoozes - plan.snoozeCount} left)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }

            if (failsafeEnabled && plan.missionType != null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Camera unavailable? Use math failsafe",
                    fontSize = 13.sp,
                    color = Color(0x78FFFFFF),
                    modifier = Modifier
                        .clip(CouiCapsuleShape)
                        .clickable(onClick = onOpenFailsafe)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
