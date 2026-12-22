package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AvatarAppearance
import com.example.data.EmoteType
import com.example.data.FriendConnection
import com.example.data.GeoPointState
import com.example.data.HubCategory
import com.example.data.HubCheckin
import com.example.data.LikenessAnalysis
import com.example.data.PhotoAngle
import com.example.data.PhotoAvatarAiService
import com.example.data.PhotoBitmapUtils
import com.example.data.RoomMessage
import com.example.data.RoomOccupant
import com.example.data.SocialHub
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VibeSpotRepository
import com.example.data.WardrobeItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PhotoAvatarGenState {
    data object Idle : PhotoAvatarGenState
    data object Analyzing : PhotoAvatarGenState
    data class GeneratingPortrait(val analysis: LikenessAnalysis) : PhotoAvatarGenState
    data class Success(val portraitBitmap: Bitmap, val analysis: LikenessAnalysis) : PhotoAvatarGenState
    data class Error(val message: String, val partialAnalysis: LikenessAnalysis? = null) : PhotoAvatarGenState
}

@OptIn(ExperimentalCoroutinesApi::class)
class VibeSpotViewModel(
    private val repository: VibeSpotRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val photoAvatarAiService: PhotoAvatarAiService = PhotoAvatarAiService()
) : ViewModel() {

    private val _geoState = MutableStateFlow(GeoPointState())
    val geoState: StateFlow<GeoPointState> = _geoState.asStateFlow()

    private val _activeHubId = MutableStateFlow<String?>(null)
    val activeHubId: StateFlow<String?> = _activeHubId.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _photoGenState = MutableStateFlow<PhotoAvatarGenState>(PhotoAvatarGenState.Idle)
    val photoGenState: StateFlow<PhotoAvatarGenState> = _photoGenState.asStateFlow()

    private val _savedPhotoAvatar = MutableStateFlow<Bitmap?>(null)
    val savedPhotoAvatar: StateFlow<Bitmap?> = _savedPhotoAvatar.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreErrorOrRethrow(error)
                Log.w(TAG, "Profile stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val hubsState: StateFlow<UiState<List<SocialHub>>> =
        repository.observePublicHubs()
            .map<List<SocialHub>, UiState<List<SocialHub>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreErrorOrRethrow(error)
                Log.w(TAG, "Hubs stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load nearby hubs"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val checkinsState: StateFlow<UiState<List<HubCheckin>>> =
        repository.observeCheckins(currentUserId)
            .map<List<HubCheckin>, UiState<List<HubCheckin>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreErrorOrRethrow(error)
                Log.w(TAG, "Checkins stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load check-ins"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val friendsState: StateFlow<UiState<List<FriendConnection>>> =
        repository.observeFriends(currentUserId)
            .map<List<FriendConnection>, UiState<List<FriendConnection>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreErrorOrRethrow(error)
                Log.w(TAG, "Friends stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load friends"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val occupantsState: StateFlow<UiState<List<RoomOccupant>>> =
        _activeHubId.flatMapLatest { hubId ->
            if (hubId.isNullOrBlank()) {
                flowOf<UiState<List<RoomOccupant>>>(UiState.Success(emptyList()))
            } else {
                repository.observeRoomOccupants(hubId)
                    .map<List<RoomOccupant>, UiState<List<RoomOccupant>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreErrorOrRethrow(error)
                        Log.w(TAG, "Occupants stream error", root)
                        emit(UiState.Error(root.message ?: "Unable to sync room avatars"))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val messagesState: StateFlow<UiState<List<RoomMessage>>> =
        _activeHubId.flatMapLatest { hubId ->
            if (hubId.isNullOrBlank()) {
                flowOf<UiState<List<RoomMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeRoomMessages(hubId)
                    .map<List<RoomMessage>, UiState<List<RoomMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreErrorOrRethrow(error)
                        Log.w(TAG, "Messages stream error", root)
                        emit(UiState.Error(root.message ?: "Unable to load room chat"))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            val profileResult = repository.ensureUserProfile(currentUserId, initialDisplayName)
            profileResult.onFailure {
                postToast("Couldn't sync profile: ${it.localizedMessage ?: "retry shortly"}")
            }
            val geo = _geoState.value
            repository.seedStarterHubsIfEmpty(geo.latitude, geo.longitude, geo.areaLabel)
        }
    }

    fun updateGeoLocation(latitude: Double, longitude: Double, hasGpsFix: Boolean, areaLabel: String) {
        _geoState.value = GeoPointState(
            latitude = latitude,
            longitude = longitude,
            hasGpsFix = hasGpsFix,
            areaLabel = areaLabel
        )
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun postToast(msg: String) {
        _toastMessage.value = msg
    }

    fun saveAppearance(appearance: AvatarAppearance) {
        viewModelScope.launch {
            repository.updateAvatarAppearance(currentUserId, appearance)
                .onSuccess { postToast("Look saved!") }
                .onFailure { postToast(it.localizedMessage ?: "Failed to save look") }
        }
    }

    fun updateProfileDetails(displayName: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfileBio(currentUserId, displayName, bio)
                .onSuccess { postToast("Profile updated") }
                .onFailure { postToast(it.localizedMessage ?: "Could not update profile") }
        }
    }

    fun buyOrEquipItem(item: WardrobeItem) {
        viewModelScope.launch {
            repository.purchaseAndEquipItem(currentUserId, item)
                .onSuccess { postToast("Equipped ${item.name}!") }
                .onFailure { postToast(it.localizedMessage ?: "Unable to equip item") }
        }
    }

    fun createHubAtCurrentLocation(
        name: String,
        description: String,
        category: HubCategory,
        vibeTag: String,
        onCreated: (String) -> Unit
    ) {
        val geo = _geoState.value
        viewModelScope.launch {
            repository.createHub(
                name = name,
                description = description,
                category = category,
                vibeTag = vibeTag,
                cityLabel = geo.areaLabel,
                latitude = geo.latitude,
                longitude = geo.longitude
            ).onSuccess { hubId ->
                postToast("Dropped new 3D spot!")
                onCreated(hubId)
            }.onFailure {
                postToast(it.localizedMessage ?: "Failed to drop spot")
            }
        }
    }

    fun enterHubRoom(hub: SocialHub) {
        _activeHubId.value = hub.id
        viewModelScope.launch {
            val profile = (profileState.value as? UiState.Success)?.data
                ?: repository.ensureUserProfile(currentUserId, initialDisplayName).getOrNull()
                ?: return@launch

            repository.enterRoom(hub.id, profile)
            repository.checkInToHub(currentUserId, hub)
                .onSuccess { awarded ->
                    if (awarded) {
                        postToast("Checked in! +50 Vibe Coins & +40 XP")
                    }
                }
        }
    }

    fun leaveActiveRoom() {
        val hubId = _activeHubId.value ?: return
        _activeHubId.value = null
        viewModelScope.launch {
            repository.leaveRoom(hubId)
        }
    }

    suspend fun cleanupBeforeSignOut() {
        val hubId = _activeHubId.value
        _activeHubId.value = null
        if (!hubId.isNullOrBlank()) {
            repository.leaveRoom(hubId)
        }
    }

    fun moveInActiveRoom(posX: Double, posY: Double) {
        val hubId = _activeHubId.value ?: return
        viewModelScope.launch {
            repository.moveAvatarInRoom(hubId, posX, posY)
        }
    }

    fun sendEmote(emote: EmoteType) {
        val hubId = _activeHubId.value ?: return
        val name = (profileState.value as? UiState.Success)?.data?.displayName ?: initialDisplayName
        viewModelScope.launch {
            repository.triggerEmote(hubId, emote, name)
        }
    }

    fun sendChatMessage(text: String) {
        val hubId = _activeHubId.value ?: return
        val profile = (profileState.value as? UiState.Success)?.data
        val name = profile?.displayName ?: initialDisplayName
        val accent = profile?.hairColor ?: "#22E4D6"
        viewModelScope.launch {
            repository.sendRoomMessage(hubId, name, accent, text)
                .onFailure { postToast("Message failed: ${it.localizedMessage ?: "try again"}") }
        }
    }

    fun sendKudos(target: RoomOccupant) {
        val hubId = _activeHubId.value ?: return
        viewModelScope.launch {
            repository.sendKudosToOccupant(hubId, target.userId)
                .onSuccess { postToast("Sent +1 Kudos to ${target.displayName}!") }
                .onFailure { postToast("Couldn't send kudos") }
        }
    }

    fun addFriend(target: RoomOccupant, hubName: String) {
        viewModelScope.launch {
            repository.addFriendFromOccupant(currentUserId, target, hubName)
                .onSuccess { postToast("Added ${target.displayName} to friends!") }
                .onFailure { postToast("Couldn't add friend") }
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            repository.removeFriend(currentUserId, friendUid)
                .onSuccess { postToast("Removed friend") }
        }
    }

    // --- Photo-to-Avatar AI Pipeline ---
    fun loadSavedPhotoAvatar(context: Context) {
        viewModelScope.launch {
            _savedPhotoAvatar.value = PhotoBitmapUtils.loadSavedGeneratedAvatar(context, currentUserId)
        }
    }

    fun resetPhotoAvatarState() {
        _photoGenState.value = PhotoAvatarGenState.Idle
    }

    fun generateAvatarFromPhotos(
        anglePhotos: Map<PhotoAngle, Bitmap>,
        stylePrompt: String
    ) {
        if (anglePhotos.size < 4) {
            _photoGenState.value = PhotoAvatarGenState.Error("Please provide at least 4 photos from different angles.")
            return
        }
        viewModelScope.launch {
            var analysis: LikenessAnalysis? = null
            try {
                _photoGenState.value = PhotoAvatarGenState.Analyzing
                val extracted = photoAvatarAiService.analyzeMultiAnglePhotos(anglePhotos)
                analysis = extracted

                _photoGenState.value = PhotoAvatarGenState.GeneratingPortrait(extracted)
                val portrait = photoAvatarAiService.generateLifelikeAvatarPortrait(
                    anglePhotos = anglePhotos,
                    analysis = extracted,
                    stylePrompt = stylePrompt
                )
                _photoGenState.value = PhotoAvatarGenState.Success(portrait, extracted)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Photo avatar generation timed out", e)
                _photoGenState.value = PhotoAvatarGenState.Error(
                    message = "Generation timed out. Please try again on a strong connection.",
                    partialAnalysis = analysis
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo avatar generation failed", e)
                _photoGenState.value = PhotoAvatarGenState.Error(
                    message = e.localizedMessage ?: "Unable to generate avatar from photos.",
                    partialAnalysis = analysis
                )
            }
        }
    }

    fun acceptGeneratedPhotoAvatar(
        context: Context,
        portrait: Bitmap,
        analysis: LikenessAnalysis,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            PhotoBitmapUtils.saveGeneratedAvatar(context, currentUserId, portrait)
            _savedPhotoAvatar.value = portrait
            val currentAura = (profileState.value as? UiState.Success)?.data?.auraId ?: "aura_pulse"
            val updatedAppearance = analysis.toAvatarAppearance(currentAura)
            repository.updateAvatarAppearance(currentUserId, updatedAppearance)
                .onSuccess {
                    postToast("Lifelike avatar saved & applied!")
                    _photoGenState.value = PhotoAvatarGenState.Idle
                    onComplete()
                }
                .onFailure {
                    postToast("Saved portrait locally, couldn't sync traits: ${it.localizedMessage ?: "retry"}")
                    onComplete()
                }
        }
    }

    fun applyMatchedTraitsOnly(analysis: LikenessAnalysis, onComplete: () -> Unit) {
        viewModelScope.launch {
            val currentAura = (profileState.value as? UiState.Success)?.data?.auraId ?: "aura_pulse"
            repository.updateAvatarAppearance(currentUserId, analysis.toAvatarAppearance(currentAura))
                .onSuccess {
                    postToast("Applied your photo-matched 3D traits!")
                    _photoGenState.value = PhotoAvatarGenState.Idle
                    onComplete()
                }
                .onFailure {
                    postToast(it.localizedMessage ?: "Failed to apply matched traits")
                }
        }
    }

    private fun unwrapFirestoreErrorOrRethrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            throw error
        }
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "VibeSpotVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
