package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AvatarAppearance
import com.example.data.DEFAULT_UNLOCKED_ITEMS
import com.example.data.EmoteType
import com.example.data.UserProfile
import com.example.data.WardrobeCatalog
import com.example.data.WardrobeItem
import com.example.data.WardrobeSlot
import com.example.ui.components.AvatarFigure
import com.example.ui.components.CoinCounterPill
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceIndigo
import com.example.ui.theme.VioletGlow

@Composable
fun AvatarStudioScreen(
    profile: UserProfile?,
    savedPhotoAvatar: Bitmap?,
    onOpenPhotoCreator: () -> Unit,
    onSaveAppearance: (AvatarAppearance) -> Unit,
    onBuyOrEquipItem: (WardrobeItem) -> Unit
) {
    var draft by remember(profile?.id) {
        mutableStateOf(profile?.toAppearance() ?: AvatarAppearance())
    }
    var previewYaw by remember { mutableFloatStateOf(0f) }
    var previewEmote by remember { mutableStateOf(EmoteType.NONE) }
    var activeTab by remember { mutableIntStateOf(0) }
    var showPhotoPortrait by remember(savedPhotoAvatar) { mutableStateOf(savedPhotoAvatar != null) }
    val unlocked = profile?.unlockedItems ?: DEFAULT_UNLOCKED_ITEMS

    // Keep equipped items synced when profile updates after purchase
    LaunchedEffect(profile?.outfitId, profile?.accessoryId, profile?.auraId) {
        if (profile != null) {
            draft = draft.copy(
                outfitId = profile.outfitId,
                accessoryId = profile.accessoryId,
                auraId = profile.auraId
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightVoid)
    ) {
        // 3D Turntable Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(272.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1F234B), Color(0xFF131733), MidnightVoid)
                    )
                )
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        previewYaw = (previewYaw + dragAmount * 0.45f).coerceIn(-55f, 55f)
                    }
                }
        ) {
            // Top HUD
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Avatar Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Drag to rotate 3D look",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CoinCounterPill(coins = profile?.coins ?: 250L)
            }

            // Stage pedestal & Avatar (toggle between Lifelike Photo Portrait and 3D Interactive Rig)
            if (showPhotoPortrait && savedPhotoAvatar != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                        .size(182.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, ElectricCyan, CircleShape)
                ) {
                    Image(
                        bitmap = savedPhotoAvatar.asImageBitmap(),
                        contentDescription = "Your lifelike AI avatar portrait",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                AvatarFigure(
                    appearance = draft,
                    size = 195.dp,
                    yawDegrees = previewYaw,
                    emote = previewEmote,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                )
            }

            // Photo-to-Avatar CTA button (left edge of stage)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (savedPhotoAvatar != null) {
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showPhotoPortrait = !showPhotoPortrait }
                            .testTag("toggle_portrait_mode")
                    ) {
                        Text(
                            text = if (showPhotoPortrait) "3D Rig" else "Photo AI",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                Surface(
                    color = NeonCoral,
                    shape = RoundedCornerShape(50),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenPhotoCreator)
                        .testTag("open_photo_avatar_creator")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = "Create avatar from photos",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "4+ Photos",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            // Quick emote pose buttons on stage edge
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(EmoteType.WAVE, EmoteType.DANCE, EmoteType.SPARKLE).forEach { emote ->
                    Surface(
                        color = if (previewEmote == emote) ElectricCyan else SurfaceElevated,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { previewEmote = if (previewEmote == emote) EmoteType.NONE else emote }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emote.emoji, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        // Studio Category Tabs
        val tabs = listOf(
            "Look" to Icons.Rounded.Face,
            "Style" to Icons.Rounded.Checkroom,
            "Shop" to Icons.Rounded.ShoppingBag
        )
        TabRow(
            selectedTabIndex = activeTab,
            containerColor = DeepIndigo,
            contentColor = ElectricCyan
        ) {
            tabs.forEachIndexed { idx, (label, icon) ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = { Text(label, style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        // Active Tab Content
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item {
                        SectionHeader("Skin Tone")
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(WardrobeCatalog.skinTones) { tone ->
                                ColorSwatchCircle(
                                    hex = tone.hex,
                                    selected = draft.skinTone.equals(tone.hex, ignoreCase = true),
                                    onClick = { draft = draft.copy(skinTone = tone.hex) }
                                )
                            }
                        }
                    }
                    item {
                        SectionHeader("Hair Style")
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WardrobeCatalog.hairStyles) { style ->
                                FilterChip(
                                    selected = draft.hairStyle == style.id,
                                    onClick = { draft = draft.copy(hairStyle = style.id) },
                                    label = { Text(style.label) }
                                )
                            }
                        }
                    }
                    item {
                        SectionHeader("Hair Color")
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(WardrobeCatalog.hairColors) { color ->
                                ColorSwatchCircle(
                                    hex = color.hex,
                                    selected = draft.hairColor.equals(color.hex, ignoreCase = true),
                                    onClick = { draft = draft.copy(hairColor = color.hex) }
                                )
                            }
                        }
                    }
                    item {
                        SectionHeader("Eye Color")
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(WardrobeCatalog.eyeColors) { color ->
                                ColorSwatchCircle(
                                    hex = color.hex,
                                    selected = draft.eyeColor.equals(color.hex, ignoreCase = true),
                                    onClick = { draft = draft.copy(eyeColor = color.hex) }
                                )
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = { onSaveAppearance(draft) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_look_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = MidnightVoid
                            )
                        ) {
                            Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Look", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                1 -> {
                    WardrobeSlot.entries.forEach { slot ->
                        item {
                            SectionHeader(slot.label)
                            Spacer(modifier = Modifier.height(8.dp))
                            val ownedItems = WardrobeCatalog.allItems.filter {
                                it.slot == slot && (unlocked.contains(it.id) || it.priceCoins == 0)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(ownedItems, key = { it.id }) { item ->
                                    val equipped = when (slot) {
                                        WardrobeSlot.OUTFIT -> draft.outfitId == item.id
                                        WardrobeSlot.ACCESSORY -> draft.accessoryId == item.id
                                        WardrobeSlot.AURA -> draft.auraId == item.id
                                    }
                                    WardrobeCard(
                                        item = item,
                                        isOwned = true,
                                        isEquipped = equipped,
                                        onClick = {
                                            draft = when (slot) {
                                                WardrobeSlot.OUTFIT -> draft.copy(outfitId = item.id)
                                                WardrobeSlot.ACCESSORY -> draft.copy(accessoryId = item.id)
                                                WardrobeSlot.AURA -> draft.copy(auraId = item.id)
                                            }
                                            onBuyOrEquipItem(item)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val shopItems = WardrobeCatalog.allItems.filter { it.priceCoins > 0 }
                    items(shopItems, key = { it.id }) { item ->
                        val owned = unlocked.contains(item.id)
                        val equipped = when (item.slot) {
                            WardrobeSlot.OUTFIT -> draft.outfitId == item.id
                            WardrobeSlot.ACCESSORY -> draft.accessoryId == item.id
                            WardrobeSlot.AURA -> draft.auraId == item.id
                        }
                        ShopRowCard(
                            item = item,
                            isOwned = owned,
                            isEquipped = equipped,
                            playerCoins = profile?.coins ?: 0L,
                            onAction = { onBuyOrEquipItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ColorSwatchCircle(
    hex: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatchColor = WardrobeCatalog.parseColor(hex)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) ElectricCyan else Color.White.copy(alpha = 0.25f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = if (swatchColor.red + swatchColor.green + swatchColor.blue > 1.8f) MidnightVoid else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WardrobeCard(
    item: WardrobeItem,
    isOwned: Boolean,
    isEquipped: Boolean,
    onClick: () -> Unit
) {
    val primary = WardrobeCatalog.parseColor(item.primaryHex)
    val accent = WardrobeCatalog.parseColor(item.accentHex)
    Surface(
        modifier = Modifier
            .width(120.dp)
            .clickable(onClick = onClick),
        color = SurfaceIndigo,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isEquipped) 2.dp else 1.dp,
            color = if (isEquipped) ElectricCyan else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(primary, accent))),
                contentAlignment = Alignment.Center
            ) {
                if (isEquipped) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                } else if (!isOwned) {
                    Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = if (isEquipped) "Equipped" else item.rarity,
                style = MaterialTheme.typography.labelSmall,
                color = if (isEquipped) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShopRowCard(
    item: WardrobeItem,
    isOwned: Boolean,
    isEquipped: Boolean,
    playerCoins: Long,
    onAction: () -> Unit
) {
    val primary = WardrobeCatalog.parseColor(item.primaryHex)
    val accent = WardrobeCatalog.parseColor(item.accentHex)
    val rarityColor = if (item.rarity == "Epic") SolarGold else VioletGlow
    val canAfford = isOwned || playerCoins >= item.priceCoins

    Surface(
        color = SurfaceIndigo,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, rarityColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(primary, accent))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.rarity,
                        style = MaterialTheme.typography.labelSmall,
                        color = rarityColor
                    )
                    Text(
                        text = "• ${item.slot.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onAction,
                enabled = canAfford && !isEquipped,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isEquipped -> SurfaceElevated
                        isOwned -> ElectricCyan
                        else -> SolarGold
                    },
                    contentColor = MidnightVoid
                )
            ) {
                when {
                    isEquipped -> Text("Worn")
                    isOwned -> Text("Equip")
                    else -> {
                        Icon(Icons.Rounded.MonetizationOn, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(item.priceCoins.toString())
                    }
                }
            }
        }
    }
}
