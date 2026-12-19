package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CUT_PRESETS
import com.example.data.HaircutGuide
import com.example.data.HairstyleEntity
import com.example.data.SALON_CATEGORIES
import com.example.ui.ComparisonMode
import com.example.ui.SalonViewModel
import com.example.ui.StudioMode
import com.example.ui.TryOnUiState
import com.example.ui.ValidationUiState
import com.example.ui.components.AtelierShimmerCard
import com.example.ui.components.BeforeAfterSlider
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.HairstyleCompactCard
import com.example.ui.components.HairstyleImage
import com.example.ui.components.InteractiveCutGuideImage
import com.example.ui.components.SideBySideComparison
import com.example.ui.cutLevelLabelForFraction
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import kotlinx.coroutines.launch
import java.util.Locale

private enum class PhotoSlot { FRONT, SIDE }

@Composable
fun StudioScreen(
    viewModel: SalonViewModel,
    onBrowseStyles: () -> Unit,
    onOpenVoiceConsult: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val frontBitmap by viewModel.frontBitmap.collectAsStateWithLifecycle()
    val sideBitmap by viewModel.sideBitmap.collectAsStateWithLifecycle()
    val studioMode by viewModel.studioMode.collectAsStateWithLifecycle()
    val hairstyles by viewModel.hairstyles.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedStyle by viewModel.selectedStyle.collectAsStateWithLifecycle()
    val styleNote by viewModel.styleNote.collectAsStateWithLifecycle()
    val selectedCutPreset by viewModel.selectedCutPreset.collectAsStateWithLifecycle()
    val cutLineFraction by viewModel.cutLineFraction.collectAsStateWithLifecycle()
    val cutDescription by viewModel.cutDescription.collectAsStateWithLifecycle()
    val validationState by viewModel.validationState.collectAsStateWithLifecycle()
    val tryOnState by viewModel.tryOnState.collectAsStateWithLifecycle()
    val comparisonMode by viewModel.comparisonMode.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var activeSlot by remember { mutableStateOf(PhotoSlot.FRONT) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // 커트 설명서 읽어주기 TTS
    var ttsReady by remember { mutableStateOf(false) }
    var isSpeakingGuide by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.KOREAN
                ttsReady = true
            }
        }
        instance
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val filteredStyles = remember(hairstyles, selectedCategory) {
        if (selectedCategory == "전체") hairstyles
        else hairstyles.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (activeSlot == PhotoSlot.FRONT) viewModel.loadFrontPhotoFromUri(uri)
            else viewModel.loadSidePhotoFromUri(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            if (activeSlot == PhotoSlot.FRONT) viewModel.loadFrontPhotoFromUri(uri)
            else viewModel.loadSidePhotoFromUri(uri)
        }
        pendingCameraUri = null
    }

    fun launchGallery(slot: PhotoSlot) {
        activeSlot = slot
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun launchCamera(slot: PhotoSlot) {
        activeSlot = slot
        try {
            val (uri, _) = viewModel.createCameraCaptureUri()
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            viewModel.postMessage("사용 가능한 카메라 앱이 없습니다.")
        } catch (e: Exception) {
            viewModel.postMessage(e.localizedMessage ?: "카메라를 실행할 수 없습니다.")
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 히어로 배너 + 음성 상담 빠른 버튼
            item {
                StudioHeroBanner(
                    canReset = frontBitmap != null || sideBitmap != null || tryOnState !is TryOnUiState.Idle,
                    onReset = viewModel::resetSession,
                    onOpenVoiceConsult = onOpenVoiceConsult
                )
            }

            // 단계 01: 내 헤어 사진 2장 (정면 + 측면/뒷면)
            item {
                StudioStepCard(
                    stepNumber = "01",
                    title = stringResource(R.string.step_one_title),
                    subtitle = stringResource(R.string.step_one_hint)
                ) {
                    TwoPhotoPickerArea(
                        frontBitmap = frontBitmap,
                        sideBitmap = sideBitmap,
                        validationState = validationState,
                        onPickFrontGallery = { launchGallery(PhotoSlot.FRONT) },
                        onPickFrontCamera = { launchCamera(PhotoSlot.FRONT) },
                        onRotateFrontLeft = { viewModel.rotateFrontPhoto(-90f) },
                        onRotateFrontRight = { viewModel.rotateFrontPhoto(90f) },
                        onPickSideGallery = { launchGallery(PhotoSlot.SIDE) },
                        onPickSideCamera = { launchCamera(PhotoSlot.SIDE) },
                        onRotateSideRight = { viewModel.rotateSidePhoto(90f) },
                        onClearSide = viewModel::clearSidePhoto,
                        onValidate = viewModel::validateCurrentPortraits
                    )
                }
            }

            // 모드 전환 탭: 스타일 바꾸기 vs 헤어 자르기 (설명+컷)
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = studioMode == StudioMode.STYLE_SWAP,
                        onClick = { viewModel.setStudioMode(StudioMode.STYLE_SWAP) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.testTag("studio_mode_swap")
                    ) {
                        Text(stringResource(R.string.mode_style_swap))
                    }
                    SegmentedButton(
                        selected = studioMode == StudioMode.CUSTOM_CUT,
                        onClick = { viewModel.setStudioMode(StudioMode.CUSTOM_CUT) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = {
                            Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.testTag("studio_mode_cut")
                    ) {
                        Text(stringResource(R.string.mode_custom_cut))
                    }
                }
            }

            // 단계 02: 스타일 선택 OR 인터랙티브 헤어 자르기 설정
            item {
                if (studioMode == StudioMode.STYLE_SWAP) {
                    StudioStepCard(
                        stepNumber = "02",
                        title = stringResource(R.string.step_two_title),
                        subtitle = stringResource(R.string.step_two_hint),
                        headerAction = {
                            TextButton(
                                onClick = onBrowseStyles,
                                modifier = Modifier.testTag("browse_all_styles_button")
                            ) {
                                Text(stringResource(R.string.action_browse_all))
                            }
                        }
                    ) {
                        CategoryFilterRow(
                            categories = SALON_CATEGORIES,
                            selectedCategory = selectedCategory,
                            onSelect = viewModel::selectCategory
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            items(filteredStyles, key = { it.id }) { style ->
                                HairstyleCompactCard(
                                    style = style,
                                    isSelected = selectedStyle?.id == style.id,
                                    onClick = { viewModel.selectStyle(style) }
                                )
                            }
                        }
                        AnimatedVisibility(visible = selectedStyle != null, enter = fadeIn(), exit = fadeOut()) {
                            selectedStyle?.let { style ->
                                Spacer(modifier = Modifier.height(12.dp))
                                SelectedStyleSummaryBar(style = style)
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = styleNote,
                            onValueChange = viewModel::updateStyleNote,
                            label = { Text(stringResource(R.string.label_style_note)) },
                            placeholder = { Text(stringResource(R.string.placeholder_style_note)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("style_note_input")
                        )
                    }
                } else {
                    val levelLabel = cutLevelLabelForFraction(cutLineFraction)
                    StudioStepCard(
                        stepNumber = "02",
                        title = stringResource(R.string.cut_section_title),
                        subtitle = stringResource(R.string.cut_section_hint)
                    ) {
                        // 커트 프리셋 칩
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            items(CUT_PRESETS, key = { it.id }) { preset ->
                                val selected = selectedCutPreset?.id == preset.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectCutPreset(preset) },
                                    label = { Text(preset.label) },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    modifier = Modifier.testTag("cut_preset_${preset.id}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 정면 사진 위 드래그 가능한 가위 가이드라인
                        if (frontBitmap != null) {
                            InteractiveCutGuideImage(
                                bitmap = frontBitmap!!,
                                lineFraction = cutLineFraction,
                                levelLabel = levelLabel,
                                onLineFractionChange = viewModel::updateCutLineFraction
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        // 슬라이더로도 미세 조절 가능
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.cut_length_label),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = levelLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Slider(
                            value = cutLineFraction,
                            onValueChange = viewModel::updateCutLineFraction,
                            valueRange = 0.20f..0.85f,
                            modifier = Modifier.testTag("cut_length_slider")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = cutDescription,
                            onValueChange = viewModel::updateCutDescription,
                            label = { Text(stringResource(R.string.cut_description_label)) },
                            placeholder = { Text(stringResource(R.string.cut_description_placeholder)) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cut_description_input")
                        )
                    }
                }
            }

            // 단계 03: 실행 버튼 & 비교 결과 + 커트 설명서
            item {
                StudioStepCard(
                    stepNumber = "03",
                    title = stringResource(R.string.step_three_title),
                    subtitle = null
                ) {
                    val isBusy = tryOnState is TryOnUiState.Loading
                    val canRun = if (studioMode == StudioMode.STYLE_SWAP) {
                        frontBitmap != null && selectedStyle != null && !isBusy
                    } else {
                        frontBitmap != null && cutDescription.isNotBlank() && !isBusy
                    }

                    Button(
                        onClick = {
                            if (studioMode == StudioMode.STYLE_SWAP) viewModel.startTryOn()
                            else viewModel.startCustomHaircut()
                            scope.launch { listState.animateScrollToItem(4) }
                        },
                        enabled = canRun,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transform_hairstyle_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = (tryOnState as TryOnUiState.Loading).stageLabel,
                                style = MaterialTheme.typography.titleSmall
                            )
                        } else {
                            Icon(
                                imageVector = if (studioMode == StudioMode.CUSTOM_CUT) Icons.Default.ContentCut else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (studioMode == StudioMode.CUSTOM_CUT) R.string.action_apply_cut
                                    else R.string.action_transform
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    when (val state = tryOnState) {
                        is TryOnUiState.Idle -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = when {
                                            frontBitmap == null -> "1단계에서 정면 사진을 먼저 추가해 주세요."
                                            studioMode == StudioMode.STYLE_SWAP && selectedStyle == null -> "2단계에서 참고할 헤어스타일을 선택해 주세요."
                                            studioMode == StudioMode.CUSTOM_CUT -> "가위 가이드선과 커트 설명을 맞춘 뒤 실행하면 이미지와 단계별 커트 설명서가 함께 생성됩니다."
                                            else -> "\"${selectedStyle?.name}\" 스타일을 적용할 준비가 되었습니다."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        is TryOnUiState.Loading -> AtelierShimmerCard(stageLabel = state.stageLabel)

                        is TryOnUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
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
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Text(
                                            text = "작업에 실패했습니다",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            if (studioMode == StudioMode.STYLE_SWAP) viewModel.startTryOn()
                                            else viewModel.startCustomHaircut()
                                        },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        modifier = Modifier.testTag("retry_tryon_button")
                                    ) {
                                        Text(stringResource(R.string.action_retry))
                                    }
                                }
                            }
                        }

                        is TryOnUiState.Success -> {
                            ResultComparisonPanel(
                                state = state,
                                mode = comparisonMode,
                                onModeChange = viewModel::setComparisonMode,
                                onFullscreen = {
                                    val idx = when (comparisonMode) {
                                        ComparisonMode.BEFORE -> 0
                                        ComparisonMode.AFTER -> 1
                                        else -> 2
                                    }
                                    viewModel.openFullscreenResult(idx)
                                },
                                onSave = { viewModel.saveBitmapToGallery(state.afterBitmap) },
                                onShare = { viewModel.shareResult(state.savedResultPath, state.hairstyleName) }
                            )

                            // 커트 모드일 때 AI 커트 설명서 + 읽어주기 버튼
                            state.haircutGuide?.let { guide ->
                                Spacer(modifier = Modifier.height(16.dp))
                                HaircutGuideCard(
                                    guide = guide,
                                    isSpeaking = isSpeakingGuide,
                                    onToggleSpeak = {
                                        if (isSpeakingGuide) {
                                            tts.stop()
                                            isSpeakingGuide = false
                                        } else if (ttsReady) {
                                            val speechText = buildString {
                                                append("${guide.title}. ${guide.summary}. ")
                                                append("미용실 주문 멘트입니다. ${guide.stylistScript}. ")
                                                if (guide.stylingTips.isNotEmpty()) {
                                                    append("손질 팁입니다. ${guide.stylingTips.joinToString(". ")}")
                                                }
                                            }
                                            tts.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, "cut_guide")
                                            isSpeakingGuide = true
                                        } else {
                                            viewModel.postMessage("한국어 음성 엔진이 준비되지 않았습니다.")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioHeroBanner(
    canReset: Boolean,
    onReset: () -> Unit,
    onOpenVoiceConsult: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(186.dp)
            .clip(RoundedCornerShape(26.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_salon_hero),
            contentDescription = "AI 헤어살롱 배너",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x55120E24), Color(0xCC120E24), Color(0xF2120E24))
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.18f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFE7C78C), modifier = Modifier.size(14.dp))
                        Text(stringResource(R.string.studio_tagline), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onOpenVoiceConsult,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("hero_voice_consult_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("음성상담", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                    if (canReset) {
                        Surface(
                            onClick = onReset,
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.testTag("reset_session_button")
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.action_reset),
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.studio_headline), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    stringResource(R.string.studio_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun StudioStepCard(
    stepNumber: String,
    title: String,
    subtitle: String?,
    headerAction: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = stepNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                headerAction?.invoke()
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun TwoPhotoPickerArea(
    frontBitmap: Bitmap?,
    sideBitmap: Bitmap?,
    validationState: ValidationUiState,
    onPickFrontGallery: () -> Unit,
    onPickFrontCamera: () -> Unit,
    onRotateFrontLeft: () -> Unit,
    onRotateFrontRight: () -> Unit,
    onPickSideGallery: () -> Unit,
    onPickSideCamera: () -> Unit,
    onRotateSideRight: () -> Unit,
    onClearSide: () -> Unit,
    onValidate: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 슬롯 1: 정면 사진 (필수)
            PhotoSlotCard(
                label = stringResource(R.string.slot_front_label),
                bitmap = frontBitmap,
                isPrimary = true,
                onPickGallery = onPickFrontGallery,
                onPickCamera = onPickFrontCamera,
                onRotateLeft = onRotateFrontLeft,
                onRotateRight = onRotateFrontRight,
                onClear = null,
                modifier = Modifier.weight(1f)
            )
            // 슬롯 2: 측면/뒷면 사진 (선택)
            PhotoSlotCard(
                label = stringResource(R.string.slot_side_label),
                bitmap = sideBitmap,
                isPrimary = false,
                onPickGallery = onPickSideGallery,
                onPickCamera = onPickSideCamera,
                onRotateLeft = null,
                onRotateRight = onRotateSideRight,
                onClear = onClearSide,
                modifier = Modifier.weight(1f)
            )
        }

        // 사진 검사 결과 배너
        if (frontBitmap != null) {
            when (validationState) {
                is ValidationUiState.Idle -> {
                    TextButton(
                        onClick = onValidate,
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("validate_photo_button")
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_validate_photo))
                    }
                }
                is ValidationUiState.Checking -> {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.msg_validation_checking), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is ValidationUiState.Checked -> {
                    val isOk = validationState.result.isValid
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOk) EmeraldContainer else Color(0xFFFFF4DC),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = if (isOk) EmeraldSuccess else Color(0xFF9B6500),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = validationState.result.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOk) Color(0xFF0E4A36) else Color(0xFF6B4400)
                            )
                        }
                    }
                }
                is ValidationUiState.Error -> {
                    Surface(shape = RoundedCornerShape(14.dp), color = CrimsonContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(validationState.message, style = MaterialTheme.typography.bodySmall, color = CrimsonError, modifier = Modifier.weight(1f))
                            TextButton(onClick = onValidate) { Text(stringResource(R.string.action_retry)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoSlotCard(
    label: String,
    bitmap: Bitmap?,
    isPrimary: Boolean,
    onPickGallery: () -> Unit,
    onPickCamera: () -> Unit,
    onRotateLeft: (() -> Unit)?,
    onRotateRight: () -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (isPrimary && bitmap != null) 1.5.dp else 1.dp,
            if (isPrimary && bitmap != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.82f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onPickGallery)
                    .testTag(if (isPrimary) "front_photo_slot" else "side_photo_slot"),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (onClear != null) {
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "사진 삭제", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onRotateLeft != null) {
                            FilledTonalIconButton(onClick = onRotateLeft) {
                                Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "왼쪽 회전", modifier = Modifier.size(18.dp))
                            }
                        }
                        FilledTonalIconButton(onClick = onRotateRight) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "오른쪽 회전", modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    if (isPrimary) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_portrait),
                            contentDescription = "정면 사진 업로드",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x55120E24)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("정면 사진 추가", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "측면·뒷면 추가\n(선택)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = onPickGallery,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("앨범", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onPickCamera,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("촬영", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SelectedStyleSummaryBar(style: HairstyleEntity) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HairstyleImage(
                drawableName = style.drawableName,
                customPath = style.customImagePath,
                contentDescription = style.name,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(style.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    style.description.ifBlank { style.category },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ResultComparisonPanel(
    state: TryOnUiState.Success,
    mode: ComparisonMode,
    onModeChange: (ComparisonMode) -> Unit,
    onFullscreen: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val modes = listOf(
            ComparisonMode.BEFORE to stringResource(R.string.mode_before),
            ComparisonMode.AFTER to stringResource(R.string.mode_after),
            ComparisonMode.SLIDER to stringResource(R.string.mode_slider),
            ComparisonMode.SPLIT to stringResource(R.string.mode_side_by_side)
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, (itemMode, label) ->
                SegmentedButton(
                    selected = mode == itemMode,
                    onClick = { onModeChange(itemMode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    modifier = Modifier.testTag("compare_mode_${itemMode.name.lowercase()}")
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }

        when (mode) {
            ComparisonMode.BEFORE -> Image(
                bitmap = state.beforeBitmap.asImageBitmap(),
                contentDescription = "이전 헤어 사진",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.8f)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onFullscreen)
            )
            ComparisonMode.AFTER -> Image(
                bitmap = state.afterBitmap.asImageBitmap(),
                contentDescription = "이후 헤어 사진",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.8f)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onFullscreen)
            )
            ComparisonMode.SLIDER -> BeforeAfterSlider(state.beforeBitmap, state.afterBitmap)
            ComparisonMode.SPLIT -> SideBySideComparison(state.beforeBitmap, state.afterBitmap)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onFullscreen,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_fullscreen_button")
            ) {
                Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_fullscreen), maxLines = 1)
            }
            FilledTonalButton(
                onClick = onSave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_result_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_save), maxLines = 1)
            }
            Button(
                onClick = onShare,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_result_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_share), maxLines = 1)
            }
        }
    }
}

@Composable
private fun HaircutGuideCard(
    guide: HaircutGuide,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("haircut_guide_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.cut_guide_title), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text(guide.title, style = MaterialTheme.typography.headlineSmall)
                }
                FilledTonalButton(
                    onClick = onToggleSpeak,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("read_cut_guide_button")
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(if (isSpeaking) R.string.action_stop_reading else R.string.action_read_aloud))
                }
            }

            Text(guide.summary, style = MaterialTheme.typography.bodyMedium)

            if (guide.stylistScript.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.cut_guide_script_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text("\"${guide.stylistScript}\"", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (guide.cutSteps.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(stringResource(R.string.cut_guide_steps_label), style = MaterialTheme.typography.titleSmall)
                guide.cutSteps.forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }

            if (guide.stylingTips.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(stringResource(R.string.cut_guide_tips_label), style = MaterialTheme.typography.titleSmall)
                guide.stylingTips.forEach { tip ->
                    Text("• $tip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
