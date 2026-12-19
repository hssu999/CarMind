package com.hussain.carmind.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Material 3 [DatePickerDialog] + [DateRangePicker] customized in CarMind's high-contrast
 * dark automotive theme. Converts selected UTC calendar dates cleanly into local day bounds
 * `[startOfDayMs, endOfDayMs]`, ensuring single-day selections cover `[00:00:00.000, 23:59:59.999]`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CarDateRangePickerDialog(
    initialStartMs: Long?,
    initialEndMs: Long?,
    onDismiss: () -> Unit,
    onConfirmRange: (startLocalMs: Long, endLocalMs: Long) -> Unit
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartMs?.let(::localToUtcPickerMillis),
        initialSelectedEndDateMillis = initialEndMs?.let(::localToUtcPickerMillis)
    )

    val pickerColors = DatePickerDefaults.colors(
        containerColor = CarColors.Surface,
        titleContentColor = CarColors.Cyan,
        headlineContentColor = CarColors.TextPrimary,
        weekdayContentColor = CarColors.TextSecondary,
        subheadContentColor = CarColors.TextSecondary,
        navigationContentColor = CarColors.TextPrimary,
        yearContentColor = CarColors.TextPrimary,
        currentYearContentColor = CarColors.Cyan,
        selectedYearContentColor = CarColors.OnAccent,
        selectedYearContainerColor = CarColors.Cyan,
        dayContentColor = CarColors.TextPrimary,
        disabledDayContentColor = CarColors.TextSecondary.copy(alpha = 0.45f),
        selectedDayContentColor = CarColors.OnAccent,
        selectedDayContainerColor = CarColors.Cyan,
        todayContentColor = CarColors.Emerald,
        todayDateBorderColor = CarColors.Emerald,
        dayInSelectionRangeContentColor = CarColors.Cyan,
        dayInSelectionRangeContainerColor = CarColors.CyanContainer
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            shape = RoundedCornerShape(22.dp),
            colors = pickerColors,
            confirmButton = {
                val startUtc = state.selectedStartDateMillis
                val endUtc = state.selectedEndDateMillis ?: startUtc
                Button(
                    onClick = {
                        if (startUtc != null && endUtc != null) {
                            val minUtc = minOf(startUtc, endUtc)
                            val maxUtc = maxOf(startUtc, endUtc)
                            val startLocal = utcPickerToLocalStartOfDay(minUtc)
                            val endLocal = utcPickerToLocalEndOfDay(maxUtc)
                            onConfirmRange(startLocal, endLocal)
                        }
                    },
                    enabled = startUtc != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("تطبيق النطاق", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "إلغاء",
                        style = Typography.labelLarge,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "اختر تاريخ البداية ثم تاريخ النهاية",
                        style = Typography.labelMedium,
                        color = CarColors.TextSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val todayLocal = System.currentTimeMillis()
                        val monthStartLocal = Calendar.getInstance().apply {
                            timeInMillis = todayLocal
                            set(Calendar.DAY_OF_MONTH, 1)
                        }.timeInMillis

                        QuickRangeChip(label = "اليوم") {
                            val utc = localToUtcPickerMillis(todayLocal)
                            state.setSelection(utc, utc)
                            state.displayedMonthMillis = utc
                        }
                        QuickRangeChip(label = "آخر 7 أيام") {
                            val startLocal = todayLocal - 6L * 24L * 60L * 60L * 1000L
                            val startUtc = localToUtcPickerMillis(startLocal)
                            val endUtc = localToUtcPickerMillis(todayLocal)
                            state.setSelection(startUtc, endUtc)
                            state.displayedMonthMillis = endUtc
                        }
                        QuickRangeChip(label = "آخر 30 يوماً") {
                            val startLocal = todayLocal - 29L * 24L * 60L * 60L * 1000L
                            val startUtc = localToUtcPickerMillis(startLocal)
                            val endUtc = localToUtcPickerMillis(todayLocal)
                            state.setSelection(startUtc, endUtc)
                            state.displayedMonthMillis = endUtc
                        }
                        QuickRangeChip(label = "هذا الشهر") {
                            val startUtc = localToUtcPickerMillis(monthStartLocal)
                            val endUtc = localToUtcPickerMillis(todayLocal)
                            state.setSelection(startUtc, endUtc)
                            state.displayedMonthMillis = endUtc
                        }
                    }
                }

                DateRangePicker(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    colors = pickerColors,
                    showModeToggle = false,
                    title = null,
                    headline = {
                        val s = state.selectedStartDateMillis?.let(::formatUtcDate) ?: "—"
                        val e = (state.selectedEndDateMillis ?: state.selectedStartDateMillis)?.let(::formatUtcDate) ?: "—"
                        Text(
                            text = "من: ${CarBidi.isolateLtr(s)}  •  إلى: ${CarBidi.isolateLtr(e)}",
                            style = Typography.labelLarge,
                            color = CarColors.Cyan,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickRangeChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = CarColors.SurfaceElevated,
        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.4f))
    ) {
        Text(
            text = label,
            style = Typography.labelSmall,
            color = CarColors.Cyan,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun formatUtcDate(utcMs: Long): String {
    val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(utcMs))
}

private fun utcPickerToLocalStartOfDay(utcMs: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMs
    }
    val localCal = Calendar.getInstance().apply {
        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return localCal.timeInMillis
}

private fun utcPickerToLocalEndOfDay(utcMs: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMs
    }
    val localCal = Calendar.getInstance().apply {
        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return localCal.timeInMillis
}

private fun localToUtcPickerMillis(localMs: Long): Long {
    val localCal = Calendar.getInstance().apply {
        timeInMillis = localMs
    }
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(Calendar.YEAR, localCal.get(Calendar.YEAR))
        set(Calendar.MONTH, localCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
    }
    return utcCal.timeInMillis
}
