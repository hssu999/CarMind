package com.hussain.carmind.ui.screens.dashboard

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.hussain.carmind.domain.dashboard.GaugeScaleCalculator
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.ui.theme.CarMindFonts
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.LocalCarColorPalette
import com.hussain.carmind.ui.theme.LocalCarDisplayScale
import kotlin.math.roundToInt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussain.carmind.data.preferences.MafCalculationMode
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.state.TelemetrySeverity
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.LocalCarLiteGraphics
import com.hussain.carmind.ui.theme.LocalGaugeSmoothness
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun TelemetrySeverity.toCarColor(): Color = when (this) {
    TelemetrySeverity.INACTIVE -> CarColors.TextSecondary
    TelemetrySeverity.OPTIMAL -> CarColors.Emerald
    TelemetrySeverity.NORMAL -> CarColors.Cyan
    TelemetrySeverity.WARNING -> CarColors.Amber
    TelemetrySeverity.DANGER -> CarColors.Crimson
}

fun TelemetrySeverity.toContainerColor(): Color = when (this) {
    TelemetrySeverity.INACTIVE -> CarColors.SurfaceElevated
    TelemetrySeverity.OPTIMAL -> CarColors.EmeraldContainer
    TelemetrySeverity.NORMAL -> CarColors.CyanContainer
    TelemetrySeverity.WARNING -> CarColors.AmberContainer
    TelemetrySeverity.DANGER -> CarColors.CrimsonContainer
}

@Composable
fun GaugeCardShell(
    titleArabic: String,
    badgeLtr: String,
    severity: TelemetrySeverity,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val borderColor = when (severity) {
        TelemetrySeverity.DANGER -> CarColors.Crimson.copy(alpha = 0.65f)
        TelemetrySeverity.WARNING -> CarColors.Amber.copy(alpha = 0.45f)
        else -> CarColors.Border
    }

    Surface(
        modifier = modifier,
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titleArabic,
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = severity.toContainerColor(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = CarBidi.isolateLtr(badgeLtr),
                        style = Typography.labelSmall,
                        color = severity.toCarColor(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            content()
        }
    }
}

/**
 * 60fps Hero Circular Canvas Gauge for RPM (with redline zone) and Speed.
 * Reads animated [State<Float>] strictly during the draw phase to avoid per-frame recomposition.
 */
@Composable
fun HeroDialCanvasGauge(
    titleArabic: String,
    badgeLtr: String,
    valueText: String,
    unitText: String,
    subLabelArabic: String,
    normalizedTarget: Float,
    severity: TelemetrySeverity,
    majorTickCount: Int,
    minorTicksPerMajor: Int,
    warningStartFraction: Float? = null,
    dangerStartFraction: Float? = null,
    modifier: Modifier = Modifier,
    dialSizeLimit: Dp = 230.dp,
    scaleMin: Float = 0f,
    scaleMax: Float? = null,
    scaleStep: Float? = null,
    showScaleNumbers: Boolean = false,
    useScaleKAbbreviation: Boolean = false,
    footerContent: (@Composable () -> Unit)? = null
) {
    val liteMode = LocalCarLiteGraphics.current
    val gaugeSmoothness = LocalGaugeSmoothness.current
    val gaugeAnimSpec = rememberGaugeAnimationSpec(gaugeSmoothness, liteMode)
    val animatedProgress: State<Float> = animateFloatAsState(
        targetValue = normalizedTarget.coerceIn(0f, 1f),
        animationSpec = gaugeAnimSpec,
        label = "HeroGaugeProgress"
    )

    val activeColor = severity.toCarColor()
    val tickLabelColor = CarColors.TextSecondary
    val textMeasurer = rememberTextMeasurer()
    val effectiveMax = scaleMax ?: majorTickCount.coerceAtLeast(2).toFloat()
    val resolvedScale = remember(
        scaleMin,
        effectiveMax,
        scaleStep,
        majorTickCount,
        minorTicksPerMajor,
        useScaleKAbbreviation
    ) {
        GaugeScaleCalculator.computeScale(
            minValue = scaleMin,
            maxValue = effectiveMax,
            manualStep = scaleStep ?: if (scaleMax == null) 1f else null,
            minorSubdivisionsPerStep = minorTicksPerMajor.coerceIn(1, 5),
            useKAbbreviation = useScaleKAbbreviation
        )
    }
    val heroTickLabels = remember(resolvedScale, showScaleNumbers, tickLabelColor) {
        if (!showScaleNumbers) {
            emptyList()
        } else {
            val style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = tickLabelColor,
                fontFeatureSettings = "tnum"
            )
            resolvedScale.majorTicks.map { tick ->
                tick.fraction to textMeasurer.measure(tick.label, style, maxLines = 1, softWrap = false)
            }
        }
    }

    GaugeCardShell(
        titleArabic = titleArabic,
        badgeLtr = badgeLtr,
        severity = severity,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = dialSizeLimit)
                    .fillMaxWidth()
                    .aspectRatio(1.12f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val startAngle = 145f
                            val totalSweep = 250f
                            val strokePx = size.minDimension * 0.085f
                            val inset = strokePx * 1.15f
                            val arcSize = Size(
                                width = (size.minDimension - inset * 2f).coerceAtLeast(10f),
                                height = (size.minDimension - inset * 2f).coerceAtLeast(10f)
                            )
                            val arcTopLeft = Offset(
                                x = (size.width - arcSize.width) / 2f,
                                y = (size.height - arcSize.height) / 2f + strokePx * 0.25f
                            )
                            val center = Offset(
                                x = arcTopLeft.x + arcSize.width / 2f,
                                y = arcTopLeft.y + arcSize.height / 2f
                            )
                            val radius = arcSize.width / 2f
                            val trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                            val zoneStroke = Stroke(width = strokePx * 0.34f, cap = StrokeCap.Butt)
                            val innerBackdropBrush = Brush.radialGradient(
                                colors = listOf(
                                    activeColor.copy(alpha = 0.14f),
                                    CarColors.CardBackground.copy(alpha = 0.92f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius * 0.92f
                            )

                            onDrawBehind {
                                // Subtle inner cockpit dial glow (skipped in Lite Graphics Mode)
                                if (!liteMode) {
                                    drawCircle(
                                        brush = innerBackdropBrush,
                                        radius = radius * 0.92f,
                                        center = center
                                    )
                                }

                                // Base gauge track
                                drawArc(
                                    color = CarColors.GaugeTrack,
                                    startAngle = startAngle,
                                    sweepAngle = totalSweep,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = trackStroke
                                )

                                // Optional warning & danger zone arcs along outer edge
                                val zoneInset = -strokePx * 0.65f
                                val zoneTopLeft = Offset(
                                    arcTopLeft.x + zoneInset,
                                    arcTopLeft.y + zoneInset
                                )
                                val zoneSize = Size(
                                    arcSize.width - zoneInset * 2f,
                                    arcSize.height - zoneInset * 2f
                                )
                                if (warningStartFraction != null) {
                                    val warnEnd = dangerStartFraction ?: 1f
                                    drawArc(
                                        color = CarColors.Amber.copy(alpha = 0.48f),
                                        startAngle = startAngle + totalSweep * warningStartFraction,
                                        sweepAngle = totalSweep * (warnEnd - warningStartFraction),
                                        useCenter = false,
                                        topLeft = zoneTopLeft,
                                        size = zoneSize,
                                        style = zoneStroke
                                    )
                                }
                                if (dangerStartFraction != null) {
                                    drawArc(
                                        color = CarColors.Crimson.copy(alpha = 0.72f),
                                        startAngle = startAngle + totalSweep * dangerStartFraction,
                                        sweepAngle = totalSweep * (1f - dangerStartFraction),
                                        useCenter = false,
                                        topLeft = zoneTopLeft,
                                        size = zoneSize,
                                        style = zoneStroke
                                    )
                                }

                                // Precision step-graduated dial ticks with generous inner digit breathing room
                                drawScaleLayoutTicks(
                                    center = center,
                                    outerRadius = radius - strokePx * 0.72f,
                                    startAngle = startAngle,
                                    totalSweep = totalSweep,
                                    majorFractions = resolvedScale.majorTicks.map { it.fraction },
                                    minorFractions = resolvedScale.minorFractions,
                                    warningStart = warningStartFraction,
                                    dangerStart = dangerStartFraction
                                )
                                if (heroTickLabels.isNotEmpty()) {
                                    val labelRadius = (radius - strokePx * 0.72f - radius * 0.20f)
                                        .coerceAtLeast(radius * 0.42f)
                                    val stepIdx = if (heroTickLabels.size > 10) 2 else 1
                                    for (idx in heroTickLabels.indices step stepIdx) {
                                        val (frac, layout) = heroTickLabels[idx]
                                        val rad = ((startAngle + totalSweep * frac) * PI / 180.0).toFloat()
                                        val lx = (center.x + cos(rad) * labelRadius - layout.size.width * 0.5f)
                                            .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                                        val ly = (center.y + sin(rad) * labelRadius - layout.size.height * 0.5f)
                                            .coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f))
                                        drawText(layout, topLeft = Offset(lx, ly))
                                    }
                                }

                                // Active animated sweep & needle (draw-phase read -> 0 recompositions)
                                val p = animatedProgress.value
                                val activeSweep = (totalSweep * p).coerceAtLeast(1.5f)
                                if (p > 0.005f) {
                                    // Outer luminous aura (skipped in Lite Graphics Mode)
                                    if (!liteMode) {
                                        drawArc(
                                            color = activeColor.copy(alpha = 0.24f),
                                            startAngle = startAngle,
                                            sweepAngle = activeSweep,
                                            useCenter = false,
                                            topLeft = arcTopLeft,
                                            size = arcSize,
                                            style = Stroke(width = strokePx * 1.45f, cap = StrokeCap.Round)
                                        )
                                    }
                                    // Crisp active arc
                                    drawArc(
                                        color = activeColor,
                                        startAngle = startAngle,
                                        sweepAngle = activeSweep,
                                        useCenter = false,
                                        topLeft = arcTopLeft,
                                        size = arcSize,
                                        style = trackStroke
                                    )
                                }

                                // Needle pointer
                                val needleAngleRad = ((startAngle + totalSweep * p) * PI / 180.0).toFloat()
                                val needleTip = Offset(
                                    x = center.x + cos(needleAngleRad) * (radius - strokePx * 0.55f),
                                    y = center.y + sin(needleAngleRad) * (radius - strokePx * 0.55f)
                                )
                                val needleTail = Offset(
                                    x = center.x + cos(needleAngleRad) * (radius * 0.58f),
                                    y = center.y + sin(needleAngleRad) * (radius * 0.58f)
                                )
                                drawLine(
                                    color = activeColor,
                                    start = needleTail,
                                    end = needleTip,
                                    strokeWidth = (strokePx * 0.24f).coerceAtLeast(3f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                )

                // Centered tabular readout
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(top = 10.dp, start = 24.dp, end = 24.dp)
                ) {
                    Text(
                        text = valueText,
                        style = CarTypography.NumericHero.copy(fontSize = 34.sp),
                        color = CarColors.TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = CarBidi.isolateLtr(unitText),
                        style = Typography.labelMedium,
                        color = activeColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subLabelArabic,
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (footerContent != null) {
                Spacer(modifier = Modifier.height(4.dp))
                footerContent()
            }
        }
    }
}

/**
 * 60fps Semi-Circular Canvas Arc Gauge for Coolant Temp, MAF, and Battery Voltage.
 */
@Composable
fun ArcCanvasGauge(
    titleArabic: String,
    badgeLtr: String,
    valueText: String,
    unitText: String,
    statusArabic: String,
    normalizedTarget: Float,
    severity: TelemetrySeverity,
    minLabelLtr: String,
    maxLabelLtr: String,
    modifier: Modifier = Modifier,
    extraNoteArabic: String? = null
) {
    val liteMode = LocalCarLiteGraphics.current
    val gaugeSmoothness = LocalGaugeSmoothness.current
    val gaugeAnimSpec = rememberGaugeAnimationSpec(gaugeSmoothness, liteMode)
    val animatedProgress: State<Float> = animateFloatAsState(
        targetValue = normalizedTarget.coerceIn(0f, 1f),
        animationSpec = gaugeAnimSpec,
        label = "ArcGaugeProgress"
    )
    val activeColor = severity.toCarColor()

    GaugeCardShell(
        titleArabic = titleArabic,
        badgeLtr = badgeLtr,
        severity = severity,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = (size.minDimension * 0.12f).coerceIn(10f, 16f)
                    val diameter = minOf(size.width - strokePx * 2f, (size.height - strokePx) * 1.85f)
                        .coerceAtLeast(40f)
                    val arcSize = Size(diameter, diameter)
                    val topLeft = Offset(
                        x = (size.width - diameter) / 2f,
                        y = size.height - diameter / 2f - strokePx * 0.55f
                    )
                    val startAngle = 180f
                    val sweepTotal = 180f
                    val trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round)

                    drawArc(
                        color = CarColors.GaugeTrack,
                        startAngle = startAngle,
                        sweepAngle = sweepTotal,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = trackStroke
                    )

                    val p = animatedProgress.value
                    val activeSweep = sweepTotal * p
                    if (p > 0.005f) {
                        drawArc(
                            color = activeColor.copy(alpha = 0.22f),
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx * 1.5f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = activeColor,
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = trackStroke
                        )
                    }

                    // Indicator dot on the arc tip
                    val tipAngleRad = ((startAngle + activeSweep) * PI / 180.0).toFloat()
                    val center = Offset(topLeft.x + diameter / 2f, topLeft.y + diameter / 2f)
                    val tipOffset = Offset(
                        x = center.x + cos(tipAngleRad) * (diameter / 2f),
                        y = center.y + sin(tipAngleRad) * (diameter / 2f)
                    )
                    drawCircle(
                        color = CarColors.TextPrimary,
                        radius = strokePx * 0.36f,
                        center = tipOffset
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = valueText,
                            style = CarTypography.NumericLarge,
                            color = CarColors.TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = CarBidi.isolateLtr(unitText),
                            style = Typography.labelMedium,
                            color = activeColor,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CarBidi.isolateLtr(minLabelLtr),
                    style = CarTypography.NumericSmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CarColors.TextSecondary
                )
                Text(
                    text = statusArabic,
                    style = Typography.labelMedium,
                    color = activeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = CarBidi.isolateLtr(maxLabelLtr),
                    style = CarTypography.NumericSmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CarColors.TextSecondary
                )
            }

            if (extraNoteArabic != null) {
                Text(
                    text = extraNoteArabic,
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 60fps Bidirectional Center-Zero Canvas Gauge for STFT & LTFT Fuel Trims (-25% .. 0% .. +25%).
 * Preserves LTR sign isolation on all negative/positive percentages.
 */
@Composable
fun FuelTrimCanvasGauge(
    stftPercent: Float,
    ltftPercent: Float,
    stftSeverity: TelemetrySeverity,
    ltftSeverity: TelemetrySeverity,
    totalTrimPercent: Float,
    modifier: Modifier = Modifier
) {
    val worstSeverity = listOf(stftSeverity, ltftSeverity).maxByOrNull { it.ordinal }
        ?: TelemetrySeverity.INACTIVE

    val liteMode = LocalCarLiteGraphics.current
    val gaugeSmoothness = LocalGaugeSmoothness.current
    val gaugeAnimSpec = rememberGaugeAnimationSpec(gaugeSmoothness, liteMode)

    val stftAnimated: State<Float> = animateFloatAsState(
        targetValue = (stftPercent / 25f).coerceIn(-1f, 1f),
        animationSpec = gaugeAnimSpec,
        label = "StftBar"
    )
    val ltftAnimated: State<Float> = animateFloatAsState(
        targetValue = (ltftPercent / 25f).coerceIn(-1f, 1f),
        animationSpec = gaugeAnimSpec,
        label = "LtftBar"
    )

    GaugeCardShell(
        titleArabic = "تصحيح الوقود",
        badgeLtr = "STFT / LTFT",
        severity = worstSeverity,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TrimRowBar(
                labelArabic = "قصير المدى (STFT)",
                valueText = CarBidi.formatSignedDecimal(stftPercent, 1, "%"),
                severity = stftSeverity,
                normalizedSignedState = stftAnimated
            )

            TrimRowBar(
                labelArabic = "طويل المدى (LTFT)",
                valueText = CarBidi.formatSignedDecimal(ltftPercent, 1, "%"),
                severity = ltftSeverity,
                normalizedSignedState = ltftAnimated
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CarColors.Background, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "المجموع التراكمي",
                    style = Typography.labelMedium,
                    color = CarColors.TextSecondary
                )
                Text(
                    text = CarBidi.formatSignedDecimal(totalTrimPercent, 1, "%"),
                    style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                    color = worstSeverity.toCarColor()
                )
            }
        }
    }
}

@Composable
private fun TrimRowBar(
    labelArabic: String,
    valueText: String,
    severity: TelemetrySeverity,
    normalizedSignedState: State<Float>
) {
    val barColor = severity.toCarColor()
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = labelArabic,
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                style = CarTypography.NumericMedium.copy(fontSize = 18.sp),
                color = barColor,
                maxLines = 1
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val h = size.height
            val w = size.width
            val midX = w / 2f
            val corner = CornerRadius(h / 2f, h / 2f)

            // Full background track
            drawRoundRect(
                color = CarColors.GaugeTrack,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = corner
            )

            // Optimal ±5% zone band (±20% of half width)
            val safeHalf = w * 0.10f
            drawRect(
                color = CarColors.Emerald.copy(alpha = 0.16f),
                topLeft = Offset(midX - safeHalf, 0f),
                size = Size(safeHalf * 2f, h)
            )

            // Bidirectional bar extending from center zero
            val fraction = normalizedSignedState.value
            val magnitudePx = abs(fraction) * (w * 0.48f)
            if (magnitudePx > 1f) {
                val barLeft = if (fraction >= 0f) midX else midX - magnitudePx
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(barLeft, h * 0.16f),
                    size = Size(magnitudePx, h * 0.68f),
                    cornerRadius = CornerRadius(h * 0.34f, h * 0.34f)
                )
            }

            // Center 0% reference line
            drawLine(
                color = CarColors.TextPrimary.copy(alpha = 0.85f),
                start = Offset(midX, 0f),
                end = Offset(midX, h),
                strokeWidth = 2.5f
            )
        }
    }
}

private fun DrawScope.drawScaleLayoutTicks(
    center: Offset,
    outerRadius: Float,
    startAngle: Float,
    totalSweep: Float,
    majorFractions: List<Float>,
    minorFractions: List<Float>,
    warningStart: Float?,
    dangerStart: Float?
) {
    for (fraction in minorFractions) {
        val angleRad = ((startAngle + totalSweep * fraction) * PI / 180.0).toFloat()
        val tickLength = outerRadius * 0.052f
        val tickColor = when {
            dangerStart != null && fraction >= dangerStart -> CarColors.Crimson.copy(alpha = 0.65f)
            warningStart != null && fraction >= warningStart -> CarColors.Amber.copy(alpha = 0.6f)
            else -> CarColors.GaugeTickMinor
        }
        drawLine(
            color = tickColor,
            start = Offset(
                x = center.x + cos(angleRad) * (outerRadius - tickLength),
                y = center.y + sin(angleRad) * (outerRadius - tickLength)
            ),
            end = Offset(
                x = center.x + cos(angleRad) * outerRadius,
                y = center.y + sin(angleRad) * outerRadius
            ),
            strokeWidth = 1.5f,
            cap = StrokeCap.Round
        )
    }
    for (fraction in majorFractions) {
        val angleRad = ((startAngle + totalSweep * fraction) * PI / 180.0).toFloat()
        val tickLength = outerRadius * 0.105f
        val tickColor = when {
            dangerStart != null && fraction >= dangerStart -> CarColors.Crimson.copy(alpha = 0.9f)
            warningStart != null && fraction >= warningStart -> CarColors.Amber.copy(alpha = 0.85f)
            else -> CarColors.GaugeTickMajor
        }
        drawLine(
            color = tickColor,
            start = Offset(
                x = center.x + cos(angleRad) * (outerRadius - tickLength),
                y = center.y + sin(angleRad) * (outerRadius - tickLength)
            ),
            end = Offset(
                x = center.x + cos(angleRad) * outerRadius,
                y = center.y + sin(angleRad) * outerRadius
            ),
            strokeWidth = 2.8f,
            cap = StrokeCap.Round
        )
    }
}

// ============================================================================
// CarMind v1.1 Surface Textures + 7-Segment Canvas + Auto-Fit + Supercar Bar
// ============================================================================

private object CarbonWeaveCache {
    val shader: Shader by lazy {
        val tile = 16
        val pixels = IntArray(tile * tile)
        val cDark = android.graphics.Color.argb(46, 0, 0, 0)
        val cLight = android.graphics.Color.argb(30, 255, 255, 255)
        val cMid = android.graphics.Color.argb(14, 148, 163, 184)
        for (y in 0 until tile) {
            for (x in 0 until tile) {
                val diag = (x + y) % 8
                val cross = (x - y + 16) % 8
                pixels[y * tile + x] = when {
                    diag in 0..2 && (x / 4 + y / 4) % 2 == 0 -> cLight
                    cross in 0..2 && (x / 4 + y / 4) % 2 == 1 -> cDark
                    else -> cMid
                }
            }
        }
        val androidBmp = android.graphics.Bitmap.createBitmap(
            pixels,
            tile,
            tile,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        ImageShader(
            image = androidBmp.asImageBitmap(),
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated
        )
    }
}

fun Modifier.carSurfaceTexture(
    texture: SurfaceTexture,
    cardBgStart: Color,
    cardBgEnd: Color?,
    accentColor: Color,
    liteGraphicsMode: Boolean,
    isSunlightBoost: Boolean = false
): Modifier = this.drawWithCache {
    val effectiveTexture = if (liteGraphicsMode || isSunlightBoost) SurfaceTexture.CLEAN_MATTE else texture
    val darkShift = CarThemeCatalog.blendColors(cardBgStart, Color.Black, 0.24f)
    val baseEnd = cardBgEnd ?: darkShift
    val vibrantStart = CarThemeCatalog.blendColors(cardBgStart, accentColor, 0.16f)
    val vibrantEnd = CarThemeCatalog.blendColors(baseEnd, Color.Black, 0.22f)
    val carbonBrush = if (effectiveTexture == SurfaceTexture.CARBON_FIBER) {
        ShaderBrush(CarbonWeaveCache.shader)
    } else null
    val titaniumLinesBrush = if (effectiveTexture == SurfaceTexture.BRUSHED_TITANIUM) {
        val midHi = CarThemeCatalog.blendColors(cardBgStart, Color.White, 0.10f)
        val midLo = CarThemeCatalog.blendColors(cardBgStart, Color.Black, 0.10f)
        Brush.verticalGradient(
            colors = listOf(cardBgStart, midHi, midLo, midHi, cardBgStart)
        )
    } else null
    val titaniumSheenBrush = if (effectiveTexture == SurfaceTexture.BRUSHED_TITANIUM) {
        Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.08f),
                Color.Transparent
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
    } else null
    val vibrantBrush = if (effectiveTexture == SurfaceTexture.VIBRANT_GRADIENT) {
        Brush.linearGradient(
            colors = listOf(vibrantStart, cardBgStart, vibrantEnd),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
    } else null
    val standardGradientBrush = if (cardBgEnd != null) {
        Brush.verticalGradient(listOf(cardBgStart, cardBgEnd))
    } else null

    onDrawBehind {
        when (effectiveTexture) {
            SurfaceTexture.CLEAN_MATTE -> {
                if (standardGradientBrush != null) {
                    drawRect(brush = standardGradientBrush)
                } else {
                    drawRect(color = cardBgStart)
                }
            }
            SurfaceTexture.VIBRANT_GRADIENT -> {
                if (vibrantBrush != null) drawRect(brush = vibrantBrush)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.12f),
                        radius = size.maxDimension * 0.65f
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.12f),
                    radius = size.maxDimension * 0.65f
                )
            }
            SurfaceTexture.CARBON_FIBER -> {
                if (standardGradientBrush != null) {
                    drawRect(brush = standardGradientBrush)
                } else {
                    drawRect(color = cardBgStart)
                }
                carbonBrush?.let { drawRect(brush = it) }
            }
            SurfaceTexture.BRUSHED_TITANIUM -> {
                titaniumLinesBrush?.let { drawRect(brush = it) } ?: drawRect(color = cardBgStart)
                titaniumSheenBrush?.let { drawRect(brush = it) }
                val step = 10f
                var y = 3f
                while (y < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.032f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += step
                }
            }
        }
    }
}

/**
 * Applies a clean optical italic skew centered vertically so bundled single-weight TTFs
 * show an unmistakably clear Italic toggle on every Android device.
 */
fun Modifier.syntheticItalicSlant(
    isItalic: Boolean,
    inherentlyItalic: Boolean = false
): Modifier = if (!isItalic) {
    this
} else {
    this.drawWithContent {
        val cy = size.height * 0.5f
        val skewX = if (inherentlyItalic) -0.12f else -0.22f
        val canvas = drawContext.canvas.nativeCanvas
        canvas.save()
        canvas.translate(0f, cy)
        canvas.skew(skewX, 0f)
        canvas.translate(0f, -cy)
        drawContent()
        canvas.restore()
    }
}

/**
 * Renders gauge text (value, unit, or title) with unmistakably visible Bold (optical faux-stroke
 * on single-weight bundled TTFs) and Italic (optical skew) toggles.
 */
@Composable
fun StyledGaugeText(
    text: String,
    color: Color,
    style: TextStyle,
    isBold: Boolean,
    isItalic: Boolean,
    isBundledSingleWeight: Boolean,
    inherentlyItalic: Boolean = false,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    softWrap: Boolean = false
) {
    val density = LocalDensity.current
    val effectiveStyle = if (!isBundledSingleWeight && isItalic) {
        style.copy(fontStyle = FontStyle.Italic)
    } else {
        style.copy(fontStyle = FontStyle.Normal)
    }
    val slantPadModifier = if (isItalic) modifier.padding(horizontal = 2.dp) else modifier
    val useFauxBold = isBold && isBundledSingleWeight
    if (useFauxBold) {
        val strokeWidthPx = remember(style.fontSize, density) {
            with(density) { (style.fontSize.toPx() * 0.058f).coerceIn(1.2f, 4.8f) }
        }
        Box(
            modifier = slantPadModifier.syntheticItalicSlant(
                isItalic = isItalic,
                inherentlyItalic = inherentlyItalic
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = color,
                style = effectiveStyle.copy(
                    drawStyle = Stroke(
                        width = strokeWidthPx,
                        join = StrokeJoin.Round
                    )
                ),
                maxLines = maxLines,
                softWrap = softWrap
            )
            Text(
                text = text,
                color = color,
                style = effectiveStyle,
                maxLines = maxLines,
                softWrap = softWrap
            )
        }
    } else {
        Text(
            text = text,
            color = color,
            style = effectiveStyle,
            maxLines = maxLines,
            softWrap = softWrap,
            modifier = slantPadModifier.syntheticItalicSlant(
                isItalic = isItalic && isBundledSingleWeight,
                inherentlyItalic = inherentlyItalic
            )
        )
    }
}

/**
 * Renders single-line Arabic labels dynamically shrinking before wrapping or eliding (`...`).
 */
@Composable
fun AutoFitSingleLineText(
    text: String,
    color: Color,
    baseStyle: TextStyle,
    modifier: Modifier = Modifier,
    minFontSizeSp: Float = 8.5f,
    alignment: Alignment = Alignment.Center,
    isBold: Boolean = (baseStyle.fontWeight ?: FontWeight.Normal) >= FontWeight.Bold,
    isItalic: Boolean = baseStyle.fontStyle == FontStyle.Italic,
    isBundledSingleWeight: Boolean = false
) {
    val measurer: TextMeasurer = rememberTextMeasurer()
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = alignment
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(16f) }
        val startSp = baseStyle.fontSize.value.takeIf { it.isFinite() && it > 0f } ?: 13f
        val fittedSp = remember(text, startSp, minFontSizeSp, maxWidthPx.roundToInt(), baseStyle.fontWeight, isBold, isItalic) {
            var candidate = startSp
            while (candidate > minFontSizeSp) {
                val measured = measurer.measure(
                    text = text,
                    style = baseStyle.copy(fontSize = candidate.sp),
                    maxLines = 1,
                    softWrap = false
                )
                if (measured.size.width <= maxWidthPx * 0.96f) break
                candidate -= 0.8f
            }
            candidate.coerceAtLeast(minFontSizeSp)
        }
        StyledGaugeText(
            text = text,
            color = color,
            style = baseStyle.copy(fontSize = fittedSp.sp, lineHeight = (fittedSp * 1.12f).sp),
            isBold = isBold,
            isItalic = isItalic,
            isBundledSingleWeight = isBundledSingleWeight,
            maxLines = 1,
            softWrap = false
        )
    }
}

fun stripBidiIsolates(raw: String): String = buildString(raw.length) {
    for (ch in raw) {
        if (ch != '\u2066' && ch != '\u2067' && ch != '\u2068' && ch != '\u2069' &&
            ch != '\u200E' && ch != '\u200F'
        ) {
            append(ch)
        }
    }
}

/**
 * Renders live gauge numbers auto-fitted cleanly inside their card with real bundled SIL OFL fonts
 * (including genuine DSEG7 7-Segment LED and Barlow Racing Italic) and zero vertical clipping.
 */
@Composable
fun AutoFitNumericReadout(
    text: String,
    color: Color,
    baseStyle: TextStyle,
    numberFontStyle: NumberFontStyle,
    modifier: Modifier = Modifier,
    maxScaleMultiplier: Float = 1.6f,
    minFontSizeSp: Float = 13f,
    fillWidthMode: Boolean = false,
    isBold: Boolean = (baseStyle.fontWeight ?: FontWeight.Normal) >= FontWeight.Bold,
    isItalic: Boolean = baseStyle.fontStyle == FontStyle.Italic,
    contentAlignment: Alignment = Alignment.Center
) {
    val cleanText = remember(text) { stripBidiIsolates(text) }
    val is7SegText = remember(cleanText) { isSevenSegmentRepresentable(cleanText) }
    val effectiveFontFamily = remember(numberFontStyle, is7SegText) {
        when {
            numberFontStyle == NumberFontStyle.DIGITAL_7_SEGMENT && is7SegText ->
                CarMindFonts.numberFontFamily(NumberFontStyle.DIGITAL_7_SEGMENT)
            numberFontStyle == NumberFontStyle.DIGITAL_7_SEGMENT ->
                CarMindFonts.titleFontFamily(TitleFontStyle.CAIRO)
            else -> CarMindFonts.numberFontFamily(numberFontStyle)
        }
    }
    val effectiveFeatures = if (numberFontStyle == NumberFontStyle.DIGITAL_7_SEGMENT && is7SegText) {
        null
    } else {
        "tnum"
    }
    val inherentlyItalic = remember(numberFontStyle, is7SegText) {
        if (numberFontStyle == NumberFontStyle.DIGITAL_7_SEGMENT && !is7SegText) {
            false
        } else {
            CarMindFonts.isInherentlyItalic(numberFontStyle)
        }
    }
    val displayScale = LocalCarDisplayScale.current.coerceIn(1.0f, 1.24f)
    val measurer: TextMeasurer = rememberTextMeasurer()
    val tightLineHeightStyle = remember {
        LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both
        )
    }
    val safeMinSp = minOf(minFontSizeSp, 9.5f)
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = contentAlignment
    ) {
        val density = LocalDensity.current
        val maxW = with(density) { maxWidth.toPx().coerceAtLeast(24f) }
        val maxH = with(density) { maxHeight.toPx().coerceAtLeast(18f) }
        val italicFactor = if (isItalic) 0.88f else 0.94f
        val shapeKey = remember(cleanText) {
            buildString(cleanText.length) {
                for (ch in cleanText) {
                    when {
                        ch.isDigit() -> append('8')
                        ch == '.' || ch == ',' || ch == ':' -> append('.')
                        ch == '-' || ch == '+' -> append('-')
                        else -> append(ch)
                    }
                }
            }
        }
        val baseSp = (baseStyle.fontSize.value.takeIf { it.isFinite() && it > 0f } ?: 26f)
        val sizeFactor = (baseSp / 26f).coerceIn(0.55f, 1.85f)
        val heightCapSp = with(density) { (maxH * 0.86f).toSp().value }.coerceAtLeast(safeMinSp)
        val ceilingSp = if (fillWidthMode) {
            minOf(heightCapSp * sizeFactor.coerceAtMost(1.25f), heightCapSp, 96f)
                .coerceAtLeast(safeMinSp)
        } else {
            minOf((baseSp * maxScaleMultiplier * displayScale), heightCapSp, 76f)
                .coerceAtLeast(safeMinSp)
        }
        val measureBaseStyle = remember(baseStyle, effectiveFontFamily, effectiveFeatures, tightLineHeightStyle) {
            baseStyle.copy(
                fontFamily = effectiveFontFamily,
                fontStyle = FontStyle.Normal,
                fontFeatureSettings = effectiveFeatures,
                textDirection = if (is7SegText) TextDirection.Ltr else TextDirection.ContentOrRtl,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = tightLineHeightStyle
            )
        }
        val fittedSp = remember(shapeKey, ceilingSp, safeMinSp, maxW.roundToInt(), maxH.roundToInt(), measureBaseStyle, isBold, isItalic) {
            var candidate = ceilingSp
            while (candidate > safeMinSp) {
                val measured = measurer.measure(
                    text = shapeKey,
                    style = measureBaseStyle.copy(
                        fontSize = candidate.sp,
                        lineHeight = (candidate * 1.02f).sp
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                if (measured.size.width <= maxW * italicFactor && measured.size.height <= maxH * 0.92f) break
                candidate -= 1.0f
            }
            candidate.coerceAtLeast(safeMinSp)
        }
        val renderContent = @Composable {
            StyledGaugeText(
                text = if (is7SegText) cleanText else text,
                color = color,
                style = measureBaseStyle.copy(
                    fontSize = fittedSp.sp,
                    lineHeight = (fittedSp * 1.02f).sp
                ),
                isBold = isBold,
                isItalic = isItalic,
                isBundledSingleWeight = true,
                inherentlyItalic = inherentlyItalic,
                maxLines = 1,
                softWrap = false
            )
        }
        if (is7SegText) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                renderContent()
            }
        } else {
            renderContent()
        }
    }
}

fun isSevenSegmentRepresentable(text: String): Boolean {
    if (text.isEmpty()) return false
    for (ch in text) {
        if (ch !in '0'..'9' && ch != '.' && ch != '-' && ch != '+' && ch != ':' && ch != ' ') {
            return false
        }
    }
    return true
}

/**
 * Pure Compose Canvas 7-Segment numeric LCD readout (zero external font libraries).
 */
@Composable
fun SevenSegmentValueDisplay(
    text: String,
    color: Color,
    showGhostSegments: Boolean,
    modifier: Modifier = Modifier
) {
    val segmentPath = remember { Path() }
    Canvas(modifier = modifier) {
        if (text.isEmpty() || size.width < 12f || size.height < 12f) return@Canvas
        val dotCount = text.count { it == '.' || it == ':' }
        val mainCount = (text.length - dotCount).coerceAtLeast(1)
        val gapUnits = (text.length - 1).coerceAtLeast(0) * 0.22f
        val totalUnits = mainCount * 1.0f + dotCount * 0.34f + gapUnits

        val maxDigitH = size.height * 0.86f
        val unitFromW = (size.width * 0.92f) / totalUnits
        val unitW = minOf(unitFromW, maxDigitH * 0.56f)
        val digitH = minOf(maxDigitH, unitW / 0.54f)
        val totalRenderW = totalUnits * unitW
        var cursorX = (size.width - totalRenderW) * 0.5f
        val topY = (size.height - digitH) * 0.5f
        val ghostColor = color.copy(alpha = 0.085f)
        val segThick = (minOf(unitW, digitH * 0.5f) * 0.21f).coerceIn(2f, 12f)
        val slantX = unitW * 0.09f

        for (i in text.indices) {
            val ch = text[i]
            val slotW = if (ch == '.' || ch == ':') unitW * 0.34f else unitW
            when (ch) {
                '.' -> {
                    val r = (segThick * 0.65f).coerceAtLeast(2f)
                    drawCircle(
                        color = color,
                        radius = r,
                        center = Offset(cursorX + slotW * 0.5f, topY + digitH - r)
                    )
                }
                ':' -> {
                    val r = (segThick * 0.60f).coerceAtLeast(1.8f)
                    drawCircle(color = color, radius = r, center = Offset(cursorX + slotW * 0.5f, topY + digitH * 0.33f))
                    drawCircle(color = color, radius = r, center = Offset(cursorX + slotW * 0.5f, topY + digitH * 0.67f))
                }
                '-' -> {
                    drawSevenSegmentMask(
                        x = cursorX, y = topY, w = slotW, h = digitH, thick = segThick, slant = slantX,
                        mask = 0b1000000, litColor = color, ghostColor = ghostColor, showGhost = false,
                        reusablePath = segmentPath
                    )
                }
                '+' -> {
                    val midY = topY + digitH * 0.5f
                    val midX = cursorX + slotW * 0.5f
                    drawLine(color = color, start = Offset(cursorX + slotW * 0.15f, midY), end = Offset(cursorX + slotW * 0.85f, midY), strokeWidth = segThick, cap = StrokeCap.Round)
                    drawLine(color = color, start = Offset(midX, midY - slotW * 0.35f), end = Offset(midX, midY + slotW * 0.35f), strokeWidth = segThick, cap = StrokeCap.Round)
                }
                ' ' -> Unit
                in '0'..'9' -> {
                    val mask = when (ch) {
                        '0' -> 0b0111111
                        '1' -> 0b0000110
                        '2' -> 0b1011011
                        '3' -> 0b1001111
                        '4' -> 0b1100110
                        '5' -> 0b1101101
                        '6' -> 0b1111101
                        '7' -> 0b0000111
                        '8' -> 0b1111111
                        '9' -> 0b1101111
                        else -> 0
                    }
                    drawSevenSegmentMask(
                        x = cursorX, y = topY, w = slotW, h = digitH, thick = segThick, slant = slantX,
                        mask = mask, litColor = color, ghostColor = ghostColor, showGhost = showGhostSegments,
                        reusablePath = segmentPath
                    )
                }
            }
            cursorX += slotW + (unitW * 0.22f)
        }
    }
}

private fun DrawScope.drawSevenSegmentMask(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    thick: Float,
    slant: Float,
    mask: Int,
    litColor: Color,
    ghostColor: Color,
    showGhost: Boolean,
    reusablePath: Path
) {
    val halfT = thick * 0.5f
    val midY = y + h * 0.5f
    val pad = thick * 0.35f
    fun xAtY(baseX: Float, yy: Float): Float {
        val ratio = ((y + h) - yy) / h
        return baseX + slant * ratio
    }
    fun hSeg(yy: Float, lit: Boolean) {
        if (!lit && !showGhost) return
        val c = if (lit) litColor else ghostColor
        val xL = xAtY(x + pad, yy)
        val xR = xAtY(x + w - pad, yy)
        if (xR <= xL + thick) return
        reusablePath.rewind()
        reusablePath.moveTo(xL, yy)
        reusablePath.lineTo(xL + halfT, yy - halfT)
        reusablePath.lineTo(xR - halfT, yy - halfT)
        reusablePath.lineTo(xR, yy)
        reusablePath.lineTo(xR - halfT, yy + halfT)
        reusablePath.lineTo(xL + halfT, yy + halfT)
        reusablePath.close()
        drawPath(path = reusablePath, color = c)
    }
    fun vSeg(baseX: Float, yTop: Float, yBot: Float, lit: Boolean) {
        if (!lit && !showGhost) return
        val c = if (lit) litColor else ghostColor
        if (yBot <= yTop + thick) return
        val xT = xAtY(baseX, yTop)
        val xB = xAtY(baseX, yBot)
        reusablePath.rewind()
        reusablePath.moveTo(xT, yTop)
        reusablePath.lineTo(xAtY(baseX + halfT, yTop + halfT), yTop + halfT)
        reusablePath.lineTo(xAtY(baseX + halfT, yBot - halfT), yBot - halfT)
        reusablePath.lineTo(xB, yBot)
        reusablePath.lineTo(xAtY(baseX - halfT, yBot - halfT), yBot - halfT)
        reusablePath.lineTo(xAtY(baseX - halfT, yTop + halfT), yTop + halfT)
        reusablePath.close()
        drawPath(path = reusablePath, color = c)
    }

    val yTop = y + halfT
    val yBot = y + h - halfT
    val leftX = x + halfT
    val rightX = x + w - halfT

    hSeg(yTop, (mask and (1 shl 0)) != 0) // a
    vSeg(rightX, yTop + pad, midY - pad, (mask and (1 shl 1)) != 0) // b
    vSeg(rightX, midY + pad, yBot - pad, (mask and (1 shl 2)) != 0) // c
    hSeg(yBot, (mask and (1 shl 3)) != 0) // d
    vSeg(leftX, midY + pad, yBot - pad, (mask and (1 shl 4)) != 0) // e
    vSeg(leftX, yTop + pad, midY - pad, (mask and (1 shl 5)) != 0) // f
    hSeg(midY, (mask and (1 shl 6)) != 0) // g
}

/**
 * Full-width curved horizontal RPM bar for [DashboardLayoutStyle.SUPERCAR_LINEAR].
 */
@Composable
fun SupercarLinearRpmBar(
    rpmValue: Float,
    maxRpm: Float,
    redlineStartRpm: Float,
    valueText: String,
    modifier: Modifier = Modifier,
    numberFontStyle: NumberFontStyle = NumberFontStyle.RACING_ITALIC
) {
    val palette = LocalCarColorPalette.current
    val liteMode = LocalCarLiteGraphics.current
    val gaugeSmoothness = LocalGaugeSmoothness.current
    val gaugeAnimSpec = rememberGaugeAnimationSpec(gaugeSmoothness, liteMode)
    val safeMax = maxRpm.coerceAtLeast(4000f)
    val safeRedline = redlineStartRpm.coerceIn(safeMax * 0.55f, safeMax * 0.95f)
    val targetFrac = (rpmValue / safeMax).coerceIn(0f, 1f)
    val animatedFrac: State<Float> = animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = gaugeAnimSpec,
        label = "SupercarRpmFrac"
    )
    val isRedline = rpmValue >= safeRedline

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
        ) {
            val w = size.width
            val h = size.height
            val segCount = 34
            val gap = (w * 0.008f).coerceIn(2f, 5f)
            val segW = (w - gap * (segCount - 1)) / segCount
            val currentFrac = animatedFrac.value
            val litCount = (currentFrac * segCount).roundToInt().coerceIn(0, segCount)
            val redStartIdx = ((safeRedline / safeMax) * segCount).roundToInt()
            val amberStartIdx = (redStartIdx * 0.78f).roundToInt()

            for (i in 0 until segCount) {
                val x = i * (segW + gap)
                // Gentle supercar upward sweep arch on right side
                val t = i.toFloat() / (segCount - 1).coerceAtLeast(1)
                val curveLift = (1f - t) * (1f - t) * h * 0.18f
                val segH = h * (0.48f + 0.42f * t)
                val top = (h - segH - curveLift * 0.25f).coerceAtLeast(2f)
                val lit = i < litCount
                val segColor = when {
                    i >= redStartIdx -> Color(0xFFFF2E4C)
                    i >= amberStartIdx -> Color(0xFFF59E0B)
                    else -> palette.primaryAccent
                }
                val drawColor = if (lit) {
                    segColor
                } else if (i >= redStartIdx) {
                    Color(0xFFFF2E4C).copy(alpha = 0.22f)
                } else {
                    palette.gaugeTrack
                }
                drawRoundRect(
                    color = drawColor,
                    topLeft = Offset(x, top),
                    size = Size(segW, segH),
                    cornerRadius = CornerRadius(segW * 0.25f, segW * 0.25f)
                )
            }
            if (!liteMode && isRedline) {
                drawRoundRect(
                    color = Color(0xFFFF2E4C).copy(alpha = 0.16f),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.widthIn(min = 84.dp)
        ) {
            Text(
                text = "RPM",
                style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isRedline) Color(0xFFFF2E4C) else palette.textSecondary
            )
            val cleanRpmText = remember(valueText) { stripBidiIsolates(valueText) }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = cleanRpmText,
                    style = CarTypography.NumericLarge.copy(
                        fontSize = 26.sp,
                        fontFeatureSettings = if (numberFontStyle == NumberFontStyle.DIGITAL_7_SEGMENT) null else "tnum",
                        fontStyle = FontStyle.Normal,
                        fontFamily = CarMindFonts.numberFontFamily(numberFontStyle),
                        textDirection = TextDirection.Ltr,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (isRedline) Color(0xFFFF2E4C) else palette.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
