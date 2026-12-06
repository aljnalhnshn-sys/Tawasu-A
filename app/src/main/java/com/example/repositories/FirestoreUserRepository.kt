package com.example.repositories

import com.example.data.OperationType
import com.example.data.UsernameValidator
import com.example.data.handleFirestoreError
import com.example.models.BlockRecord
import com.example.models.PublicUserSummary
import com.example.models.UserProfile
import com.example.models.UsernameValidationResult
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreUserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : UserRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val currentUid = requireUserId()
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null else snapshot.toUserProfile(auth.currentUser?.email.orEmpty())
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeDirectoryUsers(
        currentUid: String,
        blockedUids: Set<String>
    ): Flow<List<PublicUserSummary>> = flow {
        val uid = requireUserId()
        if (uid != currentUid) return@flow
        val path = "users"
        emitAll(
            db.collection("users")
                .orderBy("usernameLower", Query.Direction.ASCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { it.toPublicUserSummary() }
                        .filter { it.uid != currentUid && it.uid !in blockedUids }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeBlockedUsers(currentUid: String): Flow<List<BlockRecord>> = flow {
        val uid = requireUserId()
        if (uid != currentUid) return@flow
        val path = "users/$currentUid/blocks"
        emitAll(
            db.collection("users").document(currentUid).collection("blocks")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { doc ->
                        BlockRecord(
                            blockerUid = doc.getString("blockerUid") ?: currentUid,
                            blockedUid = doc.getString("blockedUid") ?: doc.id,
                            blockedUsername = doc.getString("blockedUsername").orEmpty(),
                            createdAtMillis = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: 0L
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun isUsernameAvailable(username: String, excludeUid: String?): Result<Boolean> {
        val valid = UsernameValidator.validate(username) as? UsernameValidationResult.Valid
            ?: return Result.success(false)
        val path = "usernames/${valid.normalizedLower}"
        return try {
            requireUserId()
            val doc = db.collection("usernames").document(valid.normalizedLower).get().await()
            val available = !doc.exists() || (excludeUid != null && doc.getString("uid") == excludeUid)
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun completeProfileSetup(
        uid: String,
        displayName: String,
        username: String,
        photoUrl: String,
        email: String
    ): Result<UserProfile> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid) { "Signed-in user mismatch." }
            val valid = UsernameValidator.validate(username) as? UsernameValidationResult.Valid
                ?: return Result.failure(IllegalArgumentException("Invalid username"))
            val trimmedName = displayName.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 60) { "Invalid displayName" }

            val usernameRef = db.collection("usernames").document(valid.normalizedLower)
            val userRef = db.collection("users").document(uid)
            val privateInfoRef = userRef.collection("private").document("info")

            db.runTransaction { transaction ->
                val existingReservation = transaction.get(usernameRef)
                if (existingReservation.exists() && existingReservation.getString("uid") != uid) {
                    throw IllegalStateException("USERNAME_TAKEN")
                }
                if (!existingReservation.exists()) {
                    transaction.set(
                        usernameRef,
                        mapOf(
                            "uid" to uid,
                            "username" to valid.raw,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val existingProfile = transaction.get(userRef)
                if (!existingProfile.exists()) {
                    val userPayload = mutableMapOf<String, Any>(
                        "uid" to uid,
                        "username" to valid.raw,
                        "usernameLower" to valid.normalizedLower,
                        "displayName" to trimmedName,
                        "online" to true,
                        "profileCompleted" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (photoUrl.isNotBlank()) {
                        userPayload["photoUrl"] = photoUrl
                    }
                    transaction.set(userRef, userPayload)
                } else {
                    val updates = mutableMapOf<String, Any>(
                        "displayName" to trimmedName,
                        "online" to true,
                        "profileCompleted" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (photoUrl.isNotBlank()) {
                        updates["photoUrl"] = photoUrl
                    }
                    transaction.update(userRef, updates)
                }

                transaction.set(
                    privateInfoRef,
                    mapOf(
                        "uid" to uid,
                        "email" to email,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                UserProfile(
                    uid = uid,
                    username = valid.raw,
                    usernameLower = valid.normalizedLower,
                    displayName = trimmedName,
                    photoUrl = photoUrl,
                    email = email,
                    createdAtMillis = System.currentTimeMillis(),
                    lastSeenMillis = System.currentTimeMillis(),
                    online = true,
                    profileCompleted = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(uid: String, displayName: String, photoUrl: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid) { "Cannot update another user's profile." }
            val trimmed = displayName.trim()
            require(trimmed.isNotEmpty() && trimmed.length <= 60) { "Invalid displayName" }
            val updates = mutableMapOf<String, Any>(
                "displayName" to trimmed,
                "photoUrl" to photoUrl,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun searchUsersByUsername(
        query: String,
        currentUid: String,
        blockedUids: Set<String>
    ): Result<List<PublicUserSummary>> {
        val path = "users"
        return try {
            requireUserId()
            val normalized = UsernameValidator.normalize(query)
            if (normalized.isBlank()) return Result.success(emptyList())
            val snapshot = db.collection("users")
                .orderBy("usernameLower", Query.Direction.ASCENDING)
                .startAt(normalized)
                .endAt("$normalized\uf8ff")
                .limit(25)
                .get()
                .await()

            val results = snapshot.documents
                .mapNotNull { it.toPublicUserSummary() }
                .filter { it.uid != currentUid && it.uid !in blockedUids }
            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun blockUser(currentUid: String, targetUser: PublicUserSummary): Result<Unit> {
        val path = "users/$currentUid/blocks/${targetUser.uid}"
        return try {
            val signedUid = requireUserId()
            check(signedUid == currentUid && targetUser.uid != currentUid)
            db.collection("users").document(currentUid)
                .collection("blocks").document(targetUser.uid)
                .set(
                    mapOf(
                        "blockerUid" to currentUid,
                        "blockedUid" to targetUser.uid,
                        "blockedUsername" to targetUser.username,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun unblockUser(currentUid: String, targetUid: String): Result<Unit> {
        val path = "users/$currentUid/blocks/$targetUid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == currentUid)
            db.collection("users").document(currentUid)
                .collection("blocks").document(targetUid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun isBlockedBetween(uidA: String, uidB: String): Result<Boolean> {
        val path = "users/$uidA/blocks/$uidB"
        return try {
            requireUserId()
            val aBlocksB = db.collection("users").document(uidA)
                .collection("blocks").document(uidB).get().await().exists()
            Result.success(aBlocksB)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAccountAndData(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedUid = requireUserId()
            check(signedUid == uid)
            val userDoc = db.collection("users").document(uid).get().await()
            val usernameLower = userDoc.getString("usernameLower")

            val batch = db.batch()
            if (!usernameLower.isNullOrBlank()) {
                batch.delete(db.collection("usernames").document(usernameLower))
            }
            batch.delete(db.collection("users").document(uid).collection("private").document("info"))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()

            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toUserProfile(email: String): UserProfile = UserProfile(
        uid = getString("uid") ?: id,
        username = getString("username").orEmpty(),
        usernameLower = getString("usernameLower").orEmpty(),
        displayName = getString("displayName").orEmpty(),
        photoUrl = getString("photoUrl").orEmpty(),
        email = email,
        createdAtMillis = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L,
        lastSeenMillis = getTimestamp("lastSeen", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L,
        online = getBoolean("online") ?: false,
        profileCompleted = getBoolean("profileCompleted") ?: false
    )

    private fun DocumentSnapshot.toPublicUserSummary(): PublicUserSummary? {
        val uidVal = getString("uid") ?: id
        val uname = getString("username").orEmpty()
        if (uname.isBlank()) return null
        return PublicUserSummary(
            uid = uidVal,
            username = uname,
            usernameLower = getString("usernameLower") ?: UsernameValidator.normalize(uname),
            displayName = getString("displayName").orEmpty(),
            photoUrl = getString("photoUrl").orEmpty(),
            online = getBoolean("online") ?: false,
            lastSeenMillis = getTimestamp("lastSeen", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L
        )
    }
}
