package com.example.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object SecurityCryptoHelper {

    private const val PBKDF2_PREFIX = "PBKDF2_SHA256"
    private const val SHA256_PREFIX = "SHA256"
    private const val ENC_PREFIX = "ENCv1"
    private const val ENC_LOCAL_PREFIX = "ENCv1L"
    private const val PBKDF2_ITERATIONS = 10_000
    private const val KEYSTORE_ALIAS = "club51_vault_aes_v1"
    private const val APP_DOMAIN_PEPPER = "51CLUB_VIP_AES_KEY_MATERIAL_V1"
    private val secureRandom = SecureRandom()

    @Volatile
    private var cachedKeystoreKey: SecretKey? = null

    @Volatile
    private var keystoreUnavailable: Boolean = false

    private val fallbackKeyCache = ConcurrentHashMap<String, SecretKey>()

    fun generateSaltHex(byteLength: Int = 16): String {
        val bytes = ByteArray(byteLength.coerceAtLeast(8))
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun isHashedPin(stored: String?): Boolean {
        val value = stored?.trim().orEmpty()
        return value.startsWith("$PBKDF2_PREFIX:") || value.startsWith("$SHA256_PREFIX:")
    }

    fun hashPin(rawPin: String, saltHex: String = generateSaltHex()): String {
        val cleanPin = rawPin.trim()
        val cleanSalt = saltHex.ifBlank { generateSaltHex() }
        return try {
            val spec = PBEKeySpec(
                cleanPin.toCharArray(),
                hexToBytes(cleanSalt),
                PBKDF2_ITERATIONS,
                256
            )
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val derived = factory.generateSecret(spec).encoded
            "$PBKDF2_PREFIX:$PBKDF2_ITERATIONS:$cleanSalt:${bytesToHex(derived)}"
        } catch (_: Exception) {
            val digest = MessageDigest.getInstance("SHA-256")
            val input = "$cleanSalt:$cleanPin".toByteArray(Charsets.UTF_8)
            val hashed = digest.digest(input)
            "$SHA256_PREFIX:$cleanSalt:${bytesToHex(hashed)}"
        }
    }

    fun verifyPin(rawPin: String, stored: String?): Boolean {
        val cleanInput = rawPin.trim()
        val cleanStored = stored?.trim().orEmpty()
        if (cleanInput.isEmpty() || cleanStored.isEmpty()) return false

        return when {
            cleanStored.startsWith("$PBKDF2_PREFIX:") -> {
                val parts = cleanStored.split(":")
                if (parts.size != 4) return false
                val iterations = parts[1].toIntOrNull()?.coerceIn(1_000, 100_000) ?: return false
                val saltHex = parts[2]
                val expectedHex = parts[3]
                val computedHex = try {
                    val spec = PBEKeySpec(
                        cleanInput.toCharArray(),
                        hexToBytes(saltHex),
                        iterations,
                        256
                    )
                    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    bytesToHex(factory.generateSecret(spec).encoded)
                } catch (_: Exception) {
                    return false
                }
                constantTimeEquals(computedHex, expectedHex)
            }
            cleanStored.startsWith("$SHA256_PREFIX:") -> {
                val parts = cleanStored.split(":")
                if (parts.size != 3) return false
                val saltHex = parts[1]
                val expectedHex = parts[2]
                val digest = MessageDigest.getInstance("SHA-256")
                val computedHex = bytesToHex(digest.digest("$saltHex:$cleanInput".toByteArray(Charsets.UTF_8)))
                constantTimeEquals(computedHex, expectedHex)
            }
            else -> constantTimeEquals(cleanInput, cleanStored)
        }
    }

    fun encryptSensitive(plainText: String?, contextKey: String): String {
        val clean = plainText.orEmpty()
        if (clean.isBlank()) return ""
        if (clean.startsWith("$ENC_PREFIX:") || clean.startsWith("$ENC_LOCAL_PREFIX:")) return clean

        val aad = contextKey.trim().ifBlank { "default" }.toByteArray(Charsets.UTF_8)

        // Try hardware-backed AndroidKeyStore first; fall back cleanly in headless JVM/Robolectric
        val keystoreKey = getOrCreateKeystoreSecretKey()
        if (keystoreKey != null) {
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, keystoreKey)
                cipher.updateAAD(aad)
                val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
                val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
                val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
                return "$ENC_PREFIX:$ivB64:$dataB64"
            } catch (_: Exception) {
            }
        }

        return try {
            val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
            val fallbackKey = deriveFallbackAesKey(contextKey)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, fallbackKey, GCMParameterSpec(128, iv))
            cipher.updateAAD(aad)
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "$ENC_LOCAL_PREFIX:$ivB64:$dataB64"
        } catch (_: Exception) {
            clean
        }
    }

    fun decryptSensitive(stored: String?, contextKey: String): String {
        val raw = stored.orEmpty()
        if (raw.isBlank()) return ""

        val aad = contextKey.trim().ifBlank { "default" }.toByteArray(Charsets.UTF_8)

        if (raw.startsWith("$ENC_PREFIX:")) {
            val parts = raw.split(":", limit = 3)
            if (parts.size != 3) return ""
            val keystoreKey = getOrCreateKeystoreSecretKey() ?: return ""
            return try {
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, keystoreKey, GCMParameterSpec(128, iv))
                cipher.updateAAD(aad)
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            } catch (_: Exception) {
                ""
            }
        }

        if (raw.startsWith("$ENC_LOCAL_PREFIX:")) {
            val parts = raw.split(":", limit = 3)
            if (parts.size != 3) return ""
            return try {
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
                val fallbackKey = deriveFallbackAesKey(contextKey)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, fallbackKey, GCMParameterSpec(128, iv))
                cipher.updateAAD(aad)
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            } catch (_: Exception) {
                ""
            }
        }

        return raw
    }

    fun isSafeHttpsUrl(rawUrl: String?): Boolean {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isBlank() || candidate.length > 2048) return false
        if (candidate.any { it.isWhitespace() || it.code < 32 }) return false

        val lower = candidate.lowercase(Locale.US)
        if (!lower.startsWith("https://")) return false
        if (lower.contains("javascript:") || lower.contains("vbscript:") || lower.contains("data:")) {
            return false
        }

        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            return false
        }

        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.userInfo.isNullOrBlank()) return false

        val rawHost = uri.host?.trim()?.trim('[', ']')?.lowercase(Locale.US).orEmpty()
        if (rawHost.isBlank() || !rawHost.contains(".")) return false
        if (rawHost == "localhost" ||
            rawHost.endsWith(".localhost") ||
            rawHost.endsWith(".local") ||
            rawHost.endsWith(".internal") ||
            rawHost.endsWith(".lan") ||
            rawHost.endsWith(".home") ||
            rawHost == "metadata.google.internal"
        ) {
            return false
        }

        if (isBlockedIpLiteral(rawHost)) return false

        val port = uri.port
        if (port != -1 && port !in 1..65535) return false

        return true
    }

    fun containsUnsafePayload(raw: String?): Boolean {
        val text = raw.orEmpty()
        if (text.isBlank()) return false
        if (text.contains('\u0000')) return true

        val lower = text.lowercase(Locale.US)
        val unsafePatterns = listOf(
            "<script",
            "</script",
            "<iframe",
            "<svg",
            "javascript:",
            "vbscript:",
            "data:text/html",
            "onerror=",
            "onload=",
            "onclick=",
            "onfocus=",
            "eval(",
            "document.cookie",
            "../",
            "..\\",
            "; drop table",
            "union select",
            "' or '1'='1",
            "\" or \"1\"=\"1"
        )
        return unsafePatterns.any { lower.contains(it) }
    }

    fun sanitizeReferralToken(raw: String?, maxLen: Int = 24): String {
        val input = raw?.trim().orEmpty()
        if (input.isBlank() || containsUnsafePayload(input)) return ""
        val cleaned = input.replace(Regex("[^A-Za-z0-9_-]"), "").take(maxLen.coerceIn(4, 64))
        return if (cleaned.length >= 3) cleaned else ""
    }

    private fun isBlockedIpLiteral(host: String): Boolean {
        val ipv4Match = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(host)
        if (ipv4Match != null) {
            val octets = ipv4Match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
            if (octets.size != 4 || octets.any { it !in 0..255 }) return true
            val a = octets[0]
            val b = octets[1]
            return when {
                a == 0 -> true                                // 0.0.0.0/8
                a == 10 -> true                               // 10.0.0.0/8 private
                a == 127 -> true                              // 127.0.0.0/8 loopback
                a == 169 && b == 254 -> true                  // 169.254.0.0/16 link-local / metadata
                a == 172 && b in 16..31 -> true               // 172.16.0.0/12 private
                a == 192 && b == 168 -> true                  // 192.168.0.0/16 private
                a == 100 && b in 64..127 -> true              // 100.64.0.0/10 CGNAT
                a >= 224 -> true                              // Multicast & reserved
                else -> false
            }
        }

        if (host.contains(":")) {
            return try {
                val addr = InetAddress.getByName(host)
                when (addr) {
                    is Inet6Address -> {
                        addr.isLoopbackAddress ||
                            addr.isLinkLocalAddress ||
                            addr.isSiteLocalAddress ||
                            addr.isAnyLocalAddress ||
                            addr.isMulticastAddress ||
                            host.startsWith("fc", ignoreCase = true) ||
                            host.startsWith("fd", ignoreCase = true) ||
                            host.startsWith("fe80", ignoreCase = true) ||
                            host == "::1" ||
                            host == "::"
                    }
                    is Inet4Address -> {
                        addr.isLoopbackAddress ||
                            addr.isLinkLocalAddress ||
                            addr.isSiteLocalAddress ||
                            addr.isAnyLocalAddress
                    }
                    else -> true
                }
            } catch (_: Exception) {
                true
            }
        }
        return false
    }

    private fun getOrCreateKeystoreSecretKey(): SecretKey? {
        cachedKeystoreKey?.let { return it }
        if (keystoreUnavailable) return null
        return synchronized(this) {
            cachedKeystoreKey?.let { return it }
            if (keystoreUnavailable) return null
            try {
                val ks = KeyStore.getInstance("AndroidKeyStore")
                ks.load(null)
                val key = (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey) ?: run {
                    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                    val spec = KeyGenParameterSpec.Builder(
                        KEYSTORE_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                    keyGen.init(spec)
                    keyGen.generateKey()
                }
                cachedKeystoreKey = key
                key
            } catch (_: java.security.KeyStoreException) {
                keystoreUnavailable = true
                null
            } catch (_: java.security.NoSuchProviderException) {
                keystoreUnavailable = true
                null
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun deriveFallbackAesKey(contextKey: String): SecretKey {
        val normalized = contextKey.trim().ifBlank { "default" }
        return fallbackKeyCache.getOrPut(normalized) {
            val digest = MessageDigest.getInstance("SHA-256")
            val raw = "$APP_DOMAIN_PEPPER:$normalized".toByteArray(Charsets.UTF_8)
            val keyBytes = digest.digest(raw)
            SecretKeySpec(keyBytes, "AES")
        }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = if (hex.length % 2 == 0) hex else "0$hex"
        return ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toIntOrNull(16)?.toByte() ?: 0.toByte()
        }
    }
}
