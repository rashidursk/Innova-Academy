package com.mrvisiontech.innovaacademy

import org.json.JSONObject

internal fun studentRecordMatches(record: JSONObject, query: String, fields: List<String>): Boolean {
    val terms = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return terms.all { term -> fields.any { field -> record.optString(field, "").contains(term, ignoreCase = true) } }
}

internal fun studentMoney(value: String): String = value.toBigDecimalOrNull()?.setScale(2, java.math.RoundingMode.HALF_UP)?.toPlainString()?.let { "₹$it" } ?: "Not Set"
