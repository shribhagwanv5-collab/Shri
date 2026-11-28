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
    val timestamp: Long = System.currentTimeMillis()
)

data class ProvablyFairVerificationResult(
    val isServerHashValid: Boolean,
    val computedServerSeedHash: String,
    val computedHmacHex: String,
    val normalizedRoll: Double,
    val roulettePocket: Int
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

    fun verifyRound(
        serverSeed: String,
        clientSeed: String,
        nonce: Long,
        expectedServerHash: String
    ): ProvablyFairVerificationResult {
        val computedHash = sha256(serverSeed.trim())
        val hmac = hmacSha256(serverSeed.trim(), "${clientSeed.trim()}:$nonce")
        val first8Hex = hmac.take(8)
        val rawInt = first8Hex.toLong(16)
        val normalized = ((rawInt % 10_000L) / 100.0)
        val roulettePocket = (rawInt % 37L).toInt()
        return ProvablyFairVerificationResult(
            isServerHashValid = computedHash.equals(expectedServerHash.trim(), ignoreCase = true),
            computedServerSeedHash = computedHash,
            computedHmacHex = hmac,
            normalizedRoll = normalized,
            roulettePocket = roulettePocket
        )
    }

    fun createProofSnapshot(
        gameName: String,
        currentServerSeed: String,
        clientSeed: String,
        nonce: Long,
        summaryOutcome: String
    ): ProvablyFairRoundProof {
        val serverHash = sha256(currentServerSeed)
        val hmac = hmacSha256(currentServerSeed, "$clientSeed:$nonce")
        val first8Hex = hmac.take(8)
        val rawInt = first8Hex.toLong(16)
        val normalized = ((rawInt % 10_000L) / 100.0)
        val roulettePocket = (rawInt % 37L).toInt()
        val anchorTx = "0x" + sha256("$serverHash:$clientSeed:$nonce:$hmac").take(40)
        return ProvablyFairRoundProof(
            gameName = gameName,
            serverSeed = currentServerSeed,
            serverSeedHash = serverHash,
            clientSeed = clientSeed,
            nonce = nonce,
            hmacHex = hmac,
            blockchainAnchorTx = anchorTx,
            normalizedRoll = normalized,
            roulettePocket = roulettePocket,
            summaryOutcome = summaryOutcome
        )
    }
}
