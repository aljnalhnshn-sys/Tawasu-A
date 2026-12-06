package com.example.repositories

import com.example.authentication.FirebaseNotConfiguredException
import com.example.models.BlockRecord
import com.example.models.PublicUserSummary
import com.example.models.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface UserRepository {
    fun observeUserProfile(uid: String): Flow<UserProfile?>
    fun observeDirectoryUsers(currentUid: String, blockedUids: Set<String>): Flow<List<PublicUserSummary>>
    fun observeBlockedUsers(currentUid: String): Flow<List<BlockRecord>>
    suspend fun isUsernameAvailable(username: String, excludeUid: String? = null): Result<Boolean>
    suspend fun completeProfileSetup(
        uid: String,
        displayName: String,
        username: String,
        photoUrl: String,
        email: String
    ): Result<UserProfile>
    suspend fun updateProfile(uid: String, displayName: String, photoUrl: String): Result<Unit>
    suspend fun searchUsersByUsername(
        query: String,
        currentUid: String,
        blockedUids: Set<String>
    ): Result<List<PublicUserSummary>>
    suspend fun blockUser(currentUid: String, targetUser: PublicUserSummary): Result<Unit>
    suspend fun unblockUser(currentUid: String, targetUid: String): Result<Unit>
    suspend fun isBlockedBetween(uidA: String, uidB: String): Result<Boolean>
    suspend fun deleteAccountAndData(uid: String): Result<Unit>
}

class UnconfiguredUserRepository : UserRepository {
    override fun observeUserProfile(uid: String): Flow<UserProfile?> = flowOf(null)

    override fun observeDirectoryUsers(
        currentUid: String,
        blockedUids: Set<String>
    ): Flow<List<PublicUserSummary>> = flowOf(emptyList())

    override fun observeBlockedUsers(currentUid: String): Flow<List<BlockRecord>> = flowOf(emptyList())

    override suspend fun isUsernameAvailable(username: String, excludeUid: String?): Result<Boolean> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun completeProfileSetup(
        uid: String,
        displayName: String,
        username: String,
        photoUrl: String,
        email: String
    ): Result<UserProfile> = Result.failure(FirebaseNotConfiguredException())

    override suspend fun updateProfile(
        uid: String,
        displayName: String,
        photoUrl: String
    ): Result<Unit> = Result.failure(FirebaseNotConfiguredException())

    override suspend fun searchUsersByUsername(
        query: String,
        currentUid: String,
        blockedUids: Set<String>
    ): Result<List<PublicUserSummary>> = Result.failure(FirebaseNotConfiguredException())

    override suspend fun blockUser(currentUid: String, targetUser: PublicUserSummary): Result<Unit> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun unblockUser(currentUid: String, targetUid: String): Result<Unit> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun isBlockedBetween(uidA: String, uidB: String): Result<Boolean> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun deleteAccountAndData(uid: String): Result<Unit> =
        Result.failure(FirebaseNotConfiguredException())
}
