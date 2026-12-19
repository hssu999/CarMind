package com.hussain.carmind.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.vehicle.VehicleProfile
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.screens.dashboard.RtlDialogShell
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography
import kotlin.math.roundToInt

/**
 * Multi-vehicle management dialog allowing instant switching, creation, editing,
 * odometer setting, OBD MAC linking, and deletion while preserving each vehicle's
 * independent trips, AI reports, performance runs, and maintenance history.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehiclesManagerDialog(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    onDismiss: () -> Unit
) {
    var editingVehicle by remember { mutableStateOf<VehicleProfile?>(null) }

    RtlDialogShell(
        titleArabic = "إدارة ملفات السيارات",
        subtitleArabic = "لكل سيارة رحلاتها وتقاريرها وصيانتها وإعداداتها المستقلة",
        onDismiss = onDismiss,
        maxWidthDp = 620,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        editingVehicle = VehicleProfile(
                            id = 0L,
                            name = "",
                            modelYear = "",
                            engineDisplacementLiters = uiState.preferences.engineDisplacementLiters,
                            fuelPricePerLiter = uiState.preferences.fuelPricePerLiter,
                            coolantAlertThresholdC = uiState.preferences.coolantAlertThresholdC,
                            batteryLowAlertThresholdV = uiState.preferences.batteryLowAlertThresholdV,
                            odometerKm = 0.0,
                            obdMacAddress = null,
                            isActive = true,
                            createdAtMs = System.currentTimeMillis()
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "إضافة سيارة جديدة",
                        style = Typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Border),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "إغلاق",
                        style = Typography.labelLarge,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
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
            uiState.vehicles.forEach { vehicle ->
                val isActive = vehicle.id == uiState.activeVehicle.id
                Surface(
                    onClick = {
                        if (!isActive) {
                            onAction(CarMindAction.SelectActiveVehicle(vehicle.id))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isActive) CarColors.CyanContainer.copy(alpha = 0.25f) else CarColors.SurfaceElevated,
                    border = BorderStroke(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) CarColors.Cyan else CarColors.BorderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                Icon(
                                    imageVector = if (isActive) CarMindIcons.CheckCircle else CarMindIcons.Car,
                                    contentDescription = null,
                                    tint = if (isActive) CarColors.Cyan else CarColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = buildString {
                                            append(vehicle.name)
                                            if (vehicle.modelYear.isNotBlank()) {
                                                append(" (${vehicle.modelYear})")
                                            }
                                        },
                                        style = Typography.titleSmall,
                                        color = if (isActive) CarColors.Cyan else CarColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (isActive) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = CarColors.EmeraldContainer
                                ) {
                                    Text(
                                        text = "السيارة النشطة",
                                        style = Typography.labelSmall,
                                        color = CarColors.Emerald,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "المحرك: ${CarBidi.isolateLtr("${CarBidi.formatDecimal(vehicle.engineDisplacementLiters, 1)}L")}",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                            Text(
                                text = "البنزين: ${CarBidi.formatDecimal(vehicle.fuelPricePerLiter, 2)} ر.س",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                            Text(
                                text = "العدّاد: ${CarBidi.formatInt(vehicle.odometerKm.roundToInt())} كم",
                                style = Typography.labelSmall,
                                color = CarColors.Cyan
                            )
                            Text(
                                text = "حرارة الخطر: ${CarBidi.isolateLtr("${vehicle.coolantAlertThresholdC}°C")}",
                                style = Typography.labelSmall,
                                color = CarColors.Amber
                            )
                            Text(
                                text = "التانكي: ${CarBidi.isolateLtr("${CarBidi.formatDecimal(vehicle.tankCapacityLiters, 0)}L")}",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                            Text(
                                text = "الوزن: ${CarBidi.isolateLtr("${vehicle.vehicleWeightKg.roundToInt()} kg")}",
                                style = Typography.labelSmall,
                                color = CarColors.TextSecondary
                            )
                            val mac = vehicle.obdMacAddress
                            if (!mac.isNullOrBlank()) {
                                Text(
                                    text = "OBD: ${CarBidi.isolateLtr(mac)}",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextMuted
                                )
                            }
                            val vin = vehicle.vin
                            if (!vin.isNullOrBlank()) {
                                Text(
                                    text = "VIN: ${CarBidi.isolateLtr(vin)}",
                                    style = Typography.labelSmall,
                                    color = CarColors.Cyan
                                )
                            }
                        }

                        HorizontalDivider(color = CarColors.BorderSubtle.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isActive) {
                                OutlinedButton(
                                    onClick = { onAction(CarMindAction.SelectActiveVehicle(vehicle.id)) },
                                    modifier = Modifier.heightIn(min = 42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "تبديل لهذه السيارة",
                                        style = Typography.labelMedium,
                                        color = CarColors.Cyan,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                Text(
                                    text = "تستقبل الرحلات وتحديثات العدّاد تلقائياً",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextMuted,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = { editingVehicle = vehicle },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = CarMindIcons.Edit,
                                        contentDescription = "تعديل السيارة",
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (uiState.vehicles.size > 1) {
                                    IconButton(
                                        onClick = { onAction(CarMindAction.DeleteVehicleProfile(vehicle.id)) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = CarMindIcons.Delete,
                                            contentDescription = "حذف السيارة",
                                            tint = CarColors.Crimson,
                                            modifier = Modifier.size(18.dp)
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

    editingVehicle?.let { initial ->
        VehicleEditorDialog(
            initial = initial,
            connectedDeviceAddress = uiState.preferences.lastDeviceAddress,
            onDismiss = { editingVehicle = null },
            onSave = { savedProfile ->
                onAction(CarMindAction.SaveVehicleProfile(savedProfile))
                editingVehicle = null
            }
        )
    }
}

@Composable
private fun VehicleEditorDialog(
    initial: VehicleProfile,
    connectedDeviceAddress: String?,
    onDismiss: () -> Unit,
    onSave: (VehicleProfile) -> Unit
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var modelYear by remember(initial.id) { mutableStateOf(initial.modelYear) }
    var displacementText by remember(initial.id) {
        mutableStateOf(String.format(java.util.Locale.US, "%.1f", initial.engineDisplacementLiters))
    }
    var fuelPriceText by remember(initial.id) {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", initial.fuelPricePerLiter))
    }
    var coolantTempText by remember(initial.id) { mutableStateOf(initial.coolantAlertThresholdC.toString()) }
    var batteryVoltText by remember(initial.id) {
        mutableStateOf(String.format(java.util.Locale.US, "%.1f", initial.batteryLowAlertThresholdV))
    }
    var odometerText by remember(initial.id) {
        mutableStateOf(
            if (initial.odometerKm > 0.0) initial.odometerKm.roundToInt().toString() else ""
        )
    }
    var macAddress by remember(initial.id) { mutableStateOf(initial.obdMacAddress.orEmpty()) }
    var vinText by remember(initial.id) { mutableStateOf(initial.vin.orEmpty()) }
    var tankCapacityText by remember(initial.id) {
        mutableStateOf(String.format(java.util.Locale.US, "%.0f", initial.tankCapacityLiters))
    }
    var weightText by remember(initial.id) {
        mutableStateOf(initial.vehicleWeightKg.roundToInt().toString())
    }
    var setAsActive by remember(initial.id) { mutableStateOf(initial.isActive || initial.id == 0L) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CarColors.Cyan,
        unfocusedBorderColor = CarColors.Border,
        focusedTextColor = CarColors.TextPrimary,
        unfocusedTextColor = CarColors.TextPrimary,
        focusedLabelColor = CarColors.Cyan,
        unfocusedLabelColor = CarColors.TextSecondary
    )

    RtlDialogShell(
        titleArabic = if (initial.id == 0L) "إضافة سيارة جديدة" else "تعديل بيانات السيارة",
        onDismiss = onDismiss,
        maxWidthDp = 560,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val parsedDisp = displacementText.toFloatOrNull() ?: initial.engineDisplacementLiters
                        val parsedFuel = fuelPriceText.toFloatOrNull() ?: initial.fuelPricePerLiter
                        val parsedCoolant = coolantTempText.toIntOrNull() ?: initial.coolantAlertThresholdC
                        val parsedBatt = batteryVoltText.toFloatOrNull() ?: initial.batteryLowAlertThresholdV
                        val parsedOdo = odometerText.toDoubleOrNull() ?: 0.0
                        val parsedTank = tankCapacityText.toFloatOrNull() ?: initial.tankCapacityLiters
                        val parsedWeight = weightText.toFloatOrNull() ?: initial.vehicleWeightKg
                        onSave(
                            initial.copy(
                                name = name.trim().ifBlank { "سيارة جديدة" },
                                modelYear = modelYear.trim(),
                                engineDisplacementLiters = parsedDisp,
                                fuelPricePerLiter = parsedFuel,
                                coolantAlertThresholdC = parsedCoolant,
                                batteryLowAlertThresholdV = parsedBatt,
                                odometerKm = parsedOdo.coerceAtLeast(0.0),
                                obdMacAddress = macAddress.trim().ifBlank { null },
                                vin = vinText.trim().uppercase().ifBlank { null },
                                tankCapacityLiters = parsedTank.coerceIn(20f, 160f),
                                vehicleWeightKg = parsedWeight.coerceIn(600f, 4500f),
                                isActive = setAsActive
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
                    Text(
                        text = "حفظ السيارة",
                        style = Typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "إلغاء",
                        style = Typography.labelLarge,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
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
                value = name,
                onValueChange = { name = it },
                label = { Text("اسم السيارة (مثال: تويوتا كامري)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = modelYear,
                onValueChange = { modelYear = it },
                label = { Text("الموديل / السنة (اختياري، مثال: 2023)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = displacementText,
                    onValueChange = { displacementText = it },
                    label = { Text("سعة المحرك (L)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = fuelPriceText,
                    onValueChange = { fuelPriceText = it },
                    label = { Text("سعر البنزين (ر.س)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = coolantTempText,
                    onValueChange = { coolantTempText = it },
                    label = { Text("حرارة الخطر (°C)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = batteryVoltText,
                    onValueChange = { batteryVoltText = it },
                    label = { Text("بطارية الخطر (V)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = tankCapacityText,
                    onValueChange = { tankCapacityText = it },
                    label = { Text("سعة التانكي (لتر)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("وزن السيارة (كجم)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = odometerText,
                onValueChange = { odometerText = it },
                label = { Text("عدّاد المسافات الحالي (كم)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = macAddress,
                onValueChange = { macAddress = it },
                label = { Text("عنوان MAC لمحول OBD المرتبط (اختياري)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = vinText,
                onValueChange = { raw ->
                    vinText = raw.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(17)
                },
                label = { Text("رقم الهيكل VIN — للتعرّف التلقائي (17 حرفاً)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            if (!connectedDeviceAddress.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { macAddress = connectedDeviceAddress },
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "ربط بالمحول الأخير (${CarBidi.isolateLtr(connectedDeviceAddress)})",
                        style = Typography.labelMedium,
                        color = CarColors.Cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "جعلها السيارة النشطة فوراً",
                    style = Typography.bodyMedium,
                    color = CarColors.TextPrimary
                )
                Switch(
                    checked = setAsActive,
                    onCheckedChange = { setAsActive = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CarColors.OnAccent,
                        checkedTrackColor = CarColors.Cyan
                    )
                )
            }
        }
    }
}
