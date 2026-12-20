package com.hussain.carmind.ui.common

import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdError

/**
 * Translates domain [ObdError] and [ObdConnectionState] values into concise Arabic RTL messages,
 * keeping domain layer models free of UI strings.
 */
object ObdErrorArabicMapper {

    fun toArabicMessage(error: ObdError): String = when (error) {
        ObdError.BluetoothUnsupported ->
            "هذا الجهاز لا يدعم البلوتوث الكلاسيكي."
        ObdError.BluetoothDisabled ->
            "البلوتوث مغلق حالياً. يرجى تفعيل البلوتوث ثم إعادة المحاولة."
        ObdError.MissingPermission ->
            "صلاحيات البلوتوث مطلوبة للبحث والاتصال بمحول السيارة."
        ObdError.DeviceNotFound ->
            "تعذّر العثور على المحول المحدد. تأكد من تشغيل السيارة واقتراب المحول."
        ObdError.InvalidDeviceAddress ->
            "عنوان الجهاز غير صالح لبدء الاتصال."
        ObdError.NotConnected ->
            "لا يوجد اتصال نشط بمحول OBD2 حالياً."
        is ObdError.PairingRequired ->
            "تعذّر إتمام الإقران اليدوي من شاشة السيارة (يمكنك الاتصال المباشر بدون إقران أو تجربة الإقران من إعدادات الشاشة بالرمز 1234 أو 0000)."
        is ObdError.ConnectionFailed ->
            "تعذّر فتح قناة الاتصال مع المحول عبر المسارات المتاحة. تأكد من تشغيل السيارة واقتراب المحول، وعدم ارتباط جوال آخر بالقطعة بنفس اللحظة."
        is ObdError.InitializationFailed ->
            "فشل تهيئة المحول عند الأمر ${CarBidi.isolateLtr(error.failedCommand)}."
        is ObdError.CommandTimeout ->
            "انتهت مهلة استجابة كمبيوتر السيارة للأمر ${CarBidi.isolateLtr(error.command)}."
        is ObdError.SocketDisconnected ->
            "انقطع الاتصال اللاسلكي مع محول OBD2."
        is ObdError.Unknown ->
            "حدث خطأ غير متوقع أثناء الاتصال بالمحول."
    }

    fun technicalDetail(error: ObdError): String? = when (error) {
        is ObdError.PairingRequired -> error.causeMessage?.takeIf { it.isNotBlank() }
        is ObdError.ConnectionFailed -> error.causeMessage?.takeIf { it.isNotBlank() }
        is ObdError.InitializationFailed -> "${error.failedCommand}: ${error.response}".takeIf { error.response.isNotBlank() }
        is ObdError.CommandTimeout -> "Timeout @ ${error.command}"
        is ObdError.SocketDisconnected -> error.causeMessage?.takeIf { it.isNotBlank() }
        is ObdError.Unknown -> error.causeMessage?.takeIf { it.isNotBlank() }
        else -> null
    }

    fun connectionStateTitle(state: ObdConnectionState, isMockMode: Boolean): String = when (state) {
        ObdConnectionState.Disconnected ->
            if (isMockMode) "المحاكاة متوقفة" else "غير متصل"
        is ObdConnectionState.Connecting ->
            "جاري الاتصال بـ ${CarBidi.isolateLtr(state.deviceName)}"
        is ObdConnectionState.Initializing ->
            "جاري التهيئة (${CarBidi.isolateLtr(state.stepCommand)})"
        is ObdConnectionState.AdapterStandbyIgnitionOff ->
            "القطعة متصلة • السلف مطفأ (وضع السكون)"
        is ObdConnectionState.Connected ->
            if (isMockMode) "وضع المحاكاة نشط" else "متصل بالسيارة • المحرك نشط"
        is ObdConnectionState.Error ->
            "تعذّر الاتصال"
    }

    fun connectionStateSubtitle(state: ObdConnectionState): String = when (state) {
        ObdConnectionState.Disconnected ->
            "اختر محولاً أو فعّل وضع المحاكاة للاختبار"
        is ObdConnectionState.Connecting ->
            CarBidi.isolateLtr(state.deviceAddress)
        is ObdConnectionState.Initializing ->
            "تنفيذ تسلسل أوامر ${CarBidi.isolateLtr("ELM327 / vLinker")}"
        is ObdConnectionState.AdapterStandbyIgnitionOff ->
            buildString {
                append(CarBidi.isolateLtr(state.device.name))
                state.batteryVoltage?.let { v ->
                    append(" • ")
                    append(CarBidi.isolateLtr(String.format(java.util.Locale.US, "%.1fV", v)))
                }
                append(" • فحص هادئ كل 12 ثانية بدون إعادة اتصال")
            }
        is ObdConnectionState.Connected ->
            buildString {
                append(CarBidi.isolateLtr(state.device.name))
                if (state.protocolDescription.isNotBlank()) {
                    append(" • ")
                    append(CarBidi.isolateLtr(state.protocolDescription))
                }
            }
        is ObdConnectionState.Error ->
            toArabicMessage(state.error)
    }
}
