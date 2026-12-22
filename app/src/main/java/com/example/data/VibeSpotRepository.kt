package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.cos
import kotlin.math.sin

class VibeSpotRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                logIfStillSignedIn(userId, error, OperationType.GET, "users/$userId")
                throw error
            }

    suspend fun ensureUserProfile(userId: String, fallbackDisplayName: String): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val cleanName = fallbackDisplayName
                .trim()
                .ifBlank { "VibeTraveler" }
                .take(30)
                .let { if (it.length < 2) "Vibe$it" else it }
            val payload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "bio" to "Exploring real-world 3D spaces",
                "level" to 1L,
                "xp" to 0L,
                "coins" to 250L,
                "kudos" to 0L,
                "spotsVisited" to 0L,
                "skinTone" to "#F1C27D",
                "hairStyle" to "waves",
                "hairColor" to "#22E4D6",
                "eyeColor" to "#1D2448",
                "outfitId" to "outfit_hoodie_cyan",
                "accessoryId" to "acc_none",
                "auraId" to "aura_pulse",
                "unlockedItems" to DEFAULT_UNLOCKED_ITEMS,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            val created = ref.get().await().toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(id = uid, userId = uid, displayName = cleanName)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAvatarAppearance(
        userId: String,
        appearance: AvatarAppearance
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).update(
                mapOf(
                    "skinTone" to appearance.skinTone,
                    "hairStyle" to appearance.hairStyle,
                    "hairColor" to appearance.hairColor,
                    "eyeColor" to appearance.eyeColor,
                    "outfitId" to appearance.outfitId,
                    "accessoryId" to appearance.accessoryId,
                    "auraId" to appearance.auraId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileBio(userId: String, displayName: String, bio: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeName = displayName.trim().take(30)
            require(safeName.length in 2..30) { "Display name must be 2–30 characters" }
            val safeBio = bio.trim().take(160)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "bio" to safeBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchaseAndEquipItem(
        userId: String,
        item: WardrobeItem
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val ref = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val currentCoins = snap.getLong("coins") ?: 0L
                val unlocked = (snap.get("unlockedItems") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList() ?: DEFAULT_UNLOCKED_ITEMS.toMutableList()
                val alreadyOwned = unlocked.contains(item.id)
                if (!alreadyOwned && currentCoins < item.priceCoins) {
                    throw IllegalStateException("Need ${item.priceCoins - currentCoins} more Vibe Coins")
                }
                val newCoins = if (alreadyOwned) currentCoins else currentCoins - item.priceCoins
                if (!alreadyOwned && unlocked.size < 60) {
                    unlocked.add(item.id)
                }
                val slotField = when (item.slot) {
                    WardrobeSlot.OUTFIT -> "outfitId"
                    WardrobeSlot.ACCESSORY -> "accessoryId"
                    WardrobeSlot.AURA -> "auraId"
                }
                tx.update(
                    ref,
                    mapOf(
                        "coins" to newCoins,
                        "unlockedItems" to unlocked,
                        slotField to item.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-World Hubs ---
    fun observePublicHubs(): Flow<List<SocialHub>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("hubs")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SocialHub::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.featured }
                }
                .catch { error ->
                    logIfStillSignedIn(uid, error, OperationType.LIST, "hubs")
                    throw error
                }
        )
    }

    suspend fun seedStarterHubsIfEmpty(
        anchorLat: Double,
        anchorLon: Double,
        areaLabel: String
    ): Result<Unit> {
        val path = "hubs"
        return try {
            val uid = requireUserId()
            val existing = db.collection("hubs")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) return Result.success(Unit)

            val starterHubs = listOf(
                Triple("hub_skyline_rooftop", HubCategory.ROOFTOP, "Skyline Rooftop Lounge") to Pair(
                    "Golden-hour beats, velvet booths, and glowing skyline views.",
                    "Chill Beats"
                ),
                Triple("hub_sakura_plaza", HubCategory.PARK, "Blossom Lantern Plaza") to Pair(
                    "Open-air courtyard surrounded by glowing cherry trees & fountain.",
                    "Cozy Dusk"
                ),
                Triple("hub_neon_boardwalk", HubCategory.BOARDWALK, "Harbor Neon Arcade") to Pair(
                    "Pier boardwalk with Ferris wheel glow, retro games & sunset vibes.",
                    "Arcade Vibes"
                ),
                Triple("hub_pulse_terrace", HubCategory.ROOFTOP, "Cloud 9 Terrace") to Pair(
                    "Late-night fashion showcase deck for avatar meetups.",
                    "Fashion"
                ),
                Triple("hub_breeze_pier", HubCategory.BOARDWALK, "Starlight Pier") to Pair(
                    "Relaxed oceanfront deck to wave, chat & collect coins.",
                    "Friends"
                )
            )
            val batch = db.batch()
            starterHubs.forEachIndexed { index, (meta, copy) ->
                val angle = (index * 72.0) * Math.PI / 180.0
                val radiusDeg = 0.0024 + (index % 2) * 0.0014
                val lat = (anchorLat + sin(angle) * radiusDeg).coerceIn(-89.0, 89.0)
                val lon = (anchorLon + cos(angle) * radiusDeg).coerceIn(-179.0, 179.0)
                val docRef = db.collection("hubs").document(meta.first)
                batch.set(
                    docRef,
                    mapOf(
                        "creatorId" to uid,
                        "visibility" to "PUBLIC",
                        "name" to meta.third,
                        "description" to copy.first,
                        "category" to meta.second.wire,
                        "latitude" to lat,
                        "longitude" to lon,
                        "cityLabel" to areaLabel.take(50).ifBlank { "City Center" },
                        "vibeTag" to copy.second,
                        "featured" to (index < 3),
                        "visitCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createHub(
        name: String,
        description: String,
        category: HubCategory,
        vibeTag: String,
        cityLabel: String,
        latitude: Double,
        longitude: Double
    ): Result<String> {
        val path = "hubs"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(40)
            require(safeName.length in 2..40) { "Spot name must be 2–40 characters" }
            val safeDesc = description.trim().take(180).ifBlank { "Live 3D avatar hangout spot" }
            val safeVibe = vibeTag.trim().take(24).ifBlank { category.defaultVibe }
            val safeCity = cityLabel.trim().take(50).ifBlank { "Nearby" }

            val docRef = db.collection("hubs").document()
            docRef.set(
                mapOf(
                    "creatorId" to uid,
                    "visibility" to "PUBLIC",
                    "name" to safeName,
                    "description" to safeDesc,
                    "category" to category.wire,
                    "latitude" to latitude.coerceIn(-89.9, 89.9),
                    "longitude" to longitude.coerceIn(-179.9, 179.9),
                    "cityLabel" to safeCity,
                    "vibeTag" to safeVibe,
                    "featured" to false,
                    "visitCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkInToHub(
        userId: String,
        hub: SocialHub,
        rewardCoins: Long = 50L,
        rewardXp: Long = 40L
    ): Result<Boolean> {
        val checkinPath = "users/$userId/checkins/${hub.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val checkinRef = db.collection("users").document(uid).collection("checkins").document(hub.id)
            val alreadyChecked = checkinRef.get().await().exists()

            if (!alreadyChecked) {
                // Save passport stamp
                checkinRef.set(
                    mapOf(
                        "hubId" to hub.id,
                        "hubName" to hub.name.take(40),
                        "category" to hub.hubCategory().wire,
                        "rewardCoins" to rewardCoins,
                        "rewardXp" to rewardXp,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Award player coins, xp, level, and spotsVisited
                val userRef = db.collection("users").document(uid)
                db.runTransaction { tx ->
                    val snap = tx.get(userRef)
                    val curCoins = snap.getLong("coins") ?: 0L
                    val curXp = snap.getLong("xp") ?: 0L
                    val curVisited = snap.getLong("spotsVisited") ?: 0L
                    val newXp = curXp + rewardXp
                    val newLevel = (1L + newXp / 120L).coerceIn(1L, 100L)
                    tx.update(
                        userRef,
                        mapOf(
                            "coins" to (curCoins + rewardCoins).coerceAtMost(1000000L),
                            "xp" to newXp.coerceAtMost(1000000L),
                            "level" to newLevel,
                            "spotsVisited" to (curVisited + 1L).coerceAtMost(100000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()

                // Increment hub visitCount by +1
                val hubRef = db.collection("hubs").document(hub.id)
                db.runTransaction { tx ->
                    val snap = tx.get(hubRef)
                    val count = snap.getLong("visitCount") ?: 0L
                    tx.update(
                        hubRef,
                        mapOf(
                            "visitCount" to count + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
                Result.success(true)
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, checkinPath)
            Result.failure(e)
        }
    }

    // --- 3D Room Occupants (Live Multiplayer Presence) ---
    fun observeRoomOccupants(hubId: String): Flow<List<RoomOccupant>> = flow {
        val uid = requireUserId()
        val path = "hubs/$hubId/occupants"
        emitAll(
            db.collection("hubs").document(hubId).collection("occupants")
                .whereEqualTo("hubId", hubId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomOccupant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active }
                        .sortedBy { it.posY }
                }
                .catch { error ->
                    logIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun enterRoom(hubId: String, profile: UserProfile): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "hubs/$hubId/occupants/$uid"
        return try {
            val docRef = db.collection("hubs").document(hubId).collection("occupants").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to profile.displayName.take(30),
                        "skinTone" to profile.skinTone,
                        "hairStyle" to profile.hairStyle,
                        "hairColor" to profile.hairColor,
                        "eyeColor" to profile.eyeColor,
                        "outfitId" to profile.outfitId,
                        "accessoryId" to profile.accessoryId,
                        "auraId" to profile.auraId,
                        "emote" to EmoteType.WAVE.wire,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val startX = (0.35 + (uid.hashCode().rem(30).let { kotlin.math.abs(it) } / 100.0)).coerceIn(0.22, 0.78)
                val startY = (0.60 + (uid.hashCode().rem(16).let { kotlin.math.abs(it) } / 100.0)).coerceIn(0.56, 0.80)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "hubId" to hubId,
                        "displayName" to profile.displayName.take(30),
                        "skinTone" to profile.skinTone,
                        "hairStyle" to profile.hairStyle,
                        "hairColor" to profile.hairColor,
                        "eyeColor" to profile.eyeColor,
                        "outfitId" to profile.outfitId,
                        "accessoryId" to profile.accessoryId,
                        "auraId" to profile.auraId,
                        "posX" to startX,
                        "posY" to startY,
                        "emote" to EmoteType.WAVE.wire,
                        "lastBubble" to "",
                        "kudosCount" to 0L,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun moveAvatarInRoom(hubId: String, posX: Double, posY: Double): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "hubs/$hubId/occupants/$uid"
        return try {
            db.collection("hubs").document(hubId).collection("occupants").document(uid)
                .update(
                    mapOf(
                        "posX" to posX.coerceIn(0.10, 0.90),
                        "posY" to posY.coerceIn(0.40, 0.86),
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun triggerEmote(hubId: String, emote: EmoteType, senderName: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "hubs/$hubId/occupants/$uid"
        return try {
            db.collection("hubs").document(hubId).collection("occupants").document(uid)
                .update(
                    mapOf(
                        "emote" to emote.wire,
                        "lastBubble" to "${emote.emoji} ${emote.label}!",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (emote != EmoteType.NONE) {
                sendRoomMessage(
                    hubId = hubId,
                    senderName = senderName,
                    senderAccent = "#FF5C8A",
                    text = "${emote.emoji} ${emote.label.lowercase()}s",
                    messageType = "EMOTE"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(hubId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "hubs/$hubId/occupants/$uid"
        return try {
            db.collection("hubs").document(hubId).collection("occupants").document(uid)
                .update(
                    mapOf(
                        "active" to false,
                        "emote" to EmoteType.NONE.wire,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendKudosToOccupant(hubId: String, targetUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid == targetUid) return Result.success(Unit)
        val path = "hubs/$hubId/occupants/$targetUid"
        return try {
            val ref = db.collection("hubs").document(hubId).collection("occupants").document(targetUid)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val current = snap.getLong("kudosCount") ?: 0L
                tx.update(
                    ref,
                    mapOf(
                        "kudosCount" to current + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Live Room Messages ---
    fun observeRoomMessages(hubId: String): Flow<List<RoomMessage>> = flow {
        val uid = requireUserId()
        val path = "hubs/$hubId/messages"
        emitAll(
            db.collection("hubs").document(hubId).collection("messages")
                .whereEqualTo("hubId", hubId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        .takeLast(40)
                }
                .catch { error ->
                    logIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun sendRoomMessage(
        hubId: String,
        senderName: String,
        senderAccent: String,
        text: String,
        messageType: String = "CHAT"
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "hubs/$hubId/messages"
        return try {
            val clean = text.trim().take(180)
            require(clean.isNotEmpty()) { "Message cannot be empty" }
            val safeName = senderName.trim().take(30).let { if (it.length < 2) "Player" else it }
            db.collection("hubs").document(hubId).collection("messages").document()
                .set(
                    mapOf(
                        "hubId" to hubId,
                        "senderId" to uid,
                        "senderName" to safeName,
                        "senderAccent" to senderAccent.take(16).ifBlank { "#22E4D6" },
                        "text" to clean,
                        "messageType" to messageType,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (messageType == "CHAT") {
                db.collection("hubs").document(hubId).collection("occupants").document(uid)
                    .update(
                        mapOf(
                            "lastBubble" to clean.take(120),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Passport Check-ins & Friends ---
    fun observeCheckins(userId: String): Flow<List<HubCheckin>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/checkins"
        emitAll(
            db.collection("users").document(uid).collection("checkins")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(HubCheckin::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeFriends(userId: String): Flow<List<FriendConnection>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/friends"
        emitAll(
            db.collection("users").document(uid).collection("friends")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FriendConnection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfStillSignedIn(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addFriendFromOccupant(
        userId: String,
        occupant: RoomOccupant,
        hubName: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId || occupant.userId == uid) return Result.success(Unit)
        val path = "users/$uid/friends/${occupant.userId}"
        return try {
            db.collection("users").document(uid).collection("friends").document(occupant.userId)
                .set(
                    mapOf(
                        "friendUid" to occupant.userId,
                        "displayName" to occupant.displayName.take(30),
                        "skinTone" to occupant.skinTone,
                        "hairStyle" to occupant.hairStyle,
                        "hairColor" to occupant.hairColor,
                        "outfitId" to occupant.outfitId,
                        "accessoryId" to occupant.accessoryId,
                        "lastHubName" to hubName.take(40).ifBlank { "VibeSpot" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(userId: String, friendUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (uid != userId) return Result.success(Unit)
        val path = "users/$uid/friends/$friendUid"
        return try {
            db.collection("users").document(uid).collection("friends").document(friendUid)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logIfStillSignedIn(
        expectedUid: String,
        error: Throwable,
        op: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }
}
