package com.hussain.carmind.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.preferences.ShiftLightDisplayStyle
import com.hussain.carmind.domain.alerts.ActiveConditionalAlert
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.ui.state.EndOfTripPopupState
import com.hussain.carmind.ui.state.ShiftLightUiState
import com.hussain.carmind.ui.state.SportModeState
import com.hussain.carmind.ui.state.WarmUpBannerPhase
import com.hussain.carmind.ui.state.WarmUpBannerState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarThemePresets
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.LocalCarLiteGraphics
import com.hussain.carmind.ui.theme.Typography
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Non-interactive RPM Shift Light overlay supporting:
 * 1) F1 Top LED Bar (green -> yellow -> flashing red/blue at redline)
 * 2) Full-Screen Border Flash (glowing perimeter frame without obstructing center gauges)
 */
@Composable
fun ShiftLightOverlay(
    shiftLight: ShiftLightUiState,
    modifier: Modifier = Modifier
) {
    if (!shiftLight.isVisible) return

    val flashColor = CarThemePresets.parseColorOrDefault(
        shiftLight.flashColorHex,
        CarColors.Crimson
    )
    val liteMode = LocalCarLiteGraphics.current
    val effectiveFlashAlpha = if (shiftLight.isRedlineFlashing && !liteMode) {
        val pulseTransition = rememberInfiniteTransition(label = "ShiftLightFlash")
        val flashPhase by pulseTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 110),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ShiftLightFlashAlpha"
        )
        flashPhase
    } else {
        1f
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (shiftLight.displayStyle) {
            ShiftLightDisplayStyle.F1_TOP_BAR -> {
                val litLeds = when {
                    shiftLight.isRedlineFlashing -> 10
                    shiftLight.currentRpm < shiftLight.startRpm -> 0
                    else -> (shiftLight.progress * 10f).roundToInt().coerceIn(0, 10)
                }
                if (litLeds > 0 || shiftLight.isWarningZone) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = CarColors.Surface.copy(alpha = 0.92f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (shiftLight.isRedlineFlashing) {
                                flashColor.copy(alpha = effectiveFlashAlpha)
                            } else {
                                CarColors.Border
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until 10) {
                                val baseLedColor = when {
                                    i < 4 -> CarColors.Emerald
                                    i < 7 -> CarColors.Amber
                                    else -> flashColor
                                }
                                val isLit = i < litLeds
                                val ledColor = when {
                                    shiftLight.isRedlineFlashing -> flashColor.copy(alpha = effectiveFlashAlpha)
                                    isLit -> baseLedColor
                                    else -> CarColors.GaugeTrack
                                }
                                Box(
                                    modifier = Modifier
                                        .size(if (isLit) 11.dp else 9.dp)
                                        .clip(CircleShape)
                                        .background(ledColor)
                                )
                            }
                        }
                    }
                }
            }

            ShiftLightDisplayStyle.FULL_SCREEN_BORDER_FLASH -> {
                if (shiftLight.isWarningZone || shiftLight.isRedlineFlashing) {
                    val alpha = if (shiftLight.isRedlineFlashing) {
                        0.32f + (effectiveFlashAlpha * 0.62f)
                    } else {
                        0.28f
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val borderPx = if (shiftLight.isRedlineFlashing) 14.dp.toPx() else 7.dp.toPx()
                        val glowColor = flashColor.copy(alpha = alpha)
                        // Outer crisp border stroke
                        drawRect(
                            color = glowColor,
                            topLeft = Offset(borderPx / 2f, borderPx / 2f),
                            size = Size(size.width - borderPx, size.height - borderPx),
                            style = Stroke(width = borderPx)
                        )
                        // Soft inner edge glow strips (skipped in Lite Graphics Mode to save GPU fill-rate)
                        if (!liteMode) {
                            val glowDepth = if (shiftLight.isRedlineFlashing) 46.dp.toPx() else 24.dp.toPx()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(flashColor.copy(alpha = alpha * 0.55f), Color.Transparent),
                                    startY = 0f,
                                    endY = glowDepth
                                ),
                                size = Size(size.width, glowDepth)
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, flashColor.copy(alpha = alpha * 0.55f)),
                                    startY = size.height - glowDepth,
                                    endY = size.height
                                ),
                                topLeft = Offset(0f, size.height - glowDepth),
                                size = Size(size.width, glowDepth)
                            )
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(flashColor.copy(alpha = alpha * 0.45f), Color.Transparent),
                                    startX = 0f,
                                    endX = glowDepth
                                ),
                                size = Size(glowDepth, size.height)
                            )
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, flashColor.copy(alpha = alpha * 0.45f)),
                                    startX = size.width - glowDepth,
                                    endX = size.width
                                ),
                                topLeft = Offset(size.width - glowDepth, 0f),
                                size = Size(glowDepth, size.height)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smart Morning Engine Warm-Up Banner (`WARMING` frost card -> `READY` green card for 10s -> hidden).
 */
@Composable
fun SmartWarmUpBanner(
    warmUp: WarmUpBannerState,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = warmUp.phase != WarmUpBannerPhase.HIDDEN,
        enter = fadeIn(tween(240)) + expandVertically(tween(240)),
        exit = fadeOut(tween(240)) + shrinkVertically(tween(240)),
        modifier = modifier
    ) {
        val isReady = warmUp.phase == WarmUpBannerPhase.READY
        val frostBlue = if (CarColors.IsLight) Color(0xFF0284C7) else Color(0xFF38BDF8)
        val frostContainer = if (CarColors.IsLight) Color(0xFFE0F2FE) else Color(0xFF0A2233)
        val accent = if (isReady) CarColors.Emerald else frostBlue
        val container = if (isReady) CarColors.EmeraldContainer else frostContainer
        val animatedProgress by animateFloatAsState(
            targetValue = if (isReady) 1f else warmUp.progress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "WarmUpProgress"
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = container,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = if (isReady) {
                                "المحرك جاهز للانطلاق ✓"
                            } else {
                                "جاري إحماء المحرك — تجنب الدعس القوي (${CarBidi.isolateLtr("${warmUp.currentTempC}°C / ${warmUp.targetTempC}°C")})"
                            },
                            style = Typography.labelLarge,
                            color = if (isReady) CarColors.Emerald else CarColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = CarBidi.isolateLtr("${(animatedProgress * 100f).roundToInt()}%"),
                        style = CarTypography.NumericSmall,
                        color = accent,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = accent,
                    trackColor = CarColors.Background.copy(alpha = 0.65f)
                )
            }
        }
    }
}

/**
 * Sleek thin Sport Mode peak strip shown at top of Dashboard with Reset & Quick Exit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SportModeTopBarStrip(
    sportMode: SportModeState,
    onResetPeaks: () -> Unit,
    onStopSportMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sportRed = CarColors.Crimson
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CarColors.CrimsonContainer,
        border = BorderStroke(1.dp, sportRed.copy(alpha = 0.8f))
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = sportRed.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = "سبورت 🏎️",
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = sportRed,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                SportPeakMetric(
                    label = "أعلى RPM",
                    value = CarBidi.formatInt(sportMode.peakRpm),
                    accent = sportRed
                )
                SportPeakMetric(
                    label = "أعلى سرعة",
                    value = "${CarBidi.formatInt(sportMode.peakSpeedKmh)} km/h",
                    accent = CarColors.TextPrimary
                )
                SportPeakMetric(
                    label = "أعلى HP",
                    value = "${CarBidi.formatInt(sportMode.peakPowerHp.roundToInt())} HP",
                    accent = CarColors.Amber
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onResetPeaks,
                    modifier = Modifier.heightIn(min = 38.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.TextPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("تصفير", style = Typography.labelSmall, maxLines = 1, softWrap = false)
                }
                Surface(
                    onClick = onStopSportMode,
                    modifier = Modifier.heightIn(min = 38.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = sportRed
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "إيقاف السبورت",
                            style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = CarColors.OnDanger,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SportPeakMetric(
    label: String,
    value: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$label:",
            style = Typography.labelSmall,
            color = CarColors.TextSecondary,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = CarBidi.isolateLtr(value),
            style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Calm 15-second End-of-Trip summary popup shown on PAUSED_WAITING_RESUME without splitting/ending the trip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EndOfTripPopupCard(
    popup: EndOfTripPopupState,
    onDismiss: () -> Unit,
    onFinishAndSaveNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val healthColor = when (popup.healthStatus) {
        TripHealthStatus.HEALTHY -> CarColors.Emerald
        TripHealthStatus.WATCH -> CarColors.Amber
        TripHealthStatus.WARNING -> CarColors.Crimson
    }
    val mins = popup.durationSeconds / 60
    val secs = popup.durationSeconds % 60
    val durationFormatted = if (mins >= 60) {
        val h = mins / 60
        val m = mins % 60
        "${h}س ${m}د"
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    val liteMode = LocalCarLiteGraphics.current
    Surface(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.5.dp, CarColors.Cyan.copy(alpha = 0.7f)),
        shadowElevation = if (liteMode) 0.dp else 10.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            LinearProgressIndicator(
                progress = { popup.remainingProgress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = CarColors.Cyan,
                trackColor = CarColors.Background
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.RouteTrip,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "ملخص مشوارك حتى الآن",
                            style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CarColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CarColors.CyanContainer
                        ) {
                            Text(
                                text = "${CarBidi.formatInt(popup.remainingSeconds)}ث",
                                style = CarTypography.NumericSmall,
                                color = CarColors.Cyan,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "إغلاق",
                                tint = CarColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TripPopupMetricChip(
                        label = "المسافة",
                        value = "${CarBidi.formatDecimal(popup.distanceKm, 2)} km",
                        accent = CarColors.Cyan
                    )
                    TripPopupMetricChip(
                        label = "المدة",
                        value = durationFormatted,
                        accent = CarColors.TextPrimary
                    )
                    TripPopupMetricChip(
                        label = "تكلفة البنزين",
                        value = "${CarBidi.formatDecimal(popup.fuelCostSar, 2)} ر.س",
                        accent = CarColors.Amber
                    )
                    TripPopupMetricChip(
                        label = "متوسط الكفاءة",
                        value = if (popup.avgFuelEconomyKmPerL > 0.1f) {
                            "${CarBidi.formatDecimal(popup.avgFuelEconomyKmPerL, 1)} km/L"
                        } else "--",
                        accent = CarColors.Emerald
                    )
                    TripPopupMetricChip(
                        label = "صحة المحرك",
                        value = popup.healthStatus.titleArabic,
                        accent = healthColor
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إذا شغّلت السيارة خلال ${CarBidi.formatInt(popup.graceMinutes)} دقائق سيُستكمل نفس المشوار تلقائياً دون تقسيم",
                        style = Typography.labelMedium,
                        color = CarColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = onFinishAndSaveNow,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "حفظ وإنهاء الآن",
                            style = Typography.labelMedium,
                            color = CarColors.Emerald,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TripPopupMetricChip(
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CarColors.Background,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = Typography.labelSmall,
                color = CarColors.TextSecondary,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = CarBidi.isolateLtr(value),
                style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Top smart conditional alert visual banner.
 */
@Composable
fun ConditionalAlertBannerOverlay(
    alert: ActiveConditionalAlert,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liteMode = LocalCarLiteGraphics.current
    Surface(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CarColors.CrimsonContainer,
        border = BorderStroke(1.5.dp, CarColors.Crimson),
        shadowElevation = if (liteMode) 0.dp else 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = CarMindIcons.Warning,
                contentDescription = null,
                tint = CarColors.Crimson,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "تنبيه ذكي: ${alert.titleArabic}",
                    style = Typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = CarColors.Crimson,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = alert.detailArabic,
                    style = Typography.labelMedium,
                    color = CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = CarMindIcons.Close,
                    contentDescription = "إغلاق التنبيه",
                    tint = CarColors.Crimson,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
