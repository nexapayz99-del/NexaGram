package com.example.ui.screens.voice

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SpeakerPhone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.MicAppearanceStyle
import com.example.data.telegram.TelegramVoiceCallSnapshot
import com.example.data.telegram.TelegramVoiceParticipant
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalNexagramColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceChatSheet(
    groupCallId: Int,
    chatTitle: String,
    snapshot: TelegramVoiceCallSnapshot?,
    micAppearanceStyle: MicAppearanceStyle,
    nonBlinkingMicIndicator: Boolean,
    onToggleNonBlinkingMic: ((Boolean) -> Unit)? = null,
    onRefresh: () -> Unit,
    onToggleSelfMute: (Boolean) -> Unit,
    onLeaveCall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val ext = LocalNexagramColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selfParticipant = snapshot?.participants?.firstOrNull { it.isCurrentUser }
    val isSelfMuted = selfParticipant?.isMutedBySelf ?: true
    val isTransmitting = (snapshot?.isJoined == true) && !isSelfMuted

    var isSpeakerOn by remember {
        @Suppress("DEPRECATION")
        mutableStateOf(audioManager?.isSpeakerphoneOn ?: false)
    }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var volumeLevel by remember(audioManager) {
        val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2)
        mutableFloatStateOf(current.toFloat() / maxVolume.toFloat())
    }

    LaunchedEffect(groupCallId) {
        onRefresh()
    }

    // Pulse animation is active by default when transmitting; disabled only if user opted into non-blinking mode.
    val pulseScale = if (isTransmitting && !nonBlinkingMicIndicator) {
        val infinite = rememberInfiniteTransition(label = "mic_pulse")
        val animated by infinite.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mic_pulse_scale",
        )
        animated
    } else {
        1.0f
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot?.title?.ifBlank { "$chatTitle Voice Chat" } ?: "$chatTitle Voice Chat",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${snapshot?.participantCount ?: 0} participants · Group Call #$groupCallId",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("voice_chat_refresh_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh voice chat")
                }
            }

            // Honest, unambiguous microphone transmission state banner
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, ext.silverHairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val micAccent = if (isTransmitting) ext.verified else MaterialTheme.colorScheme.error
                    val ringModifier = when (micAppearanceStyle) {
                        MicAppearanceStyle.CLASSIC_SILVER -> Modifier.border(3.dp, ext.metallicSheen, CircleShape)
                        MicAppearanceStyle.ROYAL_PULSE -> Modifier.border(
                            3.dp,
                            Brush.linearGradient(listOf(ext.royalGradientStart, ext.royalGradientEnd)),
                            CircleShape,
                        )
                        MicAppearanceStyle.MINIMAL_RING -> Modifier.border(2.dp, micAccent, CircleShape)
                    }

                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(micAccent.copy(alpha = 0.16f))
                            .then(ringModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isTransmitting) Icons.Filled.Mic else Icons.Filled.MicOff,
                            contentDescription = if (isTransmitting) "Microphone transmitting" else "Microphone muted",
                            tint = micAccent,
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    StatusPill(
                        label = when {
                            isTransmitting -> "MIC LIVE · TRANSMITTING"
                            snapshot?.isJoined == true -> "MIC MUTED · NOT TRANSMITTING"
                            else -> "LISTENING / SIGNALLING VIEW · MIC MUTED"
                        },
                        dotColor = micAccent,
                        modifier = Modifier.testTag("voice_chat_mic_status_pill"),
                    )

                    Text(
                        text = buildString {
                            append("Indicator mode: ")
                            append(if (nonBlinkingMicIndicator) "Steady (non-blinking)" else "Pulsing (default)")
                            append(" · Style: ${micAppearanceStyle.label}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (onToggleNonBlinkingMic != null) {
                        HorizontalDivider(color = ext.silverHairline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Steady (Non-Blinking) Mic Indicator",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = "OFF by default. Always displays real mute and live state.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = nonBlinkingMicIndicator,
                                onCheckedChange = onToggleNonBlinkingMic,
                                modifier = Modifier.testTag("voice_chat_non_blinking_switch"),
                            )
                        }
                    }
                }
            }

            // Real AudioManager Speaker & Volume Controls + TDLib Signaling Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val next = !isSpeakerOn
                        isSpeakerOn = next
                        @Suppress("DEPRECATION")
                        audioManager?.isSpeakerphoneOn = next
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_chat_speaker_button"),
                ) {
                    Icon(
                        imageVector = if (isSpeakerOn) Icons.Filled.SpeakerPhone else Icons.Filled.PhoneInTalk,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSpeakerOn) "Speaker On" else "Earpiece")
                }

                Button(
                    onClick = { onToggleSelfMute(!isSelfMuted) },
                    enabled = snapshot?.isJoined == true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_chat_mute_button"),
                ) {
                    Icon(
                        imageVector = if (isSelfMuted) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSelfMuted) "Unmute" else "Mute Mic")
                }
            }

            // System output volume slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Output volume",
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = volumeLevel,
                    onValueChange = { fraction ->
                        volumeLevel = fraction
                        val index = (fraction * maxVolume).toInt().coerceIn(0, maxVolume)
                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_chat_volume_slider"),
                )
            }

            // Honest WebRTC native audio bridge notice
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TDLib handles live group call signaling, participant rosters, and mute/leave state natively. Full bidirectional PCM WebRTC audio transmission requires Telegram's separate native C++ tgcalls library, which is not bundled in tdl-coroutines.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            HorizontalDivider(color = ext.silverHairline)

            Text(
                text = "Participants (${snapshot?.participants?.size ?: 0})",
                style = MaterialTheme.typography.titleMedium,
            )

            val participants = snapshot?.participants.orEmpty()
            if (participants.isEmpty()) {
                Text(
                    text = "No participant updates received yet from TDLib for this call.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                ) {
                    items(participants, key = { it.participantKey }) { participant ->
                        VoiceParticipantRow(participant = participant)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Close")
                }
                if (snapshot?.isJoined == true) {
                    Button(
                        onClick = {
                            onLeaveCall()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_chat_leave_button"),
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Leave Call")
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceParticipantRow(participant: TelegramVoiceParticipant) {
    val ext = LocalNexagramColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (participant.isCurrentUser) "${participant.displayName} (You)" else participant.displayName,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = when {
                        participant.isSpeaking -> "Speaking"
                        participant.isMutedBySelf || participant.isMutedForAll -> "Muted"
                        participant.isHandRaised -> "Hand raised"
                        else -> "Listening"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (participant.isSpeaking) ext.verified else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = when {
                    participant.isSpeaking -> Icons.Filled.GraphicEq
                    participant.isMutedBySelf || participant.isMutedForAll -> Icons.Filled.MicOff
                    else -> Icons.Filled.Mic
                },
                contentDescription = null,
                tint = if (participant.isSpeaking) ext.verified else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
