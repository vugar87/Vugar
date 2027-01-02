package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun isFirebaseInitialized(context: Context): Boolean = try {
    FirebaseApp.getApps(context.applicationContext).isNotEmpty()
} catch (_: Exception) {
    false
}

private fun resolveWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    return try {
        context.getString(resId).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

/**
 * Silent auto sign-in using GetGoogleIdOption (one option per request for API 36 safety).
 * Never blocks offline-first local usage if no authorized credential is present.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit = {}
) {
    if (!isFirebaseInitialized(context)) {
        onUnauthenticated()
        return
    }
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        onAuthSuccess(existing)
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onUnauthenticated()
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
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val result = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val user = result.user
                if (user != null) onAuthSuccess(user) else onUnauthenticated()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption exclusively (one option per request).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isFirebaseInitialized(context)) {
        onAuthError("Bulut yapılandırması eksik (google-services.json bulunamadı).")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Google ile giriş için etkinlik penceresi bulunamadı.")
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onAuthError("Google giriş yapılandırması eksik (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val result = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val user = result.user
                if (user != null) {
                    onAuthSuccess(user)
                } else {
                    onAuthError("Google hesabı doğrulanamadı.")
                }
            } else {
                onAuthError("Beklenmeyen kimlik bilgisi türü.")
            }
        } catch (e: GetCredentialCancellationException) {
            val detail = e.errorMessage?.toString()?.trim().orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: $detail (${e.message})", e)
            val isLikelyConfigError = detail.contains("28444") ||
                detail.contains("developer", ignoreCase = true) ||
                detail.contains("caller", ignoreCase = true) ||
                detail.contains("sha", ignoreCase = true) ||
                detail.contains("reauth", ignoreCase = true) ||
                detail.contains("10:") ||
                detail.contains("16:")
            if (isLikelyConfigError) {
                onAuthError("Google giriş doğrulanamadı (SHA-1/OAuth): $detail")
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: androidx.credentials.exceptions.GetCredentialException) {
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: e.localizedMessage
            Log.e("Auth", "GetCredentialException [${e.type}]: $detail", e)
            onAuthError("Giriş hatası (${e.type.substringAfterLast('.')}): ${detail ?: "Bilinmeyen hata"}")
        } catch (e: com.google.firebase.auth.FirebaseAuthException) {
            Log.e("Auth", "FirebaseAuthException [${e.errorCode}]: ${e.message}", e)
            onAuthError("Firebase giriş hatası (${e.errorCode}): ${e.localizedMessage ?: "Bilinmeyen hata"}")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError("Giriş başarısız: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    Firebase.auth.signOut()
                } catch (e: Exception) {
                    Log.w("Auth", "Firebase signOut skipped: ${e.message}")
                }
                onSignOutComplete()
            }
        }
    }
}
