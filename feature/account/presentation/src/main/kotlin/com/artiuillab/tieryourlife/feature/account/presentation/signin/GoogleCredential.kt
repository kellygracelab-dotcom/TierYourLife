package com.artiuillab.tieryourlife.feature.account.presentation.signin

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.account.domain.signin.GoogleWebClientId
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

sealed interface GoogleCredentialResult {
    data class Token(val idToken: String) : GoogleCredentialResult
    data object Cancelled : GoogleCredentialResult
    data object NoGoogleAccount : GoogleCredentialResult
    data object Unavailable : GoogleCredentialResult
}

/**
 * Lives in the presentation layer because it opens a system sheet and needs the
 * activity showing it.
 */
interface GoogleCredential {
    suspend fun request(context: Context): GoogleCredentialResult
}

@Singleton
class CredentialManagerGoogleCredential @Inject constructor(
    @GoogleWebClientId private val webClientId: String,
) : GoogleCredential {

    override suspend fun request(context: Context): GoogleCredentialResult {
        return runSuspendCatching {
            val response = CredentialManager.create(context).getCredential(
                context = context,
                request = googleButtonSignInRequest(webClientId),
            )
            GoogleCredentialResult.Token(GoogleIdTokenCredential.createFrom(response.credential.data).idToken)
        }.getOrElse { e ->
            when (e) {
                is GetCredentialCancellationException -> GoogleCredentialResult.Cancelled
                is NoCredentialException -> GoogleCredentialResult.NoGoogleAccount
                else -> {
                    Timber.w(e, "The account picker failed")
                    GoogleCredentialResult.Unavailable
                }
            }
        }
    }
}

internal fun googleButtonSignInRequest(webClientId: String): GetCredentialRequest {
    // Every caller arrives from an explicit button, not an automatic bottom sheet.
    val option = GetSignInWithGoogleOption.Builder(webClientId).build()
    return GetCredentialRequest.Builder().addCredentialOption(option).build()
}
