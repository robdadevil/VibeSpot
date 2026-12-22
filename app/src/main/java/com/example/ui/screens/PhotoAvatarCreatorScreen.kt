package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.LikenessAnalysis
import com.example.data.PhotoAngle
import com.example.data.PhotoBitmapUtils
import com.example.data.WardrobeCatalog
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceIndigo
import com.example.viewmodel.PhotoAvatarGenState
import kotlinx.coroutines.launch

private const val MIN_REQUIRED_PHOTOS = 4

private data class AvatarStylePreset(
    val id: String,
    val label: String,
    val prompt: String
)

private val STYLE_PRESETS = listOf(
    AvatarStylePreset(
        "realistic",
        "Lifelike 3D",
        "Photorealistic 3D digital human avatar similar to next-gen game character creators with crisp hair strands, lifelike eyes, and realistic skin texture"
    ),
    AvatarStylePreset(
        "lounge",
        "Stylized Lounge",
        "Polished semi-realistic 3D social hangout avatar with sleek fashion styling, flattering studio portrait lighting, and smooth realistic likeness"
    ),
    AvatarStylePreset(
        "cyber",
        "Cyber Neon",
        "Lifelike 3D avatar wearing modern twilight streetwear with subtle cyan and coral neon accents, keeping exact natural face and hair likeness"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoAvatarCreatorScreen(
    genState: PhotoAvatarGenState,
    onBack: () -> Unit,
    onGenerate: (Map<PhotoAngle, Bitmap>, String) -> Unit,
    onAcceptGenerated: (Bitmap, LikenessAnalysis) -> Unit,
    onApplyTraitsOnly: (LikenessAnalysis) -> Unit,
    onResetState: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val anglePhotos = remember { mutableStateMapOf<PhotoAngle, Bitmap>() }
    var activePickerAngle by remember { mutableStateOf<PhotoAngle?>(null) }
    var pickerSheetAngle by remember { mutableStateOf<PhotoAngle?>(null) }
    var selectedStyle by remember { mutableStateOf(STYLE_PRESETS.first()) }
    var localHint by remember { mutableStateOf<String?>(null) }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val angle = activePickerAngle
        if (uri != null && angle != null) {
            scope.launch {
                val bmp = PhotoBitmapUtils.loadScaledBitmap(context, uri)
                if (bmp != null) {
                    anglePhotos[angle] = bmp
                    localHint = null
                } else {
                    localHint = "Couldn't decode that photo. Try another image."
                }
            }
        }
    }

    val batchPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val allAngles = PhotoAngle.entries
                var slotIdx = 0
                for (uri in uris) {
                    if (slotIdx >= allAngles.size) break
                    val bmp = PhotoBitmapUtils.loadScaledBitmap(context, uri)
                    if (bmp != null) {
                        anglePhotos[allAngles[slotIdx]] = bmp
                        slotIdx++
                    }
                }
                localHint = if (slotIdx > 0) "Loaded $slotIdx angle photos." else "Couldn't load selected photos."
            }
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        val angle = activePickerAngle
        if (bmp != null && angle != null) {
            anglePhotos[angle] = PhotoBitmapUtils.ensureMaxDimension(bmp, 768)
            localHint = null
        }
    }

    val photoCount = anglePhotos.size
    val canGenerate = photoCount >= MIN_REQUIRED_PHOTOS && genState !is PhotoAvatarGenState.Analyzing && genState !is PhotoAvatarGenState.GeneratingPortrait
    val progress = (photoCount.toFloat() / MIN_REQUIRED_PHOTOS.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("photo_creator_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Studio",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column {
                    Text(
                        text = "Photo to 3D Avatar",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Min. 4 angles for lifelike likeness",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    batchPhotoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("batch_pick_photos")
            ) {
                Icon(Icons.Rounded.Collections, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pick 4+", style = MaterialTheme.typography.labelLarge)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Generation Status / Result Card
            item {
                when (genState) {
                    is PhotoAvatarGenState.Analyzing -> {
                        GeneratingStatusCard(
                            title = "Analyzing ${photoCount} angle photos…",
                            subtitle = "Matching facial structure, skin tone, hairline, and eye color across views."
                        )
                    }
                    is PhotoAvatarGenState.GeneratingPortrait -> {
                        GeneratingStatusCard(
                            title = "Crafting your lifelike 3D avatar…",
                            subtitle = "Synthesizing from all $photoCount angles (typically 30–60s). Please keep this screen open."
                        )
                    }
                    is PhotoAvatarGenState.Success -> {
                        GeneratedResultCard(
                            bitmap = genState.portraitBitmap,
                            analysis = genState.analysis,
                            onSave = { onAcceptGenerated(genState.portraitBitmap, genState.analysis) },
                            onRegenerate = {
                                onResetState()
                                onGenerate(anglePhotos.toMap(), selectedStyle.prompt)
                            }
                        )
                    }
                    is PhotoAvatarGenState.Error -> {
                        ErrorResultCard(
                            message = genState.message,
                            analysis = genState.partialAnalysis,
                            onRetry = {
                                onResetState()
                                onGenerate(anglePhotos.toMap(), selectedStyle.prompt)
                            },
                            onApplyTraits = { traits -> onApplyTraitsOnly(traits) }
                        )
                    }
                    PhotoAvatarGenState.Idle -> Unit
                }
            }

            // Progress Tracker Card
            item {
                Surface(
                    color = SurfaceIndigo,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (photoCount >= MIN_REQUIRED_PHOTOS) MintSuccess.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (photoCount >= MIN_REQUIRED_PHOTOS) Icons.Rounded.CheckCircle else Icons.Rounded.FaceRetouchingNatural,
                                    contentDescription = null,
                                    tint = if (photoCount >= MIN_REQUIRED_PHOTOS) MintSuccess else ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (photoCount >= MIN_REQUIRED_PHOTOS) {
                                        "$photoCount angles ready!"
                                    } else {
                                        "$photoCount / $MIN_REQUIRED_PHOTOS required angles"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Max 6",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (photoCount >= MIN_REQUIRED_PHOTOS) MintSuccess else ElectricCyan,
                            trackColor = SurfaceElevated
                        )
                        if (localHint != null) {
                            Text(
                                text = localHint.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarGold
                            )
                        }
                    }
                }
            }

            // Required 4 Angles (2x2 grid)
            item {
                Text(
                    text = "Required Angles (4)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.SemiBold
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PhotoAngleSlotCard(
                            angle = PhotoAngle.FRONT,
                            bitmap = anglePhotos[PhotoAngle.FRONT],
                            modifier = Modifier.weight(1f),
                            onTap = { pickerSheetAngle = PhotoAngle.FRONT },
                            onRemove = { anglePhotos.remove(PhotoAngle.FRONT) }
                        )
                        PhotoAngleSlotCard(
                            angle = PhotoAngle.LEFT,
                            bitmap = anglePhotos[PhotoAngle.LEFT],
                            modifier = Modifier.weight(1f),
                            onTap = { pickerSheetAngle = PhotoAngle.LEFT },
                            onRemove = { anglePhotos.remove(PhotoAngle.LEFT) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PhotoAngleSlotCard(
                            angle = PhotoAngle.RIGHT,
                            bitmap = anglePhotos[PhotoAngle.RIGHT],
                            modifier = Modifier.weight(1f),
                            onTap = { pickerSheetAngle = PhotoAngle.RIGHT },
                            onRemove = { anglePhotos.remove(PhotoAngle.RIGHT) }
                        )
                        PhotoAngleSlotCard(
                            angle = PhotoAngle.BACK,
                            bitmap = anglePhotos[PhotoAngle.BACK],
                            modifier = Modifier.weight(1f),
                            onTap = { pickerSheetAngle = PhotoAngle.BACK },
                            onRemove = { anglePhotos.remove(PhotoAngle.BACK) }
                        )
                    }
                }
            }

            // Optional Extra Angles (2)
            item {
                Text(
                    text = "Extra Angles (Optional)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.SemiBold
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PhotoAngleSlotCard(
                        angle = PhotoAngle.CLOSEUP,
                        bitmap = anglePhotos[PhotoAngle.CLOSEUP],
                        modifier = Modifier.weight(1f),
                        onTap = { pickerSheetAngle = PhotoAngle.CLOSEUP },
                        onRemove = { anglePhotos.remove(PhotoAngle.CLOSEUP) }
                    )
                    PhotoAngleSlotCard(
                        angle = PhotoAngle.OUTFIT,
                        bitmap = anglePhotos[PhotoAngle.OUTFIT],
                        modifier = Modifier.weight(1f),
                        onTap = { pickerSheetAngle = PhotoAngle.OUTFIT },
                        onRemove = { anglePhotos.remove(PhotoAngle.OUTFIT) }
                    )
                }
            }

            // Avatar Render Style Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Avatar Finish",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(STYLE_PRESETS, key = { it.id }) { preset ->
                            FilterChip(
                                selected = selectedStyle.id == preset.id,
                                onClick = { selectedStyle = preset },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }
            }

            // Bottom spacing for sticky CTA
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }

        // Sticky Generate Action Bar
        Surface(
            color = DeepIndigo,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = {
                        onResetState()
                        onGenerate(anglePhotos.toMap(), selectedStyle.prompt)
                    },
                    enabled = canGenerate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("generate_photo_avatar_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = MidnightVoid
                    )
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (photoCount < MIN_REQUIRED_PHOTOS) {
                            "Add ${MIN_REQUIRED_PHOTOS - photoCount} More Photo${if (MIN_REQUIRED_PHOTOS - photoCount == 1) "" else "s"}"
                        } else {
                            "Generate Lifelike Avatar"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // Slot Photo Source Sheet (Photo Picker or Camera)
    val sheetAngle = pickerSheetAngle
    if (sheetAngle != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pickerSheetAngle = null },
            sheetState = sheetState,
            containerColor = DeepIndigo
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${sheetAngle.label} Photo",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = sheetAngle.hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        activePickerAngle = sheetAngle
                        pickerSheetAngle = null
                        singlePhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = MidnightVoid)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose from Photos", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        activePickerAngle = sheetAngle
                        pickerSheetAngle = null
                        try {
                            cameraPreviewLauncher.launch(null)
                        } catch (_: ActivityNotFoundException) {
                            localHint = "Camera app not available. Use Choose from Photos instead."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Take Photo")
                }
            }
        }
    }
}

@Composable
private fun PhotoAngleSlotCard(
    angle: PhotoAngle,
    bitmap: Bitmap?,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        modifier = modifier
            .aspectRatio(0.92f)
            .clickable(onClick = onTap)
            .testTag("photo_slot_${angle.id}"),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceIndigo,
        border = BorderStroke(
            width = if (bitmap != null) 2.dp else 1.dp,
            color = when {
                bitmap != null -> MintSuccess
                angle.isRequired -> ElectricCyan.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "${angle.label} photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MidnightVoid.copy(alpha = 0.85f))
                            )
                        )
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                ) {
                    Surface(
                        color = MidnightVoid.copy(alpha = 0.82f),
                        shape = CircleShape,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove ${angle.label} photo",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = MintSuccess, modifier = Modifier.size(16.dp))
                    Text(
                        text = angle.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = "Add ${angle.label} photo",
                                tint = if (angle.isRequired) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = angle.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = angle.hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun GeneratingStatusCard(title: String, subtitle: String) {
    Surface(
        color = SurfaceIndigo,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                color = ElectricCyan,
                strokeWidth = 3.dp,
                modifier = Modifier.size(42.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun GeneratedResultCard(
    bitmap: Bitmap,
    analysis: LikenessAnalysis,
    onSave: () -> Unit,
    onRegenerate: () -> Unit
) {
    Surface(
        color = SurfaceIndigo,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.dp, ElectricCyan),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Your Lifelike Avatar Is Ready",
                style = MaterialTheme.typography.headlineMedium,
                color = ElectricCyan,
                textAlign = TextAlign.Center
            )
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Generated lifelike 3D avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, NeonCoral.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            )
            if (analysis.likenessSummary.isNotBlank()) {
                Text(
                    text = analysis.likenessSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TraitSwatchChip("Skin", analysis.skinToneHex)
                TraitSwatchChip("Hair", analysis.hairColorHex)
                TraitSwatchChip("Eyes", analysis.eyeColorHex)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRegenerate,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry")
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_generated_avatar_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = MidnightVoid)
                ) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use This Avatar", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ErrorResultCard(
    message: String,
    analysis: LikenessAnalysis?,
    onRetry: () -> Unit,
    onApplyTraits: (LikenessAnalysis) -> Unit
) {
    Surface(
        color = SurfaceIndigo,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = ErrorRed)
                Text(
                    text = "Generation Interrupted",
                    style = MaterialTheme.typography.titleMedium,
                    color = ErrorRed
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            AnimatedVisibility(visible = analysis != null) {
                if (analysis != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Photo likeness analysis succeeded! You can apply your matched skin, hair & eye traits right now.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintSuccess
                        )
                        Button(
                            onClick = { onApplyTraits(analysis) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MintSuccess, contentColor = MidnightVoid)
                        ) {
                            Text("Apply Matched 3D Traits", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Try Again")
            }
        }
    }
}

@Composable
private fun TraitSwatchChip(label: String, hex: String) {
    val swatch = WardrobeCatalog.parseColor(hex)
    Surface(
        color = MidnightVoid.copy(alpha = 0.7f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
