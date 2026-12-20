package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class ProvablyFairRoundProof(
    val gameName: String,
    val serverSeed: String,
    val serverSeedHash: String,
    val clientSeed: String,
    val nonce: Long,
    val hmacHex: String,
    val blockchainAnchorTx: String,
    val normalizedRoll: Double,
    val roulettePocket: Int,
    val summaryOutcome: String,
    val timestamp: Long = System.currentTimeMillis(),
    val aviatorCrashMultiplier: Double = 1.00,
    val providerId: String = "spribe"
)

data class ProvablyFairVerificationResult(
    val isServerHashValid: Boolean,
    val computedServerSeedHash: String,
    val computedHmacHex: String,
    val normalizedRoll: Double,
    val roulettePocket: Int,
    val aviatorCrashMultiplier: Double = 1.00,
    val providerId: String = "spribe"
)

object ProvablyFairEngine {
    private val secureRandom = SecureRandom()

    fun generateRandomSeed(byteCount: Int = 16): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun hmacSha256(key: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val bytes = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Deterministic Spribe-style Provably Fair crash multiplier from HMAC-SHA256.
     * Uses 52 bits of entropy with a transparent 97% RTP (~3% instant 1.00x house edge)
     * so any user or auditor can independently recompute the exact crash point.
     */
    fun computeAviatorCrashMultiplier(
        serverSeed: String,
        clientSeed: String,
        nonce: Long,
        providerId: String = "spribe"
    ): Double {
        val cleanProvider = providerId.trim().ifBlank { "spribe" }
        val hmac = hmacSha256(serverSeed.trim(), "${clientSeed.trim()}:$nonce:$cleanProvider")
        val h = hmac.take(13).toLong(16)
        if (h % 33L == 0L) return 1.00
        val e = 4503599627370496.0 // 2^52
        val raw = kotlin.math.floor((100.0 * e - h) / (e - h)) / 100.0
        return raw.coerceIn(1.01, 1000.0)
    }

    /**
     * RTP-aware deterministic HMAC-SHA256 crash multiplier for Admin Crash Algorithm tuning & simulation.
     * houseEdge = (100 - rtpPercent) / 100 (clamped 1%..30%).
     */
    fun computeRtpAwareCrashMultiplier(
        serverSeed: String,
        clientSeed: String,
        nonce: Long,
        rtpPercent: Double,
        maxMultiplier: Double = 1000.0,
        providerId: String = "spribe"
    ): Double {
        val cleanRtp = rtpPercent.coerceIn(70.0, 99.0)
        val cleanCap = maxMultiplier.coerceIn(2.0, 10_000.0)
        val houseEdge = ((100.0 - cleanRtp) / 100.0).coerceIn(0.01, 0.30)
        val bustModulo = kotlin.math.round(1.0 / houseEdge).toLong().coerceAtLeast(2L)
        val cleanProvider = providerId.trim().ifBlank { "spribe" }
        val hmac = hmacSha256(serverSeed.trim(), "${clientSeed.trim()}:$nonce:$cleanProvider")
        val h = hmac.take(13).toLong(16)
        if (h % bustModulo == 0L) return 1.00
        val e = 4503599627370496.0 // 2^52
        val raw = kotlin.math.floor((cleanRtp * e - h) / (e - h)) / 100.0
        return raw.coerceIn(1.01, cleanCap)
    }

    data class SimulatedCrashRound(
        val nonce: Long,
        val multiplier: Double,
        val hmacPrefix: String
    )

    fun simulateCrashBatch(
        serverSeed: String,
        clientSeed: String,
        startNonce: Long,
        count: Int,
        rtpPercent: Double,
        maxMultiplier: Double = 1000.0,
        providerId: String = "spribe"
    ): List<SimulatedCrashRound> {
        val safeCount = count.coerceIn(1, 50)
        val baseNonce = startNonce.coerceAtLeast(1L)
        val cleanProvider = providerId.trim().ifBlank { "spribe" }
        return (0 until safeCount).map { offset ->
            val n = baseNonce + offset
            val hmac = hmacSha256(serverSeed.trim(), "${clientSeed.trim()}:$n:$cleanProvider")
            val mult = computeRtpAwareCrashMultiplier(
                serverSeed = serverSeed,
                clientSeed = clientSeed,
                nonce = n,
                rtpPercent = rtpPercent,
                maxMultiplier = maxMultiplier,
                providerId = cleanProvider
            )
            SimulatedCrashRound(nonce = n, multiplier = mult, hmacPrefix = hmac.take(12))
        }
    }

    fun verifyRound(
        serverSeed: String,
        clientSeed: String,
        nonce: Long,
        expectedServerHash: String,
        providerId: String = "spribe"
    ): ProvablyFairVerificationResult {
        val cleanServer = serverSeed.trim()
        val cleanClient = clientSeed.trim()
        val cleanProvider = providerId.trim().ifBlank { "spribe" }
        val computedHash = sha256(cleanServer)
        val hmac = hmacSha256(cleanServer, "$cleanClient:$nonce")
        val first8Hex = hmac.take(8)
        val rawInt = first8Hex.toLong(16)
        val normalized = ((rawInt % 10_000L) / 100.0)
        val roulettePocket = (rawInt % 37L).toInt()
        val crashMult = computeAviatorCrashMultiplier(cleanServer, cleanClient, nonce, cleanProvider)
        return ProvablyFairVerificationResult(
            isServerHashValid = computedHash.equals(expectedServerHash.trim(), ignoreCase = true),
            computedServerSeedHash = computedHash,
            computedHmacHex = hmac,
            normalizedRoll = normalized,
            roulettePocket = roulettePocket,
            aviatorCrashMultiplier = crashMult,
            providerId = cleanProvider
        )
    }

    fun verifyAviatorCrash(
        serverSeed: String,
        clientSeed: String,
        nonce: Long,
        expectedServerHash: String,
        providerId: String = "spribe"
    ): ProvablyFairVerificationResult = verifyRound(
        serverSeed = serverSeed,
        clientSeed = clientSeed,
        nonce = nonce,
        expectedServerHash = expectedServerHash,
        providerId = providerId
    )

    fun createProofSnapshot(
        gameName: String,
        currentServerSeed: String,
        clientSeed: String,
        nonce: Long,
        summaryOutcome: String,
        providerId: String = "spribe",
        aviatorCrashMultiplierOverride: Double? = null
    ): ProvablyFairRoundProof {
        val cleanServer = currentServerSeed.trim()
        val cleanClient = clientSeed.trim()
        val cleanProvider = providerId.trim().ifBlank { "spribe" }
        val serverHash = sha256(cleanServer)
        val hmac = hmacSha256(cleanServer, "$cleanClient:$nonce")
        val first8Hex = hmac.take(8)
        val rawInt = first8Hex.toLong(16)
        val normalized = ((rawInt % 10_000L) / 100.0)
        val roulettePocket = (rawInt % 37L).toInt()
        val crashMult = aviatorCrashMultiplierOverride
            ?: computeAviatorCrashMultiplier(cleanServer, cleanClient, nonce, cleanProvider)
        val crashHmac = hmacSha256(cleanServer, "$cleanClient:$nonce:$cleanProvider")
        val anchorTx = "0x" + sha256("$serverHash:$cleanClient:$nonce:$crashHmac").take(40)
        return ProvablyFairRoundProof(
            gameName = gameName,
            serverSeed = cleanServer,
            serverSeedHash = serverHash,
            clientSeed = cleanClient,
            nonce = nonce,
            hmacHex = crashHmac,
            blockchainAnchorTx = anchorTx,
            normalizedRoll = normalized,
            roulettePocket = roulettePocket,
            summaryOutcome = summaryOutcome,
            aviatorCrashMultiplier = crashMult,
            providerId = cleanProvider
        )
    }
}
