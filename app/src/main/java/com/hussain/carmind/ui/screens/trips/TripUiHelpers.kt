package com.hussain.carmind.ui.screens.trips

import androidx.compose.ui.graphics.Color
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.theme.CarColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal object TripUiHelpers {

    fun filterTripsByDays(
        trips: List<TripRecord>,
        daysBack: Int?,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TripRecord> {
        if (daysBack == null) return trips
        if (daysBack < 0) return trips.take(1)
        val cutoffMs = if (daysBack == 0) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        } else {
            nowMillis - (daysBack.toLong() * 24L * 60L * 60L * 1000L)
        }
        return trips.filter { it.startTimeMs >= cutoffMs }
    }

    fun filterTripsByCustomRange(
        trips: List<TripRecord>,
        customRange: Pair<Long, Long>?
    ): List<TripRecord> {
        if (customRange == null) return trips
        val (startMs, endMs) = customRange
        val low = minOf(startMs, endMs)
        val high = maxOf(startMs, endMs)
        return trips.filter { it.startTimeMs in low..high }
    }

    fun formatDateRangeLabel(customRange: Pair<Long, Long>?): String {
        if (customRange == null) return "مخصص"
        val low = minOf(customRange.first, customRange.second)
        val high = maxOf(customRange.first, customRange.second)
        val fmt = SimpleDateFormat("MM/dd", Locale.US)
        val start = fmt.format(Date(low))
        if (isSameLocalDay(low, high)) {
            return CarBidi.isolateLtr(start)
        }
        val end = fmt.format(Date(high))
        return CarBidi.isolateLtr("$start – $end")
    }

    private fun isSameLocalDay(firstMs: Long, secondMs: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = firstMs }
        val c2 = Calendar.getInstance().apply { timeInMillis = secondMs }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    fun formatDurationArabic(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return when {
            hours > 0 -> "${CarBidi.formatInt(hours)} س ${CarBidi.formatInt(mins)} د"
            mins > 0 -> "${CarBidi.formatInt(mins)} د"
            else -> "${CarBidi.formatInt(secs)} ث"
        }
    }

    fun formatFullDurationArabic(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return when {
            hours > 0 -> "${CarBidi.formatInt(hours)} س ${CarBidi.formatInt(mins)} د ${CarBidi.formatInt(secs)} ث"
            mins > 0 -> "${CarBidi.formatInt(mins)} د ${CarBidi.formatInt(secs)} ث"
            else -> "${CarBidi.formatInt(secs)} ث"
        }
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "--"
        val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
        return CarBidi.isolateLtr(fmt.format(Date(millis)))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "--"
        val fmt = SimpleDateFormat("MM/dd", Locale.US)
        return CarBidi.isolateLtr(fmt.format(Date(millis)))
    }

    fun formatCountdownMmSs(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return CarBidi.isolateLtr(String.format(Locale.US, "%02d:%02d", mins, secs))
    }

    fun healthVisuals(status: TripHealthStatus): Triple<String, Color, Color> = when (status) {
        TripHealthStatus.HEALTHY -> Triple("سليم", CarColors.Emerald, CarColors.EmeraldContainer)
        TripHealthStatus.WATCH -> Triple("متابعة", CarColors.Amber, CarColors.AmberContainer)
        TripHealthStatus.WARNING -> Triple("تنبيه", CarColors.Crimson, CarColors.CrimsonContainer)
    }

    fun scoreColor(score: Int): Color = when {
        score >= 80 -> CarColors.Emerald
        score >= 60 -> CarColors.Amber
        else -> CarColors.Crimson
    }
}
