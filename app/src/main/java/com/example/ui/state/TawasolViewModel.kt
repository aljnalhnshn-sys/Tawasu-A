package com.example.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.authentication.AuthService
import com.example.authentication.AuthSessionState
import com.example.authentication.FirebaseAuthService
import com.example.authentication.FirebaseNotConfiguredException
import com.example.authentication.UnconfiguredFirebaseAuthService
import com.example.data.FirebaseConfigInspector
import com.example.data.PreferencesManager
import com.example.data.UsernameValidator
import com.example.messaging.ConnectivityObserver
import com.example.messaging.MessageOutboxManager
import com.example.models.BlockRecord
import com.example.models.Conversation
import com.example.models.FirebaseConfigStatus
import com.example.models.Message
import com.example.models.MessageStatus
import com.example.models.MessageType
import com.example.models.PublicUserSummary
import com.example.models.UserProfile
import com.example.models.UsernameValidationResult
import com.example.repositories.ChatRepository
import com.example.repositories.FirestoreChatRepository
import com.example.repositories.FirestoreUserRepository
import com.example.repositories.UnconfiguredChatRepository
import com.example.repositories.UnconfiguredUserRepository
import com.example.repositories.UserRepository
import com.example.ui.components.LocalAvatarPresets
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class TawasolAppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val configStatus = FirebaseConfigInspector.inspect(appContext)
    private val db: FirebaseFirestore? = if (configStatus.isConfigured && configStatus.hasFirestoreDatabaseId) {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    } else {
        null
    }

    val preferencesManager = PreferencesManager(appContext)
    val connectivityObserver = ConnectivityObserver(appContext)

    val authService: AuthService = if (db != null) {
        FirebaseAuthService(appContext, db)
    } else {
        UnconfiguredFirebaseAuthService(appContext)
    }

    val userRepository: UserRepository = if (db != null) {
        FirestoreUserRepository(db)
    } else {
        UnconfiguredUserRepository()
    }

    val chatRepository: ChatRepository = if (db != null) {
        FirestoreChatRepository(db)
    } else {
        UnconfiguredChatRepository()
    }
}

data class AuthUiState(
    val isSigningIn: Boolean = false,
    val errorMessage: String? = null,
    val showSetupGuide: Boolean = false,
    val configStatus: FirebaseConfigStatus
)

class AuthViewModel(
    private val authService: AuthService
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(configStatus = authService.configStatus)
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val sessionState: StateFlow<AuthSessionState> = authService.sessionState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AuthSessionState.Unauthenticated
        )

    init {
        viewModelScope.launch {
            if (authService.configStatus.isConfigured) {
                authService.attemptSilentSignIn()
            }
        }
    }

    fun onContinueWithGoogleClicked(activityContext: Context) {
        if (_uiState.value.isSigningIn) return
        _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
        viewModelScope.launch {
            val result = authService.signInWithGoogle(activityContext)
            result.onSuccess {
                _uiState.update { it.copy(isSigningIn = false, errorMessage = null) }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                val shouldOpenGuide = error is FirebaseNotConfiguredException
                _uiState.update {
                    it.copy(
                        isSigningIn = false,
                        errorMessage = error.localizedMessage ?: "Sign in unavailable",
                        showSetupGuide = shouldOpenGuide
                    )
                }
            }
        }
    }

    fun setSetupGuideVisible(visible: Boolean) {
        _uiState.update { it.copy(showSetupGuide = visible) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}

data class ProfileSetupUiState(
    val displayName: String = "",
    val username: String = "",
    val selectedPhotoUrl: String = "",
    val googlePhotoUrl: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

class ProfileSetupViewModel(
    private val uid: String,
    private val email: String,
    initialDisplayName: String,
    initialPhotoUrl: String,
    private val userRepository: UserRepository,
    private val authService: AuthService
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileSetupUiState(
            displayName = initialDisplayName,
            selectedPhotoUrl = initialPhotoUrl.ifBlank { LocalAvatarPresets.all.first() },
            googlePhotoUrl = initialPhotoUrl
        )
    )
    val uiState: StateFlow<ProfileSetupUiState> = _uiState.asStateFlow()

    fun onDisplayNameChanged(value: String) {
        _uiState.update { it.copy(displayName = value, errorMessage = null) }
    }

    fun onUsernameChanged(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onAvatarSelected(photoUrl: String) {
        _uiState.update { it.copy(selectedPhotoUrl = photoUrl, errorMessage = null) }
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _uiState.value
        val trimmedName = current.displayName.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "DISPLAY_NAME_EMPTY") }
            return
        }
        val validation = UsernameValidator.validate(current.username)
        if (validation is UsernameValidationResult.Invalid) {
            _uiState.update { it.copy(errorMessage = validation.error.name) }
            return
        }
        val validUsername = (validation as UsernameValidationResult.Valid).raw

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            val availability = userRepository.isUsernameAvailable(validUsername, excludeUid = uid)
            val isAvailable = availability.getOrElse { error ->
                if (error is CancellationException) throw error
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = error.localizedMessage)
                }
                return@launch
            }
            if (!isAvailable) {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = "USERNAME_TAKEN") }
                return@launch
            }

            userRepository.completeProfileSetup(
                uid = uid,
                displayName = trimmedName,
                username = validUsername,
                photoUrl = current.selectedPhotoUrl,
                email = email
            ).onSuccess {
                authService.refreshProfileSession()
                _uiState.update { it.copy(isSubmitting = false) }
                onSuccess()
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = error.localizedMessage)
                }
            }
        }
    }
}

data class HomeUiState(
    val currentUser: UserProfile = UserProfile(),
    val conversations: List<Conversation> = emptyList(),
    val directoryUsers: List<PublicUserSummary> = emptyList(),
    val blockedUsers: List<BlockRecord> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<PublicUserSummary> = emptyList(),
    val isSearching: Boolean = false,
    val isOnline: Boolean = true,
    val statusMessage: String? = null,
    val isProcessingAction: Boolean = false
)

class MainViewModel(
    private val currentUid: String,
    private val userRepository: UserRepository,
    private val chatRepository: ChatRepository,
    private val authService: AuthService,
    connectivityObserver: ConnectivityObserver
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _searchResults = MutableStateFlow<List<PublicUserSummary>>(emptyList())
    private val _isSearching = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _isProcessingAction = MutableStateFlow(false)
    private val deliveredSyncMarker = mutableMapOf<String, Long>()

    private val blockedUsersFlow = userRepository.observeBlockedUsers(currentUid)
        .catch { emit(emptyList()) }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val directoryFlow = blockedUsersFlow.flatMapLatest { blocks ->
        val blockedSet = blocks.map { it.blockedUid }.toSet()
        userRepository.observeDirectoryUsers(currentUid, blockedSet)
            .catch { emit(emptyList()) }
    }

    private val conversationsFlow = combine(
        chatRepository.observeConversations(currentUid).catch { emit(emptyList()) },
        blockedUsersFlow
    ) { chats, blocks ->
        val blockedSet = blocks.map { it.blockedUid }.toSet()
        chats.filterNot { it.peerProfile.uid in blockedSet }
            .sortedByDescending { it.lastMessageTimestampMillis }
    }.onEach { visibleChats ->
        visibleChats.forEach { chat ->
            if (chat.lastMessageSenderId.isNotBlank() &&
                chat.lastMessageSenderId != currentUid &&
                chat.lastMessageStatus == MessageStatus.SENT &&
                deliveredSyncMarker[chat.chatId] != chat.lastMessageTimestampMillis
            ) {
                deliveredSyncMarker[chat.chatId] = chat.lastMessageTimestampMillis
                viewModelScope.launch {
                    chatRepository.markMessagesDelivered(chat.chatId, currentUid)
                }
            }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        userRepository.observeUserProfile(currentUid).catch { emit(null) },
        conversationsFlow,
        directoryFlow,
        blockedUsersFlow,
        _searchQuery,
        _searchResults,
        _isSearching,
        connectivityObserver.observeIsOnline().catch { emit(true) },
        _statusMessage,
        _isProcessingAction
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        HomeUiState(
            currentUser = (values[0] as? UserProfile) ?: UserProfile(uid = currentUid),
            conversations = values[1] as List<Conversation>,
            directoryUsers = values[2] as List<PublicUserSummary>,
            blockedUsers = values[3] as List<BlockRecord>,
            searchQuery = values[4] as String,
            searchResults = values[5] as List<PublicUserSummary>,
            isSearching = values[6] as Boolean,
            isOnline = values[7] as Boolean,
            statusMessage = values[8] as String?,
            isProcessingAction = values[9] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeUiState(currentUser = UserProfile(uid = currentUid))
    )

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        _isSearching.value = true
        viewModelScope.launch {
            val blockedSet = uiState.value.blockedUsers.map { it.blockedUid }.toSet()
            userRepository.searchUsersByUsername(trimmed, currentUid, blockedSet)
                .onSuccess { results ->
                    _searchResults.value = results.filter { it.uid != currentUid && it.uid !in blockedSet }
                    _isSearching.value = false
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _isSearching.value = false
                    _statusMessage.value = error.localizedMessage
                }
        }
    }

    fun startDirectChat(peer: PublicUserSummary, onChatReady: (String) -> Unit) {
        if (peer.uid == currentUid) {
            _statusMessage.value = "CANNOT_MESSAGE_SELF"
            return
        }
        if (uiState.value.blockedUsers.any { it.blockedUid == peer.uid }) {
            _statusMessage.value = "USER_BLOCKED"
            return
        }
        _isProcessingAction.value = true
        viewModelScope.launch {
            val blocked = userRepository.isBlockedBetween(currentUid, peer.uid).getOrDefault(false)
            if (blocked) {
                _isProcessingAction.value = false
                _statusMessage.value = "USER_BLOCKED"
                return@launch
            }
            chatRepository.getOrCreateDirectChat(currentUid, peer.uid)
                .onSuccess { chatId ->
                    _isProcessingAction.value = false
                    onChatReady(chatId)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _isProcessingAction.value = false
                    _statusMessage.value = error.localizedMessage
                }
        }
    }

    fun blockUser(target: PublicUserSummary) {
        if (target.uid == currentUid) return
        viewModelScope.launch {
            userRepository.blockUser(currentUid, target)
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _statusMessage.value = error.localizedMessage
                }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            userRepository.unblockUser(currentUid, targetUid)
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _statusMessage.value = error.localizedMessage
                }
        }
    }

    fun updateProfile(displayName: String, photoUrl: String) {
        val trimmed = displayName.trim()
        if (trimmed.isEmpty()) {
            _statusMessage.value = "DISPLAY_NAME_EMPTY"
            return
        }
        _isProcessingAction.value = true
        viewModelScope.launch {
            userRepository.updateProfile(currentUid, trimmed, photoUrl)
                .onSuccess { _isProcessingAction.value = false }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _isProcessingAction.value = false
                    _statusMessage.value = error.localizedMessage
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authService.signOut()
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        _isProcessingAction.value = true
        viewModelScope.launch {
            userRepository.deleteAccountAndData(currentUid)
                .onSuccess {
                    authService.signOut()
                    _isProcessingAction.value = false
                    onDeleted()
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _isProcessingAction.value = false
                    _statusMessage.value = error.localizedMessage
                }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}

data class ChatUiState(
    val chatId: String = "",
    val peerProfile: PublicUserSummary = PublicUserSummary(),
    val messages: List<Message> = emptyList(),
    val composerText: String = "",
    val isLoadingOlder: Boolean = false,
    val hasMoreOlder: Boolean = true,
    val isOnline: Boolean = true,
    val isPeerBlocked: Boolean = false,
    val errorMessage: String? = null
)

class ChatViewModel(
    private val chatId: String,
    private val currentUid: String,
    private val chatRepository: ChatRepository,
    private val userRepository: UserRepository,
    connectivityObserver: ConnectivityObserver
) : ViewModel() {

    private val outboxManager = MessageOutboxManager()
    private val _olderMessages = MutableStateFlow<List<Message>>(emptyList())
    private val _composerText = MutableStateFlow("")
    private val _isLoadingOlder = MutableStateFlow(false)
    private val _hasMoreOlder = MutableStateFlow(true)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private var lastMarkedReadMessageId: String? = null

    private val inferredPeerUid: String = chatId.split("_")
        .firstOrNull { it != currentUid && it.isNotBlank() }
        .orEmpty()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val livePeerProfileFlow = chatRepository.observeConversations(currentUid)
        .catch { emit(emptyList()) }
        .flatMapLatest { chats ->
            val conversation = chats.firstOrNull { it.chatId == chatId }
            val resolvedPeerUid = conversation?.peerProfile?.uid?.takeIf { it.isNotBlank() }
                ?: conversation?.participantUids?.firstOrNull { it != currentUid }.orEmpty()
                    .ifBlank { inferredPeerUid }

            if (resolvedPeerUid.isBlank()) {
                flowOf(PublicUserSummary())
            } else {
                userRepository.observeUserProfile(resolvedPeerUid)
                    .catch { emit(null) }
                    .combine(flowOf(conversation?.peerProfile)) { liveProfile, cachedPeer ->
                        if (liveProfile != null) {
                            PublicUserSummary(
                                uid = liveProfile.uid,
                                username = liveProfile.username,
                                usernameLower = liveProfile.usernameLower,
                                displayName = liveProfile.displayName,
                                photoUrl = liveProfile.photoUrl,
                                online = liveProfile.online,
                                lastSeenMillis = liveProfile.lastSeenMillis
                            )
                        } else {
                            cachedPeer ?: PublicUserSummary(uid = resolvedPeerUid)
                        }
                    }
            }
        }

    private val peerProfileFlow = combine(
        livePeerProfileFlow,
        userRepository.observeBlockedUsers(currentUid).catch { emit(emptyList()) }
    ) { peer, blocks ->
        val isBlocked = peer.uid.isNotBlank() && blocks.any { it.blockedUid == peer.uid }
        peer to isBlocked
    }

    private val liveMessagesFlow = chatRepository.observeMessages(chatId, currentUid, PAGE_SIZE)
        .catch { emit(emptyList()) }
        .onEach { incomingMessages ->
            val latestUnread = incomingMessages.lastOrNull {
                it.senderId != currentUid && it.status != MessageStatus.READ
            }
            if (latestUnread != null && latestUnread.id != lastMarkedReadMessageId) {
                lastMarkedReadMessageId = latestUnread.id
                viewModelScope.launch {
                    chatRepository.markMessagesRead(chatId, currentUid)
                }
            }
        }

    val uiState: StateFlow<ChatUiState> = combine(
        peerProfileFlow,
        liveMessagesFlow,
        _olderMessages,
        outboxManager.pendingAndFailed,
        _composerText,
        _isLoadingOlder,
        _hasMoreOlder,
        connectivityObserver.observeIsOnline().catch { emit(true) },
        _errorMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val peerPair = values[0] as Pair<PublicUserSummary, Boolean>
        @Suppress("UNCHECKED_CAST")
        val liveMessages = values[1] as List<Message>
        @Suppress("UNCHECKED_CAST")
        val older = values[2] as List<Message>
        @Suppress("UNCHECKED_CAST")
        val localOutbox = values[3] as List<Message>

        val merged = (older + liveMessages + localOutbox)
            .filterNot { currentUid in it.hiddenForUids }
            .distinctBy { it.id }
            .sortedBy { it.createdAtMillis }

        ChatUiState(
            chatId = chatId,
            peerProfile = peerPair.first,
            isPeerBlocked = peerPair.second,
            messages = merged,
            composerText = values[4] as String,
            isLoadingOlder = values[5] as Boolean,
            hasMoreOlder = values[6] as Boolean,
            isOnline = values[7] as Boolean,
            errorMessage = values[8] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ChatUiState(chatId = chatId)
    )

    init {
        viewModelScope.launch {
            chatRepository.markMessagesRead(chatId, currentUid)
        }
    }

    fun onComposerTextChanged(text: String) {
        _composerText.value = text
    }

    fun sendTextMessage() {
        val text = _composerText.value.trim()
        if (text.isEmpty() || uiState.value.isPeerBlocked) return
        _composerText.value = ""
        val recipientId = uiState.value.peerProfile.uid.ifBlank { inferredPeerUid }
        val tempId = "local_${UUID.randomUUID()}"
        val pending = Message(
            id = tempId,
            chatId = chatId,
            senderId = currentUid,
            recipientId = recipientId,
            type = MessageType.TEXT,
            text = text,
            status = MessageStatus.SENDING,
            createdAtMillis = System.currentTimeMillis()
        )
        outboxManager.enqueueSending(pending)

        viewModelScope.launch {
            chatRepository.sendTextMessage(chatId, currentUid, recipientId, text)
                .onSuccess {
                    outboxManager.markSent(tempId)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    outboxManager.markFailed(tempId, error.localizedMessage ?: "Send failed")
                    _errorMessage.value = error.localizedMessage
                }
        }
    }

    fun retryMessage(message: Message) {
        outboxManager.enqueueSending(message)
        viewModelScope.launch {
            chatRepository.retryFailedMessage(message)
                .onSuccess { outboxManager.markSent(message.id) }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    outboxManager.markFailed(message.id, error.localizedMessage ?: "Retry failed")
                }
        }
    }

    fun loadOlderMessages() {
        if (_isLoadingOlder.value || !_hasMoreOlder.value) return
        val oldestTimestamp = uiState.value.messages.firstOrNull()?.createdAtMillis ?: return
        _isLoadingOlder.value = true
        viewModelScope.launch {
            chatRepository.loadOlderMessages(chatId, currentUid, oldestTimestamp, PAGE_SIZE)
                .onSuccess { page ->
                    _olderMessages.update { existing -> (page + existing).distinctBy { it.id } }
                    _hasMoreOlder.value = page.size >= PAGE_SIZE
                    _isLoadingOlder.value = false
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _isLoadingOlder.value = false
                    _errorMessage.value = error.localizedMessage
                }
        }
    }

    fun hideMessageForSelf(messageId: String) {
        viewModelScope.launch {
            chatRepository.hideMessageForSelf(chatId, messageId, currentUid)
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _errorMessage.value = error.localizedMessage
                }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    companion object {
        const val PAGE_SIZE = 30
    }
}
