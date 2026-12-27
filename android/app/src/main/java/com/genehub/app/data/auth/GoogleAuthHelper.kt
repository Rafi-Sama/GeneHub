package com.genehub.app.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.genehub.app.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

sealed interface GoogleAuthResult {
    data class Success(val firebaseIdToken: String) : GoogleAuthResult
    data object Cancelled : GoogleAuthResult
    data class Error(val message: String) : GoogleAuthResult
}

object GoogleAuthHelper {
    suspend fun signInAndGetFirebaseIdToken(context: Context): GoogleAuthResult {
        val activity = context.findActivity()
            ?: return GoogleAuthResult.Error("Unable to open Google sign-in from this screen.")

        val serverClientId = runCatching {
            activity.getString(R.string.default_web_client_id)
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return GoogleAuthResult.Error("Google Sign-In is not configured for this build.")

        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                request = request,
                context = activity
            )
            val credential = response.credential
            if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return GoogleAuthResult.Error("Unsupported credential returned by Google.")
            }

            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).await()
            val firebaseIdToken = authResult.user?.getIdToken(false)?.await()?.token

            if (firebaseIdToken.isNullOrBlank()) {
                GoogleAuthResult.Error("Could not obtain Firebase ID token.")
            } else {
                GoogleAuthResult.Success(firebaseIdToken)
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleAuthResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleAuthResult.Error("No Google account available on this device. Add a Google account or verify your SHA-1 fingerprint in Firebase Console.")
        } catch (e: GoogleIdTokenParsingException) {
            GoogleAuthResult.Error("Invalid Google ID token: ${e.message ?: "parse failed"}")
        } catch (e: GetCredentialException) {
            GoogleAuthResult.Error(e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: "Google sign-in failed.")
        } catch (e: Exception) {
            GoogleAuthResult.Error(e.message ?: "Google sign-in failed.")
        }
    }

    suspend fun signOut(context: Context? = null) {
        runCatching { FirebaseAuth.getInstance().signOut() }
        if (context != null) {
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
