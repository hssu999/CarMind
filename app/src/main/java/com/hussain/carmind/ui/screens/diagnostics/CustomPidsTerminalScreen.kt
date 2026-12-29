package com.hussain.carmind.ui.screens.diagnostics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.obd.ObdPollingScheduler
import com.hussain.carmind.data.obd.PidFormulaEvaluator
import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.CustomPidPollingTier
import com.hussain.carmind.domain.obd.CustomPidPresets
import com.hussain.carmind.domain.obd.CustomPidTestResult
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.screens.dashboard.carOutlinedFieldColors
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

/**
 * Custom Mode 22/01 PID Builder (with safe Kotlin formula evaluator, live tester, quick presets,
 * and optional Gemini formula advisor) + collapsible ELM327 Raw AT Terminal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomPidsTerminalScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val customState = uiState.batch3.customPids
    var editingPid by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showPresetsCard by rememberSaveable { mutableStateOf(false) }
    var terminalExpanded by rememberSaveable { mutableStateOf(false) }
    var terminalCommandText by rememberSaveable { mutableStateOf("") }

    val targetForEdit = editingPid?.let { eid -> customState.pids.firstOrNull { it.id == eid } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "custom_pids_header_card") {
            Surface(
                color = CarColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "حساسات Mode 22 المخصصة (Custom PIDs)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "أضف أي PID خاص بالشركة (مثل حرارة زيت القير) مع دعم الهيدر (ATSH مثل 7E1)، وسيظهر تلقائياً في لوحة القيادة والمراقب والمؤشرات.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                editingPid = null
                                showAddDialog = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Cyan,
                                contentColor = CarColors.OnAccent
                            )
                        ) {
                            Icon(imageVector = CarMindIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إضافة PID جديد", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                        }

                        OutlinedButton(
                            onClick = { showPresetsCard = !showPresetsCard },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                        ) {
                            Icon(imageVector = CarMindIcons.Layers, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showPresetsCard) "إخفاء القوالب" else "قوالب جاهزة",
                                style = Typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (showPresetsCard) {
            item(key = "custom_pids_presets") {
                Surface(
                    color = CarColors.SurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CarColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "أمثلة وقوالب سريعة الإضافة",
                            style = Typography.titleSmall,
                            color = CarColors.Cyan
                        )
                        CustomPidPresets.items.forEach { preset ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = preset.name, style = Typography.titleSmall, color = CarColors.TextPrimary)
                                    Text(
                                        text = "${CarBidi.isolateLtr(preset.commandHex)} • ${preset.normalizedHeader?.let { "Header $it • " } ?: ""}${CarBidi.isolateLtr(preset.formula)} (${preset.unit})",
                                        style = Typography.labelSmall,
                                        color = CarColors.TextSecondary
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onAction(CarMindAction.SaveCustomPid(preset)) },
                                    modifier = Modifier.heightIn(min = 42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CarColors.Emerald),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Emerald)
                                ) {
                                    Text("إضافة", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                            HorizontalDivider(color = CarColors.BorderSubtle.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }

        customState.liveTestResult?.let { testRes ->
            item(key = "custom_pid_test_result") {
                CustomPidTestResultBanner(
                    result = testRes,
                    onDismiss = { onAction(CarMindAction.ClearCustomPidTestResult) }
                )
            }
        }

        if (customState.pids.isEmpty()) {
            item(key = "custom_pids_empty") {
                Surface(
                    color = CarColors.Surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CarColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "لا توجد PIDs مخصصة مضافة بعد. أضف مثالاً من «قوالب جاهزة» أو أنشئ كودك الخاص.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = customState.pids,
                key = { "custom_pid_${it.id}" }
            ) { pid ->
                val liveVal = if (uiState.isConnected) uiState.telemetry.customPidValues[pid.sensorId] else null
                Surface(
                    color = CarColors.Surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (pid.enabled) CarColors.Border else CarColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = pid.name, style = Typography.titleSmall, color = CarColors.TextPrimary)
                                val effectiveTier = ObdPollingScheduler.classifyCustomPid(pid)
                                val tierSummary = if (pid.pollingTier == CustomPidPollingTier.AUTO) {
                                    "التحديث: تلقائي (${effectiveTier.titleArabic})"
                                } else {
                                    "التحديث: ${pid.pollingTier.shortArabic}"
                                }
                                Text(
                                    text = "${CarBidi.isolateLtr(pid.normalizedCommandHex)} • " +
                                        "${pid.normalizedHeader?.let { "Header: ${CarBidi.isolateLtr(it)} • " } ?: ""}" +
                                        "المعادلة: ${CarBidi.isolateLtr(pid.formula)} • $tierSummary",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextSecondary
                                )
                            }
                            Switch(
                                checked = pid.enabled,
                                onCheckedChange = { onAction(CarMindAction.ToggleCustomPidEnabled(pid.id, it)) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = CarColors.OnAccent,
                                    checkedTrackColor = CarColors.Cyan
                                )
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (liveVal != null) {
                                    "القراءة الحية: ${CarBidi.isolateLtr("${CarBidi.formatDecimal(liveVal, 1)} ${pid.unit}")}"
                                } else {
                                    "النطاق: ${CarBidi.isolateLtr("${pid.minVal.toInt()}..${pid.maxVal.toInt()} ${pid.unit}")}"
                                },
                                style = CarTypography.NumericSmall,
                                color = if (liveVal != null) CarColors.Emerald else CarColors.TextMuted
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { onAction(CarMindAction.TestCustomPid(pid)) },
                                    enabled = !customState.isTestingPid,
                                    modifier = Modifier.heightIn(min = 42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("اختبار الكود الآن", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                IconButton(onClick = {
                                    editingPid = pid.id
                                    showAddDialog = true
                                }) {
                                    Icon(imageVector = CarMindIcons.Edit, contentDescription = "تعديل", tint = CarColors.Cyan)
                                }
                                IconButton(onClick = { onAction(CarMindAction.DeleteCustomPid(pid.id)) }) {
                                    Icon(imageVector = CarMindIcons.Delete, contentDescription = "حذف", tint = CarColors.Crimson)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Collapsible bottom section: ELM327 Raw AT Terminal
        item(key = "elm_terminal_accordion") {
            Surface(
                color = CarColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { terminalExpanded = !terminalExpanded },
                        color = CarColors.SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(imageVector = CarMindIcons.TerminalPrompt, contentDescription = null, tint = CarColors.Amber)
                                Column {
                                    Text(
                                        text = "طرفية أوامر ELM327 (AT Terminal)",
                                        style = Typography.titleSmall,
                                        color = CarColors.TextPrimary
                                    )
                                    Text(
                                        text = "أرسل أوامر مباشرة مثل ATI / ATRV / 0100 / 221E1C",
                                        style = Typography.labelSmall,
                                        color = CarColors.TextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (terminalExpanded) CarMindIcons.ChevronUp else CarMindIcons.ChevronDown,
                                contentDescription = null,
                                tint = CarColors.Amber
                            )
                        }
                    }

                    if (terminalExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("ATI", "ATRV", "ATDP", "0100", "0101", "221E1C").forEach { cmd ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onAction(CarMindAction.SendElmTerminalCommand(cmd)) },
                                    label = {
                                        Text(
                                            text = CarBidi.isolateLtr(cmd),
                                            style = CarTypography.NumericSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = CarColors.SurfaceElevated,
                                        labelColor = CarColors.Cyan
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = terminalCommandText,
                                    onValueChange = { terminalCommandText = it.uppercase() },
                                    placeholder = { Text("ATI / 010C / 221E1C") },
                                    singleLine = true,
                                    colors = carOutlinedFieldColors(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    val cmd = terminalCommandText.trim()
                                    if (cmd.isNotEmpty()) {
                                        terminalCommandText = ""
                                        onAction(CarMindAction.SendElmTerminalCommand(cmd))
                                    }
                                },
                                enabled = terminalCommandText.isNotBlank() && !customState.isSendingTerminalCommand,
                                modifier = Modifier.heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CarColors.Amber,
                                    contentColor = CarColors.OnAmber
                                )
                            ) {
                                Text("إرسال", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                            }
                        }

                        if (customState.terminalLog.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("سجل الاستجابات الحية:", style = Typography.labelMedium, color = CarColors.TextSecondary)
                                OutlinedButton(
                                    onClick = { onAction(CarMindAction.ClearElmTerminalLog) },
                                    modifier = Modifier.heightIn(min = 38.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("مسح", style = Typography.labelSmall, maxLines = 1, softWrap = false)
                                }
                            }
                            Surface(
                                color = CarColors.Background,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CarColors.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    customState.terminalLog.take(16).forEach { entry ->
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "> ${entry.command}",
                                                    style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = CarColors.Cyan
                                                )
                                                Text(
                                                    text = entry.response,
                                                    style = CarTypography.NumericSmall,
                                                    color = if (entry.isError) CarColors.Crimson else CarColors.Emerald
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = CarColors.BorderSubtle.copy(alpha = 0.4f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        CustomPidEditorDialog(
            initial = targetForEdit ?: CustomPidDefinition(
                name = "",
                unit = "°C",
                header = null,
                commandHex = "221E1C",
                formula = "((A*256)+B)/16-40",
                minVal = 0f,
                maxVal = 140f,
                enabled = true
            ),
            liveTestResult = customState.liveTestResult,
            isTestingPid = customState.isTestingPid,
            aiSuggestion = customState.aiFormulaSuggestion,
            isAskingAi = customState.isAskingFormulaAi,
            onTestNow = { draft -> onAction(CarMindAction.TestCustomPid(draft)) },
            onAskGemini = { n, c, s -> onAction(CarMindAction.AskGeminiForPidFormula(n, c, s)) },
            onClearAiSuggestion = { onAction(CarMindAction.ClearPidFormulaSuggestion) },
            onDismiss = {
                showAddDialog = false
                editingPid = null
                onAction(CarMindAction.ClearPidFormulaSuggestion)
            },
            onSave = { saved ->
                onAction(CarMindAction.SaveCustomPid(saved))
                showAddDialog = false
                editingPid = null
                onAction(CarMindAction.ClearPidFormulaSuggestion)
            }
        )
    }
}

@Composable
private fun CustomPidTestResultBanner(
    result: CustomPidTestResult,
    onDismiss: () -> Unit
) {
    val isOk = result.errorArabic == null && result.computedValue != null
    Surface(
        color = if (isOk) CarColors.EmeraldContainer else CarColors.CrimsonContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isOk) CarColors.Emerald else CarColors.Crimson),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val computed = result.computedValue
                Text(
                    text = if (isOk && computed != null) {
                        "نجح الاختبار: ${CarBidi.isolateLtr(CarBidi.formatDecimal(computed, 2))}"
                    } else {
                        "نتيجة الاختبار"
                    },
                    style = Typography.titleSmall,
                    color = if (isOk) CarColors.Emerald else CarColors.Crimson
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = CarMindIcons.Close, contentDescription = "إغلاق", tint = CarColors.TextSecondary)
                }
            }
            Text(
                text = "الرد الخام: ${CarBidi.isolateLtr(result.rawResponse)}",
                style = CarTypography.NumericSmall,
                color = CarColors.TextPrimary
            )
            if (result.extractedBytes.isNotEmpty()) {
                val labels = result.extractedBytes.take(4).mapIndexed { i, b ->
                    "${('A' + i)}=$b"
                }.joinToString(" • ")
                Text(
                    text = "البايتات المستخرجة: ${CarBidi.isolateLtr(labels)}",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary
                )
            }
            result.errorArabic?.let { err ->
                Text(text = err, style = Typography.labelSmall, color = CarColors.Crimson)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomPidEditorDialog(
    initial: CustomPidDefinition,
    liveTestResult: CustomPidTestResult?,
    isTestingPid: Boolean,
    aiSuggestion: String?,
    isAskingAi: Boolean,
    onTestNow: (CustomPidDefinition) -> Unit,
    onAskGemini: (String, String, String?) -> Unit,
    onClearAiSuggestion: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (CustomPidDefinition) -> Unit
) {
    var name by rememberSaveable(initial.id) { mutableStateOf(initial.name) }
    var unit by rememberSaveable(initial.id) { mutableStateOf(initial.unit) }
    var headerText by rememberSaveable(initial.id) { mutableStateOf(initial.header.orEmpty()) }
    var commandHex by rememberSaveable(initial.id) { mutableStateOf(initial.commandHex) }
    var formula by rememberSaveable(initial.id) { mutableStateOf(initial.formula) }
    var minText by rememberSaveable(initial.id) { mutableStateOf(initial.minVal.toInt().toString()) }
    var maxText by rememberSaveable(initial.id) { mutableStateOf(initial.maxVal.toInt().toString()) }
    var pollingTier by rememberSaveable(initial.id) { mutableStateOf(initial.pollingTier) }

    val formulaErr = PidFormulaEvaluator.validate(formula)

    fun buildDraft(): CustomPidDefinition = initial.copy(
        name = name.trim().ifBlank { "حساس مخصص" },
        unit = unit.trim(),
        header = headerText.trim().uppercase().ifBlank { null },
        commandHex = commandHex.trim().uppercase(),
        formula = formula.trim(),
        minVal = minText.toFloatOrNull() ?: 0f,
        maxVal = maxText.toFloatOrNull() ?: 100f,
        pollingTier = pollingTier
    )

    RtlDialogShell(
        titleArabic = if (initial.id == 0L) "إضافة Custom PID" else "تعديل Custom PID",
        subtitleArabic = "يدعم المعادلات الحسابية للمتغيرات A, B, C, D",
        onDismiss = onDismiss,
        maxWidthDp = 540,
        footer = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onTestNow(buildDraft()) },
                    enabled = !isTestingPid && formulaErr == null && commandHex.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                ) {
                    Text(
                        text = if (isTestingPid) "جاري الاختبار..." else "اختبار الكود الآن",
                        style = Typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Button(
                    onClick = { onSave(buildDraft()) },
                    enabled = name.isNotBlank() && commandHex.length >= 4 && formulaErr == null,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("حفظ PID", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("اسم الحساس") },
                placeholder = { Text("مثل: حرارة زيت القير") },
                singleLine = true,
                colors = carOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = commandHex,
                        onValueChange = { commandHex = it.uppercase().filter { ch -> ch in '0'..'9' || ch in 'A'..'F' }.take(8) },
                        label = { Text("Hex PID") },
                        placeholder = { Text("221E1C") },
                        singleLine = true,
                        colors = carOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = headerText,
                        onValueChange = { headerText = it.uppercase().filter { ch -> ch in '0'..'9' || ch in 'A'..'F' }.take(6) },
                        label = { Text("Header (اختياري)") },
                        placeholder = { Text("7E1") },
                        singleLine = true,
                        colors = carOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = formula,
                    onValueChange = { formula = it.uppercase() },
                    label = { Text("المعادلة (A, B, C, D + - * /)") },
                    placeholder = { Text("((A*256)+B)/16-40") },
                    singleLine = true,
                    isError = formulaErr != null,
                    supportingText = if (formulaErr != null) {
                        { Text(formulaErr, color = CarColors.Crimson) }
                    } else null,
                    colors = carOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("الوحدة") },
                    placeholder = { Text("°C") },
                    singleLine = true,
                    colors = carOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minText,
                    onValueChange = { minText = it },
                    label = { Text("Min") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = carOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { maxText = it },
                    label = { Text("Max") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = carOutlinedFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val previewEffectiveTier = ObdPollingScheduler.classifyCustomPid(buildDraft())
                Text(
                    text = "سرعة الاستطلاع التلقائي (${previewEffectiveTier.titleArabic}):",
                    style = Typography.labelMedium,
                    color = CarColors.TextSecondary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomPidPollingTier.entries.forEach { tierOpt ->
                        val selected = pollingTier == tierOpt
                        FilterChip(
                            selected = selected,
                            onClick = { pollingTier = tierOpt },
                            label = {
                                Text(
                                    text = tierOpt.shortArabic,
                                    style = Typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CarColors.SurfaceElevated,
                                labelColor = CarColors.TextSecondary,
                                selectedContainerColor = CarColors.CyanContainer,
                                selectedLabelColor = CarColors.Cyan
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selected) CarColors.Cyan else CarColors.BorderSubtle
                            )
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { onAskGemini(name, commandHex, liveTestResult?.rawResponse) },
                enabled = !isAskingAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Amber)
            ) {
                if (isAskingAi) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CarColors.Amber)
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    Icon(imageVector = CarMindIcons.SparkAi, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("استشارة Gemini لصياغة المعادلة", style = Typography.labelMedium, maxLines = 1, softWrap = false)
            }

            if (!aiSuggestion.isNullOrBlank()) {
                Surface(
                    color = CarColors.SurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("اقتراح Gemini:", style = Typography.labelSmall, color = CarColors.Amber)
                            IconButton(onClick = onClearAiSuggestion, modifier = Modifier.size(22.dp)) {
                                Icon(imageVector = CarMindIcons.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            text = CarBidi.isolateTechnicalTokensInArabicText(aiSuggestion),
                            style = Typography.bodyMedium,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            }

            if (liveTestResult != null) {
                CustomPidTestResultBanner(result = liveTestResult, onDismiss = {})
            }
        }
    }
}
