package com.example.data

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * 로컬 Room DB 및 이미지 저장소를 관리하는 저장소 클래스 (한국어 버전).
 */
class SalonRepository(
    context: Context,
    private val hairstyleDao: HairstyleDao = SalonDatabase.getInstance(context).hairstyleDao(),
    private val historyDao: TryOnHistoryDao = SalonDatabase.getInstance(context).historyDao(),
    val storage: SalonStorage = SalonStorage(context),
    val preferences: SalonPreferences = SalonPreferences(context)
) {
    val hairstyles: Flow<List<HairstyleEntity>> = hairstyleDao.observeAll()
    val history: Flow<List<TryOnHistoryEntity>> = historyDao.observeAll()
    val settings: Flow<SalonSettings> = preferences.settingsFlow

    suspend fun ensureSeeded() {
        if (hairstyleDao.count() > 0) return
        val baseTime = System.currentTimeMillis() - 100_000L
        val seeded = defaultHairstyles().mapIndexed { index, style ->
            style.copy(createdAt = baseTime + index * 1000L)
        }
        hairstyleDao.insertAll(seeded)
    }

    suspend fun addCustomHairstyle(
        name: String,
        category: String,
        description: String,
        bitmap: Bitmap
    ): HairstyleEntity {
        val imagePath = storage.saveBitmap(bitmap, prefix = "style")
        val entity = HairstyleEntity(
            id = "custom_${UUID.randomUUID()}",
            name = name.trim(),
            category = category.trim().ifBlank { "중간머리" },
            description = description.trim(),
            customImagePath = imagePath,
            isCustom = true,
            createdAt = System.currentTimeMillis()
        )
        hairstyleDao.insert(entity)
        return entity
    }

    suspend fun deleteCustomHairstyle(style: HairstyleEntity) {
        if (!style.isCustom) return
        storage.deleteFileQuietly(style.customImagePath)
        hairstyleDao.deleteById(style.id)
    }

    suspend fun recordHistory(entry: TryOnHistoryEntity) {
        historyDao.insert(entry)
    }

    suspend fun deleteHistoryItem(item: TryOnHistoryEntity) {
        storage.deleteFileQuietly(item.resultPhotoPath)
        storage.deleteFileQuietly(item.userPhotoPath)
        historyDao.deleteById(item.id)
    }

    suspend fun clearHistory() {
        historyDao.deleteAll()
        storage.clearAllGeneratedFiles()
    }

    private fun defaultHairstyles(): List<HairstyleEntity> = listOf(
        HairstyleEntity(
            id = "style_chestnut_straight",
            name = "체스넛 실크 스트레이트",
            category = "긴머리",
            description = "윤기 나는 딥 체스넛 컬러의 긴 생머리에 가벼운 시스루 앞머리를 더한 스타일.",
            drawableName = "hair_chestnut_straight"
        ),
        HairstyleEntity(
            id = "style_layered_collarbone",
            name = "쇄골 레이어드 컷",
            category = "중간머리",
            description = "쇄골에 부드럽게 닿는 층 있는 중단발과 자연스럽게 안쪽으로 감기는 옆머리.",
            drawableName = "hair_layered_collarbone"
        ),
        HairstyleEntity(
            id = "style_sleek_bob",
            name = "클래식 턱선 보브",
            category = "숏컷·단발",
            description = "단정한 가르마와 윤기 있는 질감이 돋보이는 세련된 턱선 단발.",
            drawableName = "hair_sleek_bob"
        ),
        HairstyleEntity(
            id = "style_french_wavy_bob",
            name = "프렌치 웨이브 단발",
            category = "펌·웨이브",
            description = "개성 있는 처피뱅과 경쾌한 컬감이 어우러진 턱선 길이의 웨이브 단발.",
            drawableName = "hair_french_wavy_bob"
        ),
        HairstyleEntity(
            id = "style_high_ponytail",
            name = "하이 소프트 포니테일",
            category = "업스타일",
            description = "볼륨감 있게 높게 묶고 잔머리와 시스루 앞머리로 얼굴형을 살린 포니테일.",
            drawableName = "hair_high_ponytail"
        ),
        HairstyleEntity(
            id = "style_half_up_waves",
            name = "하프업 로맨틱 웨이브",
            category = "긴머리",
            description = "긴 웨이브 헤어를 부드럽게 반묶음하여 우아하고 청순한 분위기를 연출.",
            drawableName = "hair_half_up_waves"
        ),
        HairstyleEntity(
            id = "style_fluffy_twoblock",
            name = "내추럴 플러피 투블럭",
            category = "숏컷·단발",
            description = "옆머리는 깔끔하게 누르고 윗머리에 공기감 있는 볼륨을 준 한국형 투블럭.",
            drawableName = "hair_fluffy_twoblock"
        ),
        HairstyleEntity(
            id = "style_comma_part",
            name = "콤마 뱅 가르마 펌",
            category = "숏컷·단발",
            description = "부드럽게 말린 쉼표 앞머리와 자연스러운 옆가르마로 깔끔한 인상 연출.",
            drawableName = "hair_comma_part"
        ),
        HairstyleEntity(
            id = "style_silver_crop",
            name = "실버 애쉬 크롭컷",
            category = "염색",
            description = "트렌디한 실버 애쉬 탈색 컬러와 거친 질감을 살린 짧은 텍스처 크롭.",
            drawableName = "hair_silver_crop"
        ),
        HairstyleEntity(
            id = "style_modern_mullet",
            name = "모던 울프 멀릿",
            category = "중간머리",
            description = "윗머리 볼륨과 길게 뻗는 목선이 시크한 매력을 주는 세미 울프 컷.",
            drawableName = "hair_modern_mullet"
        ),
        HairstyleEntity(
            id = "style_messy_curls",
            name = "소프트 메쉬 컬",
            category = "펌·웨이브",
            description = "자연스럽게 흩날리는 블랙 웨이브와 가벼운 앞머리로 자유로운 무드 완성.",
            drawableName = "hair_messy_curls"
        ),
        HairstyleEntity(
            id = "style_airy_middle_part",
            name = "에어리 애즈펌",
            category = "숏컷·단발",
            description = "가운데 가르마에서 양옆으로 가볍게 흐르는 볼륨 있는 숏 레이어 스타일.",
            drawableName = "hair_airy_middle_part"
        ),
        HairstyleEntity(
            id = "style_side_taper",
            name = "클래식 사이드 테이퍼",
            category = "숏컷·단발",
            description = "귀 라인을 단정하게 정돈하고 이마를 시원하게 드러낸 포멀 사이드 파트.",
            drawableName = "hair_side_taper"
        ),
        HairstyleEntity(
            id = "style_clean_buzz",
            name = "클린 미니멀 버즈컷",
            category = "숏컷·단발",
            description = "두상 라인과 턱선을 또렷하게 강조하는 극도로 깔끔한 짧은 버즈컷.",
            drawableName = "hair_clean_buzz"
        )
    )
}
