package com.hussain.carmind.domain.obd

/**
 * SAE J2012 primary system prefix for OBD-II Diagnostic Trouble Codes.
 */
enum class DtcCategory(
    val prefixChar: Char,
    val titleArabic: String,
    val shortTitleArabic: String
) {
    POWERTRAIN('P', "المحرك وناقل الحركة (Powertrain)", "المحرك والقير"),
    CHASSIS('C', "الهيكل والتعليق والفرامل (Chassis)", "الشاصيه والفرامل"),
    BODY('B', "المقصورة والهيكل الكهربائي (Body)", "الهيكل والمقصورة"),
    NETWORK('U', "شبكة الاتصال بين الحواسيب (Network)", "الشبكة والاتصال")
}

/**
 * Storage status of a DTC read from OBD-II Modes 03, 07, and 0A.
 */
enum class DtcStatus(
    val titleArabic: String,
    val shortArabic: String,
    val modeLabel: String
) {
    CONFIRMED("أعطال مؤكدة (Mode 03)", "مؤكد", "Mode 03"),
    PENDING("أعطال مؤقتة قيد التأكيد (Mode 07)", "مؤقت", "Mode 07"),
    PERMANENT("أعطال دائمة / أرشيف (Mode 0A)", "دائم", "Mode 0A")
}

enum class DtcSeverity(val titleArabic: String) {
    LOW("منخفض"),
    MEDIUM("متوسط"),
    HIGH("عالٍ"),
    CRITICAL("حرج")
}

/**
 * Rich Arabic + English diagnostic information for an OBD-II trouble code.
 */
data class DtcInfo(
    val code: String,
    val titleArabic: String,
    val titleEnglish: String,
    val descriptionArabic: String,
    val possibleCausesArabic: List<String>,
    val severity: DtcSeverity,
    val category: DtcCategory,
    val subsystemArabic: String,
    val isKnownInDictionary: Boolean = true
)

/**
 * A single trouble code discovered in a specific OBD-II storage mode.
 */
data class DtcRecord(
    val code: String,
    val status: DtcStatus,
    val info: DtcInfo
)

/**
 * Freeze Frame snapshot (OBD-II Mode 02) captured by the ECU at the moment a fault occurred.
 */
data class FreezeFrameSnapshot(
    val causingDtcCode: String? = null,
    val engineLoadPercent: Float? = null,
    val coolantTempC: Int? = null,
    val stftPercent: Float? = null,
    val ltftPercent: Float? = null,
    val rpm: Int? = null,
    val speedKmh: Int? = null,
    val mafGramsPerSec: Float? = null,
    val throttlePositionPercent: Float? = null,
    val capturedAtMillis: Long = System.currentTimeMillis()
) {
    val hasAnyData: Boolean
        get() = causingDtcCode != null ||
            engineLoadPercent != null ||
            coolantTempC != null ||
            stftPercent != null ||
            ltftPercent != null ||
            rpm != null ||
            speedKmh != null ||
            mafGramsPerSec != null ||
            throttlePositionPercent != null
}

/**
 * Aggregated result of a full DTC + Freeze Frame diagnostic scan.
 */
data class DtcScanResult(
    val confirmed: List<DtcRecord> = emptyList(),
    val pending: List<DtcRecord> = emptyList(),
    val permanent: List<DtcRecord> = emptyList(),
    val freezeFrame: FreezeFrameSnapshot? = null,
    val scannedAtMillis: Long = System.currentTimeMillis()
) {
    val activeFaultCount: Int
        get() = confirmed.size + pending.size

    val totalFaultCount: Int
        get() = confirmed.size + pending.size + permanent.size

    val primaryFaultCode: String?
        get() = confirmed.firstOrNull()?.code ?: pending.firstOrNull()?.code
}

/**
 * Status of the silent automatic DTC check performed right after OBD-II connection stabilizes.
 */
sealed interface SilentDtcBadgeState {
    data object Idle : SilentDtcBadgeState
    data object Scanning : SilentDtcBadgeState
    data class Clean(val checkedAtMillis: Long) : SilentDtcBadgeState
    data class FaultsFound(
        val confirmedCount: Int,
        val pendingCount: Int,
        val permanentCount: Int,
        val primaryCode: String?
    ) : SilentDtcBadgeState {
        val totalActive: Int get() = confirmedCount + pendingCount
    }
}
