package com.example.vocards.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException

/** Outcome of a Google sign-in attempt. */
sealed interface GoogleSignInResult {
    data class Success(val idToken: String, val email: String?) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Failure(val message: String) : GoogleSignInResult
}

/**
 * Google sign-in through Credential Manager (replaces the deprecated GoogleSignIn API).
 *
 * [context] must be an Activity context so the system sheet can be shown.
 * [webClientId] is the OAuth *web* client ID from the Firebase project.
 */
object GoogleSignInHelper {

    suspend fun signIn(context: Context, webClientId: String): GoogleSignInResult {
        if (webClientId.isBlank()) return GoogleSignInResult.Failure("Google sign-in is not configured.")

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()

        return try {
            val response = CredentialManager.create(context).getCredential(context, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInResult.Success(google.idToken, google.id.takeIf { it.contains("@") })
            } else {
                GoogleSignInResult.Failure("Unsupported credential type.")
            }
        } catch (e: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            GoogleSignInResult.Failure("No Google account found on this device.")
        } catch (e: GoogleIdTokenParsingException) {
            GoogleSignInResult.Failure("Received an invalid Google credential.")
        } catch (e: GetCredentialException) {
            GoogleSignInResult.Failure("Google sign-in failed: ${e.message ?: e.type}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GoogleSignInResult.Failure("Google sign-in failed: ${e.message}")
        }
    }
}
