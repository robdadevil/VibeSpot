package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.EmoteType
import com.example.data.RoomMessage
import com.example.data.RoomOccupant
import com.example.data.SocialHub
import com.example.data.UiState
import com.example.data.WardrobeCatalog
import com.example.ui.components.AvatarFigure
import com.example.ui.components.GlassHudPill
import com.example.ui.components.OnlineDot
import com.example.ui.components.hubAccentColor
import com.example.ui.components.hubBackdropRes
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceGlass
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
    hub: SocialHub,
    currentUserId: String,
    occupantsState: UiState<List<RoomOccupant>>,
    messagesState: UiState<List<RoomMessage>>,
    onBack: () -> Unit,
    onTapFloor: (Double, Double) -> Unit,
    onSendEmote: (EmoteType) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendKudos: (RoomOccupant) -> Unit,
    onAddFriend: (RoomOccupant) -> Unit
) {
    BackHandler(onBack = onBack)

    var showChatDrawer by remember { mutableStateOf(false) }
    var draftMessage by remember { mutableStateOf("") }
    var selectedPeer by remember { mutableStateOf<RoomOccupant?>(null) }

    val occupants = (occupantsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val accent = hubAccentColor(hub.hubCategory())
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, showChatDrawer) {
        if (messages.isNotEmpty() && showChatDrawer) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightVoid)
    ) {
        // Full-bleed 3D perspective stage backdrop
        Image(
            painter = painterResource(id = hubBackdropRes(hub.hubCategory())),
            contentDescription = hub.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MidnightVoid.copy(alpha = 0.55f),
                            Color.Transparent,
                            Color.Transparent,
                            MidnightVoid.copy(alpha = 0.72f)
                        )
                    )
                )
        )

        // Interactive 3D Floor Plane & Depth-Sorted Avatars
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hub.id) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width.toFloat()).toDouble().coerceIn(0.10, 0.90)
                        val ny = (offset.y / size.height.toFloat()).toDouble().coerceIn(0.42, 0.84)
                        onTapFloor(nx, ny)
                    }
                }
        ) {
            val stageW = constraints.maxWidth.toFloat()
            val stageH = constraints.maxHeight.toFloat()

            // Sort back-to-front by posY for realistic 3D perspective stacking
            occupants.sortedBy { it.posY }.forEach { occupant ->
                val isMe = occupant.userId == currentUserId
                val animX by animateFloatAsState(
                    targetValue = occupant.posX.toFloat(),
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "avatar_x_${occupant.userId}"
                )
                val animY by animateFloatAsState(
                    targetValue = occupant.posY.toFloat(),
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "avatar_y_${occupant.userId}"
                )
                // Scale avatars bigger in foreground (higher Y) and smaller further back!
                val depthScale = (0.72f + ((animY - 0.40f).coerceIn(0f, 0.50f) * 0.85f))
                val avatarSize = (132 * depthScale).dp

                Column(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (animX * stageW - (avatarSize.toPx() / 2f)).roundToInt(),
                                (animY * stageH - avatarSize.toPx() * 0.90f).roundToInt()
                            )
                        }
                        .clickable { if (!isMe) selectedPeer = occupant },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Floating speech bubble above head
                    if (occupant.lastBubble.isNotBlank()) {
                        Surface(
                            color = MidnightVoid.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isMe) ElectricCyan.copy(alpha = 0.7f) else NeonCoral.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .widthIn(max = 156.dp)
                        ) {
                            Text(
                                text = occupant.lastBubble,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    AvatarFigure(
                        appearance = occupant.toAppearance(),
                        size = avatarSize,
                        emote = EmoteType.fromWire(occupant.emote),
                        showPedestal = true
                    )

                    // Nameplate
                    Surface(
                        color = if (isMe) ElectricCyan else MidnightVoid.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.offset(y = (-8).dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = occupant.displayName.take(14),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMe) MidnightVoid else MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            if (occupant.kudosCount > 0L) {
                                Text(
                                    text = "♥${occupant.kudosCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMe) MidnightVoid else NeonCoral
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = SurfaceGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("room_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Leave 3D room",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            GlassHudPill(borderColor = accent.copy(alpha = 0.6f)) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = hub.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        OnlineDot(color = accent)
                        Text(
                            text = "${occupants.size} in space · Tap floor to move",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                color = SurfaceGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                IconButton(
                    onClick = { showChatDrawer = !showChatDrawer },
                    modifier = Modifier.testTag("toggle_chat_button")
                ) {
                    Icon(
                        imageVector = if (showChatDrawer) Icons.Rounded.Close else Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "Toggle live chat",
                        tint = ElectricCyan
                    )
                }
            }
        }

        // Bottom Controls: Emote Bar + Optional Live Chat Drawer + Quick Input
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = showChatDrawer) {
                Surface(
                    color = MidnightVoid.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    if (messages.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Say hi or wave to start the conversation!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val senderColor = WardrobeCatalog.parseColor(msg.senderAccent, ElectricCyan)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg.senderName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = senderColor
                                    )
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Emote Dock
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(EmoteType.entries.filter { it != EmoteType.NONE }) { emote ->
                    Surface(
                        color = SurfaceGlass,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .clickable { onSendEmote(emote) }
                            .testTag("emote_${emote.wire}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = emote.emoji, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = emote.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Chat Input Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftMessage,
                    onValueChange = { if (it.length <= 180) draftMessage = it },
                    placeholder = { Text("Say something in the room…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MidnightVoid.copy(alpha = 0.88f),
                        unfocusedContainerColor = MidnightVoid.copy(alpha = 0.82f),
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("room_chat_input")
                )
                Surface(
                    color = ElectricCyan,
                    shape = CircleShape,
                    modifier = Modifier.size(50.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (draftMessage.isNotBlank()) {
                                onSendMessage(draftMessage)
                                draftMessage = ""
                            }
                        },
                        modifier = Modifier.testTag("send_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message",
                            tint = MidnightVoid
                        )
                    }
                }
            }
        }
    }

    // Peer Avatar Social Sheet
    val peer = selectedPeer
    if (peer != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedPeer = null },
            sheetState = sheetState,
            containerColor = DeepIndigo
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarFigure(
                    appearance = peer.toAppearance(),
                    size = 140.dp,
                    emote = EmoteType.WAVE
                )
                Text(
                    text = peer.displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Favorite, null, tint = NeonCoral, modifier = Modifier.size(16.dp))
                    Text(
                        text = "${peer.kudosCount} Kudos in this room",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            onSendKudos(peer)
                            selectedPeer = null
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCoral, contentColor = Color.White)
                    ) {
                        Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kudos +1")
                    }
                    OutlinedButton(
                        onClick = {
                            onAddFriend(peer)
                            selectedPeer = null
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Friend")
                    }
                }
            }
        }
    }
}
