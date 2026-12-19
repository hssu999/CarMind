package com.hussain.carmind.domain.maintenance

import com.hussain.carmind.domain.trip.TripRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Monthly fuel + maintenance true operating cost summary with month-over-month cost-per-km delta.
 */
data class MonthlyCostSummary(
    val currentMonthLabelArabic: String,
    val previousMonthLabelArabic: String,
    val currentDistanceKm: Float,
    val currentFuelCostSar: Float,
    val currentMaintenanceCostSar: Float,
    val totalCurrentCostSar: Float,
    val currentCostPerKmSar: Float,
    val previousCostPerKmSar: Float,
    val costPerKmChangePercent: Float?,
    val hasPreviousMonthComparison: Boolean
)

/**
 * Aggregates trips fuel costs and maintenance logs by local calendar month to compute true SAR/km.
 */
object MonthlyCostAnalyzer {

    fun calculate(
        trips: List<TripRecord>,
        logs: List<MaintenanceLog>,
        nowMs: Long = System.currentTimeMillis()
    ): MonthlyCostSummary {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val curYear = cal.get(Calendar.YEAR)
        val curMonth = cal.get(Calendar.MONTH)
        val curStart = monthStartMillis(curYear, curMonth)
        val nextStart = nextMonthStartMillis(curYear, curMonth)

        val prevCal = Calendar.getInstance().apply {
            timeInMillis = curStart
            add(Calendar.MONTH, -1)
        }
        val prevStart = monthStartMillis(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH))

        val curTrips = trips.filter { it.startTimeMs in curStart until nextStart }
        val prevTrips = trips.filter { it.startTimeMs in prevStart until curStart }

        val curLogs = logs.filter { it.serviceDateMs in curStart until nextStart }
        val prevLogs = logs.filter { it.serviceDateMs in prevStart until curStart }

        val curDist = curTrips.sumOf { it.distanceKm.toDouble() }.toFloat()
        val curFuel = curTrips.sumOf { it.fuelCostSar.toDouble() }.toFloat()
        val curMaint = curLogs.sumOf { it.costSar.toDouble() }.toFloat()
        val curTotal = curFuel + curMaint

        val prevDist = prevTrips.sumOf { it.distanceKm.toDouble() }.toFloat()
        val prevFuel = prevTrips.sumOf { it.fuelCostSar.toDouble() }.toFloat()
        val prevMaint = prevLogs.sumOf { it.costSar.toDouble() }.toFloat()
        val prevTotal = prevFuel + prevMaint

        val curPerKm = if (curDist >= 1f) curTotal / curDist else 0f
        val prevPerKm = if (prevDist >= 1f) prevTotal / prevDist else 0f

        val hasPrev = prevDist >= 5f && curDist >= 5f && prevPerKm > 0.001f
        val changePct = if (hasPrev) ((curPerKm - prevPerKm) / prevPerKm) * 100f else null

        val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("ar"))
        return MonthlyCostSummary(
            currentMonthLabelArabic = monthFmt.format(Date(curStart)),
            previousMonthLabelArabic = monthFmt.format(Date(prevStart)),
            currentDistanceKm = curDist,
            currentFuelCostSar = curFuel,
            currentMaintenanceCostSar = curMaint,
            totalCurrentCostSar = curTotal,
            currentCostPerKmSar = curPerKm,
            previousCostPerKmSar = prevPerKm,
            costPerKmChangePercent = changePct,
            hasPreviousMonthComparison = hasPrev
        )
    }

    private fun monthStartMillis(year: Int, month: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun nextMonthStartMillis(year: Int, month: Int): Long =
        Calendar.getInstance().apply {
            timeInMillis = monthStartMillis(year, month)
            add(Calendar.MONTH, 1)
        }.timeInMillis
}
