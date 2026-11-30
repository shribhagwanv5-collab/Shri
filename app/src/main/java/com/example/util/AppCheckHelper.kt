package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var appCheckConfigured: Boolean = false

private fun readStringResourceSafe(context: Context, name: String): String {
    return try {
        val resId = context.resources.getIdentifier(name, "string", context.packageName)
        if (resId != 0) context.getString(resId).trim() else ""
    } catch (_: Exception) {
        ""
    }
}

/**
 * Ensures the default [FirebaseApp] is initialized even in release/shrunk APK builds where
 * dynamic resource lookup in FirebaseInitProvider may need explicit fallback initialization.
 */
fun ensureFirebaseInitialized(context: Context): Boolean {
    val appCtx = context.applicationContext ?: context
    return try {
        if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
            true
        } else {
            val initialized = FirebaseApp.initializeApp(appCtx)
            if (initialized != null || FirebaseApp.getApps(appCtx).isNotEmpty()) {
                true
            } else {
                val appId = readStringResourceSafe(appCtx, "google_app_id")
                val apiKey = readStringResourceSafe(appCtx, "google_api_key")
                val projectId = readStringResourceSafe(appCtx, "project_id")
                val gcmSenderId = readStringResourceSafe(appCtx, "gcm_defaultSenderId")
                val storageBucket = readStringResourceSafe(appCtx, "google_storage_bucket")
                val databaseUrl = readStringResourceSafe(appCtx, "firebase_database_url")
                if (appId.isNotBlank() && apiKey.isNotBlank()) {
                    val optionsBuilder = FirebaseOptions.Builder()
                        .setApplicationId(appId)
                        .setApiKey(apiKey)
                    if (projectId.isNotBlank()) optionsBuilder.setProjectId(projectId)
                    if (gcmSenderId.isNotBlank()) optionsBuilder.setGcmSenderId(gcmSenderId)
                    if (storageBucket.isNotBlank()) optionsBuilder.setStorageBucket(storageBucket)
                    if (databaseUrl.isNotBlank()) optionsBuilder.setDatabaseUrl(databaseUrl)
                    FirebaseApp.initializeApp(appCtx, optionsBuilder.build()) != null ||
                        FirebaseApp.getApps(appCtx).isNotEmpty()
                } else {
                    Log.e(TAG, "Firebase resources missing (google_app_id / google_api_key).")
                    false
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize FirebaseApp", e)
        false
    }
}

fun configureAppCheckIfNeeded(context: Context) {
    if (!appCheckConfigured || FirebaseApp.getApps(context.applicationContext ?: context).isEmpty()) {
        configureAppCheck(context, null)
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext ?: context
    try {
        if (!ensureFirebaseInitialized(appCtx)) {
            Log.e(TAG, "Skipping App Check setup because FirebaseApp is not initialized.")
            return
        }

        val firebaseApp = FirebaseApp.getInstance()
        val firebaseAppCheck = FirebaseAppCheck.getInstance(firebaseApp)

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appCtx.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Must use commit() synchronously before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            firebaseAppCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckConfigured = true
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val siteKey = try {
                appCtx.getString(R.string.recaptcha_site_key).trim()
            } catch (_: Exception) {
                readStringResourceSafe(appCtx, RECAPTCHA_SITE_KEY_RES)
            }
            if (siteKey.isNotBlank()) {
                firebaseAppCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                appCheckConfigured = true
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.e(TAG, "recaptcha_site_key string resource is blank or missing.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
