package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val AUTH_TAG = "CloudMindAuth"
private const val SILENT_SIGN_IN_TIMEOUT_MS = 4_000L
private const val TOKEN_WARMUP_TIMEOUT_MS = 5_000L
private const val CLEAR_CREDENTIAL_TIMEOUT_MS = 3_000L

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptSilentGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onFinish: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onFinish()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onFinish()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        var succeeded = false
        try {
            val signedIn = withTimeoutOrNull(SILENT_SIGN_IN_TIMEOUT_MS) {
                val credential = credentialManager.getCredential(activity, request).credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                        .await()
                    val signedInUser = authResult.user
                    if (signedInUser != null) {
                        try {
                            signedInUser.getIdToken(false).await()
                        } catch (tokenErr: Exception) {
                            Log.w(AUTH_TAG, "Silent sign-in token warm-up failed: ${tokenErr.message}")
                        }
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
            if (signedIn == true || Firebase.auth.currentUser != null) {
                succeeded = true
                onSuccess()
            } else if (signedIn == null) {
                Log.w(AUTH_TAG, "Silent sign-in timed out after ${SILENT_SIGN_IN_TIMEOUT_MS}ms")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(AUTH_TAG, "Silent sign-in skipped: ${e.message}")
        } finally {
            if (!succeeded) {
                onFinish()
            }
        }
    }
}

fun launchInteractiveGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to start Google Sign-In without an active screen.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google Sign-In configuration missing.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = try {
                credentialManager.getCredential(activity, request).credential
            } catch (e: NoCredentialException) {
                Log.w(AUTH_TAG, "GetSignInWithGoogleOption returned NoCredentialException; retrying with GetGoogleIdOption", e)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest).credential
            }

            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .await()
                val signedInUser = authResult.user
                if (signedInUser == null) {
                    onError("Google authentication succeeded, but no user session was created. Please try again.")
                    return@launch
                }
                try {
                    withTimeoutOrNull(TOKEN_WARMUP_TIMEOUT_MS) {
                        signedInUser.getIdToken(false).await()
                    }
                } catch (tokenErr: Exception) {
                    Log.w(AUTH_TAG, "Token warm-up after interactive sign-in failed: ${tokenErr.message}")
                }
                onSuccess()
            } else {
                onError("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            val raw = e.localizedMessage.orEmpty()
            val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
            val friendly = when {
                e is FirebaseNetworkException ->
                    "No internet connection or Firebase could not be reached. Check your connection and try again."
                e is FirebaseAuthInvalidUserException ->
                    "This account is no longer active or has been disabled. Please choose another Google account."
                authCode == "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Google Sign-In is disabled in Firebase Console. Enable it under Authentication → Sign-in method."
                authCode == "ERROR_USER_DISABLED" ->
                    "This account has been disabled in Firebase Authentication."
                raw.contains("28444") ||
                    raw.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    raw.contains("Developer console is not set up", ignoreCase = true) ||
                    raw.contains("10:") ->
                    "Google Sign-In isn't configured for this app build's SHA-1 fingerprint. Register the release/APK SHA-1 & SHA-256 in Firebase Console → Project Settings → Your Android app, then download an updated google-services.json."
                e is NoCredentialException ->
                    "No Google account credential is available on this device, or this build's SHA-1 isn't registered in Firebase."
                else -> raw.ifBlank { "Sign-in failed. Please try again." }
            }
            onError(friendly)
        }
    }
}

fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(CLEAR_CREDENTIAL_TIMEOUT_MS) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}
