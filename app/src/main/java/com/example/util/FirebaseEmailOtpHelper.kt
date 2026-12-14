package com.example.util

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Real Firebase Authentication Email Verification & Password Reset helper.
 * Supports Google's built-in Firebase Auth email verification and reset flows without third-party servers.
 */
object FirebaseEmailOtpHelper {

    suspend fun sendFirebaseVerificationEmail(
        email: String,
        password: String,
        purpose: String
    ): Result<String> = suspendCancellableCoroutine { cont ->
        val cleanEmail = email.trim()
        if (!GmailAlertSender.isValidEmail(cleanEmail)) {
            cont.resume(Result.failure(Exception("Kripya sahi Gmail ID dalein (e.g. name@gmail.com)")))
            return@suspendCancellableCoroutine
        }

        val auth = try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            cont.resume(Result.failure(Exception(e.localizedMessage ?: "Firebase Auth initialize nahi ho paaya")))
            return@suspendCancellableCoroutine
        }

        if (purpose.equals("FORGOT_PASSWORD", ignoreCase = true) ||
            (purpose.equals("TEST", ignoreCase = true) && password.isBlank())
        ) {
            auth.sendPasswordResetEmail(cleanEmail)
                .addOnSuccessListener {
                    if (cont.isActive) {
                        val msg = if (purpose.equals("TEST", ignoreCase = true)) {
                            "✅ Firebase Auth Test Email $cleanEmail par bhej diya gaya! (Registered user inbox/spam check karein)"
                        } else {
                            "✅ Firebase Password Reset email $cleanEmail par bhej diya gaya hai! Gmail inbox check karein."
                        }
                        cont.resume(Result.success(msg))
                    }
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) {
                        cont.resume(Result.failure(Exception(formatFirebaseAuthError(e))))
                    }
                }
            return@suspendCancellableCoroutine
        }

        val current = auth.currentUser
        if (current != null && current.email.equals(cleanEmail, ignoreCase = true)) {
            if (current.isEmailVerified) {
                cont.resume(Result.success("✅ Gmail ($cleanEmail) Firebase par pehle se verified hai!"))
                return@suspendCancellableCoroutine
            }
            current.sendEmailVerification()
                .addOnSuccessListener {
                    if (cont.isActive) {
                        cont.resume(
                            Result.success(
                                "✅ Firebase Verification link $cleanEmail par bheja gaya hai! Gmail me link click karke Verify dabayein."
                            )
                        )
                    }
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) {
                        cont.resume(Result.failure(Exception(formatFirebaseAuthError(e))))
                    }
                }
            return@suspendCancellableCoroutine
        }

        val cleanPassword = password.trim()
        if (cleanPassword.length < 6) {
            cont.resume(
                Result.failure(
                    Exception(
                        "Firebase Auth Verification ke liye kam se kam 6-character Password dalein — ya Admin Panel me Direct Gmail SMTP / Email API se 4/6-digit OTP chunein."
                    )
                )
            )
            return@suspendCancellableCoroutine
        }

        auth.createUserWithEmailAndPassword(cleanEmail, cleanPassword)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user == null) {
                    if (cont.isActive) cont.resume(Result.failure(Exception("Firebase user session unavailable")))
                    return@addOnSuccessListener
                }
                user.sendEmailVerification()
                    .addOnSuccessListener {
                        if (cont.isActive) {
                            cont.resume(
                                Result.success(
                                    "✅ Firebase Verification Email $cleanEmail par bhej diya gaya! Gmail me link par click karein."
                                )
                            )
                        }
                    }
                    .addOnFailureListener { e ->
                        if (cont.isActive) {
                            cont.resume(Result.failure(Exception(formatFirebaseAuthError(e))))
                        }
                    }
            }
            .addOnFailureListener { createErr ->
                if (createErr is FirebaseAuthUserCollisionException) {
                    auth.signInWithEmailAndPassword(cleanEmail, cleanPassword)
                        .addOnSuccessListener { signInRes ->
                            val user = signInRes.user
                            if (user == null) {
                                if (cont.isActive) cont.resume(Result.failure(Exception("Firebase user session unavailable")))
                                return@addOnSuccessListener
                            }
                            if (user.isEmailVerified) {
                                if (cont.isActive) {
                                    cont.resume(Result.success("✅ Gmail ($cleanEmail) Firebase par pehle se verified hai!"))
                                }
                                return@addOnSuccessListener
                            }
                            user.sendEmailVerification()
                                .addOnSuccessListener {
                                    if (cont.isActive) {
                                        cont.resume(
                                            Result.success(
                                                "✅ Firebase Verification Email $cleanEmail par bhej diya gaya! Link verify karke app me confirm karein."
                                            )
                                        )
                                    }
                                }
                                .addOnFailureListener { e ->
                                    if (cont.isActive) {
                                        cont.resume(Result.failure(Exception(formatFirebaseAuthError(e))))
                                    }
                                }
                        }
                        .addOnFailureListener { signInErr ->
                            if (cont.isActive) {
                                val msg = if (signInErr is FirebaseAuthInvalidCredentialsException) {
                                    "Firebase account password match nahi hua"
                                } else {
                                    formatFirebaseAuthError(signInErr)
                                }
                                cont.resume(Result.failure(Exception(msg)))
                            }
                        }
                } else if (cont.isActive) {
                    cont.resume(Result.failure(Exception(formatFirebaseAuthError(createErr))))
                }
            }
    }

    private fun formatFirebaseAuthError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ->
                "Firebase Console -> Authentication -> Sign-in method me 'Email/Password' ON karein (ya Admin Panel me Direct Gmail SMTP / Email API chunein)."
            raw.contains("TOO_MANY_REQUESTS", ignoreCase = true) ->
                "Bahut zyada requests bheji gayi hain. Thodi der baad try karein."
            else -> raw.ifBlank { "Firebase Auth email fail hua. Firebase Console me Email/Password enable check karein." }
        }
    }

    suspend fun reloadAndCheckEmailVerified(expectedEmail: String): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            val cleanEmail = expectedEmail.trim()
            val auth = try {
                FirebaseAuth.getInstance()
            } catch (e: Exception) {
                cont.resume(Result.failure(Exception(e.localizedMessage ?: "Firebase Auth unavailable")))
                return@suspendCancellableCoroutine
            }

            val user = auth.currentUser
            if (user == null || !user.email.equals(cleanEmail, ignoreCase = true)) {
                cont.resume(Result.failure(Exception("Pehle 'Send OTP / Verify Link' par click karein")))
                return@suspendCancellableCoroutine
            }

            user.reload()
                .addOnSuccessListener {
                    if (!cont.isActive) return@addOnSuccessListener
                    if (user.isEmailVerified) {
                        cont.resume(Result.success(Unit))
                    } else {
                        cont.resume(
                            Result.failure(
                                Exception("Gmail abhi verify nahi hua! Apne Gmail inbox me Firebase verification link par click karein.")
                            )
                        )
                    }
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) {
                        cont.resume(Result.failure(Exception(e.localizedMessage ?: "Firebase email verification check failed")))
                    }
                }
        }
}
