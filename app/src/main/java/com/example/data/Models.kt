package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class HubCategory(val wire: String, val displayLabel: String, val defaultVibe: String) {
    ROOFTOP("ROOFTOP", "Rooftop Lounge", "Chill Beats"),
    PARK("PARK", "Blossom Plaza", "Golden Dusk"),
    BOARDWALK("BOARDWALK", "Harbor Arcade", "Neon Pier");

    companion object {
        fun fromWire(raw: String): HubCategory =
            entries.firstOrNull { it.wire == raw } ?: ROOFTOP
    }
}

enum class EmoteType(val wire: String, val label: String, val emoji: String) {
    NONE("none", "Idle", ""),
    WAVE("wave", "Wave", "👋"),
    DANCE("dance", "Dance", "💃"),
    HEART("heart", "Heart", "💖"),
    LAUGH("laugh", "Laugh", "😂"),
    SPARKLE("sparkle", "Sparkle", "✨"),
    SPIN("spin", "Spin", "🌀");

    companion object {
        fun fromWire(raw: String): EmoteType =
            entries.firstOrNull { it.wire == raw } ?: NONE
    }
}

data class AvatarAppearance(
    val skinTone: String = "#F1C27D",
    val hairStyle: String = "waves",
    val hairColor: String = "#22E4D6",
    val eyeColor: String = "#1D2448",
    val outfitId: String = "outfit_hoodie_cyan",
    val accessoryId: String = "acc_none",
    val auraId: String = "aura_pulse"
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Traveler",
    val bio: String = "Exploring real-world 3D spaces",
    val level: Long = 1L,
    val xp: Long = 0L,
    val coins: Long = 250L,
    val kudos: Long = 0L,
    val spotsVisited: Long = 0L,
    val skinTone: String = "#F1C27D",
    val hairStyle: String = "waves",
    val hairColor: String = "#22E4D6",
    val eyeColor: String = "#1D2448",
    val outfitId: String = "outfit_hoodie_cyan",
    val accessoryId: String = "acc_none",
    val auraId: String = "aura_pulse",
    val unlockedItems: List<String> = DEFAULT_UNLOCKED_ITEMS,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAppearance(): AvatarAppearance = AvatarAppearance(
        skinTone = skinTone,
        hairStyle = hairStyle,
        hairColor = hairColor,
        eyeColor = eyeColor,
        outfitId = outfitId,
        accessoryId = accessoryId,
        auraId = auraId
    )
}

@Keep
@IgnoreExtraProperties
data class HubCheckin(
    @DocumentId val id: String = "",
    val hubId: String = "",
    val hubName: String = "",
    val category: String = HubCategory.ROOFTOP.wire,
    val rewardCoins: Long = 50L,
    val rewardXp: Long = 40L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendConnection(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val skinTone: String = "#F1C27D",
    val hairStyle: String = "waves",
    val hairColor: String = "#22E4D6",
    val outfitId: String = "outfit_hoodie_cyan",
    val accessoryId: String = "acc_none",
    val lastHubName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toAppearance(): AvatarAppearance = AvatarAppearance(
        skinTone = skinTone,
        hairStyle = hairStyle,
        hairColor = hairColor,
        outfitId = outfitId,
        accessoryId = accessoryId,
        auraId = "aura_none"
    )
}

@Keep
@IgnoreExtraProperties
data class SocialHub(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val visibility: String = "PUBLIC",
    val name: String = "",
    val description: String = "",
    val category: String = HubCategory.ROOFTOP.wire,
    val latitude: Double = 37.7749,
    val longitude: Double = -122.4194,
    val cityLabel: String = "Downtown",
    val vibeTag: String = "Chill Beats",
    val featured: Boolean = false,
    val visitCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hubCategory(): HubCategory = HubCategory.fromWire(category)
}

@Keep
@IgnoreExtraProperties
data class RoomOccupant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val hubId: String = "",
    val displayName: String = "Player",
    val skinTone: String = "#F1C27D",
    val hairStyle: String = "waves",
    val hairColor: String = "#22E4D6",
    val eyeColor: String = "#1D2448",
    val outfitId: String = "outfit_hoodie_cyan",
    val accessoryId: String = "acc_none",
    val auraId: String = "aura_pulse",
    val posX: Double = 0.5,
    val posY: Double = 0.65,
    val emote: String = EmoteType.NONE.wire,
    val lastBubble: String = "",
    val kudosCount: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAppearance(): AvatarAppearance = AvatarAppearance(
        skinTone = skinTone,
        hairStyle = hairStyle,
        hairColor = hairColor,
        eyeColor = eyeColor,
        outfitId = outfitId,
        accessoryId = accessoryId,
        auraId = auraId
    )
}

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val hubId: String = "",
    val senderId: String = "",
    val senderName: String = "Player",
    val senderAccent: String = "#22E4D6",
    val text: String = "",
    val messageType: String = "CHAT",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GeoPointState(
    val latitude: Double = 37.7749,
    val longitude: Double = -122.4194,
    val hasGpsFix: Boolean = false,
    val areaLabel: String = "City Center"
)
