package com.hussain.carmind.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.diagnostics.GuidedTestResultRecord
import com.hussain.carmind.domain.diagnostics.SmartDriftReport
import com.hussain.carmind.domain.maintenance.MaintenanceLog
import com.hussain.carmind.domain.maintenance.MaintenanceReminder
import com.hussain.carmind.domain.maintenance.MonthlyCostSummary
import com.hussain.carmind.domain.obd.DtcRecord
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.vehicle.VehicleProfile
import com.hussain.carmind.ui.state.CarMindUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Generates an executive Arabic RTL HTML Vehicle Health Passport ("جواز صحة السيارة")
 * and launches Android's native [WebView] + [PrintManager] Save-as-PDF / Print sheet with
 * zero third-party libraries.
 */
object CarHealthPassportExporter {

    fun exportPdf(
        context: Context,
        vehicle: VehicleProfile,
        trips: List<TripRecord>,
        dtcs: List<DtcRecord>,
        guidedResults: List<GuidedTestResultRecord>,
        maintenanceLogs: List<MaintenanceLog>,
        maintenanceReminders: List<MaintenanceReminder>,
        smartDrift: SmartDriftReport,
        monthlyCost: MonthlyCostSummary,
        latestAiReport: AiReportRecord?
    ): Result<Unit> = runCatching {
        val activity = context.findActivity()
            ?: error("تعذّر فتح نافذة الطباعة من السياق الحالي.")
        val html = buildPassportHtml(
            vehicle = vehicle,
            trips = trips,
            dtcs = dtcs,
            guidedResults = guidedResults,
            maintenanceLogs = maintenanceLogs,
            maintenanceReminders = maintenanceReminders,
            smartDrift = smartDrift,
            monthlyCost = monthlyCost,
            latestAiReport = latestAiReport,
            includeBrowserPrintToolbar = false
        )

        val lifecycleOwner = activity as? LifecycleOwner
        var retainedWebView: WebView? = null
        var observer: LifecycleEventObserver? = null

        fun cleanupWebView(destroyNow: Boolean) {
            observer?.let { obs ->
                lifecycleOwner?.lifecycle?.removeObserver(obs)
                observer = null
            }
            val wv = retainedWebView
            retainedWebView = null
            if (wv != null && destroyNow) {
                runCatching {
                    wv.stopLoading()
                    wv.destroy()
                }
            }
        }

        val webView = WebView(activity).apply {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.defaultTextEncodingName = "UTF-8"
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    val finishedView = view ?: run {
                        cleanupWebView(destroyNow = true)
                        return
                    }
                    val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (printManager != null && !activity.isFinishing && !activity.isDestroyed) {
                        val safeName = vehicle.name.replace(Regex("[^\\w\\u0600-\\u06FF-]+"), "_").take(24)
                        val jobName = "CarMind_Health_Passport_$safeName"
                        val adapter = finishedView.createPrintDocumentAdapter(jobName)
                        val attrs = PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                            .build()
                        printManager.print(jobName, adapter, attrs)
                        cleanupWebView(destroyNow = false)
                    } else {
                        cleanupWebView(destroyNow = true)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        cleanupWebView(destroyNow = true)
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    cleanupWebView(destroyNow = true)
                    return true
                }
            }
        }
        retainedWebView = webView
        if (lifecycleOwner != null) {
            val obs = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_DESTROY) {
                    cleanupWebView(destroyNow = true)
                }
            }
            observer = obs
            lifecycleOwner.lifecycle.addObserver(obs)
        }
        webView.loadDataWithBaseURL(null, html, "text/html; charset=UTF-8", "UTF-8", null)
    }

    fun buildPassportHtml(
        uiState: CarMindUiState,
        includeBrowserPrintToolbar: Boolean = false
    ): String {
        val activeVehicle = uiState.activeVehicle
        val dtcs = uiState.dtcState.lastScanResult?.let { it.confirmed + it.pending }.orEmpty()
        val vehicleTrips = uiState.tripsState.trips.filter { it.vehicleId == activeVehicle.id }
        val latestReport = uiState.aiState.reports.firstOrNull { it.vehicleId == activeVehicle.id }
            ?: uiState.aiState.reports.firstOrNull()
        return buildPassportHtml(
            vehicle = activeVehicle,
            trips = vehicleTrips,
            dtcs = dtcs,
            guidedResults = uiState.batch3.guidedLab.resultsHistory,
            maintenanceLogs = uiState.maintenanceState.logs,
            maintenanceReminders = uiState.maintenanceState.reminders,
            smartDrift = uiState.batch3.smartDriftReport,
            monthlyCost = uiState.batch3.monthlyCostSummary,
            latestAiReport = latestReport,
            includeBrowserPrintToolbar = includeBrowserPrintToolbar
        )
    }

    fun buildPassportHtml(
        vehicle: VehicleProfile,
        trips: List<TripRecord>,
        dtcs: List<DtcRecord>,
        guidedResults: List<GuidedTestResultRecord>,
        maintenanceLogs: List<MaintenanceLog>,
        maintenanceReminders: List<MaintenanceReminder>,
        smartDrift: SmartDriftReport,
        monthlyCost: MonthlyCostSummary,
        latestAiReport: AiReportRecord?,
        includeBrowserPrintToolbar: Boolean = false
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val generatedAt = dateFmt.format(Date())

        val recentTrips = trips.sortedByDescending { it.startTimeMs }.take(10)
        val avgEcon = recentTrips.map { it.avgFuelEconomyKmPerL }.filter { it in 2f..35f }.average().takeIf { !it.isNaN() }
        val avgCoolant = recentTrips.map { it.avgCoolantC }.filter { it > 35f }.average().takeIf { !it.isNaN() }
        val avgLtft = recentTrips.map { it.avgLtft }.average().takeIf { !it.isNaN() }

        val dtcSection = if (dtcs.isEmpty()) {
            """<div class="badge-ok">✓ السجل خالٍ من أكواد الأعطال النشطة أو المسجلة وقت التصدير</div>"""
        } else {
            val rows = dtcs.take(15).joinToString("") { dtc ->
                """
                <tr>
                    <td class="ltr"><strong>${esc(dtc.code)}</strong></td>
                    <td>${esc(dtc.status.titleArabic)}</td>
                    <td>${esc(dtc.info.titleArabic)}</td>
                </tr>
                """.trimIndent()
            }
            """
            <table>
                <thead><tr><th>الكود</th><th>الحالة</th><th>التفصيل التشخيصي</th></tr></thead>
                <tbody>$rows</tbody>
            </table>
            """.trimIndent()
        }

        val driftSection = when {
            !smartDrift.hasEnoughData ->
                """<p class="muted">البصمة الذكية ما زالت في طور المعايرة (${trips.size} رحلات مسجلة).</p>"""
            smartDrift.alerts.isEmpty() ->
                """<div class="badge-ok">✓ مؤشرات المحرك متطابقة مع البصمة التاريخية لسيارتك (${smartDrift.baselineCount} رحلة سابقة مقارنة بآخر ${smartDrift.recentCount} رحلات).</div>"""
            else -> smartDrift.alerts.joinToString("") { alert ->
                """<div class="alert-box"><strong>${esc(alert.metricTitleArabic)}:</strong> ${esc(alert.messageArabic)}</div>"""
            }
        }

        val guidedRows = if (guidedResults.isEmpty()) {
            """<p class="muted">لم يتم تنفيذ فحوصات موجهة مسجلة لهذه السيارة حتى الآن.</p>"""
        } else {
            val latestByType = guidedResults.distinctBy { it.testType }
            val trs = latestByType.joinToString("") { r ->
                val cls = when (r.status.dbKey) {
                    "PASS" -> "pill-pass"
                    "FAIL" -> "pill-fail"
                    else -> "pill-watch"
                }
                """
                <tr>
                    <td>${esc(r.testType.titleArabic)}</td>
                    <td><span class="$cls">${esc(r.status.badgeEmoji)} ${esc(r.status.labelArabic)}</span></td>
                    <td class="ltr">${dayFmt.format(Date(r.timestampMs))}</td>
                    <td>${esc(r.summaryArabic)}</td>
                </tr>
                """.trimIndent()
            }
            """
            <table>
                <thead><tr><th>الفحص الموجه</th><th>النتيجة</th><th>التاريخ</th><th>الملخص</th></tr></thead>
                <tbody>$trs</tbody>
            </table>
            """.trimIndent()
        }

        val maintRows = if (maintenanceLogs.isEmpty()) {
            """<p class="muted">لا توجد سجلات صيانة مسجلة بعد.</p>"""
        } else {
            val trs = maintenanceLogs.sortedByDescending { it.serviceDateMs }.take(8).joinToString("") { log ->
                """
                <tr>
                    <td>${esc(log.title)}</td>
                    <td class="ltr">${dayFmt.format(Date(log.serviceDateMs))}</td>
                    <td class="ltr">${fmtInt(log.odometerKm.roundToInt())} km</td>
                    <td class="ltr">${fmtDec(log.costSar, 0)} SAR</td>
                </tr>
                """.trimIndent()
            }
            """
            <table>
                <thead><tr><th>الصيانة المنفذة</th><th>التاريخ</th><th>العداد</th><th>التكلفة</th></tr></thead>
                <tbody>$trs</tbody>
            </table>
            """.trimIndent()
        }

        val reminderItems = maintenanceReminders.take(6).joinToString("") { rem ->
            val interval = rem.intervalKm
            if (interval != null && interval > 0) {
                val targetOdo = rem.lastServiceOdometerKm + interval
                val remainKm = (targetOdo - vehicle.odometerKm).roundToInt()
                """<li><strong>${esc(rem.title)}:</strong> المتبقي نحو ${fmtInt(remainKm)} كم (دورية كل ${fmtInt(interval)} كم)</li>"""
            } else {
                """<li><strong>${esc(rem.title)}:</strong> تذكير زمني متكرر</li>"""
            }
        }.ifBlank { """<li class="muted">لا توجد تذكيرات مجدولة حالياً.</li>""" }

        val aiHtml = if (latestAiReport == null) {
            """<p class="muted">لا يوجد تقرير محفوظ من مستشار CarMind AI حتى الآن.</p>"""
        } else {
            """
            <div class="ai-box">
                <div class="meta-line"><strong>${esc(latestAiReport.title)}</strong> — <span class="ltr">${dateFmt.format(Date(latestAiReport.createdAtMs))}</span></div>
                <pre class="ai-text">${esc(latestAiReport.reportText.take(1800))}</pre>
            </div>
            """.trimIndent()
        }

        val toolbarBlock = if (includeBrowserPrintToolbar) {
            """
            <div class="print-toolbar">
                <button type="button" class="print-btn" onclick="window.print()">حفظ كـ PDF / طباعة 🖨️</button>
                <a class="back-btn" href="/">العودة لصفحة النقل</a>
            </div>
            """.trimIndent()
        } else {
            ""
        }

        return """
            <!DOCTYPE html>
            <html dir="rtl" lang="ar">
            <head>
                <meta charset="UTF-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                <style>
                    @page { size: A4; margin: 14mm; }
                    @media print { .print-toolbar { display: none !important; } body { padding: 0 !important; } }
                    .print-toolbar { position: sticky; top: 0; z-index: 10; background: #0f172a; color: #f8fafc; padding: 10px 14px; display: flex; flex-wrap: wrap; gap: 10px; align-items: center; justify-content: space-between; border-bottom: 2px solid #0284c7; margin: -12px -12px 14px -12px; }
                    .print-btn { background: #10b981; color: #052e16; border: none; border-radius: 8px; padding: 10px 18px; font-size: 14px; font-weight: 800; cursor: pointer; }
                    .back-btn { background: #1e293b; color: #e2e8f0; border: 1px solid #475569; border-radius: 8px; padding: 9px 14px; font-size: 13px; text-decoration: none; font-weight: 700; }
                    body { font-family: sans-serif; color: #111827; background: #ffffff; margin: 0; padding: ${if (includeBrowserPrintToolbar) "12px" else "0"}; font-size: 12px; line-height: 1.55; direction: rtl; }
                    .ltr { direction: ltr; unicode-bidi: isolate; display: inline-block; }
                    .header { border-bottom: 3px solid #0284c7; padding-bottom: 10px; margin-bottom: 14px; display: flex; justify-content: space-between; align-items: flex-end; }
                    .brand { font-size: 20px; font-weight: 800; color: #0369a1; }
                    .sub { font-size: 11px; color: #4b5563; }
                    .section { margin-bottom: 14px; page-break-inside: avoid; }
                    h2 { font-size: 14px; color: #0f172a; border-right: 4px solid #0284c7; padding-right: 8px; margin: 0 0 8px 0; }
                    .grid { display: table; width: 100%; border-collapse: collapse; margin-bottom: 6px; }
                    .grid-row { display: table-row; }
                    .grid-cell { display: table-cell; border: 1px solid #cbd5e1; padding: 6px 8px; width: 25%; background: #f8fafc; }
                    .k { font-size: 10px; color: #64748b; display: block; }
                    .v { font-size: 12px; font-weight: 700; color: #0f172a; }
                    table { width: 100%; border-collapse: collapse; margin-top: 4px; }
                    th, td { border: 1px solid #cbd5e1; padding: 6px 8px; text-align: right; vertical-align: top; }
                    th { background: #f1f5f9; font-weight: 700; font-size: 11px; color: #334155; }
                    .badge-ok { background: #ecfdf5; border: 1px solid #10b981; color: #065f46; padding: 7px 10px; border-radius: 6px; font-weight: 600; }
                    .alert-box { background: #fffbeb; border: 1px solid #f59e0b; color: #92400e; padding: 6px 10px; border-radius: 6px; margin-bottom: 6px; }
                    .pill-pass { color: #047857; font-weight: 700; }
                    .pill-watch { color: #b45309; font-weight: 700; }
                    .pill-fail { color: #b91c1c; font-weight: 700; }
                    .ai-box { border: 1px solid #cbd5e1; background: #f8fafc; padding: 10px; border-radius: 6px; }
                    .ai-text { white-space: pre-wrap; font-family: sans-serif; font-size: 11px; margin: 6px 0 0 0; line-height: 1.5; }
                    .muted { color: #64748b; font-size: 11px; }
                    ul { margin: 4px 0; padding-right: 18px; }
                    .footer { border-top: 1px solid #e2e8f0; padding-top: 6px; margin-top: 14px; font-size: 10px; color: #64748b; text-align: center; }
                </style>
            </head>
            <body>
                $toolbarBlock
                <div class="header">
                    <div>
                        <div class="brand">CarMind — جواز صحة السيارة</div>
                        <div class="sub">تقرير فني ومالي موثق من بيانات OBD-II وسجلات الصيانة</div>
                    </div>
                    <div class="sub">تاريخ الإصدار: <span class="ltr">$generatedAt</span></div>
                </div>

                <div class="section">
                    <h2>بطاقة المركبة التعريفية</h2>
                    <div class="grid">
                        <div class="grid-row">
                            <div class="grid-cell"><span class="k">السيارة</span><span class="v">${esc(vehicle.name)} ${esc(vehicle.modelYear)}</span></div>
                            <div class="grid-cell"><span class="k">سعة المحرك</span><span class="v ltr">${fmtDec(vehicle.engineDisplacementLiters, 1)} L</span></div>
                            <div class="grid-cell"><span class="k">عدّاد المسافات</span><span class="v ltr">${fmtInt(vehicle.odometerKm.roundToInt())} km</span></div>
                            <div class="grid-cell"><span class="k">رقم الهيكل VIN</span><span class="v ltr">${esc(vehicle.vin ?: "غير مسجل")}</span></div>
                        </div>
                        <div class="grid-row">
                            <div class="grid-cell"><span class="k">الرحلات المسجلة</span><span class="v ltr">${trips.size}</span></div>
                            <div class="grid-cell"><span class="k">متوسط استهلاك البنزين</span><span class="v ltr">${avgEcon?.let { "${fmtDec(it.toFloat(), 1)} km/L" } ?: "—"}</span></div>
                            <div class="grid-cell"><span class="k">متوسط حرارة التبريد</span><span class="v ltr">${avgCoolant?.let { "${it.roundToInt()} °C" } ?: "—"}</span></div>
                            <div class="grid-cell"><span class="k">متوسط تصحيح الوقود LTFT</span><span class="v ltr">${avgLtft?.let { "${fmtSigned(it.toFloat())}%" } ?: "—"}</span></div>
                        </div>
                    </div>
                </div>

                <div class="section">
                    <h2>الفحص الإلكتروني وأكواد الأعطال (DTC)</h2>
                    $dtcSection
                </div>

                <div class="section">
                    <h2>البصمة الذكية المتأقلمة (Smart Drift)</h2>
                    $driftSection
                </div>

                <div class="section">
                    <h2>نتائج الفحوصات الموجهة الـ 5 (Guided Lab)</h2>
                    $guidedRows
                </div>

                <div class="section">
                    <h2>ملخص التشغيل وتكلفة الكيلومتر (${esc(monthlyCost.currentMonthLabelArabic)})</h2>
                    <div class="grid">
                        <div class="grid-row">
                            <div class="grid-cell"><span class="k">المسافة الشهرية</span><span class="v ltr">${fmtDec(monthlyCost.currentDistanceKm, 1)} km</span></div>
                            <div class="grid-cell"><span class="k">وقود الشهر</span><span class="v ltr">${fmtDec(monthlyCost.currentFuelCostSar, 1)} SAR</span></div>
                            <div class="grid-cell"><span class="k">صيانة الشهر</span><span class="v ltr">${fmtDec(monthlyCost.currentMaintenanceCostSar, 1)} SAR</span></div>
                            <div class="grid-cell"><span class="k">تكلفة الكيلومتر الحقيقية</span><span class="v ltr">${fmtDec(monthlyCost.currentCostPerKmSar, 2)} SAR/km</span></div>
                        </div>
                    </div>
                </div>

                <div class="section">
                    <h2>أحدث سجل الصيانات والتنبيهات القادمة</h2>
                    $maintRows
                    <ul>$reminderItems</ul>
                </div>

                <div class="section">
                    <h2>أحدث تقرير لمستشار CarMind AI</h2>
                    $aiHtml
                </div>

                <div class="footer">تم إنشاء هذا التقرير عبر تطبيق CarMind للتشخيص الذكي</div>
            </body>
            </html>
        """.trimIndent()
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun esc(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    private fun fmtDec(v: Float, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", v)

    private fun fmtInt(v: Int): String = String.format(Locale.US, "%,d", v)

    private fun fmtSigned(v: Float): String {
        val sign = if (v >= 0f) "+" else "-"
        return String.format(Locale.US, "%s%.1f", sign, kotlin.math.abs(v))
    }
}
