package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hairstyles")
data class HairstyleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val description: String,
    val drawableName: String? = null,
    val customImagePath: String? = null,
    val isCustom: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tryon_history")
data class TryOnHistoryEntity(
    @PrimaryKey val id: String,
    val hairstyleId: String,
    val hairstyleName: String,
    val hairstyleCategory: String,
    val userPhotoPath: String,
    val styleDrawableName: String? = null,
    val styleImagePath: String? = null,
    val resultPhotoPath: String? = null,
    val userNote: String = "",
    val status: String, // "completed" or "failed"
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class PortraitValidation(
    val isValid: Boolean,
    val hasPerson: Boolean,
    val isFrontal: Boolean,
    val hasUpperBody: Boolean,
    val hairVisible: Boolean,
    val goodQuality: Boolean,
    val message: String
)

data class HairstyleAnalysis(
    val suggestedName: String,
    val category: String,
    val description: String,
    val suitableFor: String,
    val styleLevel: String,
    val hasModel: Boolean
)

data class HaircutGuide(
    val title: String,
    val summary: String,
    val targetLength: String,
    val cutSteps: List<String>,
    val stylistScript: String,
    val stylingTips: List<String>
)

data class CutPreset(
    val id: String,
    val label: String,
    val defaultLineFraction: Float,
    val defaultDescription: String
)

data class ConsultationMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val usedPhotos: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class DesignerCutManual(
    val styleTitle: String,
    val styleSummary: String,
    val frontLength: String,
    val sideLength: String,
    val backLength: String,
    val sectioningGuide: String,
    val cutSteps: List<String>,
    val layeringAndTexture: String,
    val stylistScript: String,
    val blowDry1Title: String,
    val blowDry1Method: String,
    val blowDry2Title: String,
    val blowDry2Method: String,
    val careTips: List<String>
)

enum class LookbookSlotKind(val label: String, val isBlowDry: Boolean = false) {
    FRONT("앞 (정면)"),
    LEFT("왼쪽 측면"),
    BACK("뒷모습"),
    RIGHT("오른쪽 측면"),
    DRY_1("드라이 연출 1", isBlowDry = true),
    DRY_2("드라이 연출 2", isBlowDry = true)
}

sealed interface SlotImageState {
    data object Idle : SlotImageState
    data object Loading : SlotImageState
    data class Ready(val bitmap: android.graphics.Bitmap, val savedPath: String? = null) : SlotImageState
    data class Error(val message: String) : SlotImageState
}

val SALON_CATEGORIES = listOf("전체", "숏컷·단발", "중간머리", "긴머리", "펌·웨이브", "업스타일", "염색")
val EDITABLE_CATEGORIES = listOf("숏컷·단발", "중간머리", "긴머리", "펌·웨이브", "업스타일", "염색")

val CUT_PRESETS = listOf(
    CutPreset(
        id = "trim",
        label = "끝 다듬기",
        defaultLineFraction = 0.68f,
        defaultDescription = "손상된 모발 끝만 2~3cm 깔끔하게 정리하고 자연스러운 볼륨을 살려주세요."
    ),
    CutPreset(
        id = "layered",
        label = "레이어드 컷",
        defaultLineFraction = 0.56f,
        defaultDescription = "얼굴선을 감싸는 부드러운 레이어드 층을 내고 끝부분을 가볍게 질감 처리해 주세요."
    ),
    CutPreset(
        id = "bob",
        label = "턱선 보브 단발",
        defaultLineFraction = 0.44f,
        defaultDescription = "턱선에 깔끔하게 떨어지는 보브 단발 기장으로 자르고, 안쪽으로 살짝 감기게 정돈해 주세요."
    ),
    CutPreset(
        id = "bangs",
        label = "시스루 앞머리",
        defaultLineFraction = 0.30f,
        defaultDescription = "전체 기장은 유지하면서 눈썹을 살짝 덮는 가벼운 시스루 앞머리와 사이드뱅을 만들어 주세요."
    ),
    CutPreset(
        id = "hush",
        label = "허쉬 컷",
        defaultLineFraction = 0.52f,
        defaultDescription = "윗머리는 풍성하고 아랫부분은 가볍게 뻗는 트렌디한 허쉬 컷으로 층을 강하게 주세요."
    ),
    CutPreset(
        id = "twoblock",
        label = "댄디 투블럭",
        defaultLineFraction = 0.36f,
        defaultDescription = "옆머리와 뒷머리를 깔끔하게 정리하고 윗머리에 자연스러운 질감과 볼륨을 살려 주세요."
    )
)
