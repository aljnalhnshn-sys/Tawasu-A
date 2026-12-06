package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UsernameValidator
import com.example.models.UsernameValidationError
import com.example.models.UsernameValidationResult
import com.example.ui.components.AvatarPresetSelector
import com.example.ui.components.UserAvatar
import com.example.ui.state.ProfileSetupUiState
import com.example.ui.theme.LocalAppStrings

@Composable
fun ProfileSetupScreen(
    uiState: ProfileSetupUiState,
    onDisplayNameChanged: (String) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onAvatarSelected: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val strings = LocalAppStrings.current

    val liveValidation = UsernameValidator.validate(uiState.username)
    val errorText = when (uiState.errorMessage) {
        "DISPLAY_NAME_EMPTY" -> strings.displayNameErrorEmpty
        "USERNAME_TAKEN" -> strings.usernameErrorTaken
        UsernameValidationError.EMPTY.name -> strings.usernameErrorEmpty
        UsernameValidationError.INVALID_LENGTH.name -> strings.usernameErrorLength
        UsernameValidationError.INVALID_CHARACTERS.name -> strings.usernameErrorChars
        else -> uiState.errorMessage
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = strings.profileSetupTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.profileSetupSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                UserAvatar(
                    displayName = uiState.displayName.ifBlank { "ت" },
                    photoUrl = uiState.selectedPhotoUrl,
                    size = 96.dp
                )

                Text(
                    text = strings.chooseAvatar,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AvatarPresetSelector(
                    displayName = uiState.displayName,
                    selectedPhotoUrl = uiState.selectedPhotoUrl,
                    googlePhotoUrl = uiState.googlePhotoUrl,
                    onSelect = onAvatarSelected
                )

                OutlinedTextField(
                    value = uiState.displayName,
                    onValueChange = onDisplayNameChanged,
                    label = { Text(strings.displayNameLabel) },
                    placeholder = { Text(strings.displayNameHint) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Person, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_display_name_input")
                )

                OutlinedTextField(
                    value = uiState.username,
                    onValueChange = onUsernameChanged,
                    label = { Text(strings.usernameLabel) },
                    placeholder = { Text(strings.usernameHint) },
                    leadingIcon = {
                        Icon(Icons.Rounded.AlternateEmail, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    supportingText = {
                        when {
                            uiState.username.isBlank() -> Text(strings.usernameRulesHint)
                            liveValidation is UsernameValidationResult.Valid -> Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${strings.usernameAvailableHint}${liveValidation.normalizedLower}",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            liveValidation is UsernameValidationResult.Invalid -> {
                                val reason = when (liveValidation.error) {
                                    UsernameValidationError.EMPTY -> strings.usernameErrorEmpty
                                    UsernameValidationError.INVALID_LENGTH -> strings.usernameErrorLength
                                    UsernameValidationError.INVALID_CHARACTERS -> strings.usernameErrorChars
                                }
                                Text(text = reason, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_username_input")
                )

                if (!errorText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.privacyEmailNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onSubmit,
                    enabled = !uiState.isSubmitting &&
                        liveValidation is UsernameValidationResult.Valid &&
                        uiState.displayName.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("complete_profile_setup_button")
                ) {
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(strings.completeSetupButton)
                    }
                }
            }
        }
    }
}
