package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.models.MessageStatus
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalTawasolColors

object LocalAvatarPresets {
    val all = listOf(
        "preset:emerald",
        "preset:teal",
        "preset:ocean",
        "preset:gold",
        "preset:plum"
    )

    fun gradientFor(photoUrl: String, primary: Color, secondary: Color): List<Color> = when (photoUrl) {
        "preset:emerald" -> listOf(Color(0xFF0B6E4F), Color(0xFF14996B))
        "preset:teal" -> listOf(Color(0xFF0D7377), Color(0xFF14A098))
        "preset:ocean" -> listOf(Color(0xFF1D4E89), Color(0xFF2E86AB))
        "preset:gold" -> listOf(Color(0xFFB76E00), Color(0xFFE09F3E))
        "preset:plum" -> listOf(Color(0xFF6B2D5C), Color(0xFF9C4A8B))
        else -> listOf(primary, secondary)
    }
}

@Composable
fun UserAvatar(
    displayName: String,
    photoUrl: String,
    size: Dp = 48.dp,
    isOnline: Boolean = false,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalTawasolColors.current
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "ت"
    val isRemoteImage = photoUrl.startsWith("https://") || photoUrl.startsWith("http://")

    Box(modifier = modifier.size(size)) {
        if (isRemoteImage) {
            AsyncImage(
                model = photoUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )
        } else {
            val colors = LocalAvatarPresets.gradientFor(
                photoUrl = photoUrl,
                primary = MaterialTheme.colorScheme.primary,
                secondary = MaterialTheme.colorScheme.secondary
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(colors = colors))
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(extendedColors.onlineDot)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun AvatarPresetSelector(
    displayName: String,
    selectedPhotoUrl: String,
    googlePhotoUrl: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = buildList {
        if (!googlePhotoUrl.isNullOrBlank() &&
            (googlePhotoUrl.startsWith("https://") || googlePhotoUrl.startsWith("http://"))
        ) {
            add(googlePhotoUrl)
        }
        addAll(LocalAvatarPresets.all)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.horizontalScroll(rememberScrollState())
    ) {
        options.forEachIndexed { idx, option ->
            val isSelected = selectedPhotoUrl == option ||
                (selectedPhotoUrl.isBlank() && idx == 0)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = CircleShape
                    )
                    .padding(3.dp)
                    .clickable { onSelect(option) }
                    .testTag("avatar_preset_$idx")
            ) {
                UserAvatar(
                    displayName = displayName.ifBlank { "ت" },
                    photoUrl = option,
                    size = 44.dp
                )
            }
        }
    }
}

@Composable
fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val label = if (count > 99) "99+" else count.toString()
    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = CircleShape,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MessageStatusIcon(
    status: MessageStatus,
    tintDefault: Color,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extendedColors = LocalTawasolColors.current
    when (status) {
        MessageStatus.SENDING -> Icon(
            imageVector = Icons.Rounded.AccessTime,
            contentDescription = strings.messageStatusSending,
            tint = tintDefault.copy(alpha = 0.75f),
            modifier = modifier.size(15.dp)
        )
        MessageStatus.SENT -> Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = strings.messageStatusSent,
            tint = tintDefault.copy(alpha = 0.85f),
            modifier = modifier.size(16.dp)
        )
        MessageStatus.DELIVERED -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = strings.messageStatusDelivered,
            tint = tintDefault.copy(alpha = 0.85f),
            modifier = modifier.size(16.dp)
        )
        MessageStatus.READ -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = strings.messageStatusRead,
            tint = extendedColors.readReceipt,
            modifier = modifier.size(16.dp)
        )
        MessageStatus.FAILED -> Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = strings.messageStatusFailed,
            tint = MaterialTheme.colorScheme.error,
            modifier = modifier.size(16.dp)
        )
    }
}

@Composable
fun OfflineBanner(isOnline: Boolean, modifier: Modifier = Modifier) {
    if (isOnline) return
    val strings = LocalAppStrings.current
    Surface(
        color = LocalTawasolColors.current.warningBanner.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = strings.offlineLabel,
                tint = LocalTawasolColors.current.warningBanner,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.offlineBannerText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FirebaseSetupGuideDialog(onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = strings.setupGuideTitle,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = strings.setupGuideTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                strings.setupGuideSteps.forEach { step ->
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.securityTransparencyBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_setup_guide_button")
            ) {
                Text(strings.close)
            }
        }
    )
}
