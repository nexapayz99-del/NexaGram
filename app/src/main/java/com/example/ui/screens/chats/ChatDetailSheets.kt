package com.example.ui.screens.chats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.ChatBackgroundPreset
import com.example.data.telegram.TelegramChatItem
import com.example.data.telegram.TelegramMessageItem
import com.example.ui.components.IconBadge
import com.example.ui.components.TelegramAvatar
import com.example.ui.theme.LocalNexagramColors

val QuickReactionEmojis = listOf("👍", "❤️", "🔥", "🎉", "😂", "👏", "🤔", "🙏")
val ComposerEmojiPalette = listOf(
    "😀", "😂", "😍", "🥳", "🤔", "😎", "🙏", "👍",
    "❤️", "🔥", "✨", "🎉", "👏", "🚀", "🔒", "🛡️",
    "📄", "🎙️", "📷", "🎬", "⚡", "✅", "💙", "⭐",
)

@Composable
fun ChatBackgroundLayer(
    preset: ChatBackgroundPreset,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNexagramColors.current
    val bgColor = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary

    when (preset) {
        ChatBackgroundPreset.ROYAL_CLEAN -> {
            Box(modifier = modifier.fillMaxSize().background(bgColor))
        }
        ChatBackgroundPreset.ROYAL_LATTICE -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                bgColor,
                                primary.copy(alpha = 0.08f),
                                bgColor,
                            )
                        )
                    ),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 52.dp.toPx()
                    val strokeColor = ext.silverHairline.copy(alpha = 0.45f)
                    var x = 0f
                    while (x < size.width + size.height) {
                        drawLine(
                            color = strokeColor,
                            start = Offset(x, 0f),
                            end = Offset(0f, x),
                            strokeWidth = 1.dp.toPx(),
                        )
                        x += step
                    }
                }
            }
        }
        ChatBackgroundPreset.SILVER_MIST -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                bgColor,
                                ext.metallicSheen.copy(alpha = 0.25f),
                                bgColor,
                            )
                        )
                    ),
            )
        }
        ChatBackgroundPreset.DEEP_OBSIDIAN -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF040814),
                                Color(0xFF0A142E),
                                Color(0xFF050A18),
                            )
                        )
                    ),
            )
        }
    }
}

@Composable
fun EmojiPickerBar(
    onSelectEmoji: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalNexagramColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.silverHairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ComposerEmojiPalette, key = { it }) { emoji ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectEmoji(emoji) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = emoji, fontSize = 20.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsSheet(
    message: TelegramMessageItem,
    chatHasProtectedContent: Boolean,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onSelectMultiple: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onForward: () -> Unit,
    onTogglePin: () -> Unit,
    onArchiveToVault: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val canSaveOrForward = message.canBeSaved && !message.isSelfDestructing && !chatHasProtectedContent

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Quick emoji reaction bar
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(QuickReactionEmojis, key = { it }) { emoji ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                onReact(emoji)
                                onDismiss()
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SheetActionItem(
                icon = Icons.AutoMirrored.Filled.Reply,
                label = "Reply",
                onClick = {
                    onReply()
                    onDismiss()
                },
                testTag = "msg_action_reply",
            )
            SheetActionItem(
                icon = Icons.Filled.CheckCircle,
                label = "Select Multiple Messages",
                onClick = {
                    onSelectMultiple()
                    onDismiss()
                },
                testTag = "msg_action_select_multiple",
            )
            if (message.isOutgoing && message.text.isNotBlank()) {
                SheetActionItem(
                    icon = Icons.Filled.Edit,
                    label = "Edit Message",
                    onClick = {
                        onEdit()
                        onDismiss()
                    },
                    testTag = "msg_action_edit",
                )
            }
            if (message.text.isNotBlank() && canSaveOrForward) {
                SheetActionItem(
                    icon = Icons.Filled.ContentCopy,
                    label = "Copy Text",
                    onClick = {
                        onCopy()
                        onDismiss()
                    },
                    testTag = "msg_action_copy",
                )
                SheetActionItem(
                    icon = Icons.Filled.Share,
                    label = "Share Message",
                    onClick = {
                        onShare()
                        onDismiss()
                    },
                    testTag = "msg_action_share",
                )
            }
            if (canSaveOrForward) {
                SheetActionItem(
                    icon = Icons.AutoMirrored.Filled.Forward,
                    label = "Forward",
                    onClick = {
                        onForward()
                        onDismiss()
                    },
                    testTag = "msg_action_forward",
                )
            }
            SheetActionItem(
                icon = Icons.Filled.PushPin,
                label = if (message.isPinned) "Unpin Message" else "Pin Message",
                onClick = {
                    onTogglePin()
                    onDismiss()
                },
                testTag = "msg_action_pin",
            )
            if (canSaveOrForward) {
                SheetActionItem(
                    icon = Icons.Filled.Lock,
                    label = "Archive to Local Vault (SHA-256)",
                    onClick = {
                        onArchiveToVault()
                        onDismiss()
                    },
                    testTag = "msg_action_vault",
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            SheetActionItem(
                icon = Icons.Filled.Delete,
                label = "Delete for Me",
                tint = MaterialTheme.colorScheme.error,
                onClick = {
                    onDeleteForMe()
                    onDismiss()
                },
                testTag = "msg_action_delete_self",
            )
            if (message.isOutgoing) {
                SheetActionItem(
                    icon = Icons.Filled.DeleteForever,
                    label = "Delete for Everyone",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        onDeleteForEveryone()
                        onDismiss()
                    },
                    testTag = "msg_action_delete_revoke",
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardTargetSheet(
    chats: List<TelegramChatItem>,
    title: String = "Forward Message To",
    onSelectChat: (TelegramChatItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filterQuery by remember { mutableStateOf("") }
    val filteredChats = remember(chats, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) chats
        else chats.filter {
            it.title.contains(q, ignoreCase = true) || it.kind.label.contains(q, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (chats.isEmpty()) {
                Text(
                    text = "No other synced chats are available yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 20.dp),
                )
            } else {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Search target chat…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filterQuery.isNotEmpty()) {
                            IconButton(onClick = { filterQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear target search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forward_target_search_input"),
                )
                if (filteredChats.isEmpty()) {
                    Text(
                        text = "No synced chats match \"$filterQuery\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                    ) {
                        items(filteredChats, key = { it.chatId }) { target ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable {
                                        onSelectChat(target)
                                        onDismiss()
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TelegramAvatar(
                                        title = target.title,
                                        localFilePath = target.avatarLocalPath,
                                        size = 40.dp,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = target.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = target.kind.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentPickerSheet(
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickDocument: () -> Unit,
    onRecordVoiceNote: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = LocalNexagramColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Attach & Send", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Uses Android Photo Picker and Storage Access Framework with zero broad storage permissions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AttachmentTile(
                    icon = Icons.Filled.Image,
                    title = "Photo",
                    subtitle = "Photo Picker",
                    accent = MaterialTheme.colorScheme.primary,
                    borderColor = ext.silverHairline,
                    onClick = {
                        onDismiss()
                        onPickPhoto()
                    },
                    testTag = "attach_photo_option",
                    modifier = Modifier.weight(1f),
                )
                AttachmentTile(
                    icon = Icons.Filled.Videocam,
                    title = "Video",
                    subtitle = "Photo Picker",
                    accent = MaterialTheme.colorScheme.tertiary,
                    borderColor = ext.silverHairline,
                    onClick = {
                        onDismiss()
                        onPickVideo()
                    },
                    testTag = "attach_video_option",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AttachmentTile(
                    icon = Icons.Filled.AttachFile,
                    title = "Document",
                    subtitle = "Any File (SAF)",
                    accent = ext.verified,
                    borderColor = ext.silverHairline,
                    onClick = {
                        onDismiss()
                        onPickDocument()
                    },
                    testTag = "attach_document_option",
                    modifier = Modifier.weight(1f),
                )
                AttachmentTile(
                    icon = Icons.Filled.Mic,
                    title = "Voice Note",
                    subtitle = "Record Audio",
                    accent = MaterialTheme.colorScheme.secondary,
                    borderColor = ext.silverHairline,
                    onClick = {
                        onDismiss()
                        onRecordVoiceNote()
                    },
                    testTag = "attach_voice_option",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconBadge(
                icon = icon,
                contentDescription = title,
                tint = accent,
                containerColor = accent.copy(alpha = 0.16f),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = icon,
            contentDescription = null,
            tint = tint,
            containerColor = tint.copy(alpha = 0.14f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface,
        )
    }
}
