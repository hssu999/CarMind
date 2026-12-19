package com.hussain.carmind.ui.screens.performance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.performance.DynoCurvePoint
import com.hussain.carmind.domain.performance.DynoRunRecord
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.screens.dashboard.carOutlinedFieldColors
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.roundToInt

/**
 * Virtual Dyno screen rendering Horsepower (`HP`) and Torque (`N·m`) curves vs RPM via Compose
 * [Canvas], with vehicle weight input, live acceleration curve capture, and 2-run before/after
 * comparison overlay. Strictly uses one root [LazyColumn] and single-line buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VirtualDynoScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val dynoState = uiState.batch3.virtualDyno
    val live = dynoState.liveDyno
    val runs = dynoState.runs
    val activeVehicle = uiState.activeVehicle

    var weightText by rememberSaveable(activeVehicle.id, activeVehicle.vehicleWeightKg) {
        mutableStateOf(activeVehicle.vehicleWeightKg.roundToInt().toString())
    }
    var pullNote by rememberSaveable { mutableStateOf("") }

    val primaryRun = remember(runs, dynoState.primaryRunId) {
        runs.firstOrNull { it.id == dynoState.primaryRunId } ?: runs.firstOrNull()
    }
    val compareRun = remember(runs, dynoState.compareRunId) {
        runs.firstOrNull { it.id == dynoState.compareRunId }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "dyno_weight_card") {
            Surface(
                color = CarColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CarColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "الداينو الافتراضي (HP & N·m vs RPM)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "يحسب القدرة والعزم من معدل التسارع، تدفق MAF، ووزن السيارة الفعلي.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("وزن السيارة (كجم)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = carOutlinedFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val parsed = weightText.toFloatOrNull()
                                if (parsed != null && parsed in 600f..4500f) {
                                    onAction(CarMindAction.UpdateActiveVehicleWeight(parsed))
                                }
                            },
                            modifier = Modifier.heightIn(min = 50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.SurfaceElevated,
                                contentColor = CarColors.Cyan
                            ),
                            border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f))
                        ) {
                            Text("حفظ الوزن", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        item(key = "dyno_controls_card") {
            Surface(
                color = if (live.isRecording) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (live.isRecording) CarColors.Cyan else CarColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!live.isRecording) {
                        OutlinedTextField(
                            value = pullNote,
                            onValueChange = { pullNote = it },
                            label = { Text("ملاحظة القياس (اختياري، مثل: بعد تغيير البواجي)") },
                            singleLine = true,
                            colors = carOutlinedFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onAction(CarMindAction.StartVirtualDynoPull) },
                                enabled = uiState.isConnected,
                                modifier = Modifier.heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CarColors.Cyan,
                                    contentColor = CarColors.OnAccent
                                )
                            ) {
                                Icon(imageVector = CarMindIcons.Acceleration, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("بدء قياس الداينو", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                            }
                            if (uiState.isMockMode) {
                                OutlinedButton(
                                    onClick = { onAction(CarMindAction.SimulateMockDynoPull) },
                                    modifier = Modifier.heightIn(min = 50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Amber)
                                ) {
                                    Text("محاكاة دعسة كاملة", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DynoPeakStatBox("القدرة اللحظية", "${live.currentHp.roundToInt()} HP", CarColors.Cyan)
                            DynoPeakStatBox("العزم اللحظي", "${live.currentTorqueNm.roundToInt()} N·m", CarColors.Amber)
                            DynoPeakStatBox("الأعلى HP", "${live.peakHpSoFar.roundToInt()} HP", CarColors.Emerald)
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val savedNote = pullNote.trim()
                                    pullNote = ""
                                    onAction(CarMindAction.StopAndSaveVirtualDynoPull(savedNote))
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CarColors.Emerald,
                                    contentColor = CarColors.OnEmerald
                                )
                            ) {
                                Icon(imageVector = CarMindIcons.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إيقاف وحفظ المنحنى", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { onAction(CarMindAction.CancelVirtualDynoPull) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                            ) {
                                Text("إلغاء", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // Dual-Curve Chart Canvas Card
        val chartPrimaryPoints = if (live.isRecording && live.livePoints.size >= 2) {
            live.livePoints
        } else {
            primaryRun?.points.orEmpty()
        }

        item(key = "dyno_chart_card") {
            Surface(
                color = CarColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CarColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (primaryRun != null && !live.isRecording) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DynoPeakStatBox(
                                label = "أقصى قدرة (Peak HP)",
                                value = "${primaryRun.peakHp.roundToInt()} HP @ ${primaryRun.peakHpRpm}",
                                accent = CarColors.Cyan
                            )
                            DynoPeakStatBox(
                                label = "أقصى عزم (Peak N·m)",
                                value = "${primaryRun.peakTorqueNm.roundToInt()} N·m @ ${primaryRun.peakTorqueRpm}",
                                accent = CarColors.Amber
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = CarColors.Cyan, label = "القدرة HP")
                        LegendDot(color = CarColors.Amber, label = "العزم N·m")
                        if (compareRun != null && !live.isRecording) {
                            LegendDot(color = CarColors.Emerald, label = "مقارنة (متقطع)")
                        }
                    }

                    if (chartPrimaryPoints.size < 2) {
                        Surface(
                            color = CarColors.Background,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "لا يوجد منحنى داينو معروض حالياً",
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary
                                )
                                Text(
                                    text = "ابدأ قياس داينو أو استخدم محاكاة دعسة لرسم المنحنى",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextMuted
                                )
                            }
                        }
                    } else {
                        VirtualDynoDualCanvas(
                            primaryPoints = chartPrimaryPoints,
                            comparePoints = if (live.isRecording) emptyList() else compareRun?.points.orEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(230.dp)
                        )
                        val minRpm = chartPrimaryPoints.minOf { it.rpm }
                        val maxRpm = chartPrimaryPoints.maxOf { it.rpm }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = CarBidi.isolateLtr("$minRpm RPM"),
                                style = CarTypography.NumericSmall,
                                color = CarColors.TextMuted
                            )
                            Text(
                                text = CarBidi.isolateLtr("${(minRpm + maxRpm) / 2} RPM"),
                                style = CarTypography.NumericSmall,
                                color = CarColors.TextMuted
                            )
                            Text(
                                text = CarBidi.isolateLtr("$maxRpm RPM"),
                                style = CarTypography.NumericSmall,
                                color = CarColors.TextMuted
                            )
                        }
                    }
                }
            }
        }

        if (runs.isNotEmpty()) {
            item(key = "dyno_history_hdr") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "القياسات المحفوظة (${CarBidi.formatInt(runs.size)})",
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "اضغط «رئيسي» أو «مقارنة» لتركيب منحنيين فوق بعض بعد الصيانة.",
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary
                    )
                }
            }
            items(
                items = runs,
                key = { "dyno_run_${it.id}" }
            ) { run ->
                val isPrimary = run.id == primaryRun?.id
                val isCompare = run.id == compareRun?.id
                Surface(
                    color = CarColors.Surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isPrimary || isCompare) 1.5.dp else 1.dp,
                        color = when {
                            isPrimary -> CarColors.Cyan
                            isCompare -> CarColors.Emerald
                            else -> CarColors.BorderSubtle
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = CarBidi.isolateLtr("${run.peakHp.roundToInt()} HP • ${run.peakTorqueNm.roundToInt()} N·m"),
                                    style = CarTypography.NumericMedium.copy(fontWeight = FontWeight.Bold),
                                    color = CarColors.TextPrimary
                                )
                                Text(
                                    text = "${TripUiHelpers.formatTimestamp(run.timestampMs)} • وزن ${run.vehicleWeightKg.roundToInt()} كجم",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextMuted
                                )
                                if (run.note.isNotBlank()) {
                                    Text(text = run.note, style = Typography.bodyMedium, color = CarColors.Cyan)
                                }
                            }
                            IconButton(onClick = { onAction(CarMindAction.DeleteDynoRun(run.id)) }) {
                                Icon(imageVector = CarMindIcons.Delete, contentDescription = "حذف", tint = CarColors.Crimson)
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = isPrimary,
                                onClick = {
                                    onAction(
                                        CarMindAction.SelectDynoCompareRuns(
                                            primaryId = run.id,
                                            compareId = if (compareRun?.id == run.id) null else compareRun?.id
                                        )
                                    )
                                },
                                label = { Text("عرض رئيسي", style = Typography.labelMedium, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CarColors.CyanContainer,
                                    selectedLabelColor = CarColors.Cyan
                                )
                            )
                            FilterChip(
                                selected = isCompare,
                                onClick = {
                                    onAction(
                                        CarMindAction.SelectDynoCompareRuns(
                                            primaryId = primaryRun?.id ?: run.id,
                                            compareId = if (isCompare) null else run.id
                                        )
                                    )
                                },
                                label = { Text("قارن فوقه 🆚", style = Typography.labelMedium, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CarColors.EmeraldContainer,
                                    selectedLabelColor = CarColors.Emerald
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualDynoDualCanvas(
    primaryPoints: List<DynoCurvePoint>,
    comparePoints: List<DynoCurvePoint>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CarColors.CardBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, CarColors.Border),
        modifier = modifier
    ) {
        val hpColor = CarColors.Cyan
        val tqColor = CarColors.Amber
        val cmpHpColor = CarColors.Emerald
        val gridColor = CarColors.Border.copy(alpha = 0.55f)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            val allPts = primaryPoints + comparePoints
            val minRpm = allPts.minOf { it.rpm }.toFloat()
            val maxRpm = allPts.maxOf { it.rpm }.toFloat().let { if (it <= minRpm) minRpm + 1000f else it }
            val maxHp = (allPts.maxOf { it.hp } * 1.12f).coerceAtLeast(50f)
            val maxTq = (allPts.maxOf { it.torqueNm } * 1.12f).coerceAtLeast(50f)

            val w = size.width
            val h = size.height

            // Horizontal grid lines
            for (step in 1..3) {
                val y = h * (step / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            fun xForRpm(rpm: Int): Float = ((rpm - minRpm) / (maxRpm - minRpm)) * w
            fun yForVal(v: Float, maxV: Float): Float = h - ((v / maxV).coerceIn(0f, 1f) * h)

            fun buildCurvePath(pts: List<DynoCurvePoint>, valueFn: (DynoCurvePoint) -> Float, maxV: Float): Path {
                val sorted = pts.sortedBy { it.rpm }
                return Path().apply {
                    sorted.forEachIndexed { idx, p ->
                        val x = xForRpm(p.rpm)
                        val y = yForVal(valueFn(p), maxV)
                        if (idx == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
            }

            // Comparison overlay curves (dashed emerald for HP + dashed lighter amber for torque)
            if (comparePoints.size >= 2) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                drawPath(
                    path = buildCurvePath(comparePoints, { it.hp }, maxHp),
                    color = cmpHpColor.copy(alpha = 0.85f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
                )
                drawPath(
                    path = buildCurvePath(comparePoints, { it.torqueNm }, maxTq),
                    color = tqColor.copy(alpha = 0.45f),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
                )
            }

            // Primary HP curve (Cyan)
            drawPath(
                path = buildCurvePath(primaryPoints, { it.hp }, maxHp),
                color = hpColor,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
            )
            // Primary Torque curve (Amber)
            drawPath(
                path = buildCurvePath(primaryPoints, { it.torqueNm }, maxTq),
                color = tqColor,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun DynoPeakStatBox(label: String, value: String, accent: Color) {
    Surface(
        color = CarColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(text = label, style = Typography.labelSmall, color = CarColors.TextSecondary)
            Text(
                text = CarBidi.isolateLtr(value),
                style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(color = color, shape = RoundedCornerShape(50), modifier = Modifier.size(10.dp)) {}
        Text(text = label, style = Typography.labelSmall, color = CarColors.TextSecondary, maxLines = 1, softWrap = false)
    }
}
