package com.hussain.carmind.ui.screens.maintenance

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.maintenance.MaintenanceCalculator
import com.hussain.carmind.domain.maintenance.MaintenanceCategory
import com.hussain.carmind.domain.maintenance.MaintenanceImpactReport
import com.hussain.carmind.domain.maintenance.MaintenanceLog
import com.hussain.carmind.domain.maintenance.MaintenanceReminder
import com.hussain.carmind.domain.maintenance.MaintenanceTemplates
import com.hussain.carmind.domain.maintenance.MonthlyCostSummary
import com.hussain.carmind.domain.maintenance.ReminderProgressStatus
import com.hussain.carmind.domain.maintenance.ReminderUrgency
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarHealthPassportExporter
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.common.WiFiTransferDialog
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.screens.home.VehiclesManagerDialog
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Phase 5: Consumables Maintenance Tracker, Smart Kilometer/Time Reminders,
 * and Expense & Invoice Logbook inside a single unified LazyColumn.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaintenanceScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    onBuildBackupJson: () -> String = { "{}" },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val maintenanceState = uiState.maintenanceState
    val activeVehicle = uiState.activeVehicle

    var editingReminder by remember { mutableStateOf<MaintenanceReminder?>(null) }
    var reminderToMarkServiced by remember { mutableStateOf<MaintenanceReminder?>(null) }
    var showAddLogDialog by rememberSaveable { mutableStateOf(false) }
    var showOdometerDialog by rememberSaveable { mutableStateOf(false) }
    var showVehiclesManagerDialog by rememberSaveable { mutableStateOf(false) }
    var showWifiTransferDialog by rememberSaveable { mutableStateOf(false) }
    var selectedImpactLog by remember { mutableStateOf<MaintenanceImpactReport?>(null) }

    fun triggerHealthPassportPdf() {
        val dtcs = uiState.dtcState.lastScanResult?.let { it.confirmed + it.pending }.orEmpty()
        val vehicleTrips = uiState.tripsState.trips.filter { it.vehicleId == activeVehicle.id }
        val latestReport = uiState.aiState.reports.firstOrNull { it.vehicleId == activeVehicle.id }
            ?: uiState.aiState.reports.firstOrNull()
        val res = CarHealthPassportExporter.exportPdf(
            context = context,
            vehicle = activeVehicle,
            trips = vehicleTrips,
            dtcs = dtcs,
            guidedResults = uiState.batch3.guidedLab.resultsHistory,
            maintenanceLogs = maintenanceState.logs,
            maintenanceReminders = maintenanceState.reminders,
            smartDrift = uiState.batch3.smartDriftReport,
            monthlyCost = uiState.batch3.monthlyCostSummary,
            latestAiReport = latestReport
        )
        res.onFailure { err ->
            onAction(CarMindAction.ShowNotice(err.message ?: "تعذّر إنشاء ملف جواز صحة السيارة PDF"))
        }
    }

    val nowMs = remember(maintenanceState.reminders, activeVehicle.odometerKm) {
        System.currentTimeMillis()
    }

    val evaluatedReminders = remember(maintenanceState.reminders, activeVehicle.odometerKm, nowMs) {
        maintenanceState.reminders.map { rem ->
            rem to MaintenanceCalculator.evaluateProgress(
                reminder = rem,
                currentOdometerKm = activeVehicle.odometerKm,
                nowMs = nowMs
            )
        }.sortedWith(
            compareByDescending<Pair<MaintenanceReminder, ReminderProgressStatus>> {
                when (it.second.urgency) {
                    ReminderUrgency.OVERDUE -> 2
                    ReminderUrgency.DUE_SOON -> 1
                    ReminderUrgency.HEALTHY -> 0
                }
            }.thenByDescending { it.second.progressFraction }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SubScreenTopBar(
            titleArabic = "الصيانة والكراج",
            subtitleArabic = "${activeVehicle.name} • المصاريف والسيارات",
            onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
            helpTitleArabic = "دليل الصيانة والكراج",
            helpExplanationArabic = "تابع استهلاك القطع الاستهلاكية مثل زيت المحرك والفلاتر والفحمات تلقائياً بناءً على عدّاد السيارة وتاريخ التركيب، وسجّل فواتير الصيانة، وأدر ملفات سياراتك بالكراج.",
            helpTipArabic = "يزيد عدّاد السيارة تلقائياً مع كل رحلة جديدة مسجلة، وعند ضغط «تم التغيير الآن ✓» يُحدّث التذكير وتُضاف الفاتورة للسجل تلقائياً.",
            overflowMenuContent = { dismiss ->
                CarOverflowMenuItem(
                    title = "إدارة السيارات / الكراج (${CarBidi.formatInt(uiState.vehicles.size)})",
                    icon = CarMindIcons.Car,
                    tint = CarColors.Emerald,
                    onClick = {
                        dismiss()
                        showVehiclesManagerDialog = true
                    }
                )
                HorizontalDivider(color = CarColors.BorderSubtle)
                CarOverflowMenuItem(
                    title = "مشاركة سجل صيانة السيارة",
                    icon = CarMindIcons.Share,
                    tint = CarColors.Cyan,
                    onClick = {
                        dismiss()
                        val text = AndroidShareHelper.formatMaintenanceReport(
                            vehicle = activeVehicle,
                            reminders = maintenanceState.reminders,
                            logs = maintenanceState.logs,
                            monthCostSar = maintenanceState.totalCostThisMonthSar,
                            yearCostSar = maintenanceState.totalCostThisYearSar,
                            allTimeCostSar = maintenanceState.totalCostAllTimeSar
                        )
                        AndroidShareHelper.shareText(
                            context = context,
                            subject = "سجل صيانة ${activeVehicle.name}",
                            text = text
                        )
                    }
                )
                CarOverflowMenuItem(
                    title = "تحديث عدّاد المسافات",
                    icon = CarMindIcons.Edit,
                    tint = CarColors.Emerald,
                    onClick = {
                        dismiss()
                        showOdometerDialog = true
                    }
                )
                CarOverflowMenuItem(
                    title = "تسجيل مصروف / فاتورة جديدة",
                    icon = CarMindIcons.Add,
                    tint = CarColors.Amber,
                    onClick = {
                        dismiss()
                        showAddLogDialog = true
                    }
                )
                HorizontalDivider(color = CarColors.BorderSubtle)
                CarOverflowMenuItem(
                    title = "تصدير جواز صحة السيارة (PDF) 📄",
                    icon = CarMindIcons.PdfDocument,
                    tint = CarColors.Cyan,
                    onClick = {
                        dismiss()
                        triggerHealthPassportPdf()
                    }
                )
                CarOverflowMenuItem(
                    title = "نقل سريع للجوال عبر Wi-Fi 📡",
                    icon = CarMindIcons.Share,
                    tint = CarColors.Emerald,
                    onClick = {
                        dismiss()
                        showWifiTransferDialog = true
                    }
                )
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            // 1. Odometer & Vehicle Status Card + Garage Switcher
            item(key = "maint_garage_banner") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CarColors.Surface,
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { showVehiclesManagerDialog = true },
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth()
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
                                        imageVector = CarMindIcons.Car,
                                        contentDescription = null,
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "الكراج وإدارة السيارات (${CarBidi.formatInt(uiState.vehicles.size)})",
                                            style = Typography.labelLarge,
                                            color = CarColors.TextPrimary
                                        )
                                        Text(
                                            text = "السيارة النشطة: ${activeVehicle.name}" +
                                                (activeVehicle.vin?.let { " • ${CarBidi.isolateLtr(it)}" } ?: ""),
                                            style = Typography.labelSmall,
                                            color = CarColors.Cyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = "تبديل / إضافة ▾",
                                    style = Typography.labelMedium,
                                    color = CarColors.Emerald,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { triggerHealthPassportPdf() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan)
                        ) {
                            Icon(imageVector = CarMindIcons.PdfDocument, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تصدير جواز صحة السيارة (PDF) 📄",
                                style = Typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            item(key = "maint_odometer_card") {
                OdometerHeaderCard(
                    vehicleName = activeVehicle.name,
                    modelYear = activeVehicle.modelYear,
                    odometerKm = activeVehicle.odometerKm.toFloat(),
                    overdueCount = maintenanceState.overdueCount,
                    dueSoonOrOverdueCount = maintenanceState.dueSoonOrOverdueCount,
                    onEditOdometer = { showOdometerDialog = true }
                )
            }

            // 2. Expenses Summary Card
            item(key = "maint_expenses_summary") {
                ExpensesSummaryCard(
                    monthCostSar = maintenanceState.totalCostThisMonthSar,
                    yearCostSar = maintenanceState.totalCostThisYearSar,
                    allTimeCostSar = maintenanceState.totalCostAllTimeSar
                )
            }

            item(key = "maint_monthly_cost_per_km") {
                MonthlyCostPerKmCard(summary = uiState.batch3.monthlyCostSummary)
            }

            // 3. Quick 1-Tap Consumable Templates
            item(key = "maint_quick_templates") {
                QuickTemplatesCard(
                    onSelectPreset = { template ->
                        editingReminder = MaintenanceReminder(
                            id = 0L,
                            vehicleId = activeVehicle.id,
                            title = template.titleArabic,
                            category = template.category,
                            intervalKm = template.intervalKm,
                            intervalMonths = template.intervalMonths,
                            lastServiceOdometerKm = activeVehicle.odometerKm,
                            lastServiceDateMs = System.currentTimeMillis(),
                            notes = ""
                        )
                    },
                    onAddCustom = {
                        editingReminder = MaintenanceReminder(
                            id = 0L,
                            vehicleId = activeVehicle.id,
                            title = "",
                            category = MaintenanceCategory.CUSTOM,
                            intervalKm = 10_000,
                            intervalMonths = 6,
                            lastServiceOdometerKm = activeVehicle.odometerKm,
                            lastServiceDateMs = System.currentTimeMillis(),
                            notes = ""
                        )
                    }
                )
            }

            // 4. Reminders Header
            item(key = "maint_reminders_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "القطع الاستهلاكية والتذكيرات (${CarBidi.formatInt(evaluatedReminders.size)})",
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary
                    )
                    TextButton(
                        onClick = {
                            editingReminder = MaintenanceReminder(
                                id = 0L,
                                vehicleId = activeVehicle.id,
                                title = "",
                                category = MaintenanceCategory.OIL_FLUIDS,
                                intervalKm = 5_000,
                                intervalMonths = 6,
                                lastServiceOdometerKm = activeVehicle.odometerKm,
                                lastServiceDateMs = System.currentTimeMillis()
                            )
                        }
                    ) {
                        Text(
                            text = "+ تذكير جديد",
                            style = Typography.labelMedium,
                            color = CarColors.Cyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (evaluatedReminders.isEmpty()) {
                item(key = "maint_reminders_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CarColors.Surface,
                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                    ) {
                        Text(
                            text = "لم تُضف تذكيرات صيانة لهذه السيارة بعد. اختر أي قالب من الأعلى لبدء المتابعة بضغطة واحدة.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(
                    items = evaluatedReminders,
                    key = { "rem_${it.first.id}" }
                ) { (reminder, status) ->
                    ReminderProgressCard(
                        reminder = reminder,
                        status = status,
                        onMarkServiced = { reminderToMarkServiced = reminder },
                        onEdit = { editingReminder = reminder },
                        onDelete = { onAction(CarMindAction.DeleteMaintenanceReminder(reminder.id)) }
                    )
                }
            }

            // 5. Expenses & Service History Header
            item(key = "maint_logs_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سجل المصاريف والفواتير (${CarBidi.formatInt(maintenanceState.logs.size)})",
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary
                    )
                    Button(
                        onClick = { showAddLogDialog = true },
                        modifier = Modifier.heightIn(min = 42.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Emerald,
                            contentColor = CarColors.OnEmerald
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "إضافة مصروف",
                            style = Typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (maintenanceState.logs.isEmpty()) {
                item(key = "maint_logs_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CarColors.Surface,
                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                    ) {
                        Text(
                            text = "لا توجد مصاريف صيانة مسجلة بعد. سجّل الفواتير وتغيير الزيت والقطع لحساب تكاليف السيارة بدقة.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(
                    items = maintenanceState.logs,
                    key = { "log_${it.id}" }
                ) { log ->
                    MaintenanceLogCard(
                        log = log,
                        impact = uiState.batch3.maintenanceImpactsByLogId[log.id],
                        onInspectImpact = { rep -> selectedImpactLog = rep },
                        onDelete = { onAction(CarMindAction.DeleteMaintenanceLog(log.id)) }
                    )
                }
            }
        }
    }

    selectedImpactLog?.let { impactReport ->
        MaintenanceImpactDialog(
            report = impactReport,
            onDismiss = { selectedImpactLog = null }
        )
    }

    if (showOdometerDialog) {
        OdometerEditDialog(
            currentOdometerKm = activeVehicle.odometerKm.toFloat(),
            onDismiss = { showOdometerDialog = false },
            onConfirm = { nextKm ->
                onAction(CarMindAction.UpdateVehicleOdometer(nextKm))
                showOdometerDialog = false
            }
        )
    }

    editingReminder?.let { initial ->
        ReminderEditorDialog(
            initial = initial,
            currentVehicleOdometerKm = activeVehicle.odometerKm.toFloat(),
            onDismiss = { editingReminder = null },
            onSave = { updated ->
                onAction(CarMindAction.SaveMaintenanceReminder(updated))
                editingReminder = null
            }
        )
    }

    reminderToMarkServiced?.let { target ->
        MarkServicedDialog(
            reminder = target,
            currentVehicleOdometerKm = activeVehicle.odometerKm.toFloat(),
            onDismiss = { reminderToMarkServiced = null },
            onConfirm = { odoKm, costSar, shopName, notes ->
                onAction(
                    CarMindAction.MarkMaintenanceServiced(
                        reminderId = target.id,
                        odometerKm = odoKm,
                        costSar = costSar,
                        shopName = shopName,
                        notes = notes
                    )
                )
                reminderToMarkServiced = null
            }
        )
    }

    if (showAddLogDialog) {
        MaintenanceLogEditorDialog(
            vehicleId = activeVehicle.id,
            currentVehicleOdometerKm = activeVehicle.odometerKm.toFloat(),
            onDismiss = { showAddLogDialog = false },
            onSave = { log ->
                onAction(CarMindAction.SaveMaintenanceLog(log))
                showAddLogDialog = false
            }
        )
    }

    if (showVehiclesManagerDialog) {
        VehiclesManagerDialog(
            uiState = uiState,
            onAction = onAction,
            onDismiss = { showVehiclesManagerDialog = false }
        )
    }

    if (showWifiTransferDialog) {
        WiFiTransferDialog(
            uiState = uiState,
            onBuildBackupJson = onBuildBackupJson,
            onAction = onAction,
            onDismiss = { showWifiTransferDialog = false }
        )
    }
}

@Composable
private fun OdometerHeaderCard(
    vehicleName: String,
    modelYear: String,
    odometerKm: Float,
    overdueCount: Int,
    dueSoonOrOverdueCount: Int,
    onEditOdometer: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CarColors.Surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (overdueCount > 0) CarColors.Crimson.copy(alpha = 0.65f) else CarColors.Cyan.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Car,
                        contentDescription = null,
                        tint = CarColors.Cyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (modelYear.isNotBlank()) "$vehicleName • $modelYear" else vehicleName,
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "العدّاد:",
                        style = Typography.labelMedium,
                        color = CarColors.TextSecondary
                    )
                    Text(
                        text = "${CarBidi.formatInt(odometerKm.roundToInt())} كم",
                        style = CarTypography.NumericMedium,
                        color = CarColors.Cyan
                    )
                }
                if (dueSoonOrOverdueCount > 0) {
                    Text(
                        text = if (overdueCount > 0) {
                            "يوجد ${CarBidi.formatInt(overdueCount)} صيانة متأخرة تستوجب الانتباه"
                        } else {
                            "يوجد ${CarBidi.formatInt(dueSoonOrOverdueCount)} صيانة اقترب موعدها"
                        },
                        style = Typography.labelSmall,
                        color = if (overdueCount > 0) CarColors.Crimson else CarColors.Amber
                    )
                }
            }

            OutlinedButton(
                onClick = onEditOdometer,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = CarMindIcons.Edit,
                    contentDescription = null,
                    tint = CarColors.Cyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "تحديث العدّاد",
                    style = Typography.labelMedium,
                    color = CarColors.Cyan,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun ExpensesSummaryCard(
    monthCostSar: Float,
    yearCostSar: Float,
    allTimeCostSar: Float
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpenseSummaryCell(
                label = "هذا الشهر",
                amountSar = monthCostSar,
                color = CarColors.Cyan,
                modifier = Modifier.weight(1f)
            )
            ExpenseSummaryCell(
                label = "هذه السنة",
                amountSar = yearCostSar,
                color = CarColors.Emerald,
                modifier = Modifier.weight(1f)
            )
            ExpenseSummaryCell(
                label = "الإجمالي الكلي",
                amountSar = allTimeCostSar,
                color = CarColors.Amber,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExpenseSummaryCell(
    label: String,
    amountSar: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = CarColors.SurfaceElevated
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = Typography.labelSmall,
                color = CarColors.TextSecondary,
                maxLines = 1
            )
            Text(
                text = "${CarBidi.formatDecimal(amountSar, 0)} ر.س",
                style = CarTypography.NumericSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickTemplatesCard(
    onSelectPreset: (com.hussain.carmind.domain.maintenance.MaintenanceTemplate) -> Unit,
    onAddCustom: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "قوالب إضافة سريعة بضغطة واحدة",
                style = Typography.titleSmall,
                color = CarColors.Cyan
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MaintenanceTemplates.ALL.forEach { preset ->
                    Surface(
                        onClick = { onSelectPreset(preset) },
                        modifier = Modifier.heightIn(min = 40.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, CarColors.Border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Add,
                                contentDescription = null,
                                tint = CarColors.Emerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = preset.titleArabic,
                                style = Typography.labelMedium,
                                color = CarColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Surface(
                    onClick = onAddCustom,
                    modifier = Modifier.heightIn(min = 40.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = CarColors.CyanContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Add,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "بند مخصص",
                            style = Typography.labelMedium,
                            color = CarColors.Cyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderProgressCard(
    reminder: MaintenanceReminder,
    status: ReminderProgressStatus,
    onMarkServiced: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val urgencyColor = when (status.urgency) {
        ReminderUrgency.HEALTHY -> CarColors.Emerald
        ReminderUrgency.DUE_SOON -> CarColors.Amber
        ReminderUrgency.OVERDUE -> CarColors.Crimson
    }
    val urgencyContainer = when (status.urgency) {
        ReminderUrgency.HEALTHY -> CarColors.EmeraldContainer
        ReminderUrgency.DUE_SOON -> CarColors.AmberContainer
        ReminderUrgency.OVERDUE -> CarColors.CrimsonContainer
    }

    val remainingText = buildString {
        status.remainingKm?.let { remKm ->
            if (remKm <= 0f) {
                append("متأخر بـ ${CarBidi.formatInt((-remKm).roundToInt())} كم")
            } else {
                append("متبقي ${CarBidi.formatInt(remKm.roundToInt())} كم")
            }
        }
        status.remainingDays?.let { remDays ->
            if (isNotEmpty()) append("  •  ")
            if (remDays <= 0) {
                append("تجاوز الموعد بـ ${CarBidi.formatInt(-remDays)} يوم")
            } else {
                append("متبقي ${CarBidi.formatInt(remDays)} يوم")
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, urgencyColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = reminder.category.titleArabic,
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = urgencyContainer
                ) {
                    Text(
                        text = status.urgency.titleArabic,
                        style = Typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = urgencyColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { status.progressFraction.coerceIn(0.03f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = urgencyColor,
                trackColor = CarColors.SurfaceElevated
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (remainingText.isNotBlank()) {
                    Text(
                        text = remainingText,
                        style = Typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = urgencyColor
                    )
                }
                Text(
                    text = "آخر تغيير: ${formatShortDateArabic(reminder.lastServiceDateMs)} @ ${CarBidi.formatInt(reminder.lastServiceOdometerKm.roundToInt())} كم",
                    style = Typography.labelSmall,
                    color = CarColors.TextSecondary
                )
                val intervalDesc = buildList {
                    reminder.intervalKm?.takeIf { it > 0 }?.let { add("كل ${CarBidi.formatInt(it)} كم") }
                    reminder.intervalMonths?.takeIf { it > 0 }?.let { add("كل ${CarBidi.formatInt(it)} شهر") }
                }.joinToString(" / ")
                if (intervalDesc.isNotBlank()) {
                    Text(
                        text = intervalDesc,
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                }
            }

            if (reminder.notes.isNotBlank()) {
                Text(
                    text = reminder.notes,
                    style = Typography.bodySmall,
                    color = CarColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = CarColors.BorderSubtle.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onMarkServiced,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Emerald,
                        contentColor = CarColors.OnEmerald
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "تم التغيير الآن ✓",
                        style = Typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Edit,
                            contentDescription = "تعديل التذكير",
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Delete,
                            contentDescription = "حذف التذكير",
                            tint = CarColors.Crimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaintenanceLogCard(
    log: MaintenanceLog,
    impact: MaintenanceImpactReport?,
    onInspectImpact: (MaintenanceImpactReport) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = log.title,
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaText = buildList {
                        add(log.category.titleArabic)
                        add(formatShortDateArabic(log.serviceDateMs))
                        if (log.odometerKm > 0f) add("${CarBidi.formatInt(log.odometerKm.roundToInt())} كم")
                        if (log.shopName.isNotBlank()) add(log.shopName)
                    }.joinToString(" • ")
                    Text(
                        text = metaText,
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (log.notes.isNotBlank()) {
                        Text(
                            text = log.notes,
                            style = Typography.labelSmall,
                            color = CarColors.TextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CarColors.AmberContainer
                    ) {
                        Text(
                            text = "${CarBidi.formatDecimal(log.costSar, 0)} ر.س",
                            style = CarTypography.NumericSmall,
                            fontWeight = FontWeight.Bold,
                            color = CarColors.Amber,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = CarMindIcons.Delete,
                            contentDescription = "حذف المصروف",
                            tint = CarColors.Crimson.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (impact != null) {
                OutlinedButton(
                    onClick = { onInspectImpact(impact) },
                    modifier = Modifier.heightIn(min = 40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "أثر الصيانة (قبل 🆚 بعد)",
                        style = Typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyCostPerKmCard(summary: MonthlyCostSummary) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.38f))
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
                Text(
                    text = "الملخص الشهري وتكلفة الكيلومتر (${summary.currentMonthLabelArabic.ifBlank { "الشهر الحالي" }})",
                    style = Typography.titleSmall,
                    color = CarColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                summary.costPerKmChangePercent?.let { deltaPct ->
                    val isCheaper = deltaPct <= 0f
                    val badgeColor = if (isCheaper) CarColors.Emerald else CarColors.Crimson
                    val arrow = if (isCheaper) "▼" else "▲"
                    Surface(
                        color = badgeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = CarBidi.isolateLtr("$arrow ${CarBidi.formatDecimal(kotlin.math.abs(deltaPct), 1)}%"),
                            style = Typography.labelSmall,
                            color = badgeColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    Text("التكلفة الحقيقية للكيلو", style = Typography.labelSmall, color = CarColors.TextSecondary)
                    Text(
                        text = if (summary.currentCostPerKmSar > 0f) {
                            "${CarBidi.formatDecimal(summary.currentCostPerKmSar, 2)} ر.س/كم (${CarBidi.formatInt((summary.currentCostPerKmSar * 100f).roundToInt())} هللة)"
                        } else "لا توجد مسافة كافية هذا الشهر",
                        style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                        color = CarColors.Cyan
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("إجمالي تشغيل الشهر", style = Typography.labelSmall, color = CarColors.TextSecondary)
                    Text(
                        text = "${CarBidi.formatDecimal(summary.totalCurrentCostSar, 0)} ر.س (${CarBidi.formatDecimal(summary.currentDistanceKm, 0)} كم)",
                        style = CarTypography.NumericSmall,
                        color = CarColors.TextPrimary
                    )
                }
            }

            Text(
                text = "بنزين: ${CarBidi.formatDecimal(summary.currentFuelCostSar, 0)} ر.س  •  صيانة: ${CarBidi.formatDecimal(summary.currentMaintenanceCostSar, 0)} ر.س" +
                    if (summary.hasPreviousMonthComparison) {
                        "  •  الشهر السابق: ${CarBidi.formatDecimal(summary.previousCostPerKmSar, 2)} ر.س/كم"
                    } else "",
                style = Typography.labelSmall,
                color = CarColors.TextMuted
            )
        }
    }
}

@Composable
private fun MaintenanceImpactDialog(
    report: MaintenanceImpactReport,
    onDismiss: () -> Unit
) {
    RtlDialogShell(
        titleArabic = "أثر الصيانة (قبل 🆚 بعد)",
        subtitleArabic = "${report.serviceTitle} • ${formatShortDateArabic(report.serviceDateMs)}",
        onDismiss = onDismiss,
        maxWidthDp = 500,
        footer = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CarColors.Cyan, contentColor = CarColors.OnAccent)
                ) {
                    Text("إغلاق", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = CarColors.SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "مقارنة ${CarBidi.formatInt(report.beforeTripCount)} رحلات قبل مقابل ${CarBidi.formatInt(report.afterTripCount)} رحلات بعد الصيانة",
                        style = Typography.labelMedium,
                        color = CarColors.Cyan
                    )
                    Text(
                        text = report.verdictArabic,
                        style = Typography.bodyMedium,
                        color = CarColors.TextPrimary
                    )
                }
            }

            report.metrics.forEach { m ->
                val accent = when (m.improved) {
                    true -> CarColors.Emerald
                    false -> CarColors.Crimson
                    null -> CarColors.TextSecondary
                }
                Surface(
                    color = CarColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = m.labelArabic, style = Typography.titleSmall, color = CarColors.TextPrimary)
                            Text(text = m.deltaText, style = Typography.labelMedium, color = accent, maxLines = 1, softWrap = false)
                        }
                        Text(
                            text = "قبل: ${m.beforeValueText}  ⬅️  بعد: ${m.afterValueText}",
                            style = CarTypography.NumericSmall,
                            color = CarColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OdometerEditDialog(
    currentOdometerKm: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit
) {
    var odoText by remember(currentOdometerKm) {
        mutableStateOf(if (currentOdometerKm > 0f) currentOdometerKm.roundToInt().toString() else "")
    }
    RtlDialogShell(
        titleArabic = "تحديث عدّاد المسافات",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val value = odoText.toFloatOrNull() ?: currentOdometerKm
                        onConfirm(value.coerceAtLeast(0f))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("حفظ العدّاد", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", style = Typography.labelLarge, color = CarColors.TextSecondary, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        OutlinedTextField(
            value = odoText,
            onValueChange = { odoText = it },
            label = { Text("قراءة العدّاد الحالية بالكيلومتر (km)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CarColors.Cyan,
                unfocusedBorderColor = CarColors.Border,
                focusedTextColor = CarColors.TextPrimary,
                unfocusedTextColor = CarColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditorDialog(
    initial: MaintenanceReminder,
    currentVehicleOdometerKm: Float,
    onDismiss: () -> Unit,
    onSave: (MaintenanceReminder) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var category by remember(initial) { mutableStateOf(initial.category) }
    var intervalKmText by remember(initial) {
        mutableStateOf(initial.intervalKm?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var intervalMonthsText by remember(initial) {
        mutableStateOf(initial.intervalMonths?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var lastOdoText by remember(initial) {
        val base = if (initial.id == 0L) currentVehicleOdometerKm.toDouble() else initial.lastServiceOdometerKm
        mutableStateOf(if (base > 0.0) base.roundToInt().toString() else "0")
    }
    var notes by remember(initial) { mutableStateOf(initial.notes) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CarColors.Cyan,
        unfocusedBorderColor = CarColors.Border,
        focusedTextColor = CarColors.TextPrimary,
        unfocusedTextColor = CarColors.TextPrimary
    )

    RtlDialogShell(
        titleArabic = if (initial.id == 0L) "إضافة تذكير صيانة" else "تعديل تذكير الصيانة",
        onDismiss = onDismiss,
        maxWidthDp = 560,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSave(
                            initial.copy(
                                title = title.trim().ifBlank { category.titleArabic },
                                category = category,
                                intervalKm = intervalKmText.toIntOrNull()?.takeIf { it > 0 },
                                intervalMonths = intervalMonthsText.toIntOrNull()?.takeIf { it > 0 },
                                lastServiceOdometerKm = lastOdoText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                lastServiceDateMs = if (initial.lastServiceDateMs > 0L) initial.lastServiceDateMs else System.currentTimeMillis(),
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("حفظ التذكير", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", style = Typography.labelLarge, color = CarColors.TextSecondary, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("اسم القطعة / الخدمة") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Text("الفئة:", style = Typography.labelMedium, color = CarColors.TextSecondary)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MaintenanceCategory.entries.forEach { cat ->
                    val selected = cat == category
                    Surface(
                        onClick = { category = cat },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                    ) {
                        Text(
                            text = cat.titleArabic,
                            style = Typography.labelSmall,
                            color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = intervalKmText,
                    onValueChange = { intervalKmText = it },
                    label = { Text("كل كم (مثال: 5000)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = intervalMonthsText,
                    onValueChange = { intervalMonthsText = it },
                    label = { Text("أو كل (شهور)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = lastOdoText,
                onValueChange = { lastOdoText = it },
                label = { Text("عدّاد الكيلومتر عند آخر تغيير") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات (نوع الزيت / اللزوجة / رقم القطعة)") },
                maxLines = 2,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MarkServicedDialog(
    reminder: MaintenanceReminder,
    currentVehicleOdometerKm: Float,
    onDismiss: () -> Unit,
    onConfirm: (odometerKm: Float, costSar: Float, shopName: String, notes: String) -> Unit
) {
    var odoText by remember(reminder.id) {
        mutableStateOf(currentVehicleOdometerKm.roundToInt().toString())
    }
    var costText by remember(reminder.id) { mutableStateOf("") }
    var shopName by remember(reminder.id) { mutableStateOf("") }
    var notes by remember(reminder.id) { mutableStateOf(reminder.notes) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CarColors.Emerald,
        unfocusedBorderColor = CarColors.Border,
        focusedTextColor = CarColors.TextPrimary,
        unfocusedTextColor = CarColors.TextPrimary
    )

    RtlDialogShell(
        titleArabic = "تسجيل تغيير: ${reminder.title}",
        subtitleArabic = "سيتم تصفير العداد لهذا التذكير وحفظ فاتورة في السجل",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onConfirm(
                            odoText.toFloatOrNull()?.coerceAtLeast(0f) ?: currentVehicleOdometerKm,
                            costText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                            shopName.trim(),
                            notes.trim()
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Emerald,
                        contentColor = CarColors.OnEmerald
                    )
                ) {
                    Text("تأكيد وحفظ ✓", style = Typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", style = Typography.labelLarge, color = CarColors.TextSecondary, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = odoText,
                    onValueChange = { odoText = it },
                    label = { Text("العدّاد (كم)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("التكلفة (ر.س)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = shopName,
                onValueChange = { shopName = it },
                label = { Text("اسم الورشة / المركز (اختياري)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظة (اختياري)") },
                maxLines = 2,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaintenanceLogEditorDialog(
    vehicleId: Long,
    currentVehicleOdometerKm: Float,
    onDismiss: () -> Unit,
    onSave: (MaintenanceLog) -> Unit
) {
    var category by remember { mutableStateOf(MaintenanceCategory.OIL_FLUIDS) }
    var title by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var odoText by remember { mutableStateOf(if (currentVehicleOdometerKm > 0f) currentVehicleOdometerKm.roundToInt().toString() else "") }
    var shopName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CarColors.Cyan,
        unfocusedBorderColor = CarColors.Border,
        focusedTextColor = CarColors.TextPrimary,
        unfocusedTextColor = CarColors.TextPrimary
    )

    RtlDialogShell(
        titleArabic = "إضافة مصروف / فاتورة صيانة",
        onDismiss = onDismiss,
        maxWidthDp = 560,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSave(
                            MaintenanceLog(
                                id = 0L,
                                vehicleId = vehicleId,
                                reminderId = null,
                                category = category,
                                title = title.trim().ifBlank { category.titleArabic },
                                costSar = costText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                                serviceDateMs = System.currentTimeMillis(),
                                odometerKm = odoText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                shopName = shopName.trim(),
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Emerald,
                        contentColor = CarColors.OnEmerald
                    )
                ) {
                    Text("حفظ المصروف", style = Typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", style = Typography.labelLarge, color = CarColors.TextSecondary, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("الفئة:", style = Typography.labelMedium, color = CarColors.TextSecondary)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MaintenanceCategory.entries.forEach { cat ->
                    val selected = cat == category
                    Surface(
                        onClick = { category = cat },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) CarColors.Cyan else CarColors.BorderSubtle)
                    ) {
                        Text(
                            text = cat.titleArabic,
                            style = Typography.labelSmall,
                            color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("عنوان الصيانة أو الفاتورة") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("التكلفة (ر.س)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = odoText,
                    onValueChange = { odoText = it },
                    label = { Text("العدّاد (كم)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = shopName,
                onValueChange = { shopName = it },
                label = { Text("اسم الورشة / المحل") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات إضافية") },
                maxLines = 2,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun formatShortDateArabic(ms: Long): String {
    if (ms <= 0L) return "غير محدد"
    return CarBidi.isolateLtr(SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(ms)))
}
