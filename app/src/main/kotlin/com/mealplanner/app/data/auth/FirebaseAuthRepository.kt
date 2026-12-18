package com.mealplanner.app.data.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.mealplanner.app.R
import com.mealplanner.app.domain.model.AuthUser
import com.mealplanner.app.domain.repository.AuthRepository
import com.mealplanner.app.domain.repository.GoogleSignInResult
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val firebaseAuth: FirebaseAuth = Firebase.auth
) : AuthRepository {

    override val currentUser: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.toDomain())
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override fun getCurrentUserSnapshot(): AuthUser? = firebaseAuth.currentUser?.toDomain()

    override suspend fun signInWithGoogle(activityContext: Context): GoogleSignInResult {
        val webClientId = activityContext.getString(R.string.default_web_client_id)
        val credentialManager = CredentialManager.create(activityContext)

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = try {
                credentialManager.getCredential(activityContext, request)
            } catch (_: NoCredentialException) {
                val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(signInWithGoogleOption)
                    .build()
                credentialManager.getCredential(activityContext, fallbackRequest)
            }

            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return GoogleSignInResult.Error("Unerwarteter Anmelde-Typ vom Google-Konto.")
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(
                googleIdTokenCredential.idToken,
                null
            )
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val signedInUser = authResult.user?.toDomain()
                ?: return GoogleSignInResult.Error("Anmeldung fehlgeschlagen (kein Nutzerprofil).")

            GoogleSignInResult.Success(signedInUser)
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (e: GoogleIdTokenParsingException) {
            GoogleSignInResult.Error("Google ID-Token ungültig: ${e.localizedMessage ?: "Unbekannt"}")
        } catch (e: GetCredentialException) {
            GoogleSignInResult.Error(
                e.errorMessage?.toString()
                    ?: "Google-Anmeldung nicht möglich. Bitte erneut versuchen."
            )
        } catch (e: Exception) {
            GoogleSignInResult.Error(
                e.localizedMessage ?: "Anmeldung fehlgeschlagen. Bitte Netzwerkverbindung prüfen."
            )
        }
    }

    override suspend fun signOut(context: Context) {
        firebaseAuth.signOut()
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private fun FirebaseUser.toDomain(): AuthUser = AuthUser(
        uid = uid,
        displayName = displayName,
        email = email,
        photoUrl = photoUrl?.toString()
    )
}
