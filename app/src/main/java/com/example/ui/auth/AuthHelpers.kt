package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Returns the installed APK signing SHA-1 formatted like AA:BB:CC:... for diagnostics. */
fun getInstalledAppSha1(context: Context): String? = runCatching {
    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNING_CERTIFICATES,
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNATURES,
        )
    }
    val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
    } else {
        @Suppress("DEPRECATION")
        pkgInfo.signatures?.firstOrNull()?.toByteArray()
    } ?: return@runCatching null

    val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
    digest.joinToString(":") { "%02X".format(it) }
}.getOrNull()

suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
    val auth = FirebaseAuth.getInstance()
    auth.currentUser?.let { return it }
    val activity = context.findActivity() ?: return null
    val credentialManager = CredentialManager.create(context)
    val webClientId = context.getString(R.string.default_web_client_id)

    val googleIdOption = GetGoogleIdOption.Builder()
        .setServerClientId(webClientId)
        .setFilterByAuthorizedAccounts(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            auth.signInWithCredential(firebaseCred).await().user
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

suspend fun signInWithGoogle(context: Context): Result<FirebaseUser> {
    val activity = context.findActivity()
        ?: return Result.failure(IllegalStateException("Google সাইন ইন চালু করা যায়নি।"))
    val auth = FirebaseAuth.getInstance()
    val credentialManager = CredentialManager.create(context)
    val webClientId = context.getString(R.string.default_web_client_id)

    // Primary interactive button option (1 option per request)
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
        .build()

    return try {
        val result = try {
            credentialManager.getCredential(activity, primaryRequest)
        } catch (e: NoCredentialException) {
            Log.w("AuthError", "NoCredentialException with GetSignInWithGoogleOption, trying GetGoogleIdOption", e)
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(
                    GetGoogleIdOption.Builder()
                        .setServerClientId(webClientId)
                        .setFilterByAuthorizedAccounts(false)
                        .build()
                )
                .build()
            credentialManager.getCredential(activity, fallbackRequest)
        }

        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val user = auth.signInWithCredential(firebaseCred).await().user
            if (user != null) {
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("সাইন ইন সম্পন্ন হয়নি।"))
            }
        } else {
            Result.failure(IllegalStateException("অসমর্থিত অ্যাকাউন্ট তথ্য।"))
        }
    } catch (e: GetCredentialCancellationException) {
        val rawMsg = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
        Log.e("AuthError", "GetCredentialCancellationException: type=${e.type} msg=$rawMsg", e)
        val installedSha1 = getInstalledAppSha1(context)
        val shaHint = if (!installedSha1.isNullOrBlank()) "\nAPK SHA-1: $installedSha1" else ""
        val isConfigError = rawMsg.contains("28444") ||
            rawMsg.contains("Developer console", ignoreCase = true) ||
            rawMsg.contains("not set up", ignoreCase = true) ||
            rawMsg.contains("reauth", ignoreCase = true)
        val displayMsg = when {
            isConfigError -> "Firebase SHA-1 মিলছে না ($rawMsg)।$shaHint"
            rawMsg.isNotBlank() && !rawMsg.contains("canceled by the user", ignoreCase = true) ->
                "সাইন ইন সম্পন্ন হয়নি ($rawMsg)।$shaHint"
            else -> "সাইন ইন বাতিল করা হয়েছে।$shaHint"
        }
        Result.failure(IllegalStateException(displayMsg))
    } catch (e: GetCredentialException) {
        val rawMsg = e.errorMessage?.toString().orEmpty().ifBlank { e.message.orEmpty() }
        Log.e("AuthError", "GetCredentialException: type=${e.type} msg=$rawMsg", e)
        val installedSha1 = getInstalledAppSha1(context)
        val shaHint = if (!installedSha1.isNullOrBlank()) "\nAPK SHA-1: $installedSha1" else ""
        Result.failure(IllegalStateException("Google সাইন ইন ত্রুটি (${e.type}): $rawMsg$shaHint"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("AuthError", "Sign-in failed", e)
        Result.failure(IllegalStateException(e.message ?: "সাইন ইন করতে সমস্যা হয়েছে।"))
    }
}

suspend fun signOutGoogle(context: Context) {
    withContext(NonCancellable) {
        val credentialManager = CredentialManager.create(context)
        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
        FirebaseAuth.getInstance().signOut()
    }
}
