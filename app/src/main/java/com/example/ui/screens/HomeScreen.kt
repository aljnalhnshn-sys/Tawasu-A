package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.messaging.TimestampFormatter
import com.example.models.AppLanguage
import com.example.models.Conversation
import com.example.models.PublicUserSummary
import com.example.models.ThemePreference
import com.example.ui.components.MessageStatusIcon
import com.example.ui.components.OfflineBanner
import com.example.ui.components.UnreadBadge
import com.example.ui.components.UserAvatar
import com.example.ui.state.HomeUiState
import com.example.ui.theme.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    currentLanguage: AppLanguage,
    currentTheme: ThemePreference,
    onSearchQueryChanged: (String) -> Unit,
    onStartChatWithUser: (PublicUserSummary) -> Unit,
    onOpenConversation: (Conversation) -> Unit,
    onBlockUser: (PublicUserSummary) -> Unit,
    onUnblockUser: (String) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onChangeTheme: (ThemePreference) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onClearStatusMessage: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val code = uiState.statusMessage ?: return@LaunchedEffect
        val message = when (code) {
            "CANNOT_MESSAGE_SELF" -> strings.cannotMessageSelf
            "USER_BLOCKED" -> strings.blockedNotice
            "DISPLAY_NAME_EMPTY" -> strings.displayNameErrorEmpty
            else -> code
        }
        snackbarHostState.showSnackbar(message)
        onClearStatusMessage()
    }

    val tabTitles = listOf(
        strings.chatsTitle,
        strings.searchTitle,
        strings.contactsTitle,
        strings.profileTitle
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = tabTitles[selectedTab],
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        HomeNavItems(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it }
                        ).forEach { item ->
                            NavigationBarItem(
                                selected = item.selected,
                                onClick = item.onClick,
                                icon = {
                                    Icon(
                                        imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HomeNavItems(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it }
                        ).forEach { item ->
                            NavigationRailItem(
                                selected = item.selected,
                                onClick = item.onClick,
                                icon = {
                                    Icon(
                                        imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OfflineBanner(isOnline = uiState.isOnline)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        when (selectedTab) {
                            0 -> ChatsTab(
                                conversations = uiState.conversations,
                                currentUid = uiState.currentUser.uid,
                                language = currentLanguage,
                                onOpenConversation = onOpenConversation,
                                onGoToSearch = { selectedTab = 1 }
                            )
                            1 -> SearchUsersTab(
                                query = uiState.searchQuery,
                                results = uiState.searchResults,
                                isSearching = uiState.isSearching,
                                onQueryChanged = onSearchQueryChanged,
                                onStartChat = onStartChatWithUser,
                                onBlockUser = onBlockUser
                            )
                            2 -> ContactsTab(
                                users = uiState.directoryUsers,
                                onStartChat = onStartChatWithUser,
                                onBlockUser = onBlockUser
                            )
                            3 -> ProfileAndSettingsTab(
                                currentUser = uiState.currentUser,
                                blockedUsers = uiState.blockedUsers,
                                currentLanguage = currentLanguage,
                                currentTheme = currentTheme,
                                isProcessing = uiState.isProcessingAction,
                                onUpdateProfile = onUpdateProfile,
                                onUnblockUser = onUnblockUser,
                                onChangeLanguage = onChangeLanguage,
                                onChangeTheme = onChangeTheme,
                                onSignOut = onSignOut,
                                onDeleteAccount = onDeleteAccount
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class NavItemData(
    val label: String,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun HomeNavItems(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
): List<NavItemData> {
    val strings = LocalAppStrings.current
    return listOf(
        NavItemData(
            label = strings.tabChats,
            selectedIcon = Icons.Rounded.ChatBubble,
            unselectedIcon = Icons.Outlined.ChatBubbleOutline,
            selected = selectedTab == 0,
            testTag = "nav_tab_chats",
            onClick = { onSelectTab(0) }
        ),
        NavItemData(
            label = strings.tabSearch,
            selectedIcon = Icons.Rounded.Search,
            unselectedIcon = Icons.Outlined.Search,
            selected = selectedTab == 1,
            testTag = "nav_tab_search",
            onClick = { onSelectTab(1) }
        ),
        NavItemData(
            label = strings.tabContacts,
            selectedIcon = Icons.Rounded.Group,
            unselectedIcon = Icons.Outlined.Group,
            selected = selectedTab == 2,
            testTag = "nav_tab_contacts",
            onClick = { onSelectTab(2) }
        ),
        NavItemData(
            label = strings.tabProfile,
            selectedIcon = Icons.Rounded.Person,
            unselectedIcon = Icons.Outlined.Person,
            selected = selectedTab == 3,
            testTag = "nav_tab_profile",
            onClick = { onSelectTab(3) }
        )
    )
}

@Composable
private fun ChatsTab(
    conversations: List<Conversation>,
    currentUid: String,
    language: AppLanguage,
    onOpenConversation: (Conversation) -> Unit,
    onGoToSearch: () -> Unit
) {
    val strings = LocalAppStrings.current
    if (conversations.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_tawasol_hero_1796591042626),
                contentDescription = strings.noChatsTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(22.dp))
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = strings.noChatsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.noChatsSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onGoToSearch,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("empty_chats_search_button")
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.startSearchingButton)
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(conversations, key = { it.chatId }) { conversation ->
            val peer = conversation.peerProfile
            val isOutgoingLast = conversation.lastMessageSenderId == currentUid
            val timeLabel = TimestampFormatter.formatConversationTime(
                conversation.lastMessageTimestampMillis,
                language
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenConversation(conversation) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("conversation_item_${conversation.chatId}")
            ) {
                UserAvatar(
                    displayName = peer.displayName,
                    photoUrl = peer.photoUrl,
                    size = 54.dp,
                    isOnline = peer.online
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = peer.displayName.ifBlank { "@${peer.username}" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (conversation.unreadCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isOutgoingLast) {
                                MessageStatusIcon(
                                    status = conversation.lastMessageStatus,
                                    tintDefault = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = conversation.lastMessageText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (conversation.unreadCount > 0) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        UnreadBadge(count = conversation.unreadCount)
                    }
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun SearchUsersTab(
    query: String,
    results: List<PublicUserSummary>,
    isSearching: Boolean,
    onQueryChanged: (String) -> Unit,
    onStartChat: (PublicUserSummary) -> Unit,
    onBlockUser: (PublicUserSummary) -> Unit
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChanged("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("username_search_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        when {
            isSearching -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            query.isBlank() -> {
                Text(
                    text = strings.searchEmptyHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            results.isEmpty() -> {
                Text(
                    text = strings.searchNoResults,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { it.uid }) { user ->
                        UserDirectoryRow(
                            user = user,
                            onMessageClick = { onStartChat(user) },
                            onBlockClick = { onBlockUser(user) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UserDirectoryRow(
    user: PublicUserSummary,
    onMessageClick: () -> Unit,
    onBlockClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            UserAvatar(
                displayName = user.displayName,
                photoUrl = user.photoUrl,
                size = 48.dp,
                isOnline = user.online
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${user.username}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onBlockClick,
                modifier = Modifier.testTag("block_user_${user.uid}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = strings.blockAction,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedButton(
                onClick = onMessageClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("message_user_${user.uid}")
            ) {
                Text(strings.messageAction)
            }
        }
    }
}
