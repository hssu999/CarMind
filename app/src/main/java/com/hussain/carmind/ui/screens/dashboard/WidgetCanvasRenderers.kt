package com.hussain.carmind.ui.screens.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hussain.carmind.domain.dashboard.GaugePointerStyle
import com.hussain.carmind.domain.dashboard.GaugeScaleCalculator
import com.hussain.carmind.domain.dashboard.NeedleThemeMode
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.ScaleLayout
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TextPlacement
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetRuntimeStats
import com.hussain.carmind.domain.dashboard.WidgetStyle
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.TelemetrySeverity
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarMindFonts
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.LocalAdapterStandby
import com.hussain.carmind.ui.theme.LocalCarColorPalette
import com.hussain.carmind.ui.theme.LocalCarDisplayScale
import com.hussain.carmind.ui.theme.LocalCarLiteGraphics
import com.hussain.carmind.ui.theme.LocalCarSurfaceTexture
import com.hussain.carmind.ui.theme.LocalGaugeSmoothness
import com.hussain.carmind.ui.theme.LocalGlobalDynamicColorMorphing
import com.hussain.carmind.ui.theme.Typography
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders any [WidgetConfig] across all 8 distinct v1.1 [WidgetDisplayStyle]s + optional spacer.
 * Animation states are read strictly during Canvas draw phases to avoid per-frame recomposition.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardWidgetCard(
    widget: WidgetConfig,
    rawValue: Float?,
    stats: WidgetRuntimeStats?,
    rawHistory: List<Float>,
    isConnected: Boolean,
    modifier: Modifier = Modifier,
    isSupported: Boolean = true,
    isStandby: Boolean = LocalAdapterStandby.current,
    isEditMode: Boolean = false,
    isSwapSelected: Boolean = false,
    isSwapCandidate: Boolean = false,
    isPreviewMode: Boolean = false,
    responsePingMs: Int = 0,
    surfaceTexture: SurfaceTexture = LocalCarSurfaceTexture.current,
    fullBleedTile: Boolean = false,
    vehicleSpeedKmh: Int? = null,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val style = widget.style
    val metadata = remember(widget.sensorId) { SensorCatalog.findMetadata(widget.sensorId) }
    val resolvedTitle = widget.customTitle?.takeIf { it.isNotBlank() }
        ?: metadata?.shortTitleAr
        ?: metadata?.titleArabic
        ?: widget.sensorId
    val isBatteryInStandby = isStandby && (
        widget.sensorId == SensorCatalog.ID_BATTERY ||
            widget.sensorId == SensorCatalog.ID_CONTROL_MODULE_VOLTAGE
        )
    val resolvedUnit = if (isSupported || !isConnected || isStandby) {
        widget.customUnit?.takeIf { it.isNotBlank() } ?: metadata?.defaultUnit ?: ""
    } else {
        ""
    }
    val isSigned = (metadata?.supportsSignedDisplay == true) || style.minValue < 0f

    val calibratedValue: Float? = when {
        isBatteryInStandby && rawValue != null && rawValue > 0f -> rawValue + style.calibrationOffset
        isStandby -> null
        isConnected && isSupported && rawValue != null -> rawValue + style.calibrationOffset
        else -> null
    }

    val valueText = when {
        isBatteryInStandby && calibratedValue != null -> SensorCatalog.formatCalibratedValue(
            value = calibratedValue,
            decimalPlaces = style.decimalPlaces,
            signed = false
        )
        isStandby -> "--"
        isConnected && !isSupported -> "غير مدعوم"
        calibratedValue != null -> SensorCatalog.formatCalibratedValue(
            value = calibratedValue,
            decimalPlaces = style.decimalPlaces,
            signed = isSigned
        )
        else -> "--"
    }

    val activePalette = LocalCarColorPalette.current
    val liteMode = LocalCarLiteGraphics.current
    val gaugeSmoothness = LocalGaugeSmoothness.current
    val globalDynamicMorphing = LocalGlobalDynamicColorMorphing.current

    val range = (style.maxValue - style.minValue).let { if (abs(it) < 0.0001f) 1f else it }
    val targetProgress = if (calibratedValue != null) {
        ((calibratedValue - style.minValue) / range).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progressAnimSpec = rememberGaugeAnimationSpec(gaugeSmoothness, liteMode)
    val animatedProgress: State<Float> = animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = progressAnimSpec,
        label = "WidgetProgressSmooth"
    )

    val effectiveRadiusDp = if (fullBleedTile) 0 else style.cornerRadiusDp.coerceIn(0, 36)
    val shape = remember(effectiveRadiusDp) { RoundedCornerShape(effectiveRadiusDp.dp) }

    if (style.displayStyle == WidgetDisplayStyle.EMPTY_SPACE) {
        EmptySpaceWidgetTile(
            modifier = modifier,
            shape = shape,
            isEditMode = isEditMode || isPreviewMode || isSwapSelected || isSwapCandidate,
            isSwapSelected = isSwapSelected,
            isSwapCandidate = isSwapCandidate,
            onClick = onClick,
            onLongClick = onLongClick
        )
        return
    }

    val renderColors = remember(
        widget,
        calibratedValue,
        isConnected,
        isSupported,
        isStandby,
        activePalette,
        vehicleSpeedKmh,
        globalDynamicMorphing
    ) {
        resolveFullWidgetColors(
            widget = widget,
            calibratedValue = calibratedValue,
            isConnected = isConnected,
            isSupported = isSupported,
            palette = activePalette,
            vehicleSpeedKmh = vehicleSpeedKmh,
            isStandby = isStandby,
            globalDynamicMorphing = globalDynamicMorphing
        )
    }

    val useMorphSmoothColor = (style.dynamicColorMorphing || globalDynamicMorphing) && !liteMode
    val morphedAccentColor by animateColorAsState(
        targetValue = renderColors.activeZoneOrSemanticColor,
        animationSpec = tween(durationMillis = if (useMorphSmoothColor) 260 else 0),
        label = "WidgetDynamicMorphColor"
    )
    val effectiveAccentColor = if (useMorphSmoothColor) morphedAccentColor else renderColors.activeZoneOrSemanticColor

    val visualAlertActive = !isStandby && (
        renderColors.semanticSeverity == TelemetrySeverity.DANGER ||
            (widget.alert.enabled && widget.alert.visualAlertEnabled &&
                isWidgetAlertBreached(widget, calibratedValue, isConnected, isSupported, vehicleSpeedKmh))
        )

    val alertPulseState: State<Float> = if (visualAlertActive && !liteMode) {
        val transition = rememberInfiniteTransition(label = "CarMindAlertPulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "AlertPulseAlpha"
        )
    } else if (visualAlertActive) {
        remember { mutableFloatStateOf(0.85f) }
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val alertRimColor = if (renderColors.isAlertFilled) {
        renderColors.primaryText
    } else {
        parseHexColorOrDefault(widget.alert.visualAlertColorHex, activePalette.dangerColor)
    }

    val effectiveBorderColor = when {
        isSwapSelected -> CarColors.Amber
        isSwapCandidate -> CarColors.Cyan
        visualAlertActive -> alertRimColor
        isEditMode -> CarColors.Cyan.copy(alpha = 0.65f)
        else -> renderColors.border.copy(alpha = style.borderOpacity.coerceIn(0f, 1f))
    }
    val borderWidth = when {
        fullBleedTile && !isEditMode && !isSwapSelected && !visualAlertActive -> 0.5.dp
        isSwapSelected || visualAlertActive -> 1.8.dp
        isSwapCandidate || isEditMode -> 1.4.dp
        else -> 1.dp
    }

    val effectiveTexture = if (renderColors.isAlertFilled ||
        (style.displayStyle == WidgetDisplayStyle.STATUS_PILL && isConnected && isSupported && !isStandby)
    ) {
        SurfaceTexture.CLEAN_MATTE
    } else {
        surfaceTexture
    }

    val drawMatteGlassSheen = !liteMode && !activePalette.isLight && !activePalette.isSunlightBoost &&
        !renderColors.isAlertFilled && effectiveTexture == SurfaceTexture.CLEAN_MATTE

    Box(
        modifier = modifier
            .clip(shape)
            .carSurfaceTexture(
                texture = effectiveTexture,
                cardBgStart = renderColors.cardBgStart,
                cardBgEnd = renderColors.cardBgEnd,
                accentColor = effectiveAccentColor,
                liteGraphicsMode = liteMode,
                isSunlightBoost = activePalette.isSunlightBoost
            )
            .drawBehind {
                if (drawMatteGlassSheen) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.045f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.45f
                        )
                    )
                }
                if (visualAlertActive) {
                    val pulse = alertPulseState.value
                    val rPx = effectiveRadiusDp.dp.toPx()
                    drawRoundRect(
                        color = alertRimColor.copy(alpha = 0.25f + pulse * 0.55f),
                        cornerRadius = CornerRadius(rPx, rPx),
                        style = Stroke(width = 3.5.dp.toPx())
                    )
                }
            }
            .border(width = borderWidth, color = effectiveBorderColor, shape = shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(
                horizontal = if (fullBleedTile) 7.dp else 9.dp,
                vertical = if (fullBleedTile) 5.dp else 6.dp
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            WidgetTopBand(
                title = resolvedTitle,
                valueText = valueText,
                unit = resolvedUnit,
                style = style,
                titleColor = renderColors.secondaryText,
                valueColor = renderColors.primaryText,
                unitColor = renderColors.unitText,
                visualAlertActive = visualAlertActive,
                alertColor = alertRimColor,
                isEditMode = isEditMode,
                isSwapSelected = isSwapSelected,
                colSpan = widget.normalizedColSpan,
                pingMs = responsePingMs,
                isConnected = isConnected,
                isStandby = isStandby,
                cardBgColor = renderColors.cardBgStart,
                isAlertFilled = renderColors.isAlertFilled || (style.displayStyle == WidgetDisplayStyle.STATUS_PILL && isConnected && isSupported && !isStandby)
            )

            WidgetTopReadoutBand(
                valueText = valueText,
                unit = resolvedUnit,
                style = style,
                valueColor = renderColors.primaryText,
                unitColor = renderColors.unitText
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val defaultStep = metadata?.defaultScaleStep
                when (style.displayStyle) {
                    WidgetDisplayStyle.CLASSIC_DIAL -> ClassicDialBody(
                        style = style,
                        defaultScaleStep = defaultStep,
                        progressState = animatedProgress,
                        valueText = valueText,
                        unit = resolvedUnit,
                        trackColor = renderColors.track,
                        accentColor = effectiveAccentColor,
                        pointerColor = renderColors.pointer,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText,
                        tickLabelColor = renderColors.secondaryText,
                        liteMode = liteMode
                    )

                    WidgetDisplayStyle.GIANT_DIGITAL -> GiantDigitalBody(
                        style = style,
                        valueText = valueText,
                        unit = resolvedUnit,
                        accentColor = effectiveAccentColor,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText
                    )

                    WidgetDisplayStyle.GRADUATED_BAR -> GraduatedBarBody(
                        style = style,
                        defaultScaleStep = defaultStep,
                        progressState = animatedProgress,
                        valueText = valueText,
                        unit = resolvedUnit,
                        trackColor = renderColors.track,
                        accentColor = effectiveAccentColor,
                        pointerColor = renderColors.pointer,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText,
                        scaleColor = renderColors.secondaryText
                    )

                    WidgetDisplayStyle.BOLD_RING -> BoldRingBody(
                        style = style,
                        defaultScaleStep = defaultStep,
                        progressState = animatedProgress,
                        valueText = valueText,
                        unit = resolvedUnit,
                        trackColor = renderColors.track,
                        accentColor = effectiveAccentColor,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText,
                        scaleColor = renderColors.secondaryText,
                        liteMode = liteMode
                    )

                    WidgetDisplayStyle.WIDE_SEMI_ARC -> WideSemiArcBody(
                        style = style,
                        defaultScaleStep = defaultStep,
                        progressState = animatedProgress,
                        valueText = valueText,
                        unit = resolvedUnit,
                        trackColor = renderColors.track,
                        accentColor = effectiveAccentColor,
                        pointerColor = renderColors.pointer,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText,
                        scaleColor = renderColors.secondaryText,
                        liteMode = liteMode
                    )

                    WidgetDisplayStyle.VERTICAL_PILL -> VerticalPillBody(
                        style = style,
                        defaultScaleStep = defaultStep,
                        progressState = animatedProgress,
                        valueText = valueText,
                        unit = resolvedUnit,
                        trackColor = renderColors.track,
                        accentColor = effectiveAccentColor,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText,
                        scaleColor = renderColors.secondaryText
                    )

                    WidgetDisplayStyle.LIVE_SPARKLINE -> LiveSparklineBody(
                        style = style,
                        defaultScaleStep = defaultStep,
                        rawHistory = rawHistory,
                        calibratedValue = calibratedValue,
                        valueText = valueText,
                        unit = resolvedUnit,
                        trackColor = renderColors.track,
                        accentColor = effectiveAccentColor,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText,
                        scaleColor = renderColors.secondaryText,
                        liteMode = liteMode
                    )

                    WidgetDisplayStyle.STATUS_PILL -> StatusPillBody(
                        style = style,
                        valueText = valueText,
                        unit = resolvedUnit,
                        severity = renderColors.semanticSeverity,
                        valueColor = renderColors.primaryText,
                        unitColor = renderColors.unitText,
                        cardBg = renderColors.cardBgStart,
                        isConnected = isConnected,
                        isSupported = isSupported
                    )

                    WidgetDisplayStyle.EMPTY_SPACE -> Unit
                }
            }

            WidgetBottomBand(
                title = resolvedTitle,
                valueText = valueText,
                unit = resolvedUnit,
                style = style,
                titleColor = renderColors.secondaryText,
                valueColor = renderColors.primaryText,
                unitColor = renderColors.unitText
            )

            WidgetStatsFooterRow(
                style = style,
                stats = stats,
                isSigned = isSigned,
                cardBgColor = renderColors.cardBgStart,
                textColor = renderColors.primaryText,
                accentColor = renderColors.activeZoneOrSemanticColor
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmptySpaceWidgetTile(
    modifier: Modifier,
    shape: RoundedCornerShape,
    isEditMode: Boolean,
    isSwapSelected: Boolean,
    isSwapCandidate: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val dashColor = when {
        isSwapSelected -> CarColors.Amber
        isSwapCandidate -> CarColors.Cyan
        isEditMode -> CarColors.Border
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (isEditMode) {
                    Modifier
                        .background(CarColors.Surface.copy(alpha = 0.25f), shape)
                        .drawBehind {
                            drawRoundRect(
                                color = dashColor,
                                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                                style = Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                )
                            )
                        }
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isEditMode) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(8.dp)
            ) {
                Icon(
                    imageVector = CarMindIcons.Layers,
                    contentDescription = null,
                    tint = CarColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "فراغ",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun WidgetTopBand(
    title: String,
    valueText: String,
    unit: String,
    style: WidgetStyle,
    titleColor: Color,
    valueColor: Color,
    unitColor: Color,
    visualAlertActive: Boolean,
    alertColor: Color,
    isEditMode: Boolean,
    isSwapSelected: Boolean,
    colSpan: Int,
    pingMs: Int,
    isConnected: Boolean,
    isStandby: Boolean = false,
    cardBgColor: Color,
    isAlertFilled: Boolean = false
) {
    val showTitleTop = style.titleStyle.placement == TextPlacement.TOP ||
        style.titleStyle.placement == TextPlacement.START ||
        style.titleStyle.placement == TextPlacement.END
    val showPing = style.showPingMs && isConnected && !isStandby && pingMs > 0

    if (!showTitleTop && !visualAlertActive && !isEditMode && !isSwapSelected && !showPing && !isStandby) {
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showTitleTop) {
            AutoFitSingleLineText(
                text = title,
                color = titleColor,
                baseStyle = style.titleStyle.toComposeTextStyle(
                    isNumeric = false,
                    titleFontStyle = style.titleFontStyle
                ),
                minFontSizeSp = 8.5f,
                alignment = when (style.titleStyle.placement) {
                    TextPlacement.END -> Alignment.CenterEnd
                    TextPlacement.TOP -> Alignment.Center
                    else -> Alignment.CenterStart
                },
                isBold = style.titleStyle.isBold,
                isItalic = style.titleStyle.isItalic,
                isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isStandby) {
                Surface(
                    color = CarColors.AmberContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "السلف مطفأ",
                        style = Typography.labelSmall.copy(fontSize = 9.sp),
                        color = CarColors.Amber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            if (showPing) {
                val chipBg = CarThemeCatalog.blendColors(cardBgColor, valueColor, 0.14f)
                Surface(
                    color = chipBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = CarBidi.isolateLtr("${pingMs}ms"),
                        style = CarTypography.NumericSmall.copy(fontSize = 9.5.sp),
                        color = titleColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            if (visualAlertActive) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(alertColor)
                )
            }
            if (isEditMode && colSpan == 2) {
                val badgeBg = if (isAlertFilled) valueColor.copy(alpha = 0.18f) else CarColors.CyanContainer
                val badgeFg = if (isAlertFilled) valueColor else CarColors.Cyan
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = CarBidi.isolateLtr("2×"),
                        style = Typography.labelSmall,
                        color = badgeFg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            if (isEditMode) {
                Icon(
                    imageVector = CarMindIcons.Edit,
                    contentDescription = "تعديل",
                    tint = when {
                        isAlertFilled -> valueColor
                        isSwapSelected -> CarColors.Amber
                        else -> CarColors.Cyan
                    },
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun WidgetTopReadoutBand(
    valueText: String,
    unit: String,
    style: WidgetStyle,
    valueColor: Color,
    unitColor: Color
) {
    val showValueTop = style.valueStyle.placement == TextPlacement.TOP
    val showUnitTop = unit.isNotBlank() && style.unitStyle.placement == TextPlacement.TOP && !isValueInGaugeBody(style)
    if (!showValueTop && !showUnitTop) return

    val showUnitBesideTopValue = showValueTop && unit.isNotBlank() &&
        style.unitStyle.placement != TextPlacement.HIDDEN &&
        style.unitStyle.placement != TextPlacement.BOTTOM

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showValueTop) {
            if (showUnitBesideTopValue && style.unitStyle.placement == TextPlacement.START) {
                StyledGaugeText(
                    text = CarBidi.isolateLtr(unit),
                    color = unitColor,
                    style = style.unitStyle.toComposeTextStyle(
                        isNumeric = false,
                        titleFontStyle = style.titleFontStyle
                    ).copy(fontSize = style.unitStyle.fontSizeSp.safeCoerceIn(8f, 16f).sp),
                    isBold = style.unitStyle.isBold,
                    isItalic = style.unitStyle.isItalic,
                    isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            StyledGaugeText(
                text = stripBidiIsolates(valueText),
                color = valueColor,
                style = style.valueStyle.toComposeTextStyle(
                    isNumeric = true,
                    numberFontStyle = style.numberFontStyle
                ).copy(fontSize = style.valueStyle.fontSizeSp.safeCoerceIn(10f, 22f).sp),
                isBold = style.valueStyle.isBold,
                isItalic = style.valueStyle.isItalic,
                isBundledSingleWeight = true,
                inherentlyItalic = CarMindFonts.isInherentlyItalic(style.numberFontStyle),
                maxLines = 1,
                softWrap = false
            )
            if (showUnitBesideTopValue && style.unitStyle.placement != TextPlacement.START) {
                Spacer(modifier = Modifier.width(5.dp))
                StyledGaugeText(
                    text = CarBidi.isolateLtr(unit),
                    color = unitColor,
                    style = style.unitStyle.toComposeTextStyle(
                        isNumeric = false,
                        titleFontStyle = style.titleFontStyle
                    ).copy(fontSize = style.unitStyle.fontSizeSp.safeCoerceIn(8f, 16f).sp),
                    isBold = style.unitStyle.isBold,
                    isItalic = style.unitStyle.isItalic,
                    isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else if (showUnitTop) {
            StyledGaugeText(
                text = CarBidi.isolateLtr(unit),
                color = unitColor,
                style = style.unitStyle.toComposeTextStyle(
                    isNumeric = false,
                    titleFontStyle = style.titleFontStyle
                ).copy(fontSize = style.unitStyle.fontSizeSp.safeCoerceIn(8f, 16f).sp),
                isBold = style.unitStyle.isBold,
                isItalic = style.unitStyle.isItalic,
                isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun isValueInGaugeBody(style: WidgetStyle): Boolean =
    style.valueStyle.placement == TextPlacement.CENTER ||
        style.valueStyle.placement == TextPlacement.START ||
        style.valueStyle.placement == TextPlacement.END

@Composable
private fun WidgetBottomBand(
    title: String,
    valueText: String,
    unit: String,
    style: WidgetStyle,
    titleColor: Color,
    valueColor: Color,
    unitColor: Color
) {
    val showTitleBottom = style.titleStyle.placement == TextPlacement.BOTTOM
    val showValueBottom = style.valueStyle.placement == TextPlacement.BOTTOM
    val showUnitBottom = unit.isNotBlank() &&
        !isValueInGaugeBody(style) &&
        style.unitStyle.placement == TextPlacement.BOTTOM
    val showUnitInlineWithBottomValue = showValueBottom && unit.isNotBlank() &&
        style.unitStyle.placement != TextPlacement.HIDDEN &&
        style.unitStyle.placement != TextPlacement.TOP &&
        !showUnitBottom

    if (!showTitleBottom && !showValueBottom && !showUnitBottom) return

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showTitleBottom) {
            AutoFitSingleLineText(
                text = title,
                color = titleColor,
                baseStyle = style.titleStyle.toComposeTextStyle(
                    isNumeric = false,
                    titleFontStyle = style.titleFontStyle
                ),
                minFontSizeSp = 8.5f,
                isBold = style.titleStyle.isBold,
                isItalic = style.titleStyle.isItalic,
                isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        if (showValueBottom) {
            if (showTitleBottom) Spacer(modifier = Modifier.width(6.dp))
            if (showUnitInlineWithBottomValue && style.unitStyle.placement == TextPlacement.START) {
                StyledGaugeText(
                    text = CarBidi.isolateLtr(unit),
                    color = unitColor,
                    style = style.unitStyle.toComposeTextStyle(
                        isNumeric = false,
                        titleFontStyle = style.titleFontStyle
                    ).copy(fontSize = style.unitStyle.fontSizeSp.safeCoerceIn(8f, 16f).sp),
                    isBold = style.unitStyle.isBold,
                    isItalic = style.unitStyle.isItalic,
                    isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            StyledGaugeText(
                text = stripBidiIsolates(valueText),
                color = valueColor,
                style = style.valueStyle.toComposeTextStyle(
                    isNumeric = true,
                    numberFontStyle = style.numberFontStyle
                ).copy(fontSize = style.valueStyle.fontSizeSp.safeCoerceIn(10f, 22f).sp),
                isBold = style.valueStyle.isBold,
                isItalic = style.valueStyle.isItalic,
                isBundledSingleWeight = true,
                inherentlyItalic = CarMindFonts.isInherentlyItalic(style.numberFontStyle),
                maxLines = 1,
                softWrap = false
            )
            if (showUnitInlineWithBottomValue && style.unitStyle.placement != TextPlacement.START) {
                Spacer(modifier = Modifier.width(4.dp))
                StyledGaugeText(
                    text = CarBidi.isolateLtr(unit),
                    color = unitColor,
                    style = style.unitStyle.toComposeTextStyle(
                        isNumeric = false,
                        titleFontStyle = style.titleFontStyle
                    ).copy(fontSize = style.unitStyle.fontSizeSp.safeCoerceIn(8f, 16f).sp),
                    isBold = style.unitStyle.isBold,
                    isItalic = style.unitStyle.isItalic,
                    isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        if (showUnitBottom) {
            if (showTitleBottom || showValueBottom) Spacer(modifier = Modifier.width(4.dp))
            StyledGaugeText(
                text = CarBidi.isolateLtr(unit),
                color = unitColor,
                style = style.unitStyle.toComposeTextStyle(
                    isNumeric = false,
                    titleFontStyle = style.titleFontStyle
                ).copy(fontSize = style.unitStyle.fontSizeSp.safeCoerceIn(8f, 16f).sp),
                isBold = style.unitStyle.isBold,
                isItalic = style.unitStyle.isItalic,
                isBundledSingleWeight = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Shared single-source-of-truth readout composable honoring `valueStyle` and `unitStyle`
 * (`isBold`, `isItalic`, `placement`, `colorHex`, `fontSizeSp`) inside every gauge body.
 */
@Composable
private fun GaugeValueAndUnitReadout(
    style: WidgetStyle,
    valueText: String,
    unit: String,
    valueColor: Color,
    unitColor: Color,
    maxScaleMultiplier: Float = 1.35f,
    minFontSizeSp: Float = 12f,
    fillWidthMode: Boolean = false,
    unitSizeMultiplier: Float = 1.0f,
    unitMaxFontSizeSp: Float? = null,
    defaultUnitHorizontal: Boolean = false,
    leadingUnitDecor: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val showValueInBody = isValueInGaugeBody(style)
    val unitPlacement = style.unitStyle.placement
    val showUnitInBody = unit.isNotBlank() && unitPlacement != TextPlacement.HIDDEN && (
        showValueInBody ||
            (unitPlacement != TextPlacement.TOP && unitPlacement != TextPlacement.BOTTOM &&
                style.valueStyle.placement != TextPlacement.TOP && style.valueStyle.placement != TextPlacement.BOTTOM)
        )
    if (!showValueInBody && !showUnitInBody) return

    val valueAlignment = when (style.valueStyle.placement) {
        TextPlacement.START -> Alignment.CenterStart
        TextPlacement.END -> Alignment.CenterEnd
        else -> Alignment.Center
    }
    val colHAlign = when (style.valueStyle.placement) {
        TextPlacement.START -> Alignment.Start
        TextPlacement.END -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val resolvedUnitSp = (style.unitStyle.fontSizeSp * unitSizeMultiplier)
        .let { if (unitMaxFontSizeSp != null) it.coerceAtMost(unitMaxFontSizeSp) else it }
        .coerceAtLeast(8.0f)
    val unitBundled = CarMindFonts.isBundledSingleWeightTitle(style.titleFontStyle)
    val unitStyleCompose = style.unitStyle.toComposeTextStyle(
        isNumeric = false,
        titleFontStyle = style.titleFontStyle
    ).copy(fontSize = resolvedUnitSp.sp)

    val renderUnit: @Composable () -> Unit = {
        StyledGaugeText(
            text = CarBidi.isolateLtr(unit),
            color = unitColor,
            style = unitStyleCompose,
            isBold = style.unitStyle.isBold,
            isItalic = style.unitStyle.isItalic,
            isBundledSingleWeight = unitBundled,
            maxLines = 1,
            softWrap = false
        )
    }

    val renderValue: @Composable (Modifier) -> Unit = { m ->
        AutoFitNumericReadout(
            text = valueText,
            color = valueColor,
            baseStyle = style.valueStyle.toComposeTextStyle(
                isNumeric = true,
                numberFontStyle = style.numberFontStyle
            ),
            numberFontStyle = style.numberFontStyle,
            maxScaleMultiplier = maxScaleMultiplier,
            minFontSizeSp = minFontSizeSp,
            fillWidthMode = fillWidthMode,
            isBold = style.valueStyle.isBold,
            isItalic = style.valueStyle.isItalic,
            contentAlignment = valueAlignment,
            modifier = m
        )
    }

    if (!showValueInBody) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            renderUnit()
        }
        return
    }

    if (!showUnitInBody) {
        Box(modifier = modifier, contentAlignment = valueAlignment) {
            renderValue(Modifier.fillMaxSize())
        }
        return
    }

    val useHorizontal = when (unitPlacement) {
        TextPlacement.START, TextPlacement.END -> true
        TextPlacement.TOP, TextPlacement.BOTTOM -> false
        TextPlacement.CENTER -> defaultUnitHorizontal
        TextPlacement.HIDDEN -> false
    }

    if (useHorizontal) {
        val hArr = when (style.valueStyle.placement) {
            TextPlacement.START -> Arrangement.Start
            TextPlacement.END -> Arrangement.End
            else -> Arrangement.Center
        }
        Row(
            modifier = modifier,
            horizontalArrangement = hArr,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (unitPlacement == TextPlacement.START) {
                renderUnit()
                Spacer(modifier = Modifier.width(5.dp))
                renderValue(Modifier.weight(1f, fill = false).fillMaxHeight())
            } else {
                renderValue(Modifier.weight(1f, fill = false).fillMaxHeight())
                Spacer(modifier = Modifier.width(5.dp))
                renderUnit()
            }
        }
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = colHAlign,
            verticalArrangement = Arrangement.Center
        ) {
            if (unitPlacement == TextPlacement.TOP) {
                renderUnit()
                renderValue(Modifier.fillMaxWidth().weight(1f))
            } else {
                renderValue(Modifier.fillMaxWidth().weight(1f))
                if (leadingUnitDecor != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        leadingUnitDecor()
                        Spacer(modifier = Modifier.width(10.dp))
                        renderUnit()
                    }
                } else {
                    renderUnit()
                }
            }
        }
    }
}

private fun Float.safeCoerceIn(minVal: Float, maxVal: Float): Float =
    if (!this.isFinite()) minVal
    else if (maxVal <= minVal) maxVal
    else this.coerceIn(minVal, maxVal)

@Composable
private fun WidgetStatsFooterRow(
    style: WidgetStyle,
    stats: WidgetRuntimeStats?,
    isSigned: Boolean,
    cardBgColor: Color,
    textColor: Color,
    accentColor: Color
) {
    if (!style.showMin && !style.showMax && !style.showAvg) return
    val activeCount = (if (style.showMin) 1 else 0) +
        (if (style.showAvg) 1 else 0) +
        (if (style.showMax) 1 else 0)
    val chipBg = CarThemeCatalog.blendColors(cardBgColor, textColor, 0.14f)
    val displayScale = LocalCarDisplayScale.current.coerceIn(1.0f, 1.15f)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availW = maxWidth
        val configuredSp = style.statsFontSizeSp.coerceIn(9f, 20f)
        val widthCapSp = when {
            activeCount == 1 || availW >= 220.dp -> 20.0f
            activeCount == 2 && availW >= 145.dp -> 17.5f
            activeCount == 2 -> 14.0f
            availW >= 195.dp -> 16.0f
            availW >= 145.dp -> 13.5f
            else -> 11.5f
        }
        val valueFontSp = minOf(configuredSp * displayScale, widthCapSp).coerceIn(9f, 20f)
        val symbolFontSp = (valueFontSp * 0.84f).coerceIn(8.5f, 15.5f)
        val hPad = if (activeCount >= 3 && availW < 150.dp) 4.dp else 7.dp
        val vPad = if (activeCount >= 3 && availW < 150.dp) 2.dp else 3.dp
        val minSymbolColor = if (CarThemeCatalog.contrastRatio(accentColor, cardBgColor) >= 3.2f) accentColor else textColor
        val avgSymbolColor = if (CarThemeCatalog.contrastRatio(CarColors.Emerald, cardBgColor) >= 3.2f) CarColors.Emerald else textColor
        val maxSymbolColor = if (CarThemeCatalog.contrastRatio(CarColors.Amber, cardBgColor) >= 3.2f) CarColors.Amber else textColor

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (style.showMin) {
                CornerStatChip(
                    symbol = "▼",
                    symbolColor = minSymbolColor,
                    valueText = stats?.let {
                        SensorCatalog.formatCalibratedValue(it.min, style.decimalPlaces, isSigned)
                    } ?: "--",
                    chipBg = chipBg,
                    textColor = textColor,
                    symbolFontSp = symbolFontSp,
                    valueFontSp = valueFontSp,
                    horizontalPadDp = hPad,
                    verticalPadDp = vPad,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            if (style.showAvg) {
                CornerStatChip(
                    symbol = "Ø",
                    symbolColor = avgSymbolColor,
                    valueText = stats?.let {
                        SensorCatalog.formatCalibratedValue(it.avg, style.decimalPlaces, isSigned)
                    } ?: "--",
                    chipBg = chipBg,
                    textColor = textColor,
                    symbolFontSp = symbolFontSp,
                    valueFontSp = valueFontSp,
                    horizontalPadDp = hPad,
                    verticalPadDp = vPad,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            if (style.showMax) {
                CornerStatChip(
                    symbol = "▲",
                    symbolColor = maxSymbolColor,
                    valueText = stats?.let {
                        SensorCatalog.formatCalibratedValue(it.max, style.decimalPlaces, isSigned)
                    } ?: "--",
                    chipBg = chipBg,
                    textColor = textColor,
                    symbolFontSp = symbolFontSp,
                    valueFontSp = valueFontSp,
                    horizontalPadDp = hPad,
                    verticalPadDp = vPad,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}

@Composable
private fun CornerStatChip(
    symbol: String,
    symbolColor: Color,
    valueText: String,
    chipBg: Color,
    textColor: Color,
    symbolFontSp: Float,
    valueFontSp: Float,
    horizontalPadDp: androidx.compose.ui.unit.Dp,
    verticalPadDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val chipShape = remember { RoundedCornerShape(8.dp) }
    Row(
        modifier = modifier
            .clip(chipShape)
            .background(chipBg, chipShape)
            .border(width = 0.9.dp, color = symbolColor.copy(alpha = 0.48f), shape = chipShape)
            .padding(horizontal = horizontalPadDp, vertical = verticalPadDp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = symbol,
            style = Typography.labelMedium.copy(
                fontSize = symbolFontSp.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = symbolColor,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = CarBidi.isolateLtr(valueText),
            style = CarTypography.NumericSmall.copy(
                fontSize = valueFontSp.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

// ============================================================================
// Shape 1: CLASSIC_DIAL (Car Scanner Style Graduated Dial + Redline + Needle)
// ============================================================================
@Composable
private fun ClassicDialBody(
    style: WidgetStyle,
    defaultScaleStep: Float?,
    progressState: State<Float>,
    valueText: String,
    unit: String,
    trackColor: Color,
    accentColor: Color,
    pointerColor: Color,
    valueColor: Color,
    unitColor: Color,
    tickLabelColor: Color,
    liteMode: Boolean
) {
    val startAngle = style.gaugeStartAngle.takeIf { it.isFinite() } ?: 135f
    val sweepAngle = style.gaugeSweepAngle.takeIf { it.isFinite() && it in 180f..300f } ?: 270f
    val range = (style.maxValue - style.minValue).let { if (abs(it) < 0.0001f) 1f else it }
    val measurer = rememberTextMeasurer()
    val needlePath = remember { Path() }

    val scaleLayout: ScaleLayout = remember(
        style.minValue,
        style.maxValue,
        style.scaleStep,
        defaultScaleStep,
        style.decimalPlaces,
        style.useScaleKAbbreviation,
        style.useScaleX1000
    ) {
        GaugeScaleCalculator.computeScale(
            minValue = style.minValue,
            maxValue = style.maxValue,
            manualStep = style.scaleStep,
            defaultStep = defaultScaleStep,
            decimalPlaces = style.decimalPlaces,
            useKAbbreviation = style.useScaleKAbbreviation,
            minorSubdivisionsPerStep = 2,
            useX1000Scale = style.useScaleX1000
        )
    }

    val tickLabelSizeSp = style.scaleNumberSizeSp.coerceIn(6f, 16f)
    val tickLabels: List<Pair<Float, TextLayoutResult>> = remember(
        scaleLayout,
        style.showScaleNumbers,
        tickLabelColor,
        tickLabelSizeSp
    ) {
        if (!style.showScaleNumbers) {
            emptyList()
        } else {
            val densityAdjusted = if (scaleLayout.majorTicks.size > 9) {
                (tickLabelSizeSp * 0.90f).coerceAtLeast(6f)
            } else {
                tickLabelSizeSp
            }
            val labelStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = densityAdjusted.sp,
                fontWeight = FontWeight.SemiBold,
                color = tickLabelColor,
                fontFeatureSettings = "tnum"
            )
            scaleLayout.majorTicks.map { tick ->
                tick.fraction to measurer.measure(
                    text = tick.label,
                    style = labelStyle,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
    val x1000IndicatorLayout: TextLayoutResult? = remember(style.useScaleX1000, style.showScaleNumbers, tickLabelColor, tickLabelSizeSp) {
        if (style.useScaleX1000 && style.showScaleNumbers) {
            measurer.measure(
                text = "×1000",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = (tickLabelSizeSp * 0.96f).coerceIn(7f, 12f).sp,
                    fontWeight = FontWeight.Bold,
                    color = tickLabelColor.copy(alpha = 0.88f)
                ),
                maxLines = 1,
                softWrap = false
            )
        } else {
            null
        }
    }
    val visualScale = style.gaugeVisualScale.coerceIn(0.70f, 1.25f)
    val thicknessScale = style.gaugeThicknessScale.coerceIn(0.55f, 1.85f)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val maxFit = minOf(maxWidth, maxHeight)
        val diameterDp = (maxFit * visualScale).coerceAtMost(maxFit)

        Box(
            modifier = Modifier.size(diameterDp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDim = size.minDimension
                if (minDim < 36f) return@Canvas
                val outerPad = minDim * (0.065f / visualScale.coerceAtLeast(0.85f)).coerceIn(0.025f, 0.14f)
                val trackStroke = (minDim * 0.065f * thicknessScale).safeCoerceIn(3.5f, (minDim * 0.16f).coerceAtLeast(3.5f))
                val dialDiameter = minDim - outerPad * 2f
                val topLeft = Offset(
                    x = (size.width - dialDiameter) * 0.5f,
                    y = (size.height - dialDiameter) * 0.5f
                )
                val arcSize = Size(dialDiameter, dialDiameter)
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val outerRadius = dialDiameter * 0.5f
                val trackStrokeObj = Stroke(width = trackStroke, cap = StrokeCap.Round)
                val zoneStrokeObj = Stroke(width = trackStroke * 0.55f, cap = StrokeCap.Butt)

                // Base dark track
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = trackStrokeObj
                )

                // Semantic zones / Redline highlight sector along outer rim
                if (style.zonesEnabled && style.zones.isNotEmpty()) {
                    style.zones.forEach { z ->
                        val fStart = ((z.startValue - style.minValue) / range).coerceIn(0f, 1f)
                        val fEnd = ((z.endValue - style.minValue) / range).coerceIn(0f, 1f)
                        if (fEnd > fStart) {
                            val zColor = parseHexColorOrDefault(z.colorHex, accentColor)
                            drawArc(
                                color = zColor.copy(alpha = 0.65f),
                                startAngle = startAngle + sweepAngle * fStart,
                                sweepAngle = sweepAngle * (fEnd - fStart),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = zoneStrokeObj
                            )
                        }
                    }
                } else {
                    // Subtle default redline accent at upper 18%
                    drawArc(
                        color = Color(0xFFFF2E4C).copy(alpha = 0.72f),
                        startAngle = startAngle + sweepAngle * 0.82f,
                        sweepAngle = sweepAngle * 0.18f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = zoneStrokeObj
                    )
                }

                // Step-aligned Minor & Major ticks
                val tickOuter = outerRadius - trackStroke * 0.72f
                val minorTickLen = outerRadius * 0.052f
                val majorTickLen = outerRadius * 0.105f

                for (frac in scaleLayout.minorFractions) {
                    val rad = ((startAngle + sweepAngle * frac) * PI / 180.0).toFloat()
                    val tickCol = if (frac >= 0.82f) {
                        Color(0xFFFF3B5C).copy(alpha = 0.68f)
                    } else {
                        tickLabelColor.copy(alpha = 0.48f)
                    }
                    drawLine(
                        color = tickCol,
                        start = Offset(
                            center.x + cos(rad) * (tickOuter - minorTickLen),
                            center.y + sin(rad) * (tickOuter - minorTickLen)
                        ),
                        end = Offset(center.x + cos(rad) * tickOuter, center.y + sin(rad) * tickOuter),
                        strokeWidth = 1.2f,
                        cap = StrokeCap.Round
                    )
                }

                for (tick in scaleLayout.majorTicks) {
                    val frac = tick.fraction
                    val rad = ((startAngle + sweepAngle * frac) * PI / 180.0).toFloat()
                    val tickCol = if (frac >= 0.82f) Color(0xFFFF3B5C) else tickLabelColor
                    drawLine(
                        color = tickCol,
                        start = Offset(
                            center.x + cos(rad) * (tickOuter - majorTickLen),
                            center.y + sin(rad) * (tickOuter - majorTickLen)
                        ),
                        end = Offset(center.x + cos(rad) * tickOuter, center.y + sin(rad) * tickOuter),
                        strokeWidth = 2.4f,
                        cap = StrokeCap.Round
                    )
                }

                // Scale numbers cleanly separated inward with stride collision avoidance
                if (tickLabels.isNotEmpty() && minDim >= 88f) {
                    val labelRadius = (tickOuter - majorTickLen - (outerRadius * 0.165f).coerceAtLeast(14f))
                        .coerceAtLeast(outerRadius * 0.34f)
                    val stride = computeRadialLabelStride(
                        tickLabels = tickLabels,
                        labelRadius = labelRadius,
                        sweepAngle = sweepAngle
                    )
                    for (idx in tickLabels.indices step stride) {
                        val (frac, layout) = tickLabels[idx]
                        val rad = ((startAngle + sweepAngle * frac) * PI / 180.0).toFloat()
                        val lx = (center.x + cos(rad) * labelRadius - layout.size.width * 0.5f)
                            .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                        val ly = (center.y + sin(rad) * labelRadius - layout.size.height * 0.5f)
                            .coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f))
                        drawText(textLayoutResult = layout, topLeft = Offset(lx, ly))
                    }
                }
                if (x1000IndicatorLayout != null && minDim >= 88f) {
                    val ix = center.x - x1000IndicatorLayout.size.width * 0.5f
                    val iy = (center.y - outerRadius * 0.34f).coerceAtLeast(outerRadius * 0.14f)
                    drawText(textLayoutResult = x1000IndicatorLayout, topLeft = Offset(ix, iy))
                }

                // Smooth animated progress fill + Racing needle
                val progress = progressState.value.coerceIn(0f, 1f)
                val activeSweep = sweepAngle * progress
                if (style.needleThemeMode == NeedleThemeMode.ARC_ONLY_NO_NEEDLE ||
                    style.pointerStyle == GaugePointerStyle.ARC_FILL_AND_NEEDLE
                ) {
                    if (progress > 0.004f) {
                        drawArc(
                            color = accentColor,
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = trackStrokeObj
                        )
                    }
                }

                if (style.needleThemeMode != NeedleThemeMode.ARC_ONLY_NO_NEEDLE && pointerColor != Color.Transparent) {
                    val needleRad = ((startAngle + activeSweep) * PI / 180.0).toFloat()
                    val perpRad = needleRad + (PI / 2.0).toFloat()
                    val tipLen = tickOuter - outerRadius * 0.05f
                    val tailLen = outerRadius * 0.17f
                    val baseHalf = (minDim * 0.028f).coerceIn(2.6f, 6.5f)

                    val tipPt = Offset(center.x + cos(needleRad) * tipLen, center.y + sin(needleRad) * tipLen)
                    val tailCenter = Offset(center.x - cos(needleRad) * tailLen, center.y - sin(needleRad) * tailLen)
                    val baseL = Offset(tailCenter.x + cos(perpRad) * baseHalf, tailCenter.y + sin(perpRad) * baseHalf)
                    val baseR = Offset(tailCenter.x - cos(perpRad) * baseHalf, tailCenter.y - sin(perpRad) * baseHalf)

                    needlePath.rewind()
                    needlePath.moveTo(tipPt.x, tipPt.y)
                    needlePath.lineTo(baseL.x, baseL.y)
                    needlePath.lineTo(baseR.x, baseR.y)
                    needlePath.close()

                    if (!liteMode) {
                        drawPath(path = needlePath, color = pointerColor.copy(alpha = 0.25f), style = Stroke(width = 5f))
                    }
                    drawPath(path = needlePath, color = pointerColor)
                    drawCircle(
                        color = trackColor,
                        radius = (minDim * 0.08f).coerceIn(5f, 15f),
                        center = center
                    )
                    drawCircle(
                        color = pointerColor,
                        radius = (minDim * 0.045f).coerceIn(3f, 8f),
                        center = center
                    )
                }
            }

            // Bottom digital value cleanly framed inside open 90-degree dial notch
            GaugeValueAndUnitReadout(
                style = style,
                valueText = valueText,
                unit = unit,
                valueColor = valueColor,
                unitColor = unitColor,
                maxScaleMultiplier = 1.25f,
                minFontSizeSp = 12f,
                unitSizeMultiplier = 0.88f,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.56f)
                    .fillMaxHeight(0.32f)
                    .padding(bottom = 5.dp)
            )
        }
    }
}

// ============================================================================
// Shape 2: GIANT_DIGITAL (Car Scanner Auto-Expanding Full-Width Readout)
// ============================================================================
@Composable
private fun GiantDigitalBody(
    style: WidgetStyle,
    valueText: String,
    unit: String,
    accentColor: Color,
    valueColor: Color,
    unitColor: Color
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxHeight < 68.dp
        val showValueInBody = isValueInGaugeBody(style)
        val showUnitInBody = unit.isNotBlank() && style.unitStyle.placement != TextPlacement.HIDDEN && showValueInBody
        val unitIsBottomOrCenter = style.unitStyle.placement == TextPlacement.BOTTOM || style.unitStyle.placement == TextPlacement.CENTER
        GaugeValueAndUnitReadout(
            style = style,
            valueText = valueText,
            unit = unit,
            valueColor = valueColor,
            unitColor = unitColor,
            maxScaleMultiplier = 2.4f,
            minFontSizeSp = if (isCompact) 12f else 16f,
            fillWidthMode = true,
            unitMaxFontSizeSp = if (isCompact) 12f else null,
            leadingUnitDecor = if (showUnitInBody && unitIsBottomOrCenter) {
                {
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accentColor)
                    )
                }
            } else null,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = if (isCompact) 1.dp else 4.dp)
        )
    }
}

// ============================================================================
// Shape 3: GRADUATED_BAR (Thick Bar + Step-Graduated Numeric Ruler Underneath)
// ============================================================================
@Composable
private fun GraduatedBarBody(
    style: WidgetStyle,
    defaultScaleStep: Float?,
    progressState: State<Float>,
    valueText: String,
    unit: String,
    trackColor: Color,
    accentColor: Color,
    pointerColor: Color,
    valueColor: Color,
    unitColor: Color,
    scaleColor: Color
) {
    val range = (style.maxValue - style.minValue).let { if (abs(it) < 0.0001f) 1f else it }
    val measurer = rememberTextMeasurer()
    val scaleLayout: ScaleLayout = remember(
        style.minValue,
        style.maxValue,
        style.scaleStep,
        defaultScaleStep,
        style.decimalPlaces,
        style.useScaleKAbbreviation,
        style.useScaleX1000
    ) {
        GaugeScaleCalculator.computeScale(
            minValue = style.minValue,
            maxValue = style.maxValue,
            manualStep = style.scaleStep,
            defaultStep = defaultScaleStep,
            decimalPlaces = style.decimalPlaces,
            useKAbbreviation = style.useScaleKAbbreviation,
            minorSubdivisionsPerStep = 2,
            useX1000Scale = style.useScaleX1000
        )
    }

    val scaleFontSp = style.scaleNumberSizeSp.coerceIn(6f, 16f)
    val rulerLabels: List<Pair<Float, TextLayoutResult>> = remember(
        scaleLayout,
        style.showScaleNumbers,
        scaleColor,
        scaleFontSp
    ) {
        if (!style.showScaleNumbers) {
            emptyList()
        } else {
            val fontSize = if (scaleLayout.majorTicks.size > 9) {
                (scaleFontSp * 0.92f).coerceAtLeast(6f).sp
            } else {
                scaleFontSp.sp
            }
            val lStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                color = scaleColor,
                fontFeatureSettings = "tnum"
            )
            scaleLayout.majorTicks.map { tick ->
                tick.fraction to measurer.measure(
                    text = tick.label,
                    style = lStyle,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
    val thicknessScale = style.gaugeThicknessScale.coerceIn(0.55f, 1.85f)
    val visualScale = style.gaugeVisualScale.coerceIn(0.70f, 1.25f)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactRow = maxHeight < 78.dp
        val showUnit = style.unitStyle.placement != TextPlacement.HIDDEN && unit.isNotBlank()

        @Composable
        fun ValueUnitReadout(rowModifier: Modifier, minValSp: Float, compactUnit: Boolean) {
            GaugeValueAndUnitReadout(
                style = style,
                valueText = valueText,
                unit = unit,
                valueColor = valueColor,
                unitColor = unitColor,
                maxScaleMultiplier = if (compactUnit) 1.25f else 1.55f,
                minFontSizeSp = minValSp,
                unitMaxFontSizeSp = if (compactUnit) 11.5f else null,
                defaultUnitHorizontal = true,
                modifier = rowModifier
            )
        }

        @Composable
        fun BarRulerCanvas(canvasModifier: Modifier) {
            Canvas(modifier = canvasModifier) {
                val w = size.width
                val h = size.height
                if (w < 24f || h < 8f) return@Canvas
                val canShowRuler = style.showScaleNumbers && h >= 22.dp.toPx()
                val baseBarH = if (canShowRuler) {
                    (h * 0.36f * thicknessScale).safeCoerceIn(8f, (h * 0.56f).coerceAtLeast(10f))
                } else {
                    (h * 0.68f * thicknessScale).safeCoerceIn(9f, h.coerceAtLeast(10f))
                }
                val barTop = if (canShowRuler) 0f else (h - baseBarH) * 0.5f
                val corner = CornerRadius(baseBarH * 0.35f, baseBarH * 0.35f)

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(w, baseBarH),
                    cornerRadius = corner
                )

                if (style.zonesEnabled && style.zones.isNotEmpty()) {
                    style.zones.forEach { z ->
                        val f0 = ((z.startValue - style.minValue) / range).coerceIn(0f, 1f)
                        val f1 = ((z.endValue - style.minValue) / range).coerceIn(0f, 1f)
                        if (f1 > f0) {
                            val zc = parseHexColorOrDefault(z.colorHex, accentColor)
                            drawRect(
                                color = zc.copy(alpha = 0.42f),
                                topLeft = Offset(w * f0, barTop),
                                size = Size(w * (f1 - f0), baseBarH * 0.26f)
                            )
                        }
                    }
                }

                val p = progressState.value.coerceIn(0f, 1f)
                val fillW = (w * p).coerceAtLeast(if (p > 0.005f) baseBarH * 0.6f else 0f)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(0f, barTop),
                        size = Size(fillW, baseBarH),
                        cornerRadius = corner
                    )
                    val markerX = fillW.safeCoerceIn(3f, (w - 3f).coerceAtLeast(3f))
                    val tipCol = if (pointerColor != Color.Transparent) pointerColor else Color.White
                    drawLine(
                        color = tipCol,
                        start = Offset(markerX, barTop + 1f),
                        end = Offset(markerX, barTop + baseBarH - 1f),
                        strokeWidth = (2.8f * thicknessScale).coerceIn(2f, 5.5f),
                        cap = StrokeCap.Round
                    )
                }

                val tickTop = barTop + baseBarH + 3f
                if (style.showScaleNumbers && h - tickTop >= 5f) {
                    val minorLen = minOf(3.5f, (h - tickTop).coerceAtLeast(2f))
                    val majorLen = minOf(6f, (h - tickTop).coerceAtLeast(3f))
                    for (minorFrac in scaleLayout.minorFractions) {
                        val x = (w * minorFrac).safeCoerceIn(1f, (w - 1f).coerceAtLeast(1f))
                        drawLine(
                            color = scaleColor.copy(alpha = 0.5f),
                            start = Offset(x, tickTop),
                            end = Offset(x, tickTop + minorLen),
                            strokeWidth = 1.1f
                        )
                    }
                    for (tick in scaleLayout.majorTicks) {
                        val x = (w * tick.fraction).safeCoerceIn(1f, (w - 1f).coerceAtLeast(1f))
                        drawLine(
                            color = scaleColor,
                            start = Offset(x, tickTop),
                            end = Offset(x, tickTop + majorLen),
                            strokeWidth = 1.8f
                        )
                    }
                    if (canShowRuler && h - baseBarH >= 14.dp.toPx() && rulerLabels.isNotEmpty()) {
                        val labelY = (tickTop + majorLen + 2f).coerceAtMost((h - rulerLabels.first().second.size.height).coerceAtLeast(tickTop))
                        val stride = computeLinearLabelStride(rulerLabels, w, minGapPx = 4.dp.toPx())
                        for (idx in rulerLabels.indices step stride) {
                            val (frac, layout) = rulerLabels[idx]
                            val idealX = (w * frac) - layout.size.width * 0.5f
                            val clampedX = idealX.coerceIn(0f, (w - layout.size.width).coerceAtLeast(0f))
                            val clampedY = labelY.coerceIn(0f, (h - layout.size.height).coerceAtLeast(0f))
                            drawText(textLayoutResult = layout, topLeft = Offset(clampedX, clampedY))
                        }
                    }
                }
            }
        }

        if (isCompactRow) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ValueUnitReadout(
                    rowModifier = Modifier
                        .fillMaxWidth()
                        .weight(0.58f)
                        .heightIn(min = 20.dp),
                    minValSp = 11f,
                    compactUnit = true
                )
                BarRulerCanvas(
                    canvasModifier = Modifier
                        .fillMaxWidth()
                        .weight(0.42f)
                        .heightIn(min = 12.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BarRulerCanvas(
                    canvasModifier = Modifier
                        .fillMaxWidth()
                        .weight(if (style.showScaleNumbers) 0.48f else 0.34f)
                        .heightIn(min = 22.dp, max = (56f * visualScale).dp)
                )
                if (style.useScaleX1000 && style.showScaleNumbers) {
                    Text(
                        text = CarBidi.isolateLtr("×1000"),
                        style = Typography.labelSmall.copy(
                            fontSize = (scaleFontSp * 0.92f).coerceIn(7f, 11f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = scaleColor.copy(alpha = 0.85f),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                ValueUnitReadout(
                    rowModifier = Modifier
                        .fillMaxWidth()
                        .weight(if (style.showScaleNumbers) 0.52f else 0.66f),
                    minValSp = 12f,
                    compactUnit = false
                )
            }
        }
    }
}

// ============================================================================
// Shape 4: BOLD_RING (Ultra-Thick High-Contrast Ring + Step Ticks & Scale)
// ============================================================================
@Composable
private fun BoldRingBody(
    style: WidgetStyle,
    defaultScaleStep: Float?,
    progressState: State<Float>,
    valueText: String,
    unit: String,
    trackColor: Color,
    accentColor: Color,
    valueColor: Color,
    unitColor: Color,
    scaleColor: Color,
    liteMode: Boolean
) {
    val range = (style.maxValue - style.minValue).let { if (abs(it) < 0.0001f) 1f else it }
    val measurer = rememberTextMeasurer()
    val scaleLayout: ScaleLayout = remember(
        style.minValue,
        style.maxValue,
        style.scaleStep,
        defaultScaleStep,
        style.decimalPlaces,
        style.useScaleKAbbreviation,
        style.useScaleX1000
    ) {
        GaugeScaleCalculator.computeScale(
            minValue = style.minValue,
            maxValue = style.maxValue,
            manualStep = style.scaleStep,
            defaultStep = defaultScaleStep,
            decimalPlaces = style.decimalPlaces,
            useKAbbreviation = style.useScaleKAbbreviation,
            minorSubdivisionsPerStep = 2,
            useX1000Scale = style.useScaleX1000
        )
    }

    val ringFontSp = style.scaleNumberSizeSp.coerceIn(6f, 16f)
    val ringLabels: List<Pair<Float, TextLayoutResult>> = remember(
        scaleLayout,
        style.showScaleNumbers,
        scaleColor,
        ringFontSp
    ) {
        if (!style.showScaleNumbers) {
            emptyList()
        } else {
            val lStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = ringFontSp.sp,
                fontWeight = FontWeight.SemiBold,
                color = scaleColor,
                fontFeatureSettings = "tnum"
            )
            scaleLayout.majorTicks.map { tick ->
                tick.fraction to measurer.measure(tick.label, lStyle, maxLines = 1, softWrap = false)
            }
        }
    }
    val x1000Layout: TextLayoutResult? = remember(style.useScaleX1000, style.showScaleNumbers, scaleColor, ringFontSp) {
        if (style.useScaleX1000 && style.showScaleNumbers) {
            measurer.measure(
                text = "×1000",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = (ringFontSp * 0.92f).coerceIn(7f, 11f).sp,
                    fontWeight = FontWeight.Bold,
                    color = scaleColor.copy(alpha = 0.86f)
                ),
                maxLines = 1,
                softWrap = false
            )
        } else null
    }
    val visualScale = style.gaugeVisualScale.coerceIn(0.70f, 1.25f)
    val thicknessScale = style.gaugeThicknessScale.coerceIn(0.55f, 1.85f)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val maxFit = minOf(maxWidth, maxHeight)
        val diameterDp = (maxFit * visualScale).coerceAtMost(maxFit)
        Box(
            modifier = Modifier.size(diameterDp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDim = size.minDimension
                if (minDim < 32f) return@Canvas
                val showOuterScale = style.showScaleNumbers && minDim >= 106f
                val stroke = (if (showOuterScale) minDim * 0.125f else minDim * 0.145f)
                    .let { (it * thicknessScale).safeCoerceIn(5f, (minDim * 0.24f).coerceAtLeast(5f)) }
                val outerLabelPad = if (showOuterScale) 13.dp.toPx() else 0f
                val inset = stroke * 0.65f + outerLabelPad
                val arcDim = (minDim - inset * 2f).coerceAtLeast(24f)
                val arcSize = Size(arcDim, arcDim)
                val topLeft = Offset((size.width - arcSize.width) * 0.5f, (size.height - arcSize.height) * 0.5f)
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val outerRadius = arcDim * 0.5f + stroke * 0.5f
                val startAngle = 135f
                val totalSweep = 270f

                // Track ring
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Thin red/zone indicator ring around outer rim
                if (style.zonesEnabled && style.zones.isNotEmpty()) {
                    style.zones.lastOrNull()?.let { dangerZone ->
                        val f0 = ((dangerZone.startValue - style.minValue) / range).coerceIn(0f, 1f)
                        val f1 = ((dangerZone.endValue - style.minValue) / range).coerceIn(0f, 1f)
                        if (f1 > f0) {
                            val zc = parseHexColorOrDefault(dangerZone.colorHex, Color(0xFFFF3B5C))
                            drawArc(
                                color = zc.copy(alpha = 0.55f),
                                startAngle = startAngle + totalSweep * f0,
                                sweepAngle = totalSweep * (f1 - f0),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // Step-aligned tick notches along outer ring rim
                val tickBaseR = outerRadius + 1.5f
                for (minorFrac in scaleLayout.minorFractions) {
                    val rad = ((startAngle + totalSweep * minorFrac) * PI / 180.0).toFloat()
                    val tLen = 3.dp.toPx()
                    drawLine(
                        color = scaleColor.copy(alpha = 0.45f),
                        start = Offset(center.x + cos(rad) * tickBaseR, center.y + sin(rad) * tickBaseR),
                        end = Offset(center.x + cos(rad) * (tickBaseR + tLen), center.y + sin(rad) * (tickBaseR + tLen)),
                        strokeWidth = 1.2f,
                        cap = StrokeCap.Round
                    )
                }
                for (tick in scaleLayout.majorTicks) {
                    val rad = ((startAngle + totalSweep * tick.fraction) * PI / 180.0).toFloat()
                    val tLen = 5.dp.toPx()
                    drawLine(
                        color = if (tick.fraction >= 0.85f) Color(0xFFFF3B5C) else scaleColor.copy(alpha = 0.85f),
                        start = Offset(center.x + cos(rad) * tickBaseR, center.y + sin(rad) * tickBaseR),
                        end = Offset(center.x + cos(rad) * (tickBaseR + tLen), center.y + sin(rad) * (tickBaseR + tLen)),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round
                    )
                }

                if (showOuterScale && ringLabels.isNotEmpty()) {
                    val labelRadius = (outerRadius + 9.5.dp.toPx()).coerceAtMost(minDim * 0.48f)
                    val stride = computeRadialLabelStride(ringLabels, labelRadius, totalSweep)
                    for (idx in ringLabels.indices step stride) {
                        val (frac, layout) = ringLabels[idx]
                        val rad = ((startAngle + totalSweep * frac) * PI / 180.0).toFloat()
                        val lx = (center.x + cos(rad) * labelRadius - layout.size.width * 0.5f)
                            .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                        val ly = (center.y + sin(rad) * labelRadius - layout.size.height * 0.5f)
                            .coerceIn(0f, (size.height - layout.size.height).coerceAtLeast(0f))
                        drawText(textLayoutResult = layout, topLeft = Offset(lx, ly))
                    }
                }
                if (x1000Layout != null && minDim >= 88f) {
                    drawText(
                        textLayoutResult = x1000Layout,
                        topLeft = Offset(
                            center.x - x1000Layout.size.width * 0.5f,
                            (size.height - x1000Layout.size.height - 2f).coerceAtLeast(center.y + arcDim * 0.25f)
                        )
                    )
                }

                val p = progressState.value.coerceIn(0f, 1f)
                if (p > 0.004f) {
                    val activeSweep = totalSweep * p
                    if (!liteMode) {
                        drawArc(
                            color = accentColor.copy(alpha = 0.24f),
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke * 1.32f, cap = StrokeCap.Round)
                        )
                    }
                    drawArc(
                        color = accentColor,
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }

            GaugeValueAndUnitReadout(
                style = style,
                valueText = valueText,
                unit = unit,
                valueColor = valueColor,
                unitColor = unitColor,
                maxScaleMultiplier = 1.45f,
                minFontSizeSp = 14f,
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .fillMaxHeight(0.50f)
            )
        }
    }
}

// ============================================================================
// Shape 5: WIDE_SEMI_ARC (Centered Semi-Arc + Outer Scale + Safe Inner Readout)
// ============================================================================
internal data class WideSemiArcGeometry(
    val strokePx: Float,
    val diameterPx: Float,
    val radiusPx: Float,
    val centerX: Float,
    val centerY: Float,
    val arcTopLeftX: Float,
    val arcTopLeftY: Float,
    val tickOuterPx: Float,
    val minorTickLenPx: Float,
    val majorTickLenPx: Float,
    val outerLabelRadiusPx: Float,
    val readoutLeftPx: Float,
    val readoutTopPx: Float,
    val readoutWidthPx: Float,
    val readoutHeightPx: Float
)

internal fun computeWideSemiArcGeometry(
    widthPx: Float,
    heightPx: Float,
    strokeScale: Float = 1f,
    visualScale: Float = 1f,
    showScaleNumbers: Boolean = true,
    labelHeightPx: Float = 18f,
    densityPxPerDp: Float = 2.5f
): WideSemiArcGeometry {
    val safeW = widthPx.coerceAtLeast(1f)
    val safeH = heightPx.coerceAtLeast(1f)
    val safeDensity = if (densityPxPerDp.isFinite() && densityPxPerDp > 0f) densityPxPerDp else 2.5f
    val safeStrokeScale = if (strokeScale.isFinite()) strokeScale.coerceIn(0.55f, 1.85f) else 1f
    val safeVisualScale = if (visualScale.isFinite()) visualScale.coerceIn(0.70f, 1.25f) else 1f
    val safeLabelH = if (showScaleNumbers && labelHeightPx.isFinite()) labelHeightPx.coerceAtLeast(8f) else 0f
    val labelGap = if (showScaleNumbers) (3.5f * safeDensity).coerceAtLeast(3f) else 0f
    val topLabelPad = if (showScaleNumbers) safeLabelH + labelGap else 2f * safeDensity
    val bottomLabelPad = if (showScaleNumbers) safeLabelH + (2.5f * safeDensity) else 2f * safeDensity
    val sidePad = if (showScaleNumbers) (8f * safeDensity).coerceAtLeast(4f) else 2f * safeDensity

    val rawStroke = minOf(safeW, safeH * 1.45f) * 0.115f * safeStrokeScale
    val maxStroke = (minOf(safeW, safeH) * 0.20f).coerceAtLeast(4f)
    val strokePx = rawStroke.safeCoerceIn(4f, maxStroke)
    val halfStroke = strokePx * 0.5f

    val availForRadiusH = (safeH - topLabelPad - bottomLabelPad - strokePx * 1.08f).coerceAtLeast(8f)
    val availForRadiusW = ((safeW - sidePad * 2f - strokePx) * 0.5f).coerceAtLeast(8f)
    val maxFitRadius = minOf(availForRadiusW, availForRadiusH).coerceAtLeast(8f)
    val baseRadius = (maxFitRadius * safeVisualScale).safeCoerceIn(8f, maxFitRadius)
    val diameterPx = baseRadius * 2f

    // Vertically center the complete assembly (outer labels + arc + bottom endpoint labels)
    val totalAssemblyH = topLabelPad + baseRadius + strokePx * 1.08f + bottomLabelPad
    val extraV = (safeH - totalAssemblyH).coerceAtLeast(0f)
    val assemblyTop = extraV * 0.46f
    val centerX = safeW * 0.5f
    val centerY = assemblyTop + topLabelPad + halfStroke + baseRadius
    val arcTopLeftX = centerX - baseRadius
    val arcTopLeftY = centerY - baseRadius

    // Graduation ticks on inner rim of the semi-arc
    val tickOuterPx = (baseRadius - halfStroke - 1.5f).coerceAtLeast(4f)
    val minorTickLenPx = (baseRadius * 0.048f).safeCoerceIn(2f, (tickOuterPx * 0.14f).coerceAtLeast(2f))
    val majorTickLenPx = (baseRadius * 0.088f).safeCoerceIn(3f, (tickOuterPx * 0.22f).coerceAtLeast(3f))

    // Upper tick labels sit cleanly OUTSIDE the outer edge of the arc
    val outerLabelRadiusPx = baseRadius + halfStroke + labelGap + safeLabelH * 0.5f

    // Safe inner readout cavity strictly BELOW inner arc edge + major ticks
    val innerClearancePad = (3f * safeDensity).coerceAtLeast(2f)
    val innerRadiusPx = (tickOuterPx - majorTickLenPx - innerClearancePad).coerceAtLeast(8f)
    val arcInnerTopPx = arcTopLeftY + halfStroke + majorTickLenPx + 1f
    val readoutTopPx = maxOf(centerY - innerRadiusPx * 0.86f, arcInnerTopPx)
    val readoutBottomPx = (centerY + halfStroke * 0.88f).coerceAtMost(safeH - 1f)
    val safeReadoutTopPx = minOf(readoutTopPx, (readoutBottomPx - 10f).coerceAtLeast(0f))
    val readoutHeightPx = (readoutBottomPx - safeReadoutTopPx).coerceAtLeast(10f)
    val maxReadoutWidth = (innerRadiusPx * 1.72f).safeCoerceIn(16f, (safeW * 0.82f).coerceAtLeast(16f))
    val readoutLeftPx = (centerX - maxReadoutWidth * 0.5f).safeCoerceIn(0f, (safeW - maxReadoutWidth).coerceAtLeast(0f))

    return WideSemiArcGeometry(
        strokePx = strokePx,
        diameterPx = diameterPx,
        radiusPx = baseRadius,
        centerX = centerX,
        centerY = centerY,
        arcTopLeftX = arcTopLeftX,
        arcTopLeftY = arcTopLeftY,
        tickOuterPx = tickOuterPx,
        minorTickLenPx = minorTickLenPx,
        majorTickLenPx = majorTickLenPx,
        outerLabelRadiusPx = outerLabelRadiusPx,
        readoutLeftPx = readoutLeftPx,
        readoutTopPx = safeReadoutTopPx,
        readoutWidthPx = maxReadoutWidth,
        readoutHeightPx = readoutHeightPx
    )
}

@Composable
private fun WideSemiArcBody(
    style: WidgetStyle,
    defaultScaleStep: Float?,
    progressState: State<Float>,
    valueText: String,
    unit: String,
    trackColor: Color,
    accentColor: Color,
    pointerColor: Color,
    valueColor: Color,
    unitColor: Color,
    scaleColor: Color,
    liteMode: Boolean
) {
    val measurer = rememberTextMeasurer()
    val scaleLayout: ScaleLayout = remember(
        style.minValue,
        style.maxValue,
        style.scaleStep,
        defaultScaleStep,
        style.decimalPlaces,
        style.useScaleKAbbreviation,
        style.useScaleX1000
    ) {
        GaugeScaleCalculator.computeScale(
            minValue = style.minValue,
            maxValue = style.maxValue,
            manualStep = style.scaleStep,
            defaultStep = defaultScaleStep,
            decimalPlaces = style.decimalPlaces,
            useKAbbreviation = style.useScaleKAbbreviation,
            minorSubdivisionsPerStep = 2,
            useX1000Scale = style.useScaleX1000
        )
    }

    val arcFontSp = style.scaleNumberSizeSp.coerceIn(6f, 16f)
    val arcLabels: List<Pair<Float, TextLayoutResult>> = remember(
        scaleLayout,
        style.showScaleNumbers,
        scaleColor,
        arcFontSp
    ) {
        if (!style.showScaleNumbers) {
            emptyList()
        } else {
            val lStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = arcFontSp.sp,
                fontWeight = FontWeight.SemiBold,
                color = scaleColor,
                fontFeatureSettings = "tnum"
            )
            scaleLayout.majorTicks.map { tick ->
                tick.fraction to measurer.measure(tick.label, lStyle, maxLines = 1, softWrap = false)
            }
        }
    }
    val x1000Layout: TextLayoutResult? = remember(style.useScaleX1000, style.showScaleNumbers, scaleColor, arcFontSp) {
        if (style.useScaleX1000 && style.showScaleNumbers) {
            measurer.measure(
                text = "×1000",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = (arcFontSp * 0.92f).coerceIn(7f, 11f).sp,
                    fontWeight = FontWeight.Bold,
                    color = scaleColor.copy(alpha = 0.86f)
                ),
                maxLines = 1,
                softWrap = false
            )
        } else null
    }
    val visualScale = style.gaugeVisualScale.coerceIn(0.70f, 1.25f)
    val thicknessScale = style.gaugeThicknessScale.coerceIn(0.55f, 1.85f)
    val maxLabelHeightPx = remember(arcLabels) {
        arcLabels.maxOfOrNull { it.second.size.height.toFloat() } ?: 18f
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val heightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val geom = remember(
            widthPx,
            heightPx,
            thicknessScale,
            visualScale,
            style.showScaleNumbers,
            maxLabelHeightPx,
            density.density
        ) {
            computeWideSemiArcGeometry(
                widthPx = widthPx,
                heightPx = heightPx,
                strokeScale = thicknessScale,
                visualScale = visualScale,
                showScaleNumbers = style.showScaleNumbers,
                labelHeightPx = maxLabelHeightPx,
                densityPxPerDp = density.density
            )
        }

        val drawTickLabels = style.showScaleNumbers && arcLabels.isNotEmpty() && geom.radiusPx >= 28f * density.density

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w < 40f || h < 30f) return@Canvas

            val arcSize = Size(geom.diameterPx, geom.diameterPx)
            val topLeft = Offset(geom.arcTopLeftX, geom.arcTopLeftY)
            val center = Offset(geom.centerX, geom.centerY)
            val radius = geom.radiusPx
            val stroke = geom.strokePx

            // Base arc track
            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            // Step-aligned graduation ticks along inner edge of semi-arc
            val tickOuter = geom.tickOuterPx
            for (minorFrac in scaleLayout.minorFractions) {
                val rad = ((180f + 180f * minorFrac) * PI / 180.0).toFloat()
                drawLine(
                    color = scaleColor.copy(alpha = 0.45f),
                    start = Offset(
                        center.x + cos(rad) * (tickOuter - geom.minorTickLenPx),
                        center.y + sin(rad) * (tickOuter - geom.minorTickLenPx)
                    ),
                    end = Offset(center.x + cos(rad) * tickOuter, center.y + sin(rad) * tickOuter),
                    strokeWidth = 1.2f,
                    cap = StrokeCap.Round
                )
            }
            for (tick in scaleLayout.majorTicks) {
                val rad = ((180f + 180f * tick.fraction) * PI / 180.0).toFloat()
                drawLine(
                    color = if (tick.fraction >= 0.85f) Color(0xFFFF3B5C) else scaleColor,
                    start = Offset(
                        center.x + cos(rad) * (tickOuter - geom.majorTickLenPx),
                        center.y + sin(rad) * (tickOuter - geom.majorTickLenPx)
                    ),
                    end = Offset(center.x + cos(rad) * tickOuter, center.y + sin(rad) * tickOuter),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }

            // Active animated arc fill
            val p = progressState.value.coerceIn(0f, 1f)
            if (p > 0.004f) {
                val activeSweep = 180f * p
                if (!liteMode) {
                    drawArc(
                        color = accentColor.copy(alpha = 0.22f),
                        startAngle = 180f,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke * 1.35f, cap = StrokeCap.Round)
                    )
                }
                drawArc(
                    color = accentColor,
                    startAngle = 180f,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }

            // Optional pointer dot on arc tip
            if (style.needleThemeMode != NeedleThemeMode.ARC_ONLY_NO_NEEDLE && pointerColor != Color.Transparent) {
                val rad = ((180f + 180f * p) * PI / 180.0).toFloat()
                val tip = Offset(center.x + cos(rad) * radius, center.y + sin(rad) * radius)
                drawCircle(color = pointerColor, radius = (stroke * 0.42f).coerceAtLeast(4f), center = tip)
            }

            // Scale labels cleanly outside the upper arc rim; endpoints under the left/right tips
            if (drawTickLabels) {
                val stride = computeRadialLabelStride(arcLabels, geom.outerLabelRadiusPx, 180f)
                val endpointY = (center.y + stroke * 0.55f + 2f * density.density)
                    .safeCoerceIn(0f, (h - maxLabelHeightPx).coerceAtLeast(0f))
                for (idx in arcLabels.indices step stride) {
                    val (frac, layout) = arcLabels[idx]
                    if (frac <= 0.05f) {
                        val lx = (geom.arcTopLeftX - layout.size.width * 0.35f)
                            .safeCoerceIn(0f, (w - layout.size.width).coerceAtLeast(0f))
                        drawText(layout, topLeft = Offset(lx, endpointY))
                    } else if (frac >= 0.95f) {
                        val lx = (geom.arcTopLeftX + geom.diameterPx - layout.size.width * 0.65f)
                            .safeCoerceIn(0f, (w - layout.size.width).coerceAtLeast(0f))
                        drawText(layout, topLeft = Offset(lx, endpointY))
                    } else {
                        val rad = ((180f + 180f * frac) * PI / 180.0).toFloat()
                        val lx = (center.x + cos(rad) * geom.outerLabelRadiusPx - layout.size.width * 0.5f)
                            .safeCoerceIn(0f, (w - layout.size.width).coerceAtLeast(0f))
                        val ly = (center.y + sin(rad) * geom.outerLabelRadiusPx - layout.size.height * 0.5f)
                            .safeCoerceIn(0f, (h - layout.size.height).coerceAtLeast(0f))
                        drawText(layout, topLeft = Offset(lx, ly))
                    }
                }
            }
            if (x1000Layout != null && h >= 54f) {
                drawText(
                    x1000Layout,
                    topLeft = Offset(w - x1000Layout.size.width - 2f, 2f)
                )
            }
        }

        val readoutWidthDp = with(density) { geom.readoutWidthPx.toDp() }
        val readoutHeightDp = with(density) { geom.readoutHeightPx.toDp() }
        GaugeValueAndUnitReadout(
            style = style,
            valueText = valueText,
            unit = unit,
            valueColor = valueColor,
            unitColor = unitColor,
            maxScaleMultiplier = 1.35f,
            minFontSizeSp = 12f,
            modifier = Modifier
                .offset { IntOffset(geom.readoutLeftPx.roundToInt(), geom.readoutTopPx.roundToInt()) }
                .size(width = readoutWidthDp, height = readoutHeightDp)
        )
    }
}

// ============================================================================
// Shape 6: VERTICAL_PILL (Thick Vertical Fill Capsule + Step Ruler Scale)
// ============================================================================
@Composable
private fun VerticalPillBody(
    style: WidgetStyle,
    defaultScaleStep: Float?,
    progressState: State<Float>,
    valueText: String,
    unit: String,
    trackColor: Color,
    accentColor: Color,
    valueColor: Color,
    unitColor: Color,
    scaleColor: Color
) {
    val measurer = rememberTextMeasurer()
    val scaleLayout: ScaleLayout = remember(
        style.minValue,
        style.maxValue,
        style.scaleStep,
        defaultScaleStep,
        style.decimalPlaces,
        style.useScaleKAbbreviation,
        style.useScaleX1000
    ) {
        GaugeScaleCalculator.computeScale(
            minValue = style.minValue,
            maxValue = style.maxValue,
            manualStep = style.scaleStep,
            defaultStep = defaultScaleStep,
            decimalPlaces = style.decimalPlaces,
            useKAbbreviation = style.useScaleKAbbreviation,
            minorSubdivisionsPerStep = 2,
            useX1000Scale = style.useScaleX1000
        )
    }

    val pillFontSp = style.scaleNumberSizeSp.coerceIn(6f, 16f)
    val rulerLabels: List<Pair<Float, TextLayoutResult>> = remember(
        scaleLayout,
        style.showScaleNumbers,
        scaleColor,
        pillFontSp
    ) {
        if (!style.showScaleNumbers) {
            emptyList()
        } else {
            val lStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = pillFontSp.sp,
                fontWeight = FontWeight.Medium,
                color = scaleColor,
                fontFeatureSettings = "tnum"
            )
            scaleLayout.majorTicks.map { tick ->
                tick.fraction to measurer.measure(tick.label, lStyle, maxLines = 1, softWrap = false)
            }
        }
    }
    val thicknessScale = style.gaugeThicknessScale.coerceIn(0.55f, 1.85f)
    val visualScale = style.gaugeVisualScale.coerceIn(0.70f, 1.25f)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width((if (style.showScaleNumbers) 54f else 26f).let { (it * thicknessScale.coerceAtMost(1.35f)).dp })
                .fillMaxHeight((0.88f * visualScale).coerceIn(0.65f, 0.98f))
        ) {
            val totalW = size.width
            val h = size.height
            if (totalW < 8f || h < 16f) return@Canvas
            val pillW = if (style.showScaleNumbers) {
                (20.dp.toPx() * thicknessScale).safeCoerceIn(10.dp.toPx(), (totalW * 0.52f).coerceAtLeast(10.dp.toPx()))
            } else {
                totalW
            }
            val corner = CornerRadius(pillW * 0.5f, pillW * 0.5f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset.Zero,
                size = Size(pillW, h),
                cornerRadius = corner
            )
            // Danger top zone cue
            drawRoundRect(
                color = Color(0xFFFF3B5C).copy(alpha = 0.25f),
                topLeft = Offset.Zero,
                size = Size(pillW, h * 0.18f),
                cornerRadius = corner
            )

            val p = progressState.value.coerceIn(0f, 1f)
            val fillH = (h * p).coerceAtLeast(if (p > 0.005f) pillW * 0.8f else 0f)
            if (fillH > 0f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(0f, h - fillH),
                    size = Size(pillW, fillH),
                    cornerRadius = corner
                )
            }

            // Step-aligned minor & major graduation notches on pill
            for (minorFrac in scaleLayout.minorFractions) {
                val yy = (h * (1f - minorFrac)).safeCoerceIn(2f, (h - 2f).coerceAtLeast(2f))
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(pillW * 0.30f, yy),
                    end = Offset(pillW * 0.70f, yy),
                    strokeWidth = 1f
                )
            }
            for (tick in scaleLayout.majorTicks) {
                val yy = (h * (1f - tick.fraction)).safeCoerceIn(2f, (h - 2f).coerceAtLeast(2f))
                drawLine(
                    color = Color.White.copy(alpha = 0.55f),
                    start = Offset(pillW * 0.20f, yy),
                    end = Offset(pillW * 0.85f, yy),
                    strokeWidth = 1.6f
                )
            }

            // Vertical step scale labels right beside the pill
            if (style.showScaleNumbers && rulerLabels.isNotEmpty() && totalW > pillW + 14f) {
                val labelStartX = pillW + 4.dp.toPx()
                val labelStride = computeLinearLabelStride(rulerLabels, h, minGapPx = 3.dp.toPx(), vertical = true)
                for (idx in rulerLabels.indices step labelStride) {
                    val (frac, layout) = rulerLabels[idx]
                    val idealY = (h * (1f - frac)) - layout.size.height * 0.5f
                    val clampedY = idealY.coerceIn(0f, (h - layout.size.height).coerceAtLeast(0f))
                    drawText(layout, topLeft = Offset(labelStartX, clampedY))
                }
            }
        }

        GaugeValueAndUnitReadout(
            style = style,
            valueText = valueText,
            unit = unit,
            valueColor = valueColor,
            unitColor = unitColor,
            maxScaleMultiplier = 1.65f,
            minFontSizeSp = 15f,
            fillWidthMode = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

// ============================================================================
// Shape 7: LIVE_SPARKLINE (Large Readout + Live 30s Sparkline Curve + Scale)
// ============================================================================
@Composable
private fun LiveSparklineBody(
    style: WidgetStyle,
    defaultScaleStep: Float?,
    rawHistory: List<Float>,
    calibratedValue: Float?,
    valueText: String,
    unit: String,
    trackColor: Color,
    accentColor: Color,
    valueColor: Color,
    unitColor: Color,
    scaleColor: Color,
    liteMode: Boolean
) {
    val calibratedPoints = remember(rawHistory, style.calibrationOffset) {
        if (rawHistory.isEmpty()) {
            emptyList()
        } else if (abs(style.calibrationOffset) < 0.0001f) {
            rawHistory
        } else {
            rawHistory.map { it + style.calibrationOffset }
        }
    }
    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val measurer = rememberTextMeasurer()

    val (lo, hi) = remember(calibratedPoints, calibratedValue, style.minValue, style.maxValue) {
        val pts = when {
            calibratedPoints.size >= 2 -> calibratedPoints
            calibratedValue != null -> listOf(calibratedValue, calibratedValue)
            else -> listOf(style.minValue, style.maxValue)
        }
        val dMin = pts.minOrNull() ?: style.minValue
        val dMax = pts.maxOrNull() ?: style.maxValue
        val span = (dMax - dMin).let { d ->
            if (d < 0.25f) maxOf(abs(style.maxValue - style.minValue) * 0.2f, 2f) else d
        }
        (dMin - span * 0.14f) to (dMax + span * 0.14f)
    }

    val sparkScaleFontSp = style.scaleNumberSizeSp.coerceIn(6f, 16f)
    val yScaleLabels: List<Pair<Float, TextLayoutResult>> = remember(
        lo,
        hi,
        style.scaleStep,
        defaultScaleStep,
        style.decimalPlaces,
        style.useScaleKAbbreviation,
        style.useScaleX1000,
        style.showScaleNumbers,
        scaleColor,
        sparkScaleFontSp
    ) {
        if (!style.showScaleNumbers) {
            emptyList()
        } else {
            val scale = GaugeScaleCalculator.computeScale(
                minValue = lo,
                maxValue = hi,
                manualStep = style.scaleStep,
                defaultStep = defaultScaleStep,
                decimalPlaces = style.decimalPlaces,
                useKAbbreviation = style.useScaleKAbbreviation,
                minorSubdivisionsPerStep = 1,
                useX1000Scale = style.useScaleX1000
            )
            val lStyle = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = sparkScaleFontSp.sp,
                fontWeight = FontWeight.Medium,
                color = scaleColor.copy(alpha = 0.85f),
                fontFeatureSettings = "tnum"
            )
            scale.majorTicks.map { t ->
                t.fraction to measurer.measure(t.label, lStyle, maxLines = 1, softWrap = false)
            }
        }
    }
    val thicknessScale = style.gaugeThicknessScale.coerceIn(0.55f, 1.85f)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        GaugeValueAndUnitReadout(
            style = style,
            valueText = valueText,
            unit = unit,
            valueColor = valueColor,
            unitColor = unitColor,
            maxScaleMultiplier = 1.35f,
            minFontSizeSp = 14f,
            defaultUnitHorizontal = true,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.55f)
        ) {
            val w = size.width
            val h = size.height
            if (w < 20f || h < 14f) return@Canvas

            val pad = 4.dp.toPx()
            val chartW = (w - pad * 2f).coerceAtLeast(8f)
            val chartH = (h - pad * 2f).coerceAtLeast(8f)

            drawRoundRect(
                color = trackColor.copy(alpha = 0.45f),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )

            val pts = when {
                calibratedPoints.size >= 2 -> calibratedPoints
                calibratedValue != null -> listOf(calibratedValue, calibratedValue)
                else -> return@Canvas
            }
            val ySpan = (hi - lo).coerceAtLeast(0.01f)

            // Step-aligned horizontal reference lines + edge labels
            if (yScaleLabels.isNotEmpty()) {
                val stride = computeLinearLabelStride(yScaleLabels, chartH, minGapPx = 3.dp.toPx(), vertical = true)
                for (idx in yScaleLabels.indices step stride) {
                    val (frac, layout) = yScaleLabels[idx]
                    val gy = pad + chartH * (1f - frac)
                    drawLine(
                        color = scaleColor.copy(alpha = 0.14f),
                        start = Offset(pad, gy),
                        end = Offset(w - pad, gy),
                        strokeWidth = 1f
                    )
                    val ly = (gy - layout.size.height * 0.5f).coerceIn(1f, (h - layout.size.height - 1f).coerceAtLeast(1f))
                    drawText(layout, topLeft = Offset(pad + 2f, ly))
                }
            }

            // Zero center guide line if signed range spans 0
            if (lo < 0f && hi > 0f) {
                val zeroY = pad + chartH * (1f - (0f - lo) / ySpan)
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(pad, zeroY),
                    end = Offset(w - pad, zeroY),
                    strokeWidth = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                )
            }

            linePath.rewind()
            fillPath.rewind()
            val lastIdx = pts.lastIndex.coerceAtLeast(1)
            var lastX = pad
            var lastY = pad + chartH * 0.5f

            for (i in pts.indices) {
                val x = pad + chartW * (i.toFloat() / lastIdx.toFloat())
                val normY = ((pts[i] - lo) / ySpan).coerceIn(0f, 1f)
                val y = pad + chartH * (1f - normY)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h - pad)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                lastX = x
                lastY = y
            }
            fillPath.lineTo(lastX, h - pad)
            fillPath.close()

            if (!liteMode) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent),
                        startY = pad,
                        endY = h - pad
                    )
                )
            }
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = (2.6f * thicknessScale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(color = accentColor, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
            drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = Offset(lastX, lastY))
        }
    }
}

// ============================================================================
// Shape 8: STATUS_PILL (Semantic Full-Card Status Indicator + Auto-Contrast)
// ============================================================================
@Composable
private fun StatusPillBody(
    style: WidgetStyle,
    valueText: String,
    unit: String,
    severity: TelemetrySeverity,
    valueColor: Color,
    unitColor: Color,
    cardBg: Color,
    isConnected: Boolean,
    isSupported: Boolean
) {
    val statusLabel = when {
        !isConnected -> "غير متصل"
        !isSupported -> "غير مدعوم"
        severity == TelemetrySeverity.DANGER -> "خطر حرج!"
        severity == TelemetrySeverity.WARNING -> "يحتاج متابعة"
        else -> "وضع طبيعي"
    }
    val isBrightSurface = severity == TelemetrySeverity.WARNING ||
        CarThemeCatalog.computeAutoTextColor(cardBg) != Color.White
    val pillBg = if (isBrightSurface) {
        Color(0xFF090D14).copy(alpha = 0.14f)
    } else {
        CarThemeCatalog.blendColors(cardBg, valueColor, 0.18f)
    }
    val pillBorder = BorderStroke(1.dp, valueColor.copy(alpha = if (isBrightSurface) 0.30f else 0.16f))

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxHeight < 68.dp
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = pillBg,
                border = pillBorder,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = if (isCompact) 2.dp else 4.dp)
            ) {
                Text(
                    text = statusLabel,
                    style = style.titleStyle.toComposeTextStyle(
                        isNumeric = false,
                        titleFontStyle = style.titleFontStyle
                    ).copy(
                        fontSize = if (isCompact) 9.5.sp else 11.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = valueColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(
                        horizontal = if (isCompact) 7.dp else 10.dp,
                        vertical = if (isCompact) 1.dp else 2.dp
                    )
                )
            }
            GaugeValueAndUnitReadout(
                style = style,
                valueText = valueText,
                unit = unit,
                valueColor = valueColor,
                unitColor = unitColor,
                maxScaleMultiplier = if (isCompact) 1.4f else 1.9f,
                minFontSizeSp = if (isCompact) 11f else 12f,
                fillWidthMode = !isCompact,
                unitMaxFontSizeSp = if (isCompact) 11.5f else null,
                defaultUnitHorizontal = isCompact,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

// ============================================================================
// Shared Helpers & Mini Thumbnails
// ============================================================================
private fun computeRadialLabelStride(
    tickLabels: List<Pair<Float, TextLayoutResult>>,
    labelRadius: Float,
    sweepAngle: Float
): Int {
    if (tickLabels.size <= 2) return 1
    val sweepRad = (sweepAngle * PI / 180.0).toFloat()
    val maxLabelW = tickLabels.maxOfOrNull { maxOf(it.second.size.width, it.second.size.height) }?.toFloat() ?: 18f
    for (stride in 1..4) {
        var fitsAll = true
        var prevIdx = -1
        for (idx in tickLabels.indices step stride) {
            if (prevIdx >= 0) {
                val fracDelta = abs(tickLabels[idx].first - tickLabels[prevIdx].first)
                val arcDist = fracDelta * sweepRad * labelRadius
                val reqDist = maxLabelW * 1.15f + 4f
                if (arcDist < reqDist) {
                    fitsAll = false
                    break
                }
            }
            prevIdx = idx
        }
        if (fitsAll) return stride
    }
    return 4
}

private fun computeLinearLabelStride(
    labels: List<Pair<Float, TextLayoutResult>>,
    axisLengthPx: Float,
    minGapPx: Float,
    vertical: Boolean = false
): Int {
    if (labels.size <= 2 || axisLengthPx <= 1f) return 1
    for (stride in 1..5) {
        var fitsAll = true
        var prevEnd = Float.NEGATIVE_INFINITY
        for (idx in labels.indices step stride) {
            val (frac, layout) = labels[idx]
            val dim = if (vertical) layout.size.height.toFloat() else layout.size.width.toFloat()
            val pos = if (vertical) (1f - frac) * axisLengthPx else frac * axisLengthPx
            val clampedStart = (pos - dim * 0.5f).coerceIn(0f, (axisLengthPx - dim).coerceAtLeast(0f))
            if (prevEnd > Float.NEGATIVE_INFINITY) {
                if (vertical) {
                    // vertical walks top -> bottom (descending frac)
                    if (prevEnd - (clampedStart + dim) < minGapPx && clampedStart - prevEnd < minGapPx) {
                        fitsAll = false
                        break
                    }
                } else if (clampedStart < prevEnd + minGapPx) {
                    fitsAll = false
                    break
                }
            }
            prevEnd = if (vertical) clampedStart else clampedStart + dim
        }
        if (fitsAll) return stride
    }
    return 5
}

private fun DrawScope.drawGaugePointerAndArc(
    pointerStyle: GaugePointerStyle,
    progress: Float,
    startAngle: Float,
    sweepAngle: Float,
    topLeft: Offset,
    arcSize: Size,
    center: Offset,
    radius: Float,
    strokePx: Float,
    accentColor: Color,
    pointerColor: Color,
    liteMode: Boolean = false
) {
    val p = progress.coerceIn(0f, 1f)
    val activeSweep = sweepAngle * p
    val showArc = pointerStyle == GaugePointerStyle.ARC_FILL ||
        pointerStyle == GaugePointerStyle.ARC_FILL_AND_NEEDLE

    if (showArc && p > 0.004f) {
        if (!liteMode) {
            drawArc(
                color = accentColor.copy(alpha = 0.22f),
                startAngle = startAngle,
                sweepAngle = activeSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx * 1.45f, cap = StrokeCap.Round)
            )
        }
        drawArc(
            color = accentColor,
            startAngle = startAngle,
            sweepAngle = activeSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }

    val angleRad = ((startAngle + activeSweep) * PI / 180.0).toFloat()
    when (pointerStyle) {
        GaugePointerStyle.NEEDLE,
        GaugePointerStyle.ARC_FILL_AND_NEEDLE -> {
            val tip = Offset(
                x = center.x + cos(angleRad) * (radius - strokePx * 0.45f),
                y = center.y + sin(angleRad) * (radius - strokePx * 0.45f)
            )
            val tail = Offset(
                x = center.x + cos(angleRad) * (radius * 0.48f),
                y = center.y + sin(angleRad) * (radius * 0.48f)
            )
            drawLine(
                color = pointerColor,
                start = tail,
                end = tip,
                strokeWidth = (strokePx * 0.25f).coerceAtLeast(2.5f),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = pointerColor,
                radius = (strokePx * 0.22f).coerceAtLeast(2.5f),
                center = tip
            )
        }

        GaugePointerStyle.TRIANGLE -> {
            val tipR = radius - strokePx * 0.55f
            val baseR = radius - strokePx * 1.35f
            val spreadRad = 0.14f
            val tip = Offset(center.x + cos(angleRad) * tipR, center.y + sin(angleRad) * tipR)
            val left = Offset(
                center.x + cos(angleRad - spreadRad) * baseR,
                center.y + sin(angleRad - spreadRad) * baseR
            )
            val right = Offset(
                center.x + cos(angleRad + spreadRad) * baseR,
                center.y + sin(angleRad + spreadRad) * baseR
            )
            val tri = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(left.x, left.y)
                lineTo(right.x, right.y)
                close()
            }
            drawPath(tri, color = pointerColor)
        }

        GaugePointerStyle.ARC_FILL -> {
            val tip = Offset(
                x = center.x + cos(angleRad) * radius,
                y = center.y + sin(angleRad) * radius
            )
            drawCircle(
                color = CarColors.TextPrimary,
                radius = (strokePx * 0.28f).coerceAtLeast(2.5f),
                center = tip
            )
        }
    }
}

@Composable
fun DisplayStyleMiniPreview(
    displayStyle: WidgetDisplayStyle,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(36.dp)) {
        val w = size.width
        val h = size.height
        val track = CarColors.GaugeTrack
        val stroke = 3.2.dp.toPx()

        when (displayStyle) {
            WidgetDisplayStyle.CLASSIC_DIAL -> {
                val pad = stroke / 2f
                val arcSize = Size(w - stroke, h - stroke)
                drawArc(
                    color = track,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFFFF3B5C),
                    startAngle = 355f,
                    sweepAngle = 50f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawLine(
                    color = Color(0xFFFF2E4C),
                    start = Offset(w / 2f, h / 2f),
                    end = Offset(w * 0.78f, h * 0.30f),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(color = CarColors.TextPrimary, radius = 2.5.dp.toPx(), center = Offset(w / 2f, h / 2f))
            }

            WidgetDisplayStyle.GIANT_DIGITAL -> {
                drawRoundRect(
                    color = track,
                    topLeft = Offset(2f, h * 0.14f),
                    size = Size(w - 4f, h * 0.72f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawLine(
                    color = accentColor,
                    start = Offset(w * 0.18f, h * 0.44f),
                    end = Offset(w * 0.82f, h * 0.44f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = CarColors.TextSecondary,
                    start = Offset(w * 0.30f, h * 0.70f),
                    end = Offset(w * 0.70f, h * 0.70f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            WidgetDisplayStyle.GRADUATED_BAR -> {
                val barH = h * 0.28f
                val top = h * 0.24f
                drawRoundRect(
                    color = track,
                    topLeft = Offset(2f, top),
                    size = Size(w - 4f, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                )
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(2f, top),
                    size = Size((w - 4f) * 0.68f, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                )
                val rulerY = top + barH + 4.dp.toPx()
                for (i in 0..4) {
                    val tx = 4f + ((w - 8f) * i / 4f)
                    drawLine(
                        color = CarColors.TextSecondary,
                        start = Offset(tx, rulerY),
                        end = Offset(tx, rulerY + 4.dp.toPx()),
                        strokeWidth = 1.4.dp.toPx()
                    )
                }
            }

            WidgetDisplayStyle.BOLD_RING -> {
                val thick = 5.2.dp.toPx()
                val pad = thick / 2f
                val arcSize = Size(w - thick, h - thick)
                drawArc(
                    color = track,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = thick, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor,
                    startAngle = 135f,
                    sweepAngle = 195f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = thick, cap = StrokeCap.Round)
                )
            }

            WidgetDisplayStyle.WIDE_SEMI_ARC -> {
                val pad = stroke / 2f
                val d = w - stroke
                val topLeft = Offset(pad, h * 0.26f)
                drawArc(
                    color = track,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(d, d),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor,
                    startAngle = 180f,
                    sweepAngle = 128f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(d, d),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            WidgetDisplayStyle.VERTICAL_PILL -> {
                val barW = w * 0.28f
                drawRoundRect(
                    color = track,
                    topLeft = Offset(w * 0.16f, 3f),
                    size = Size(barW, h - 6f),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
                val fillH = (h - 6f) * 0.65f
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(w * 0.16f, (h - 3f) - fillH),
                    size = Size(barW, fillH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
                drawLine(
                    color = CarColors.TextPrimary,
                    start = Offset(w * 0.54f, h * 0.45f),
                    end = Offset(w * 0.88f, h * 0.45f),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accentColor,
                    start = Offset(w * 0.56f, h * 0.65f),
                    end = Offset(w * 0.82f, h * 0.65f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            WidgetDisplayStyle.LIVE_SPARKLINE -> {
                val path = Path().apply {
                    moveTo(2f, h * 0.78f)
                    lineTo(w * 0.28f, h * 0.45f)
                    lineTo(w * 0.52f, h * 0.64f)
                    lineTo(w * 0.76f, h * 0.24f)
                    lineTo(w - 3f, h * 0.36f)
                }
                drawPath(
                    path = path,
                    color = accentColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = CarColors.TextPrimary,
                    radius = 2.5.dp.toPx(),
                    center = Offset(w - 3f, h * 0.36f)
                )
            }

            WidgetDisplayStyle.STATUS_PILL -> {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(2f, h * 0.14f),
                    size = Size(w - 4f, h * 0.72f),
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                )
                drawLine(
                    color = CarThemeCatalog.computeAutoTextColor(accentColor),
                    start = Offset(w * 0.24f, h * 0.50f),
                    end = Offset(w * 0.76f, h * 0.50f),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            WidgetDisplayStyle.EMPTY_SPACE -> {
                drawRoundRect(
                    color = CarColors.TextSecondary,
                    topLeft = Offset(4f, 4f),
                    size = Size(w - 8f, h - 8f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                    )
                )
            }
        }
    }
}

@Composable
fun PointerStyleMiniPreview(
    pointerStyle: GaugePointerStyle,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(28.dp)) {
        val pad = 3.dp.toPx()
        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
        val topLeft = Offset(pad, pad)
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = arcSize.width / 2f
        val strokePx = 2.8.dp.toPx()

        drawArc(
            color = CarColors.GaugeTrack,
            startAngle = 140f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
        drawGaugePointerAndArc(
            pointerStyle = pointerStyle,
            progress = 0.68f,
            startAngle = 140f,
            sweepAngle = 260f,
            topLeft = topLeft,
            arcSize = arcSize,
            center = center,
            radius = radius,
            strokePx = strokePx,
            accentColor = accentColor,
            pointerColor = CarColors.TextPrimary
        )
    }
}
