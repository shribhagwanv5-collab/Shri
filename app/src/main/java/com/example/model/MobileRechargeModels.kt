package com.example.model

import org.json.JSONArray
import org.json.JSONObject

enum class RechargeStatus(val label: String, val colorHex: Long) {
    PENDING("Pending", 0xFFFF9800),
    SUCCESS("Success", 0xFF00E676),
    REJECTED("Rejected & Refunded", 0xFFFF3366)
}

data class RechargePlanPreset(
    val amount: Double,
    val validity: String,
    val dataBenefit: String,
    val tag: String = ""
)

data class MobileRechargeRecord(
    val id: String,
    val userId: String,
    val userName: String,
    val userMobile: String,
    val rechargeNumber: String,
    val operator: String,
    val circle: String = "All India",
    val amount: Double,
    val planLabel: String = "Custom Recharge",
    val status: RechargeStatus = RechargeStatus.PENDING,
    val operatorRefId: String = "",
    val adminRemark: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val processedAt: Long = 0L,
    val deductedFromDeposit: Double = 0.0,
    val deductedFromWinnings: Double = 0.0,
    val deductedFromBonus: Double = 0.0,
    val cashbackAmount: Double = 0.0,
    val cashbackCredited: Boolean = false
)

object MobileRechargeCatalog {
    const val CASHBACK_RATE_PCT = 1.5
    const val SLA_HOURS = 24

    fun computeCashback(amount: Double): Double {
        if (amount <= 0.0) return 0.0
        return kotlin.math.round(amount * (CASHBACK_RATE_PCT / 100.0) * 100.0) / 100.0
    }

    val operators = listOf("Jio", "Airtel", "Vi", "BSNL")

    val circles = listOf(
        "All India",
        "Delhi NCR",
        "UP East",
        "UP West",
        "Maharashtra & Goa",
        "Mumbai",
        "Bihar & Jharkhand",
        "Rajasthan",
        "Gujarat",
        "MP & Chhattisgarh",
        "Punjab",
        "Haryana",
        "West Bengal",
        "Karnataka",
        "Tamil Nadu",
        "Andhra Pradesh & Telangana",
        "Kerala"
    )

    fun popularPlansFor(operator: String): List<RechargePlanPreset> = when (operator.lowercase()) {
        "jio" -> listOf(
            RechargePlanPreset(199.0, "18 Days", "1.5GB/Day • Unlimited", "BUDGET"),
            RechargePlanPreset(249.0, "28 Days", "1GB/Day • Unlimited", "POPULAR"),
            RechargePlanPreset(299.0, "28 Days", "1.5GB/Day • Unlimited", "BEST"),
            RechargePlanPreset(349.0, "28 Days", "2GB/Day • 5G Unlimited", "5G"),
            RechargePlanPreset(666.0, "70 Days", "1.5GB/Day • Unlimited", "SAVER"),
            RechargePlanPreset(859.0, "84 Days", "2GB/Day • 5G Unlimited", "VALUE")
        )
        "airtel" -> listOf(
            RechargePlanPreset(199.0, "28 Days", "2GB Data • Unlimited", "BUDGET"),
            RechargePlanPreset(299.0, "28 Days", "1GB/Day • Unlimited", "POPULAR"),
            RechargePlanPreset(349.0, "28 Days", "1.5GB/Day • Unlimited", "BEST"),
            RechargePlanPreset(409.0, "28 Days", "2.5GB/Day • 5G", "5G"),
            RechargePlanPreset(579.0, "56 Days", "1.5GB/Day • Unlimited", "SAVER"),
            RechargePlanPreset(859.0, "84 Days", "1.5GB/Day • Unlimited", "VALUE")
        )
        "vi" -> listOf(
            RechargePlanPreset(199.0, "28 Days", "2GB Data • Unlimited", "BUDGET"),
            RechargePlanPreset(299.0, "28 Days", "1GB/Day • Unlimited", "POPULAR"),
            RechargePlanPreset(349.0, "28 Days", "1.5GB/Day • Hero", "BEST"),
            RechargePlanPreset(379.0, "1 Month", "2GB/Day • Night Data", "HERO"),
            RechargePlanPreset(579.0, "56 Days", "1.5GB/Day • Unlimited", "SAVER"),
            RechargePlanPreset(859.0, "84 Days", "1.5GB/Day • Unlimited", "VALUE")
        )
        else -> listOf(
            RechargePlanPreset(107.0, "35 Days", "3GB Data • 200 Min", "VALIDITY"),
            RechargePlanPreset(147.0, "30 Days", "10GB Data • Unlimited", "BUDGET"),
            RechargePlanPreset(199.0, "30 Days", "2GB/Day • Unlimited", "BEST"),
            RechargePlanPreset(249.0, "45 Days", "2GB/Day • Unlimited", "POPULAR"),
            RechargePlanPreset(397.0, "150 Days", "2GB/Day (30D) • Unl.", "SAVER"),
            RechargePlanPreset(797.0, "300 Days", "2GB/Day (60D) • Unl.", "VALUE")
        )
    }
}

object MobileRechargeCodec {
    fun serialize(list: List<MobileRechargeRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            val obj = JSONObject()
                .put("id", r.id)
                .put("userId", r.userId)
                .put("userName", r.userName)
                .put("userMobile", r.userMobile)
                .put("rechargeNumber", r.rechargeNumber)
                .put("operator", r.operator)
                .put("circle", r.circle)
                .put("amount", r.amount)
                .put("planLabel", r.planLabel)
                .put("status", r.status.name)
                .put("operatorRefId", r.operatorRefId)
                .put("adminRemark", r.adminRemark)
                .put("timestamp", r.timestamp)
                .put("processedAt", r.processedAt)
                .put("deductedFromDeposit", r.deductedFromDeposit)
                .put("deductedFromWinnings", r.deductedFromWinnings)
                .put("deductedFromBonus", r.deductedFromBonus)
                .put("cashbackAmount", r.cashbackAmount)
                .put("cashbackCredited", r.cashbackCredited)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserialize(raw: String?): List<MobileRechargeRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<MobileRechargeRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val statusName = obj.optString("status", RechargeStatus.PENDING.name)
                val status = RechargeStatus.entries.find { it.name.equals(statusName, ignoreCase = true) }
                    ?: RechargeStatus.PENDING
                result.add(
                    MobileRechargeRecord(
                        id = obj.optString("id"),
                        userId = obj.optString("userId"),
                        userName = obj.optString("userName", "Player"),
                        userMobile = obj.optString("userMobile"),
                        rechargeNumber = obj.optString("rechargeNumber"),
                        operator = obj.optString("operator", "Jio"),
                        circle = obj.optString("circle", "All India"),
                        amount = obj.optDouble("amount", 0.0),
                        planLabel = obj.optString("planLabel", "Custom Recharge"),
                        status = status,
                        operatorRefId = obj.optString("operatorRefId"),
                        adminRemark = obj.optString("adminRemark"),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        processedAt = obj.optLong("processedAt", 0L),
                        deductedFromDeposit = obj.optDouble("deductedFromDeposit", 0.0),
                        deductedFromWinnings = obj.optDouble("deductedFromWinnings", 0.0),
                        deductedFromBonus = obj.optDouble("deductedFromBonus", 0.0),
                        cashbackAmount = obj.optDouble("cashbackAmount", 0.0),
                        cashbackCredited = obj.optBoolean("cashbackCredited", false)
                    )
                )
            }
            result.sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
