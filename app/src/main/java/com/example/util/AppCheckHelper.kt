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

@Volatile
var lastFirebaseInitError: String? = null
    private set

private fun readStringResourceDirectOrByName(context: Context, resId: Int, name: String): String {
    val direct = try {
        context.getString(resId).trim()
    } catch (_: Exception) {
        ""
    }
    if (direct.isNotBlank()) return direct
    return try {
        val id = context.resources.getIdentifier(name, "string", context.packageName)
        if (id != 0) context.getString(id).trim() else ""
    } catch (_: Exception) {
        ""
    }
}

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
            lastFirebaseInitError = null
            true
        } else {
            val initialized = try {
                FirebaseApp.initializeApp(appCtx)
            } catch (e: Exception) {
                lastFirebaseInitError = "default init: ${e.message}"
                null
            }
            if (initialized != null || FirebaseApp.getApps(appCtx).isNotEmpty()) {
                lastFirebaseInitError = null
                true
            } else {
                val appId = readStringResourceDirectOrByName(appCtx, R.string.google_app_id, "google_app_id")
                val apiKey = readStringResourceDirectOrByName(appCtx, R.string.google_api_key, "google_api_key")
                val projectId = readStringResourceDirectOrByName(appCtx, R.string.project_id, "project_id")
                val gcmSenderId = readStringResourceDirectOrByName(appCtx, R.string.gcm_defaultSenderId, "gcm_defaultSenderId")
                val storageBucket = readStringResourceDirectOrByName(appCtx, R.string.google_storage_bucket, "google_storage_bucket")
                val databaseUrl = readStringResourceSafe(appCtx, "firebase_database_url")
                // Keep direct references to remaining Firebase resources so R8 resource shrinking never drops them
                readStringResourceDirectOrByName(appCtx, R.string.default_web_client_id, "default_web_client_id")
                readStringResourceDirectOrByName(appCtx, R.string.firestore_database_id, "firestore_database_id")
                if (appId.isNotBlank() && apiKey.isNotBlank()) {
                    val optionsBuilder = FirebaseOptions.Builder()
                        .setApplicationId(appId)
                        .setApiKey(apiKey)
                    if (projectId.isNotBlank()) optionsBuilder.setProjectId(projectId)
                    if (gcmSenderId.isNotBlank()) optionsBuilder.setGcmSenderId(gcmSenderId)
                    if (storageBucket.isNotBlank()) optionsBuilder.setStorageBucket(storageBucket)
                    if (databaseUrl.isNotBlank()) optionsBuilder.setDatabaseUrl(databaseUrl)
                    FirebaseApp.initializeApp(appCtx, optionsBuilder.build())
                    val ok = FirebaseApp.getApps(appCtx).isNotEmpty()
                    if (ok) {
                        lastFirebaseInitError = null
                    } else if (lastFirebaseInitError == null) {
                        lastFirebaseInitError = "FirebaseApp.initializeApp(options) did not register default app"
                    }
                    ok
                } else {
                    lastFirebaseInitError = "Missing Firebase config (appId=${appId.isNotBlank()}, apiKey=${apiKey.isNotBlank()})"
                    Log.e(TAG, lastFirebaseInitError!!)
                    false
                }
            }
        }
    } catch (e: Exception) {
        lastFirebaseInitError = e.localizedMessage ?: e.javaClass.simpleName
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
