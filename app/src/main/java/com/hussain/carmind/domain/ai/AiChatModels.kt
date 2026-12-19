package com.hussain.carmind.domain.ai

/**
 * Message sender role stored in SQLite (`USER` or `MODEL`) and sent to Gemini API `contents`.
 */
enum class AiChatRole(val apiRole: String, val dbValue: String) {
    USER("user", "USER"),
    MODEL("model", "MODEL");

    companion object {
        fun fromDb(raw: String?): AiChatRole =
            if (raw.equals("MODEL", ignoreCase = true)) MODEL else USER
    }
}

/**
 * Persistent CarMind AI conversation thread scoped to a specific vehicle and optionally a report.
 */
data class AiChatSession(
    val id: Long = 0L,
    val vehicleId: Long,
    val title: String,
    val reportId: Long? = null,
    val contextSnapshotJson: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = createdAtMs,
    val lastMessagePreview: String = ""
)

/**
 * Single persisted turn in a CarMind AI conversation.
 */
data class AiChatMessage(
    val id: Long = 0L,
    val sessionId: Long,
    val role: AiChatRole,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Curated Arabic quick-question suggestions for general chat and report follow-ups.
 */
object AiQuickPrompts {
    val generalPrompts: List<String> = listOf(
        "ما تقييمك لحالة السيارة الآن؟",
        "هل الأرقام الحالية ضمن الطبيعي؟",
        "فسّر لي قراءات تصحيح الوقود",
        "نصائح لتقليل استهلاك البنزين"
    )

    val reportFollowUpPrompts: List<String> = listOf(
        "هل الوضع آمن للقيادة؟",
        "أرخص خطوات الفحص؟",
        "ما القطع المحتملة المتأثرة؟",
        "لخّص الحالة للميكانيكي"
    )
}
