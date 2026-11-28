package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.pow

enum class CryptoCoin(
    val id: String,
    val symbol: String,
    val displayName: String,
    val coinGeckoId: String,
    val baselinePriceInr: Double,
    val baselinePriceUsd: Double,
    val baseHashrateGh: Double,
    val accentColorHex: Long
) {
    BTC(
        id = "BTC",
        symbol = "BTC",
        displayName = "Bitcoin",
        coinGeckoId = "bitcoin",
        baselinePriceInr = 7850000.0,
        baselinePriceUsd = 93200.0,
        baseHashrateGh = 48.0,
        accentColorHex = 0xFFF7931A
    ),
    USDT(
        id = "USDT",
        symbol = "USDT",
        displayName = "USD (Tether)",
        coinGeckoId = "tether",
        baselinePriceInr = 84.50,
        baselinePriceUsd = 1.00,
        baseHashrateGh = 32.0,
        accentColorHex = 0xFF26A17B
    ),
    SOL(
        id = "SOL",
        symbol = "SOL",
        displayName = "Solana",
        coinGeckoId = "solana",
        baselinePriceInr = 19850.0,
        baselinePriceUsd = 235.0,
        baseHashrateGh = 40.0,
        accentColorHex = 0xFF9945FF
    ),
    ETH(
        id = "ETH",
        symbol = "ETH",
        displayName = "Ethereum",
        coinGeckoId = "ethereum",
        baselinePriceInr = 289000.0,
        baselinePriceUsd = 3420.0,
        baseHashrateGh = 44.0,
        accentColorHex = 0xFF627EEA
    ),
    BNB(
        id = "BNB",
        symbol = "BNB",
        displayName = "BNB",
        coinGeckoId = "binancecoin",
        baselinePriceInr = 54800.0,
        baselinePriceUsd = 648.0,
        baseHashrateGh = 36.0,
        accentColorHex = 0xFFF3BA2F
    ),
    XRP(
        id = "XRP",
        symbol = "XRP",
        displayName = "XRP",
        coinGeckoId = "ripple",
        baselinePriceInr = 118.0,
        baselinePriceUsd = 1.40,
        baseHashrateGh = 34.0,
        accentColorHex = 0xFF00AAE4
    );

    companion object {
        fun fromId(id: String): CryptoCoin =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: BTC
    }
}

enum class DisplayCurrencyMode(val label: String) {
    BOTH("₹ + USDT"),
    INR("₹ INR"),
    USDT("$ USDT")
}

enum class InvestPlanTier(val label: String) {
    NORMAL("Normal"),
    VIP("VIP"),
    DAYS_60("60 Days"),
    DAYS_90("90 Days"),
    DAILY("Daily")
}

enum class CryptoHubSection(val label: String) {
    NORMAL_VIP_PLANS("Normal / VIP Plans"),
    DAILY_WITHDRAW("Daily Withdraw"),
    E_NACH_MANDATE("e-NACH Mandate"),
    OVERVIEW("Overview"),
    INVEST_TRADE("Invest & Trade"),
    MINING_HUB("Mining Hub"),
    PORTFOLIO("Portfolio"),
    ACTIVITY("Activity")
}

data class DashboardInvestPlan(
    val id: String,
    val title: String,
    val sectionLabel: String,
    val ribbonBadge: String,
    val tier: InvestPlanTier,
    val defaultCoin: CryptoCoin,
    val priceInr: Double,
    val durationDays: Int,
    val monthlyReturnPct: Double,
    val isCompounded: Boolean,
    val rigPowerLabel: String,
    val hasFixedRate: Boolean = false,
    val isEnabled: Boolean = true
) {
    val durationMonthsRounded: Int
        get() = max(1, kotlin.math.round(durationDays / 30.0).toInt())

    val dailyIncomeInr: Double
        get() = priceInr * (monthlyReturnPct / 100.0) / 30.0

    val totalMaturityInr: Double
        get() {
            val months = durationDays / 30.0
            return if (isCompounded && months >= 1.0) {
                priceInr * (1.0 + monthlyReturnPct / 100.0).pow(months)
            } else {
                priceInr + (dailyIncomeInr * durationDays)
            }
        }
}

object CryptoDualCurrencyFormatter {
    fun usdtFromInr(inr: Double, usdtRateInr: Double): Double {
        val safeRate = if (usdtRateInr > 1.0) usdtRateInr else CryptoCoin.USDT.baselinePriceInr
        return (inr / safeRate).coerceAtLeast(0.0)
    }

    fun formatInr(inr: Double, decimalsIfSmall: Boolean = true): String {
        return if (inr >= 1000.0 || !decimalsIfSmall) {
            "₹" + String.format(Locale.US, "%,.0f", inr)
        } else {
            "₹" + String.format(Locale.US, "%.2f", inr)
        }
    }

    fun formatUsdt(inr: Double, usdtRateInr: Double): String {
        val usdt = usdtFromInr(inr, usdtRateInr)
        return String.format(Locale.US, "%.2f USDT", usdt)
    }

    fun formatDualLine(
        inr: Double,
        usdtRateInr: Double,
        mode: DisplayCurrencyMode = DisplayCurrencyMode.BOTH,
        decimalsIfSmall: Boolean = true
    ): String {
        return when (mode) {
            DisplayCurrencyMode.BOTH -> "${formatInr(inr, decimalsIfSmall)}  •  ${formatUsdt(inr, usdtRateInr)}"
            DisplayCurrencyMode.INR -> formatInr(inr, decimalsIfSmall)
            DisplayCurrencyMode.USDT -> formatUsdt(inr, usdtRateInr)
        }
    }
}

object DashboardPlanCatalog {
    fun resolvePlans(
        monthlyReturnPct: Double,
        customPlans: List<DashboardInvestPlan>
    ): List<DashboardInvestPlan> {
        val rate = monthlyReturnPct.coerceIn(0.5, 200.0)
        return if (customPlans.isNotEmpty()) {
            customPlans.map { plan ->
                if (plan.hasFixedRate) plan else plan.copy(monthlyReturnPct = rate)
            }
        } else {
            buildPlans(rate)
        }
    }

    fun serializePlans(plans: List<DashboardInvestPlan>): String {
        val arr = org.json.JSONArray()
        plans.forEach { p ->
            val obj = org.json.JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("sectionLabel", p.sectionLabel)
                put("ribbonBadge", p.ribbonBadge)
                put("tier", p.tier.name)
                put("defaultCoin", p.defaultCoin.id)
                put("priceInr", p.priceInr)
                put("durationDays", p.durationDays)
                put("monthlyReturnPct", p.monthlyReturnPct)
                put("isCompounded", p.isCompounded)
                put("rigPowerLabel", p.rigPowerLabel)
                put("hasFixedRate", p.hasFixedRate)
                put("isEnabled", p.isEnabled)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserializePlans(raw: String?): List<DashboardInvestPlan> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val result = mutableListOf<DashboardInvestPlan>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val tierName = obj.optString("tier", InvestPlanTier.NORMAL.name)
                val tier = InvestPlanTier.entries.find { it.name.equals(tierName, ignoreCase = true) }
                    ?: InvestPlanTier.NORMAL
                val coin = CryptoCoin.fromId(obj.optString("defaultCoin", "BTC"))
                val price = obj.optDouble("priceInr", 100.0).coerceAtLeast(100.0)
                val days = obj.optInt("durationDays", 30).coerceIn(1, 1095)
                val rate = obj.optDouble("monthlyReturnPct", 16.0).coerceIn(0.5, 200.0)
                result.add(
                    DashboardInvestPlan(
                        id = id,
                        title = obj.optString("title", "Mining Plan").ifBlank { "Mining Plan" },
                        sectionLabel = obj.optString("sectionLabel", "${days}D Plan").ifBlank { "${days}D Plan" },
                        ribbonBadge = obj.optString("ribbonBadge", "★ Plan").ifBlank { "★ Plan" },
                        tier = tier,
                        defaultCoin = coin,
                        priceInr = price,
                        durationDays = days,
                        monthlyReturnPct = rate,
                        isCompounded = obj.optBoolean("isCompounded", false),
                        rigPowerLabel = obj.optString("rigPowerLabel", "100 GH/s Node").ifBlank { "100 GH/s Node" },
                        hasFixedRate = obj.optBoolean("hasFixedRate", false),
                        isEnabled = obj.optBoolean("isEnabled", true)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun buildPlans(monthlyReturnPct: Double): List<DashboardInvestPlan> {
        val rate = monthlyReturnPct.coerceIn(0.5, 200.0)
        return listOf(
            // NORMAL PLANS
            DashboardInvestPlan(
                id = "normal_popular",
                title = "Most Popular",
                sectionLabel = "Normal Plan 1",
                ribbonBadge = "★ Popular",
                tier = InvestPlanTier.NORMAL,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 100.0,
                durationDays = 30,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "16 GH/s Node"
            ),
            DashboardInvestPlan(
                id = "normal_starter",
                title = "Starter Miner A",
                sectionLabel = "Normal Plan 2",
                ribbonBadge = "★ Best Value",
                tier = InvestPlanTier.NORMAL,
                defaultCoin = CryptoCoin.USDT,
                priceInr = 500.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "32 GH/s USDT Rig"
            ),
            DashboardInvestPlan(
                id = "normal_solana",
                title = "Solana Boost B",
                sectionLabel = "Normal Plan 3",
                ribbonBadge = "★ Fast Growth",
                tier = InvestPlanTier.NORMAL,
                defaultCoin = CryptoCoin.SOL,
                priceInr = 1000.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "48 GH/s SOL Node"
            ),
            DashboardInvestPlan(
                id = "normal_eth",
                title = "Ethereum Cloud C",
                sectionLabel = "Normal Plan 4",
                ribbonBadge = "★ Compound",
                tier = InvestPlanTier.NORMAL,
                defaultCoin = CryptoCoin.ETH,
                priceInr = 2500.0,
                durationDays = 120,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "110 GH/s ETH Rig"
            ),

            // VIP PLANS (Rs 95,000 • 180 Day • 16% Interest Plan)
            DashboardInvestPlan(
                id = "vip_180d_95k_16pct",
                title = "VIP 180-Day 16% Vault",
                sectionLabel = "VIP 180-Day Featured",
                ribbonBadge = "★ 16% / MO",
                tier = InvestPlanTier.VIP,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 95000.0,
                durationDays = 180,
                monthlyReturnPct = 16.0,
                isCompounded = true,
                rigPowerLabel = "1.8 TH/s 16% VIP Rig",
                hasFixedRate = true
            ),
            DashboardInvestPlan(
                id = "vip_silver",
                title = "VIP Silver Node",
                sectionLabel = "VIP Plan 1",
                ribbonBadge = "★ VIP Silver",
                tier = InvestPlanTier.VIP,
                defaultCoin = CryptoCoin.BNB,
                priceInr = 5000.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "180 GH/s VIP Rig"
            ),
            DashboardInvestPlan(
                id = "vip_gold",
                title = "VIP Gold Cluster",
                sectionLabel = "VIP Plan 2",
                ribbonBadge = "★ VIP Gold",
                tier = InvestPlanTier.VIP,
                defaultCoin = CryptoCoin.ETH,
                priceInr = 10000.0,
                durationDays = 180,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "440 GH/s Cluster"
            ),
            DashboardInvestPlan(
                id = "vip_platinum",
                title = "VIP Platinum Vault",
                sectionLabel = "VIP Plan 3",
                ribbonBadge = "★ VIP Popular",
                tier = InvestPlanTier.VIP,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 25000.0,
                durationDays = 270,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "1.2 TH/s ASIC"
            ),
            DashboardInvestPlan(
                id = "vip_whale",
                title = "VIP Whale Sovereign",
                sectionLabel = "VIP Plan 4",
                ribbonBadge = "★ VIP Whale",
                tier = InvestPlanTier.VIP,
                defaultCoin = CryptoCoin.XRP,
                priceInr = 50000.0,
                durationDays = 365,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "2.4 TH/s Farm"
            ),

            // 60-DAY PLANS (2100, 4500, 8000, 15000, 20000, 25000, 45000, 99000, 1500000)
            DashboardInvestPlan(
                id = "d60_2100",
                title = "60-Day Starter Node",
                sectionLabel = "60 Days • Plan 1",
                ribbonBadge = "★ 60 Days",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 2100.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "64 GH/s BTC Rig"
            ),
            DashboardInvestPlan(
                id = "d60_4500",
                title = "60-Day USDT Miner",
                sectionLabel = "60 Days • Plan 2",
                ribbonBadge = "★ Popular",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.USDT,
                priceInr = 4500.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "120 GH/s USDT Rig"
            ),
            DashboardInvestPlan(
                id = "d60_8000",
                title = "60-Day Solana Rig",
                sectionLabel = "60 Days • Plan 3",
                ribbonBadge = "★ 60 Days",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.SOL,
                priceInr = 8000.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "220 GH/s SOL Node"
            ),
            DashboardInvestPlan(
                id = "d60_15000",
                title = "60-Day Ethereum Pro",
                sectionLabel = "60 Days • Plan 4",
                ribbonBadge = "★ Best Value",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.ETH,
                priceInr = 15000.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "420 GH/s ETH Rig"
            ),
            DashboardInvestPlan(
                id = "d60_20000",
                title = "60-Day BNB Turbo",
                sectionLabel = "60 Days • Plan 5",
                ribbonBadge = "★ 60 Days",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.BNB,
                priceInr = 20000.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "560 GH/s BNB Node"
            ),
            DashboardInvestPlan(
                id = "d60_25000",
                title = "60-Day XRP Vault",
                sectionLabel = "60 Days • Plan 6",
                ribbonBadge = "★ Fast ROI",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.XRP,
                priceInr = 25000.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "720 GH/s XRP Rig"
            ),
            DashboardInvestPlan(
                id = "d60_45000",
                title = "60-Day BTC Cluster",
                sectionLabel = "60 Days • Plan 7",
                ribbonBadge = "★ Pro Node",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 45000.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "1.3 TH/s ASIC"
            ),
            DashboardInvestPlan(
                id = "d60_99000",
                title = "60-Day VIP Rack",
                sectionLabel = "60 Days • Plan 8",
                ribbonBadge = "★ VIP 60D",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.ETH,
                priceInr = 99000.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "2.8 TH/s Cluster"
            ),
            DashboardInvestPlan(
                id = "d60_1500000",
                title = "60-Day Sovereign Farm",
                sectionLabel = "60 Days • Plan 9",
                ribbonBadge = "★ 15L Whale",
                tier = InvestPlanTier.DAYS_60,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 1500000.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "42 TH/s Data Center"
            ),

            // 90-DAY PLANS (2900, 4500, 55000, 95000, 1500000) + Rs 95,000 180-Day 16% Plan
            DashboardInvestPlan(
                id = "d90_2900",
                title = "90-Day BTC Node",
                sectionLabel = "90 Days • Plan 1",
                ribbonBadge = "★ 90 Days",
                tier = InvestPlanTier.DAYS_90,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 2900.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "95 GH/s BTC Rig"
            ),
            DashboardInvestPlan(
                id = "d90_4500",
                title = "90-Day USDT Cloud",
                sectionLabel = "90 Days • Plan 2",
                ribbonBadge = "★ Best Value",
                tier = InvestPlanTier.DAYS_90,
                defaultCoin = CryptoCoin.USDT,
                priceInr = 4500.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "150 GH/s USDT Rig"
            ),
            DashboardInvestPlan(
                id = "d90_55000",
                title = "90-Day ETH Cluster",
                sectionLabel = "90 Days • Plan 3",
                ribbonBadge = "★ Pro 90D",
                tier = InvestPlanTier.DAYS_90,
                defaultCoin = CryptoCoin.ETH,
                priceInr = 55000.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "1.6 TH/s ETH Farm"
            ),
            DashboardInvestPlan(
                id = "d90_95000",
                title = "90-Day Solana ASIC",
                sectionLabel = "90 Days • Plan 4",
                ribbonBadge = "★ VIP 90D",
                tier = InvestPlanTier.DAYS_90,
                defaultCoin = CryptoCoin.SOL,
                priceInr = 95000.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "2.9 TH/s SOL ASIC"
            ),
            DashboardInvestPlan(
                id = "d90_1500000",
                title = "90-Day Institutional",
                sectionLabel = "90 Days • Plan 5",
                ribbonBadge = "★ 15L Whale",
                tier = InvestPlanTier.DAYS_90,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 1500000.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = true,
                rigPowerLabel = "48 TH/s Sovereign"
            ),

            // DAILY PLANS (Rs 2900, 3500, 4500, 6500, 8500, 9500)
            DashboardInvestPlan(
                id = "daily_2900",
                title = "Daily Plan ₹2,900",
                sectionLabel = "Daily Plan 1 • ₹2,900",
                ribbonBadge = "30 Days Daily",
                tier = InvestPlanTier.DAILY,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 2900.0,
                durationDays = 30,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "64 GH/s BTC Rig"
            ),
            DashboardInvestPlan(
                id = "daily_3500",
                title = "Daily Plan ₹3,500",
                sectionLabel = "Daily Plan 2 • ₹3,500",
                ribbonBadge = "45 Days Daily",
                tier = InvestPlanTier.DAILY,
                defaultCoin = CryptoCoin.USDT,
                priceInr = 3500.0,
                durationDays = 45,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "88 GH/s USDT Rig"
            ),
            DashboardInvestPlan(
                id = "daily_4500",
                title = "Daily Plan ₹4,500",
                sectionLabel = "Daily Plan 3 • ₹4,500",
                ribbonBadge = "60 Days Daily",
                tier = InvestPlanTier.DAILY,
                defaultCoin = CryptoCoin.SOL,
                priceInr = 4500.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "120 GH/s SOL Node"
            ),
            DashboardInvestPlan(
                id = "daily_6500",
                title = "Daily Plan ₹6,500",
                sectionLabel = "Daily Plan 4 • ₹6,500",
                ribbonBadge = "★ Popular Daily",
                tier = InvestPlanTier.DAILY,
                defaultCoin = CryptoCoin.ETH,
                priceInr = 6500.0,
                durationDays = 60,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "180 GH/s ETH Rig"
            ),
            DashboardInvestPlan(
                id = "daily_8500",
                title = "Daily Plan ₹8,500",
                sectionLabel = "Daily Plan 5 • ₹8,500",
                ribbonBadge = "90 Days Daily",
                tier = InvestPlanTier.DAILY,
                defaultCoin = CryptoCoin.BNB,
                priceInr = 8500.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "240 GH/s BNB Node"
            ),
            DashboardInvestPlan(
                id = "daily_9500",
                title = "Daily Plan ₹9,500",
                sectionLabel = "Daily Plan 6 • ₹9,500",
                ribbonBadge = "★ VIP Daily",
                tier = InvestPlanTier.DAILY,
                defaultCoin = CryptoCoin.BTC,
                priceInr = 9500.0,
                durationDays = 90,
                monthlyReturnPct = rate,
                isCompounded = false,
                rigPowerLabel = "290 GH/s BTC ASIC"
            )
        )
    }
}

data class CryptoMarketPrice(
    val coin: CryptoCoin,
    val priceInr: Double,
    val priceUsd: Double,
    val change24hPct: Double,
    val isLiveApi: Boolean = false
)

data class CryptoInvestmentPosition(
    val id: String,
    val userMobile: String,
    val coinId: String,
    val principalInr: Double,
    val monthlyReturnPct: Double,
    val durationMonths: Int,
    val isCompounded: Boolean,
    val startedAtMs: Long,
    val lastClaimedAtMs: Long,
    val totalClaimedInr: Double = 0.0,
    val isActive: Boolean = true,
    val planName: String = "",
    val durationDays: Int = 0,
    val lastDailyWithdrawDate: String = "",
    val dailyWithdrawCount: Int = 0,
    val lastHourlyCreditAtMs: Long = startedAtMs,
    val totalHourlyCreditedInr: Double = 0.0,
    val hourlyCreditsCount: Int = 0
) {
    val coin: CryptoCoin get() = CryptoCoin.fromId(coinId)
    val effectiveDurationDays: Int get() = if (durationDays > 0) durationDays else durationMonths * 30
    val dailyYieldInr: Double get() = CryptoRoiCalculator.calculateDailyAccrual(principalInr, monthlyReturnPct)
    val exactDailyAccrualInr: Double get() = dailyYieldInr
    val hourlyYieldInr: Double get() = CryptoRoiCalculator.calculateHourlyAccrual(principalInr, monthlyReturnPct)
    val maturityAtMs: Long get() = startedAtMs + (effectiveDurationDays.toLong() * 24L * 60L * 60L * 1000L)
    val remainingDailyClaims: Int get() = (effectiveDurationDays - dailyWithdrawCount).coerceAtLeast(0)
    val maxHourlyCredits: Int get() = effectiveDurationDays * 24
    val remainingHourlyCredits: Int get() = (maxHourlyCredits - hourlyCreditsCount).coerceAtLeast(0)

    fun effectiveHourlyAnchorMs(): Long = if (lastHourlyCreditAtMs > 0L) lastHourlyCreditAtMs else startedAtMs

    fun pendingHourlyCount(nowMs: Long = System.currentTimeMillis()): Int {
        if (!isActive || hourlyYieldInr <= 0.0 || remainingHourlyCredits <= 0) return 0
        val effectiveNow = minOf(nowMs, maturityAtMs)
        val anchor = effectiveHourlyAnchorMs()
        if (effectiveNow <= anchor) return 0
        val elapsedHours = ((effectiveNow - anchor) / CryptoRoiCalculator.MILLIS_PER_HOUR).toInt()
        return elapsedHours.coerceIn(0, remainingHourlyCredits)
    }

    fun pendingHourlyAmountInr(nowMs: Long = System.currentTimeMillis()): Double =
        pendingHourlyCount(nowMs) * hourlyYieldInr

    fun millisUntilNextHourCredit(nowMs: Long = System.currentTimeMillis()): Long {
        if (!isActive || remainingHourlyCredits <= 0 || nowMs >= maturityAtMs) return 0L
        val anchor = effectiveHourlyAnchorMs()
        val nextAt = if (nowMs < anchor) anchor else anchor + CryptoRoiCalculator.MILLIS_PER_HOUR
        return (nextAt - nowMs).coerceAtLeast(0L)
    }

    fun canWithdrawDailyToday(todayDateKey: String = CryptoRoiCalculator.todayDateKey()): Boolean =
        isActive && remainingDailyClaims > 0 && lastDailyWithdrawDate != todayDateKey

    fun isMatured(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= maturityAtMs

    fun remainingMs(nowMs: Long = System.currentTimeMillis()): Long = (maturityAtMs - nowMs).coerceAtLeast(0L)

    fun remainingDays(nowMs: Long = System.currentTimeMillis()): Int {
        val rem = remainingMs(nowMs)
        return if (rem <= 0L) 0 else kotlin.math.ceil(rem / (24.0 * 60.0 * 60.0 * 1000.0)).toInt()
    }

    fun elapsedDays(nowMs: Long = System.currentTimeMillis()): Int {
        val elapsed = (nowMs - startedAtMs).coerceAtLeast(0L)
        return (elapsed / (24L * 60L * 60L * 1000L)).toInt().coerceIn(0, effectiveDurationDays)
    }

    fun progressFraction(nowMs: Long = System.currentTimeMillis()): Float {
        val total = (maturityAtMs - startedAtMs).coerceAtLeast(1L).toDouble()
        val elapsed = (nowMs - startedAtMs).coerceIn(0L, total.toLong()).toDouble()
        return (elapsed / total).toFloat().coerceIn(0f, 1f)
    }
}

data class DailyWithdrawalReceipt(
    val positionId: String,
    val planName: String,
    val coinId: String,
    val amountInr: Double,
    val dayNumber: Int,
    val totalDays: Int,
    val dateKey: String
)

data class DailyWithdrawalBatchReceipt(
    val plansWithdrawnCount: Int,
    val totalAmountInr: Double,
    val dateKey: String
)

data class HourlyProfitBatchReceipt(
    val plansCreditedCount: Int,
    val hoursCreditedTotal: Int,
    val totalAmountInr: Double,
    val creditedAtMs: Long
)

data class RoiProjection(
    val principalInr: Double,
    val monthlyReturnPct: Double,
    val durationMonths: Int,
    val isCompounded: Boolean,
    val dailyYieldInr: Double,
    val monthlyIncomeInr: Double,
    val totalProjectedProfitInr: Double,
    val grossMaturityValueInr: Double,
    val withdrawalGstPct: Double,
    val gstDeductionInr: Double,
    val netCashoutInr: Double
)

object CryptoRoiCalculator {
    const val MILLIS_PER_HOUR = 60L * 60L * 1000L
    private const val MILLIS_PER_30_DAYS = 30.0 * 24.0 * 60.0 * 60.0 * 1000.0

    fun projectRoi(
        principalInr: Double,
        monthlyReturnPct: Double,
        durationMonths: Int,
        isCompounded: Boolean,
        withdrawalGstPct: Double = 0.0
    ): RoiProjection {
        val safePrincipal = principalInr.coerceAtLeast(0.0)
        val safeRatePct = monthlyReturnPct.coerceIn(0.0, 200.0)
        val safeMonths = durationMonths.coerceIn(1, 60)
        val safeGstPct = withdrawalGstPct.coerceIn(0.0, 50.0)

        val monthlyFraction = safeRatePct / 100.0
        val simpleMonthlyIncome = safePrincipal * monthlyFraction
        val dailyYield = simpleMonthlyIncome / 30.0

        val grossMaturity = if (isCompounded) {
            safePrincipal * (1.0 + monthlyFraction).pow(safeMonths.toDouble())
        } else {
            safePrincipal + (simpleMonthlyIncome * safeMonths)
        }

        val totalProfit = (grossMaturity - safePrincipal).coerceAtLeast(0.0)
        val avgMonthlyIncome = if (safeMonths > 0) totalProfit / safeMonths else simpleMonthlyIncome
        val gstDeduction = 0.0
        val netCashout = grossMaturity

        return RoiProjection(
            principalInr = safePrincipal,
            monthlyReturnPct = safeRatePct,
            durationMonths = safeMonths,
            isCompounded = isCompounded,
            dailyYieldInr = dailyYield,
            monthlyIncomeInr = avgMonthlyIncome,
            totalProjectedProfitInr = totalProfit,
            grossMaturityValueInr = grossMaturity,
            withdrawalGstPct = 0.0,
            gstDeductionInr = gstDeduction,
            netCashoutInr = netCashout
        )
    }

    fun calculateAccruedYield(
        position: CryptoInvestmentPosition,
        nowMs: Long = System.currentTimeMillis()
    ): Double {
        if (!position.isActive || position.principalInr <= 0.0) return 0.0
        val effectiveNow = minOf(nowMs, position.maturityAtMs)
        val elapsedMs = (effectiveNow - position.lastClaimedAtMs).coerceAtLeast(0L)
        val monthsElapsed = elapsedMs.toDouble() / MILLIS_PER_30_DAYS
        val rate = position.monthlyReturnPct / 100.0
        return if (position.isCompounded) {
            position.principalInr * ((1.0 + rate).pow(monthsElapsed) - 1.0)
        } else {
            position.principalInr * rate * monthsElapsed
        }.coerceAtLeast(0.0)
    }

    fun calculateDailyAccrual(principalInr: Double, monthlyReturnPct: Double): Double {
        val safePrincipal = principalInr.coerceAtLeast(0.0)
        val safeRatePct = monthlyReturnPct.coerceIn(0.0, 200.0)
        return (safePrincipal * (safeRatePct / 100.0)) / 30.0
    }

    fun calculateHourlyAccrual(principalInr: Double, monthlyReturnPct: Double): Double {
        return calculateDailyAccrual(principalInr, monthlyReturnPct) / 24.0
    }

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
    }

    fun millisUntilNextDay(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return (cal.timeInMillis - nowMs).coerceAtLeast(0L)
    }

    fun formatCountdownHms(millis: Long): String {
        val totalSecs = (millis / 1000L).coerceAtLeast(0L)
        val hrs = totalSecs / 3600L
        val mins = (totalSecs % 3600L) / 60L
        val secs = totalSecs % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    }

    fun computeEffectiveHashrateGh(position: CryptoInvestmentPosition): Double {
        val units = (position.principalInr / 1000.0).coerceAtLeast(0.25)
        return position.coin.baseHashrateGh * units
    }
}

enum class ENachAuthMode(val label: String, val subtitle: String) {
    AADHAAR_ESIGN("Aadhaar Card e-Mandate", "12-Digit Aadhaar / VID + UIDAI OTP e-Sign"),
    NETBANKING("NetBanking e-Mandate", "Instant bank portal approval via NPCI"),
    DEBIT_CARD("Debit Card e-Mandate", "Verify via ATM PIN / Card OTP via NPCI")
}

enum class ENachFrequency(val label: String) {
    MONTHLY("Monthly"),
    WEEKLY("Weekly"),
    DAILY("Daily"),
    AS_PRESENTED("As Presented")
}

enum class ENachMandateStatus(val label: String, val colorHex: Long) {
    PENDING_ESIGN("Pending e-Sign", 0xFFF59E0B),
    PENDING_ADMIN("Pending Approval", 0xFF38BDF8),
    ACTIVE("Active", 0xFF22C55E),
    PAUSED("Paused", 0xFFFB923C),
    CANCELLED("Cancelled", 0xFF94A3B8),
    REJECTED("Rejected", 0xFFEF4444)
}

data class ENachMandateRecord(
    val id: String,
    val umrn: String,
    val userMobile: String,
    val userName: String,
    val bankName: String,
    val accountNumber: String,
    val ifscCode: String,
    val accountHolderName: String,
    val maxAmountInr: Double,
    val frequency: ENachFrequency = ENachFrequency.MONTHLY,
    val authMode: ENachAuthMode = ENachAuthMode.AADHAAR_ESIGN,
    val linkedPlanTitle: String = "Auto-Invest SIP & Wallet Top-Up",
    val aadhaarMasked: String = "",
    val eSignTxnRef: String = "",
    val status: ENachMandateStatus = ENachMandateStatus.PENDING_ESIGN,
    val eSignVerified: Boolean = false,
    val totalDebitsCount: Int = 0,
    val totalDebitedInr: Double = 0.0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastDebitAtMs: Long = 0L,
    val remarks: String = ""
) {
    val maskedAccountNumber: String
        get() {
            val digits = accountNumber.filter { it.isDigit() }
            return if (digits.length >= 4) "•••• •••• ${digits.takeLast(4)}" else "••••"
        }
}

object ENachMandateCodec {
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")

    private val VERHOEFF_D = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9),
        intArrayOf(1, 2, 3, 4, 0, 6, 7, 8, 9, 5),
        intArrayOf(2, 3, 4, 0, 1, 7, 8, 9, 5, 6),
        intArrayOf(3, 4, 0, 1, 2, 8, 9, 5, 6, 7),
        intArrayOf(4, 0, 1, 2, 3, 9, 5, 6, 7, 8),
        intArrayOf(5, 9, 8, 7, 6, 0, 4, 3, 2, 1),
        intArrayOf(6, 5, 9, 8, 7, 1, 0, 4, 3, 2),
        intArrayOf(7, 6, 5, 9, 8, 2, 1, 0, 4, 3),
        intArrayOf(8, 7, 6, 5, 9, 3, 2, 1, 0, 4),
        intArrayOf(9, 8, 7, 6, 5, 4, 3, 2, 1, 0)
    )

    private val VERHOEFF_P = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9),
        intArrayOf(1, 5, 7, 6, 2, 8, 3, 0, 9, 4),
        intArrayOf(5, 8, 0, 3, 7, 9, 6, 1, 4, 2),
        intArrayOf(8, 9, 1, 6, 0, 4, 3, 5, 2, 7),
        intArrayOf(9, 4, 5, 3, 1, 2, 6, 8, 7, 0),
        intArrayOf(4, 2, 8, 6, 5, 7, 3, 9, 0, 1),
        intArrayOf(2, 7, 9, 3, 8, 0, 6, 4, 1, 5),
        intArrayOf(7, 0, 4, 6, 9, 1, 3, 2, 5, 8)
    )

    fun passesVerhoeff(digits: String): Boolean {
        if (digits.isEmpty() || digits.any { !it.isDigit() }) return false
        var c = 0
        for (i in digits.indices) {
            val digit = digits[digits.length - 1 - i] - '0'
            c = VERHOEFF_D[c][VERHOEFF_P[i % 8][digit]]
        }
        return c == 0
    }

    fun computeVerhoeffCheckDigit(payloadDigits: String): Int {
        var c = 0
        for (i in payloadDigits.indices) {
            val digit = payloadDigits[payloadDigits.length - 1 - i] - '0'
            c = VERHOEFF_D[c][VERHOEFF_P[(i + 1) % 8][digit]]
        }
        val inv = intArrayOf(0, 4, 3, 2, 1, 5, 6, 7, 8, 9)
        return inv[c]
    }

    fun isValidIfsc(ifsc: String): Boolean = IFSC_REGEX.matches(ifsc.trim().uppercase(Locale.US))

    fun isValidAccountNumber(accountNumber: String): Boolean {
        val clean = accountNumber.filter { it.isDigit() }
        return clean.length in 9..18
    }

    fun isValidAadhaar(raw: String): Boolean {
        val clean = raw.filter { it.isDigit() }
        if (clean.length != 12) return false
        if (clean[0] !in '2'..'9') return false
        return passesVerhoeff(clean)
    }

    fun isValidVid(raw: String): Boolean {
        val clean = raw.filter { it.isDigit() }
        if (clean.length != 16) return false
        if (clean[0] == '0' || clean[0] == '1') return false
        return passesVerhoeff(clean)
    }

    fun isValidAadhaarOrVid(raw: String): Boolean = isValidAadhaar(raw) || isValidVid(raw)

    fun maskAadhaarOrVid(raw: String): String {
        val clean = raw.filter { it.isDigit() }
        if (clean.length < 4) return "XXXX"
        return if (clean.length == 16) {
            "VID XXXX XXXX XXXX ${clean.takeLast(4)}"
        } else {
            "XXXX XXXX ${clean.takeLast(4)}"
        }
    }

    fun serialize(list: List<ENachMandateRecord>): String {
        val arr = org.json.JSONArray()
        list.forEach { m ->
            val obj = org.json.JSONObject().apply {
                put("id", m.id)
                put("umrn", m.umrn)
                put("userMobile", m.userMobile)
                put("userName", m.userName)
                put("bankName", m.bankName)
                put("accountNumber", m.accountNumber)
                put("ifscCode", m.ifscCode)
                put("accountHolderName", m.accountHolderName)
                put("maxAmountInr", m.maxAmountInr)
                put("frequency", m.frequency.name)
                put("authMode", m.authMode.name)
                put("linkedPlanTitle", m.linkedPlanTitle)
                put("aadhaarMasked", m.aadhaarMasked)
                put("eSignTxnRef", m.eSignTxnRef)
                put("status", m.status.name)
                put("eSignVerified", m.eSignVerified)
                put("totalDebitsCount", m.totalDebitsCount)
                put("totalDebitedInr", m.totalDebitedInr)
                put("createdAtMs", m.createdAtMs)
                put("lastDebitAtMs", m.lastDebitAtMs)
                put("remarks", m.remarks)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserialize(raw: String?): List<ENachMandateRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val result = mutableListOf<ENachMandateRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val freq = ENachFrequency.entries.find {
                    it.name.equals(obj.optString("frequency"), ignoreCase = true)
                } ?: ENachFrequency.MONTHLY
                val mode = ENachAuthMode.entries.find {
                    it.name.equals(obj.optString("authMode"), ignoreCase = true)
                } ?: ENachAuthMode.AADHAAR_ESIGN
                val status = ENachMandateStatus.entries.find {
                    it.name.equals(obj.optString("status"), ignoreCase = true)
                } ?: ENachMandateStatus.PENDING_ESIGN
                result.add(
                    ENachMandateRecord(
                        id = id,
                        umrn = obj.optString("umrn"),
                        userMobile = obj.optString("userMobile"),
                        userName = obj.optString("userName"),
                        bankName = obj.optString("bankName"),
                        accountNumber = obj.optString("accountNumber"),
                        ifscCode = obj.optString("ifscCode"),
                        accountHolderName = obj.optString("accountHolderName"),
                        maxAmountInr = obj.optDouble("maxAmountInr", 0.0),
                        frequency = freq,
                        authMode = mode,
                        linkedPlanTitle = obj.optString("linkedPlanTitle", "Auto-Invest SIP & Wallet Top-Up"),
                        aadhaarMasked = obj.optString("aadhaarMasked"),
                        eSignTxnRef = obj.optString("eSignTxnRef"),
                        status = status,
                        eSignVerified = obj.optBoolean("eSignVerified", false),
                        totalDebitsCount = obj.optInt("totalDebitsCount", 0),
                        totalDebitedInr = obj.optDouble("totalDebitedInr", 0.0),
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        lastDebitAtMs = obj.optLong("lastDebitAtMs", 0L),
                        remarks = obj.optString("remarks")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}

