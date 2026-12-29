package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private val DEBUG_TOKEN_REGEX = Regex("""Debug token:\s*([0-9a-fA-F-]{8,})""")

@Volatile
private var appCheckProviderStatus: String = "Not initialized"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Must use commit() synchronously so DebugAppCheckProviderFactory reads the secret immediately.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckProviderStatus = "DebugAppCheckProviderFactory"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheckProviderStatus = "RecaptchaAppCheckProviderFactory"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    appCheckProviderStatus = "Missing blank recaptcha_site_key"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                appCheckProviderStatus = "Missing recaptcha_site_key resource"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        appCheckProviderStatus = "Init failed: ${e.localizedMessage ?: e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun readDebugAppCheckToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        prefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        Log.w(TAG, "Unable to read local debug App Check token: ${e.message}")
        null
    }
}

fun extractDebugTokenFromMessage(message: String): String? =
    DEBUG_TOKEN_REGEX.find(message)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

fun formatAppCheckDiagnostic(context: Context?, rawError: String): String {
    val cleanRaw = rawError.trim().take(260)
    return if (BuildConfig.DEBUG) {
        val token = context?.let(::readDebugAppCheckToken)
        if (!token.isNullOrBlank()) {
            "App Check rejected this Debug APK build.\n" +
                "Debug token: $token\n" +
                "Register this token in Firebase Console → App Check → Apps → Manage debug tokens, " +
                "or build a signed Release APK (uses reCAPTCHA Enterprise for all users)."
        } else {
            "App Check rejected this Debug APK build ($appCheckProviderStatus). " +
                "Add this device's debug token in Firebase Console → App Check → Apps → Manage debug tokens, " +
                "or build a signed Release APK (uses reCAPTCHA Enterprise for all users)."
        }
    } else {
        val detail = if (cleanRaw.isNotBlank()) "\nDetails: $cleanRaw" else ""
        "App Check attestation failed on this Release build ($appCheckProviderStatus). " +
            "Verify that reCAPTCHA Enterprise is enabled for this Android package & SHA-256 in Firebase Console → App Check → Apps, " +
            "and that Google Play Services is up to date.$detail"
    }
}
