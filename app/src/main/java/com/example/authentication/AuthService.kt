package com.example.authentication

import android.content.Context
import com.example.data.FirebaseConfigInspector
import com.example.models.FirebaseConfigStatus
import com.example.models.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class NeedsProfileSetup(
        val uid: String,
        val email: String,
        val suggestedDisplayName: String,
        val suggestedPhotoUrl: String
    ) : AuthSessionState
    data class Authenticated(val profile: UserProfile) : AuthSessionState
}

class FirebaseNotConfiguredException(
    message: String = "Firebase configuration (google-services.json) is missing."
) : IllegalStateException(message)

interface AuthService {
    val sessionState: Flow<AuthSessionState>
    val configStatus: FirebaseConfigStatus
    suspend fun attemptSilentSignIn(): Result<Unit>
    suspend fun signInWithGoogle(activityContext: Context): Result<Unit>
    suspend fun refreshProfileSession(): Result<Unit>
    suspend fun signOut(): Result<Unit>
}

class UnconfiguredFirebaseAuthService(
    context: Context
) : AuthService {
    override val configStatus: FirebaseConfigStatus =
        FirebaseConfigInspector.inspect(context.applicationContext)

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Unauthenticated)
    override val sessionState: Flow<AuthSessionState> = _sessionState.asStateFlow()

    override suspend fun attemptSilentSignIn(): Result<Unit> {
        _sessionState.value = AuthSessionState.Unauthenticated
        return Result.failure(FirebaseNotConfiguredException())
    }

    override suspend fun signInWithGoogle(activityContext: Context): Result<Unit> {
        _sessionState.value = AuthSessionState.Unauthenticated
        return Result.failure(FirebaseNotConfiguredException())
    }

    override suspend fun refreshProfileSession(): Result<Unit> {
        return Result.failure(FirebaseNotConfiguredException())
    }

    override suspend fun signOut(): Result<Unit> {
        _sessionState.value = AuthSessionState.Unauthenticated
        return Result.success(Unit)
    }
}
