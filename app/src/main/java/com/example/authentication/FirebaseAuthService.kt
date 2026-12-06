package com.example.authentication

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.FirebaseConfigInspector
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.models.FirebaseConfigStatus
import com.example.models.UserProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirebaseAuthService(
    context: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AuthService {

    private val appContext = context.applicationContext
    private val credentialManager = CredentialManager.create(appContext)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val configStatus: FirebaseConfigStatus = FirebaseConfigInspector.inspect(appContext)

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Loading)
    override val sessionState: Flow<AuthSessionState> = _sessionState.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        if (user == null) {
            _sessionState.value = AuthSessionState.Unauthenticated
        } else {
            serviceScope.launch {
                loadProfileForUser(user)
            }
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    override suspend fun attemptSilentSignIn(): Result<Unit> {
        val current = auth.currentUser
        if (current != null) {
            loadProfileForUser(current)
            return Result.success(Unit)
        }
        val clientId = try {
            appContext.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            _sessionState.value = AuthSessionState.Unauthenticated
            return Result.failure(e)
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(appContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                Result.success(Unit)
            } else {
                _sessionState.value = AuthSessionState.Unauthenticated
                Result.failure(IllegalStateException("Unexpected credential type"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _sessionState.value = AuthSessionState.Unauthenticated
            Result.failure(IllegalStateException("No saved credential"))
        }
    }

    override suspend fun signInWithGoogle(activityContext: Context): Result<Unit> {
        val clientId = try {
            appContext.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            return Result.failure(
                IllegalStateException("Google Sign-In configuration missing: default_web_client_id not found", e)
            )
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val activity = activityContext as? Activity
                ?: return Result.failure(IllegalArgumentException("Activity context required for Google Sign-In"))
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                val signedUser = authResult.user
                if (signedUser != null) {
                    loadProfileForUser(signedUser)
                }
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type"))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    override suspend fun refreshProfileSession(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        loadProfileForUser(user)
        return Result.success(Unit)
    }

    override suspend fun signOut(): Result<Unit> {
        val uid = auth.currentUser?.uid
        withContext(NonCancellable) {
            if (!uid.isNullOrBlank()) {
                try {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "online" to false,
                            "lastSeen" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                    // Best-effort presence update before sign-out
                }
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
                _sessionState.value = AuthSessionState.Unauthenticated
            }
        }
        return Result.success(Unit)
    }

    private suspend fun loadProfileForUser(user: FirebaseUser) {
        val uid = user.uid
        val path = "users/$uid"
        try {
            val snapshot = db.collection("users").document(uid).get().await()
            if (!snapshot.exists()) {
                _sessionState.value = AuthSessionState.NeedsProfileSetup(
                    uid = uid,
                    email = user.email.orEmpty(),
                    suggestedDisplayName = user.displayName.orEmpty(),
                    suggestedPhotoUrl = user.photoUrl?.toString().orEmpty()
                )
                return
            }

            val profile = UserProfile(
                uid = snapshot.getString("uid") ?: uid,
                username = snapshot.getString("username").orEmpty(),
                usernameLower = snapshot.getString("usernameLower").orEmpty(),
                displayName = snapshot.getString("displayName").orEmpty(),
                photoUrl = snapshot.getString("photoUrl").orEmpty(),
                email = user.email.orEmpty(),
                createdAtMillis = snapshot.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDate()?.time ?: 0L,
                lastSeenMillis = snapshot.getTimestamp("lastSeen", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDate()?.time ?: 0L,
                online = snapshot.getBoolean("online") ?: true,
                profileCompleted = snapshot.getBoolean("profileCompleted") ?: false
            )

            if (!profile.profileCompleted || profile.username.isBlank()) {
                _sessionState.value = AuthSessionState.NeedsProfileSetup(
                    uid = uid,
                    email = user.email.orEmpty(),
                    suggestedDisplayName = profile.displayName.ifBlank { user.displayName.orEmpty() },
                    suggestedPhotoUrl = profile.photoUrl.ifBlank { user.photoUrl?.toString().orEmpty() }
                )
                return
            }

            _sessionState.value = AuthSessionState.Authenticated(profile)

            // Update online presence best-effort
            try {
                db.collection("users").document(uid).update(
                    mapOf(
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
                // Non-fatal when offline
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            _sessionState.value = AuthSessionState.NeedsProfileSetup(
                uid = uid,
                email = user.email.orEmpty(),
                suggestedDisplayName = user.displayName.orEmpty(),
                suggestedPhotoUrl = user.photoUrl?.toString().orEmpty()
            )
        }
    }

    private companion object {
        const val TAG = "Auth"
    }
}
