package com.hussain.carmind.data.alerts

import com.hussain.carmind.domain.alerts.AlertComparisonOp
import com.hussain.carmind.domain.alerts.ConditionalAlertCondition
import com.hussain.carmind.domain.alerts.ConditionalAlertDefaults
import com.hussain.carmind.domain.alerts.ConditionalAlertDeliveryMode
import com.hussain.carmind.domain.alerts.ConditionalAlertRule
import org.json.JSONArray
import org.json.JSONObject

/**
 * Zero-dependency `org.json` serializer for [ConditionalAlertRule] lists.
 */
object ConditionalAlertJsonSerializer {

    fun toJson(rules: List<ConditionalAlertRule>): String {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(ruleToJson(rule))
        }
        return array.toString()
    }

    fun toJsonArray(rules: List<ConditionalAlertRule>): JSONArray {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(ruleToJson(rule))
        }
        return array
    }

    fun fromJson(raw: String?): List<ConditionalAlertRule>? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            fromJsonArray(JSONArray(raw))
        }.getOrNull()
    }

    fun fromJsonArray(array: JSONArray?): List<ConditionalAlertRule>? {
        if (array == null) return null
        val list = buildList {
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { obj ->
                    parseRule(obj)?.let(::add)
                }
            }
        }
        return list.ifEmpty { ConditionalAlertDefaults.builtInRules() }
    }

    private fun ruleToJson(rule: ConditionalAlertRule): JSONObject = JSONObject().apply {
        put("id", rule.id)
        put("nameArabic", rule.nameArabic)
        put("enabled", rule.enabled)
        put("isBuiltIn", rule.isBuiltIn)
        put("c1", conditionToJson(rule.condition1))
        put("c2", conditionToJson(rule.condition2))
        put("durationSeconds", rule.durationSeconds)
        put("cooldownSeconds", rule.cooldownSeconds)
        put("deliveryMode", rule.deliveryMode.name)
        put("suppressInSportMode", rule.suppressInSportMode)
    }

    private fun conditionToJson(cond: ConditionalAlertCondition): JSONObject = JSONObject().apply {
        put("sensorId", cond.sensorId)
        put("operator", cond.operator.name)
        put("threshold", cond.threshold.toDouble())
    }

    private fun parseRule(obj: JSONObject): ConditionalAlertRule? {
        val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: return null
        val nameArabic = obj.optString("nameArabic", "").ifBlank { "قاعدة تنبيه" }
        val c1Obj = obj.optJSONObject("c1") ?: return null
        val c2Obj = obj.optJSONObject("c2") ?: return null
        val c1 = parseCondition(c1Obj) ?: return null
        val c2 = parseCondition(c2Obj) ?: return null
        return ConditionalAlertRule(
            id = id,
            nameArabic = nameArabic,
            enabled = obj.optBoolean("enabled", true),
            isBuiltIn = obj.optBoolean("isBuiltIn", false),
            condition1 = c1,
            condition2 = c2,
            durationSeconds = obj.optInt("durationSeconds", 0).coerceIn(0, 600),
            cooldownSeconds = obj.optInt("cooldownSeconds", 30).coerceIn(5, 600),
            deliveryMode = ConditionalAlertDeliveryMode.fromStored(obj.optString("deliveryMode", "")),
            suppressInSportMode = obj.optBoolean("suppressInSportMode", false)
        )
    }

    private fun parseCondition(obj: JSONObject): ConditionalAlertCondition? {
        val sensorId = obj.optString("sensorId", "").takeIf { it.isNotBlank() } ?: return null
        val threshold = obj.optDouble("threshold", 0.0).toFloat().let { if (it.isFinite()) it else 0f }
        return ConditionalAlertCondition(
            sensorId = sensorId,
            operator = AlertComparisonOp.fromStored(obj.optString("operator", "")),
            threshold = threshold
        )
    }
}
