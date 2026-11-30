package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Real SMS OTP helper powered by Firebase Authentication (`PhoneAuthProvider`).
 */
object FirebasePhoneOtpHelper {

    fun sendSmsOtp(
        activity: Activity,
        mobile10Digits: String,
        onCodeSent: (verificationId: String) -> Unit,
        onAutoVerified: () -> Unit,
        onFailed: (String) -> Unit
    ) {
        val cleanDigits = mobile10Digits.filter { it.isDigit() }.takeLast(10)
        if (cleanDigits.length != 10) {
            onFailed("Kripya sahi 10-digit mobile number dalein")
            return
        }

        val auth = try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            onFailed(e.localizedMessage ?: "Firebase Auth initialize nahi ho paaya")
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                auth.signInWithCredential(credential)
                    .addOnSuccessListener { onAutoVerified() }
                    .addOnFailureListener { e ->
                        onFailed(e.localizedMessage ?: "SMS auto-verification failed")
                    }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                onFailed(
                    e.localizedMessage
                        ?: "SMS OTP send nahi ho paaya. Firebase Console me Phone Auth enable check karein."
                )
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId)
            }
        }

        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber("+91$cleanDigits")
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    fun verifySmsOtpCode(
        verificationId: String,
        otpCode: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val cleanCode = otpCode.trim()
        if (verificationId.isBlank()) {
            onResult(Result.failure(Exception("Pehle 'Send OTP' par click karein")))
            return
        }
        if (cleanCode.length < 4) {
            onResult(Result.failure(Exception("Kripya SMS par aaya 6-digit OTP dalein")))
            return
        }

        val auth = try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            onResult(Result.failure(e))
            return
        }

        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        auth.signInWithCredential(credential)
            .addOnSuccessListener {
                onResult(Result.success(Unit))
            }
            .addOnFailureListener { e ->
                onResult(
                    Result.failure(
                        Exception(e.localizedMessage ?: "Galat ya expire OTP! Sahi SMS OTP dalein.")
                    )
                )
            }
    }
}
