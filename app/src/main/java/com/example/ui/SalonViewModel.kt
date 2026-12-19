package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SalonAiService
import com.example.data.CUT_PRESETS
import com.example.data.ConsultationMessage
import com.example.data.CutPreset
import com.example.data.DesignerCutManual
import com.example.data.HaircutGuide
import com.example.data.HairstyleAnalysis
import com.example.data.HairstyleEntity
import com.example.data.LookbookSlotKind
import com.example.data.PortraitValidation
import com.example.data.SalonRepository
import com.example.data.SalonSettings
import com.example.data.SlotImageState
import com.example.data.TryOnHistoryEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "SalonViewModel"

enum class ComparisonMode { BEFORE, AFTER, SLIDER, SPLIT }
enum class StudioMode { STYLE_SWAP, CUSTOM_CUT }

sealed interface ValidationUiState {
    data object Idle : ValidationUiState
    data object Checking : ValidationUiState
    data class Checked(val result: PortraitValidation) : ValidationUiState
    data class Error(val message: String) : ValidationUiState
}

sealed interface TryOnUiState {
    data object Idle : TryOnUiState
    data class Loading(val stageLabel: String) : TryOnUiState
    data class Success(
        val beforeBitmap: Bitmap,
        val afterBitmap: Bitmap,
        val savedResultPath: String,
        val hairstyleName: String,
        val historyId: String,
        val haircutGuide: HaircutGuide? = null
    ) : TryOnUiState
    data class Error(val message: String) : TryOnUiState
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Loading : AnalysisUiState
    data class Success(val styleName: String, val analysis: HairstyleAnalysis) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

sealed interface ConsultUiState {
    data object Idle : ConsultUiState
    data object Thinking : ConsultUiState
    data class Streaming(val partialText: String) : ConsultUiState
    data class Error(val message: String) : ConsultUiState
}

data class LookbookUiState(
    val isActive: Boolean = false,
    val consultationSummary: String = "",
    val manualLoading: Boolean = false,
    val manualError: String? = null,
    val manual: DesignerCutManual? = null,
    val slots: Map<LookbookSlotKind, SlotImageState> = LookbookSlotKind.entries.associateWith { SlotImageState.Idle }
) {
    val readyCount: Int get() = slots.values.count { it is SlotImageState.Ready }
    val isGeneratingAny: Boolean get() = manualLoading || slots.values.any { it is SlotImageState.Loading }
}

data class ViewerPayload(
    val title: String,
    val beforeBitmap: Bitmap,
    val afterBitmap: Bitmap,
    val resultPath: String?,
    val initialIndex: Int = 1
)

fun cutLevelLabelForFraction(fraction: Float): String = when {
    fraction < 0.34f -> "눈썹·귀선 짧은 컷"
    fraction < 0.48f -> "턱선 보브 단발 기장"
    fraction < 0.60f -> "어깨·쇄골 중간 기장"
    fraction < 0.72f -> "가슴 위 미디엄 롱 기장"
    else -> "모발 끝 다듬기 (롱 유지)"
}

class SalonViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SalonRepository(application)
    private val aiService = SalonAiService()

    val hairstyles: StateFlow<List<HairstyleEntity>> = repository.hairstyles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<TryOnHistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<SalonSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SalonSettings())

    private val _studioMode = MutableStateFlow(StudioMode.STYLE_SWAP)
    val studioMode: StateFlow<StudioMode> = _studioMode.asStateFlow()

    private val _selectedCategory = MutableStateFlow("전체")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    // 헤어 사진 2장 (1: 정면 필수, 2: 측면/뒷면 선택)
    private val _frontBitmap = MutableStateFlow<Bitmap?>(null)
    val frontBitmap: StateFlow<Bitmap?> = _frontBitmap.asStateFlow()

    private val _sideBitmap = MutableStateFlow<Bitmap?>(null)
    val sideBitmap: StateFlow<Bitmap?> = _sideBitmap.asStateFlow()

    private val _selectedStyle = MutableStateFlow<HairstyleEntity?>(null)
    val selectedStyle: StateFlow<HairstyleEntity?> = _selectedStyle.asStateFlow()

    private val _styleNote = MutableStateFlow("")
    val styleNote: StateFlow<String> = _styleNote.asStateFlow()

    // 커트 모드 상태
    private val _selectedCutPreset = MutableStateFlow<CutPreset?>(CUT_PRESETS[1])
    val selectedCutPreset: StateFlow<CutPreset?> = _selectedCutPreset.asStateFlow()

    private val _cutLineFraction = MutableStateFlow(CUT_PRESETS[1].defaultLineFraction)
    val cutLineFraction: StateFlow<Float> = _cutLineFraction.asStateFlow()

    private val _cutDescription = MutableStateFlow(CUT_PRESETS[1].defaultDescription)
    val cutDescription: StateFlow<String> = _cutDescription.asStateFlow()

    private val _comparisonMode = MutableStateFlow(ComparisonMode.SLIDER)
    val comparisonMode: StateFlow<ComparisonMode> = _comparisonMode.asStateFlow()

    private val _validationState = MutableStateFlow<ValidationUiState>(ValidationUiState.Idle)
    val validationState: StateFlow<ValidationUiState> = _validationState.asStateFlow()

    private val _tryOnState = MutableStateFlow<TryOnUiState>(TryOnUiState.Idle)
    val tryOnState: StateFlow<TryOnUiState> = _tryOnState.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _autoDescribeState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val autoDescribeState: StateFlow<AnalysisUiState> = _autoDescribeState.asStateFlow()

    // 음성 상담 상태
    private val _consultMessages = MutableStateFlow(
        listOf(
            ConsultationMessage(
                id = "welcome",
                isUser = false,
                text = "안녕하세요! 아뜰리에 AI 수석 디자이너입니다. 원하시는 기장이나 헤어 고민을 말씀해 주세요. 스튜디오에 정면과 측면 사진 2장을 올려두시면 얼굴형에 맞춘 커트 설명과 미용실 주문 멘트까지 자세히 알려드릴게요."
            )
        )
    )
    val consultMessages: StateFlow<List<ConsultationMessage>> = _consultMessages.asStateFlow()

    private val _consultState = MutableStateFlow<ConsultUiState>(ConsultUiState.Idle)
    val consultState: StateFlow<ConsultUiState> = _consultState.asStateFlow()

    private val _attachPhotosToConsult = MutableStateFlow(true)
    val attachPhotosToConsult: StateFlow<Boolean> = _attachPhotosToConsult.asStateFlow()

    private val _lookbookState = MutableStateFlow(LookbookUiState())
    val lookbookState: StateFlow<LookbookUiState> = _lookbookState.asStateFlow()

    private val _voiceReplyEnabled = MutableStateFlow(true)
    val voiceReplyEnabled: StateFlow<Boolean> = _voiceReplyEnabled.asStateFlow()

    private val _viewerPayload = MutableStateFlow<ViewerPayload?>(null)
    val viewerPayload: StateFlow<ViewerPayload?> = _viewerPayload.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            settings.collect { current ->
                if (_styleNote.value.isEmpty() && current.defaultStyleNote.isNotEmpty()) {
                    _styleNote.value = current.defaultStyleNote
                }
            }
        }
    }

    fun setStudioMode(mode: StudioMode) {
        _studioMode.value = mode
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun selectStyle(style: HairstyleEntity) {
        _selectedStyle.value = style
        _studioMode.value = StudioMode.STYLE_SWAP
    }

    fun updateStyleNote(note: String) {
        _styleNote.value = note
    }

    fun selectCutPreset(preset: CutPreset) {
        _selectedCutPreset.value = preset
        _cutLineFraction.value = preset.defaultLineFraction
        _cutDescription.value = preset.defaultDescription
    }

    fun updateCutLineFraction(fraction: Float) {
        _cutLineFraction.value = fraction.coerceIn(0.20f, 0.85f)
    }

    fun updateCutDescription(desc: String) {
        _cutDescription.value = desc
    }

    fun setComparisonMode(mode: ComparisonMode) {
        _comparisonMode.value = mode
    }

    fun setAttachPhotosToConsult(enabled: Boolean) {
        _attachPhotosToConsult.value = enabled
    }

    fun setVoiceReplyEnabled(enabled: Boolean) {
        _voiceReplyEnabled.value = enabled
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun createCameraCaptureUri(): Pair<Uri, java.io.File> = repository.storage.createCameraOutputUri()

    fun loadFrontPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val bitmap = repository.storage.loadScaledBitmapFromUri(uri, maxDim = 1280)
                _frontBitmap.value = bitmap
                _validationState.value = ValidationUiState.Idle
                _tryOnState.value = TryOnUiState.Idle
                if (settings.value.autoValidatePortrait) {
                    validateCurrentPortraits()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load front photo", e)
                _snackbarMessage.value = e.localizedMessage ?: "정면 사진을 불러오지 못했습니다."
            }
        }
    }

    fun loadSidePhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val bitmap = repository.storage.loadScaledBitmapFromUri(uri, maxDim = 1024)
                _sideBitmap.value = bitmap
                _snackbarMessage.value = "측면·뒷면 보조 사진을 추가했습니다."
                if (_frontBitmap.value != null && settings.value.autoValidatePortrait) {
                    validateCurrentPortraits()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load side photo", e)
                _snackbarMessage.value = e.localizedMessage ?: "측면 사진을 불러오지 못했습니다."
            }
        }
    }

    fun clearSidePhoto() {
        _sideBitmap.value = null
    }

    fun rotateFrontPhoto(degrees: Float) {
        val current = _frontBitmap.value ?: return
        viewModelScope.launch {
            try {
                _frontBitmap.value = repository.storage.rotateBitmap(current, degrees)
                _validationState.value = ValidationUiState.Idle
                _tryOnState.value = TryOnUiState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = "사진을 회전하지 못했습니다."
            }
        }
    }

    fun rotateSidePhoto(degrees: Float) {
        val current = _sideBitmap.value ?: return
        viewModelScope.launch {
            try {
                _sideBitmap.value = repository.storage.rotateBitmap(current, degrees)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = "측면 사진을 회전하지 못했습니다."
            }
        }
    }

    fun validateCurrentPortraits() {
        val front = _frontBitmap.value ?: return
        val side = _sideBitmap.value
        viewModelScope.launch {
            _validationState.value = ValidationUiState.Checking
            try {
                val result = aiService.validatePortrait(front, side)
                _validationState.value = ValidationUiState.Checked(result)
            } catch (e: TimeoutCancellationException) {
                _validationState.value = ValidationUiState.Error("사진 검사 시간이 초과되었습니다. 그대로 시술을 진행하실 수 있습니다.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Portrait validation failed", e)
                _validationState.value = ValidationUiState.Error(
                    e.localizedMessage ?: "사진 검사 중 오류가 발생했습니다."
                )
            }
        }
    }

    fun startTryOn() {
        val front = _frontBitmap.value ?: run {
            _snackbarMessage.value = "먼저 1번 정면 사진을 등록해 주세요."
            return
        }
        val side = _sideBitmap.value
        val style = _selectedStyle.value ?: run {
            _snackbarMessage.value = "적용할 헤어스타일을 선택해 주세요."
            return
        }

        viewModelScope.launch {
            _tryOnState.value = TryOnUiState.Loading("사진 준비 중…")
            var userSavedPath = ""
            try {
                val styleBitmap = loadHairstyleBitmap(style)
                    ?: throw IllegalStateException("선택한 헤어스타일 참고 이미지를 불러올 수 없습니다.")
                userSavedPath = repository.storage.saveBitmap(front, prefix = "user")

                val currentSettings = settings.value
                val styleAnalysis: HairstyleAnalysis? = if (currentSettings.twoStageAnalysis) {
                    _tryOnState.value = TryOnUiState.Loading("스타일 세부 특징 분석 중…")
                    aiService.analyzeHairstyle(styleBitmap)
                } else null

                _tryOnState.value = TryOnUiState.Loading("${style.name} 스타일 적용 중…")
                val resultBitmap = aiService.tryOnHairstyle(
                    frontBitmap = front,
                    sideBitmap = side,
                    styleBitmap = styleBitmap,
                    userNote = _styleNote.value,
                    styleAnalysis = styleAnalysis
                )

                val resultPath = repository.storage.saveBitmap(resultBitmap, prefix = "result")
                val historyId = UUID.randomUUID().toString()

                repository.recordHistory(
                    TryOnHistoryEntity(
                        id = historyId,
                        hairstyleId = style.id,
                        hairstyleName = style.name,
                        hairstyleCategory = style.category,
                        userPhotoPath = userSavedPath,
                        styleDrawableName = style.drawableName,
                        styleImagePath = style.customImagePath,
                        resultPhotoPath = resultPath,
                        userNote = _styleNote.value.trim(),
                        status = "completed"
                    )
                )

                _comparisonMode.value = ComparisonMode.SLIDER
                _tryOnState.value = TryOnUiState.Success(
                    beforeBitmap = front,
                    afterBitmap = resultBitmap,
                    savedResultPath = resultPath,
                    hairstyleName = style.name,
                    historyId = historyId,
                    haircutGuide = null
                )
            } catch (e: TimeoutCancellationException) {
                val msg = "이미지 생성 시간이 초과되었습니다. 다시 시도해 주세요."
                recordFailure(style.id, style.name, style.category, userSavedPath, style.drawableName, style.customImagePath, _styleNote.value, msg)
                _tryOnState.value = TryOnUiState.Error(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Hairstyle try-on failed", e)
                val msg = e.localizedMessage ?: "가상 헤어스타일 적용에 실패했습니다."
                recordFailure(style.id, style.name, style.category, userSavedPath, style.drawableName, style.customImagePath, _styleNote.value, msg)
                _tryOnState.value = TryOnUiState.Error(msg)
            }
        }
    }

    fun startCustomHaircut() {
        val front = _frontBitmap.value ?: run {
            _snackbarMessage.value = "먼저 1번 정면 사진을 등록해 주세요."
            return
        }
        val side = _sideBitmap.value
        val desc = _cutDescription.value.trim()
        if (desc.isEmpty()) {
            _snackbarMessage.value = "원하시는 커트 설명을 입력해 주세요."
            return
        }
        val lineFraction = _cutLineFraction.value
        val levelLabel = cutLevelLabelForFraction(lineFraction)
        val cutTitle = _selectedCutPreset.value?.label ?: "맞춤 헤어 커트"

        viewModelScope.launch {
            _tryOnState.value = TryOnUiState.Loading("AI 디자이너 커트 설명서 작성 중…")
            var userSavedPath = ""
            try {
                userSavedPath = repository.storage.saveBitmap(front, prefix = "user")

                // 1. 한국어 커트 시술 설명서 생성 (미용실 주문 멘트 + 단계별 과정 + 손질 팁)
                val guide = try {
                    aiService.generateHaircutGuide(
                        frontBitmap = front,
                        sideBitmap = side,
                        cutDescription = desc,
                        cutLevelLabel = levelLabel
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Haircut guide generation failed; continuing with image cut", e)
                    null
                }

                // 2. 실제 헤어 커트 이미지 생성 (정면 + 측면 2장 참고)
                _tryOnState.value = TryOnUiState.Loading("헤어 커트 미리보기 생성 중…")
                val resultBitmap = aiService.generateCustomHaircut(
                    frontBitmap = front,
                    sideBitmap = side,
                    cutDescription = desc,
                    cutLevelLabel = levelLabel,
                    cutLineFraction = lineFraction
                )

                val resultPath = repository.storage.saveBitmap(resultBitmap, prefix = "result")
                val historyId = UUID.randomUUID().toString()
                val labelName = guide?.title?.ifBlank { cutTitle } ?: cutTitle

                repository.recordHistory(
                    TryOnHistoryEntity(
                        id = historyId,
                        hairstyleId = "custom_cut",
                        hairstyleName = labelName,
                        hairstyleCategory = "커트",
                        userPhotoPath = userSavedPath,
                        resultPhotoPath = resultPath,
                        userNote = "$levelLabel · $desc",
                        status = "completed"
                    )
                )

                _comparisonMode.value = ComparisonMode.SLIDER
                _tryOnState.value = TryOnUiState.Success(
                    beforeBitmap = front,
                    afterBitmap = resultBitmap,
                    savedResultPath = resultPath,
                    hairstyleName = labelName,
                    historyId = historyId,
                    haircutGuide = guide
                )
            } catch (e: TimeoutCancellationException) {
                val msg = "커트 미리보기 생성 시간이 초과되었습니다. 다시 시도해 주세요."
                recordFailure("custom_cut", cutTitle, "커트", userSavedPath, null, null, desc, msg)
                _tryOnState.value = TryOnUiState.Error(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Custom haircut failed", e)
                val msg = e.localizedMessage ?: "헤어 커트 미리보기 생성에 실패했습니다."
                recordFailure("custom_cut", cutTitle, "커트", userSavedPath, null, null, desc, msg)
                _tryOnState.value = TryOnUiState.Error(msg)
            }
        }
    }

    fun sendConsultationMessage(
        rawText: String,
        onCompleteSpeak: ((String) -> Unit)? = null
    ) {
        val messageText = rawText.trim()
        if (messageText.isEmpty() || _consultState.value is ConsultUiState.Thinking || _consultState.value is ConsultUiState.Streaming) {
            return
        }

        val usePhotos = _attachPhotosToConsult.value && (_frontBitmap.value != null || _sideBitmap.value != null)
        val userMsg = ConsultationMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = messageText,
            usedPhotos = usePhotos
        )
        val previousHistory = _consultMessages.value.filter { it.id != "welcome" }
        _consultMessages.value = _consultMessages.value + userMsg
        _consultState.value = ConsultUiState.Thinking

        viewModelScope.launch {
            try {
                val reply = aiService.streamConsultReply(
                    history = previousHistory,
                    userMessage = messageText,
                    frontBitmap = if (usePhotos) _frontBitmap.value else null,
                    sideBitmap = if (usePhotos) _sideBitmap.value else null,
                    onDelta = { partial ->
                        _consultState.value = ConsultUiState.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    _consultMessages.value = _consultMessages.value + ConsultationMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = reply
                    )
                    _consultState.value = ConsultUiState.Idle
                    if (_voiceReplyEnabled.value) {
                        onCompleteSpeak?.invoke(reply)
                    }
                } else {
                    _consultState.value = ConsultUiState.Error("응답이 비어 있습니다. 다시 말씀해 주세요.")
                }
            } catch (e: TimeoutCancellationException) {
                _consultState.value = ConsultUiState.Error("상담 응답 시간이 초과되었습니다. 다시 시도해 주세요.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Consultation failed", e)
                _consultState.value = ConsultUiState.Error(e.localizedMessage ?: "상담 응답에 실패했습니다.")
            }
        }
    }

    fun clearConsultationChat() {
        _consultMessages.value = listOf(
            ConsultationMessage(
                id = "welcome",
                isUser = false,
                text = "새 상담을 시작합니다. 원하시는 스타일이나 커트 고민을 음성이나 텍스트로 편하게 물어보세요."
            )
        )
        _consultState.value = ConsultUiState.Idle
    }

    /**
     * 상담 대화 내용을 기반으로:
     * 1) 미용사 전달용 커트 매뉴얼
     * 2) 4면 사진 (앞 · 왼쪽 · 뒤 · 오른쪽)
     * 3) 드라이 연출 2장 (데일리 · 외출용)
     * 을 순차적으로 실시간 생성합니다.
     */
    fun generateLookbookFromConsultation(extraStyleRequest: String = "") {
        val conversationText = buildString {
            _consultMessages.value
                .filter { it.id != "welcome" }
                .forEach { msg ->
                    appendLine(if (msg.isUser) "고객: ${msg.text}" else "디자이너: ${msg.text}")
                }
            if (extraStyleRequest.isNotBlank()) {
                appendLine("추가 요청: ${extraStyleRequest.trim()}")
            }
        }.trim()

        val summary = if (conversationText.isNotBlank()) {
            conversationText
        } else {
            "고객이 원한 기본 제안: 자연스러운 얼굴형 보완 레이어드 중간 기장 컷, 데일리 내추럴 드라이와 외출용 C컬/웨이브 연출 2가지."
        }

        val initialSlots = LookbookSlotKind.entries.associateWith<LookbookSlotKind, SlotImageState> { SlotImageState.Loading }
        _lookbookState.value = LookbookUiState(
            isActive = true,
            consultationSummary = summary,
            manualLoading = true,
            manualError = null,
            manual = null,
            slots = initialSlots
        )

        val front = _frontBitmap.value
        val side = _sideBitmap.value

        viewModelScope.launch {
            // 1. 미용사 전달용 커트 매뉴얼 생성
            val manual = try {
                val created = aiService.generateDesignerCutManual(summary, front, side)
                _lookbookState.value = _lookbookState.value.copy(manualLoading = false, manual = created)
                created
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Designer manual generation failed", e)
                _lookbookState.value = _lookbookState.value.copy(
                    manualLoading = false,
                    manualError = e.localizedMessage ?: "커트 매뉴얼을 생성하지 못했습니다."
                )
                null
            }

            // 2. 앞(FRONT) 사진을 먼저 생성해 이후 왼쪽/뒤/오른쪽/드라이 2장의 일관성 기준으로 사용
            val generatedFront = generateSingleLookbookSlot(
                slot = LookbookSlotKind.FRONT,
                styleSummary = summary,
                manual = manual,
                frontBitmap = front,
                sideBitmap = side,
                generatedFrontBitmap = null
            )

            // 3. 왼쪽 · 뒤 · 오른쪽 · 드라이 1 · 드라이 2 순차 생성 (각 슬롯 실패 시 개별 재시도 가능)
            val remainingSlots = listOf(
                LookbookSlotKind.LEFT,
                LookbookSlotKind.BACK,
                LookbookSlotKind.RIGHT,
                LookbookSlotKind.DRY_1,
                LookbookSlotKind.DRY_2
            )
            for (slot in remainingSlots) {
                generateSingleLookbookSlot(
                    slot = slot,
                    styleSummary = summary,
                    manual = manual,
                    frontBitmap = front,
                    sideBitmap = side,
                    generatedFrontBitmap = generatedFront
                )
            }
        }
    }

    fun retryLookbookSlot(slot: LookbookSlotKind) {
        val current = _lookbookState.value
        val generatedFront = (current.slots[LookbookSlotKind.FRONT] as? SlotImageState.Ready)?.bitmap
        updateSlotState(slot, SlotImageState.Loading)
        viewModelScope.launch {
            generateSingleLookbookSlot(
                slot = slot,
                styleSummary = current.consultationSummary,
                manual = current.manual,
                frontBitmap = _frontBitmap.value,
                sideBitmap = _sideBitmap.value,
                generatedFrontBitmap = if (slot == LookbookSlotKind.FRONT) null else generatedFront
            )
        }
    }

    fun retryDesignerManual() {
        val current = _lookbookState.value
        _lookbookState.value = current.copy(manualLoading = true, manualError = null)
        viewModelScope.launch {
            try {
                val created = aiService.generateDesignerCutManual(
                    current.consultationSummary,
                    _frontBitmap.value,
                    _sideBitmap.value
                )
                _lookbookState.value = _lookbookState.value.copy(manualLoading = false, manual = created)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _lookbookState.value = _lookbookState.value.copy(
                    manualLoading = false,
                    manualError = e.localizedMessage ?: "커트 매뉴얼 생성에 실패했습니다."
                )
            }
        }
    }

    private suspend fun generateSingleLookbookSlot(
        slot: LookbookSlotKind,
        styleSummary: String,
        manual: DesignerCutManual?,
        frontBitmap: Bitmap?,
        sideBitmap: Bitmap?,
        generatedFrontBitmap: Bitmap?
    ): Bitmap? {
        return try {
            val bitmap = aiService.generateLookbookSlotImage(
                slot = slot,
                styleSummary = styleSummary,
                manual = manual,
                frontBitmap = frontBitmap,
                sideBitmap = sideBitmap,
                generatedFrontBitmap = generatedFrontBitmap
            )
            val savedPath = repository.storage.saveBitmap(bitmap, prefix = "look_${slot.name.lowercase()}")
            updateSlotState(slot, SlotImageState.Ready(bitmap, savedPath))
            bitmap
        } catch (e: TimeoutCancellationException) {
            updateSlotState(slot, SlotImageState.Error("생성 시간 초과"))
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Lookbook slot $slot failed", e)
            updateSlotState(slot, SlotImageState.Error(e.localizedMessage ?: "이미지 생성 실패"))
            null
        }
    }

    private fun updateSlotState(slot: LookbookSlotKind, state: SlotImageState) {
        val current = _lookbookState.value
        val updated = current.slots.toMutableMap().apply { put(slot, state) }
        _lookbookState.value = current.copy(slots = updated)
    }

    fun openLookbook() {
        _lookbookState.value = _lookbookState.value.copy(isActive = true)
    }

    fun closeLookbook() {
        _lookbookState.value = _lookbookState.value.copy(isActive = false)
    }

    fun shareDesignerManualText(manual: DesignerCutManual) {
        val body = buildString {
            appendLine("[AI 헤어살롱 — 미용사 전달용 커트 매뉴얼]")
            appendLine("시술명: ${manual.styleTitle}")
            appendLine("요약: ${manual.styleSummary}")
            appendLine()
            appendLine("■ 기장 가이드")
            appendLine("- 앞: ${manual.frontLength}")
            appendLine("- 옆: ${manual.sideLength}")
            appendLine("- 뒤: ${manual.backLength}")
            appendLine()
            appendLine("■ 블로킹 / 섹션")
            appendLine(manual.sectioningGuide)
            appendLine()
            appendLine("■ 단계별 커트 과정")
            manual.cutSteps.forEachIndexed { idx, step ->
                appendLine("${idx + 1}. $step")
            }
            appendLine()
            appendLine("■ 층 & 질감 처리")
            appendLine(manual.layeringAndTexture)
            appendLine()
            appendLine("■ 드라이 연출 1: ${manual.blowDry1Title}")
            appendLine(manual.blowDry1Method)
            appendLine()
            appendLine("■ 드라이 연출 2: ${manual.blowDry2Title}")
            appendLine(manual.blowDry2Method)
            appendLine()
            appendLine("■ 미용실 주문 멘트")
            appendLine("\"${manual.stylistScript}\"")
        }
        val context = getApplication<Application>()
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "커트 매뉴얼: ${manual.styleTitle}")
            putExtra(android.content.Intent.EXTRA_TEXT, body)
        }
        runCatching {
            context.startActivity(
                android.content.Intent.createChooser(intent, "커트 매뉴얼 공유")
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            _snackbarMessage.value = "공유 화면을 열 수 없습니다."
        }
    }

    private suspend fun recordFailure(
        styleId: String,
        styleName: String,
        styleCategory: String,
        userSavedPath: String,
        styleDrawableName: String?,
        styleImagePath: String?,
        note: String,
        error: String
    ) {
        if (userSavedPath.isBlank()) return
        runCatching {
            repository.recordHistory(
                TryOnHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    hairstyleId = styleId,
                    hairstyleName = styleName,
                    hairstyleCategory = styleCategory,
                    userPhotoPath = userSavedPath,
                    styleDrawableName = styleDrawableName,
                    styleImagePath = styleImagePath,
                    userNote = note.trim(),
                    status = "failed",
                    errorMessage = error
                )
            )
        }
    }

    fun resetSession() {
        _frontBitmap.value = null
        _sideBitmap.value = null
        _validationState.value = ValidationUiState.Idle
        _tryOnState.value = TryOnUiState.Idle
        _styleNote.value = settings.value.defaultStyleNote
    }

    fun analyzeHairstyle(style: HairstyleEntity) {
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading
            try {
                val bitmap = loadHairstyleBitmap(style)
                    ?: throw IllegalStateException("헤어스타일 이미지를 불러올 수 없습니다.")
                val result = aiService.analyzeHairstyle(bitmap)
                _analysisState.value = AnalysisUiState.Success(style.name, result)
            } catch (e: TimeoutCancellationException) {
                _analysisState.value = AnalysisUiState.Error("분석 시간이 초과되었습니다. 다시 시도해 주세요.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Style analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(e.localizedMessage ?: "스타일 분석에 실패했습니다.")
            }
        }
    }

    fun dismissAnalysis() {
        _analysisState.value = AnalysisUiState.Idle
    }

    fun autoDescribeCustomStyle(uri: Uri, onResult: (HairstyleAnalysis) -> Unit) {
        viewModelScope.launch {
            _autoDescribeState.value = AnalysisUiState.Loading
            try {
                val bitmap = repository.storage.loadScaledBitmapFromUri(uri, maxDim = 1024)
                val result = aiService.analyzeHairstyle(bitmap)
                _autoDescribeState.value = AnalysisUiState.Success(result.suggestedName, result)
                onResult(result)
            } catch (e: TimeoutCancellationException) {
                _autoDescribeState.value = AnalysisUiState.Error("AI 설명 작성 시간이 초과되었습니다.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto-describe failed", e)
                _autoDescribeState.value = AnalysisUiState.Error(e.localizedMessage ?: "AI 설명 작성에 실패했습니다.")
            }
        }
    }

    fun resetAutoDescribe() {
        _autoDescribeState.value = AnalysisUiState.Idle
    }

    fun addCustomHairstyle(name: String, category: String, description: String, imageUri: Uri, onAdded: () -> Unit) {
        viewModelScope.launch {
            try {
                val bitmap = repository.storage.loadScaledBitmapFromUri(imageUri, maxDim = 1024)
                val created = repository.addCustomHairstyle(name, category, description, bitmap)
                _selectedStyle.value = created
                _studioMode.value = StudioMode.STYLE_SWAP
                _snackbarMessage.value = "\"${created.name}\" 스타일을 추가했습니다."
                onAdded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "커스텀 스타일을 저장하지 못했습니다."
            }
        }
    }

    fun deleteCustomHairstyle(style: HairstyleEntity) {
        viewModelScope.launch {
            if (_selectedStyle.value?.id == style.id) {
                _selectedStyle.value = null
            }
            repository.deleteCustomHairstyle(style)
            _snackbarMessage.value = "\"${style.name}\" 스타일을 삭제했습니다."
        }
    }

    fun deleteHistoryItem(item: TryOnHistoryEntity) {
        viewModelScope.launch {
            repository.deleteHistoryItem(item)
            _snackbarMessage.value = "기록을 삭제했습니다."
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _snackbarMessage.value = "모든 변신 기록을 삭제했습니다."
        }
    }

    fun openFullscreenResult(initialIndex: Int = 1) {
        val state = _tryOnState.value
        if (state is TryOnUiState.Success) {
            _viewerPayload.value = ViewerPayload(
                title = state.hairstyleName,
                beforeBitmap = state.beforeBitmap,
                afterBitmap = state.afterBitmap,
                resultPath = state.savedResultPath,
                initialIndex = initialIndex
            )
        }
    }

    fun openFullscreenFromHistory(item: TryOnHistoryEntity) {
        val resultPath = item.resultPhotoPath ?: return
        viewModelScope.launch {
            val before = repository.storage.loadBitmapFromFile(item.userPhotoPath, maxDim = 1440)
            val after = repository.storage.loadBitmapFromFile(resultPath, maxDim = 1440)
            if (before != null && after != null) {
                _viewerPayload.value = ViewerPayload(
                    title = item.hairstyleName,
                    beforeBitmap = before,
                    afterBitmap = after,
                    resultPath = resultPath,
                    initialIndex = 1
                )
            } else {
                _snackbarMessage.value = "저장된 사진을 불러올 수 없습니다."
            }
        }
    }

    fun loadHistoryIntoStudio(item: TryOnHistoryEntity, onReady: () -> Unit) {
        viewModelScope.launch {
            val before = repository.storage.loadBitmapFromFile(item.userPhotoPath, maxDim = 1280)
            if (before == null) {
                _snackbarMessage.value = "원본 사진을 찾을 수 없습니다."
                return@launch
            }
            _frontBitmap.value = before
            _selectedStyle.value = hairstyles.value.find { it.id == item.hairstyleId }
            _studioMode.value = if (item.hairstyleId == "custom_cut") StudioMode.CUSTOM_CUT else StudioMode.STYLE_SWAP
            _styleNote.value = item.userNote
            _validationState.value = ValidationUiState.Idle

            val resultPath = item.resultPhotoPath
            val after = if (resultPath != null) {
                repository.storage.loadBitmapFromFile(resultPath, maxDim = 1280)
            } else null

            _tryOnState.value = if (after != null && resultPath != null) {
                TryOnUiState.Success(
                    beforeBitmap = before,
                    afterBitmap = after,
                    savedResultPath = resultPath,
                    hairstyleName = item.hairstyleName,
                    historyId = item.id
                )
            } else TryOnUiState.Idle
            onReady()
        }
    }

    fun closeFullscreenViewer() {
        _viewerPayload.value = null
    }

    fun saveBitmapToGallery(bitmap: Bitmap) {
        viewModelScope.launch {
            val saved = repository.storage.saveToGallery(bitmap)
            _snackbarMessage.value = if (saved) "사진첩에 저장했습니다." else "사진을 저장하지 못했습니다."
        }
    }

    fun shareResult(path: String, hairstyleName: String) {
        runCatching {
            repository.storage.shareImage(path, "AI 헤어살롱 — $hairstyleName")
        }.onFailure {
            _snackbarMessage.value = "공유 화면을 열 수 없습니다."
        }
    }

    fun setAutoValidate(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAutoValidate(enabled) }
    }

    fun setTwoStageAnalysis(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setTwoStageAnalysis(enabled) }
    }

    fun setDefaultStyleNote(note: String) {
        viewModelScope.launch {
            repository.preferences.setDefaultStyleNote(note)
            _snackbarMessage.value = "기본 요청 메모를 저장했습니다."
        }
    }

    private suspend fun loadHairstyleBitmap(style: HairstyleEntity): Bitmap? {
        return when {
            !style.customImagePath.isNullOrBlank() ->
                repository.storage.loadBitmapFromFile(style.customImagePath, maxDim = 1024)
            !style.drawableName.isNullOrBlank() ->
                repository.storage.loadBitmapFromDrawableName(style.drawableName, maxDim = 1024)
            else -> null
        }
    }
}
