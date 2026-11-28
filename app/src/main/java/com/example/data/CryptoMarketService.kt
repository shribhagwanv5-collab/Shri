package com.example.data

import com.example.model.CryptoCoin
import com.example.model.CryptoMarketPrice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object CryptoMarketService {
    private const val COINGECKO_SIMPLE_URL =
        "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,tether,solana,ethereum,binancecoin,ripple&vs_currencies=inr,usd&include_24hr_change=true"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    fun baselineMarketMap(): Map<CryptoCoin, CryptoMarketPrice> {
        return CryptoCoin.entries.associateWith { coin ->
            val defaultChange = when (coin) {
                CryptoCoin.BTC -> 2.42
                CryptoCoin.USDT -> 0.04
                CryptoCoin.SOL -> 4.18
                CryptoCoin.ETH -> 1.86
                CryptoCoin.BNB -> 1.35
                CryptoCoin.XRP -> 3.12
            }
            CryptoMarketPrice(
                coin = coin,
                priceInr = coin.baselinePriceInr,
                priceUsd = coin.baselinePriceUsd,
                change24hPct = defaultChange,
                isLiveApi = false
            )
        }
    }

    suspend fun fetchLivePrices(): Map<CryptoCoin, CryptoMarketPrice> = withContext(Dispatchers.IO) {
        val fallback = baselineMarketMap().toMutableMap()
        try {
            val req = Request.Builder()
                .url(COINGECKO_SIMPLE_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "ANGPT-MINING/2.5")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext fallback
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@withContext fallback
                val root = JSONObject(body)
                CryptoCoin.entries.forEach { coin ->
                    val obj = root.optJSONObject(coin.coinGeckoId)
                    if (obj != null) {
                        val inr = obj.optDouble("inr", coin.baselinePriceInr)
                            .takeIf { it.isFinite() && it > 0.0 } ?: coin.baselinePriceInr
                        val usd = obj.optDouble("usd", coin.baselinePriceUsd)
                            .takeIf { it.isFinite() && it > 0.0 } ?: coin.baselinePriceUsd
                        val chg = obj.optDouble("inr_24h_change", fallback[coin]?.change24hPct ?: 0.0)
                            .let { if (it.isFinite()) it else 0.0 }
                        fallback[coin] = CryptoMarketPrice(
                            coin = coin,
                            priceInr = inr,
                            priceUsd = usd,
                            change24hPct = chg,
                            isLiveApi = true
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Retain cached baseline rates on offline / rate-limit fallback
        }
        fallback
    }
}
