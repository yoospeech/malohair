package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ConsultationMessage
import com.example.data.DesignerCutManual
import com.example.data.HaircutGuide
import com.example.data.HairstyleAnalysis
import com.example.data.LookbookSlotKind
import com.example.data.PortraitValidation
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SalonAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_EDIT_TIMEOUT_MS = 65_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Firebase AI Logic 기반 Gemini 서비스.
 * - 정면·측면 2장 사진 상태 검사
 * - 참고 헤어스타일 분석
 * - 가상 헤어스타일 변경 (이미지 편집)
 * - 설명이 포함된 커스텀 헤어 커트 (이미지 편집 + 한국어 단계별 시술 설명서)
 * - 음성 상담용 멀티턴 AI 헤어 디자이너 채팅
 */
class SalonAiService {

    private val validationSchema = Schema.obj(
        properties = mapOf(
            "is_valid" to Schema.boolean(description = "가상 헤어 시술에 적합한 사진이면 true"),
            "has_person" to Schema.boolean(description = "인물 1명이 명확히 보이면 true"),
            "is_frontal" to Schema.boolean(description = "정면 또는 반측면 각도면 true"),
            "has_upper_body" to Schema.boolean(description = "얼굴과 어깨선이 보이면 true"),
            "hair_visible" to Schema.boolean(description = "헤어라인과 머리카락이 잘 보이면 true"),
            "good_quality" to Schema.boolean(description = "조명과 초점이 적절하면 true"),
            "message" to Schema.string(description = "사용자에게 보여줄 친절한 한국어 피드백 1~2문장"),
        )
    )

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "suggested_name" to Schema.string(description = "세련된 한국어 헤어스타일 이름 (2~5단어)"),
            "category" to Schema.enumeration(
                values = listOf("숏컷·단발", "중간머리", "긴머리", "펌·웨이브", "업스타일", "염색"),
                description = "스타일에 가장 잘 맞는 카테고리"
            ),
            "description" to Schema.string(description = "기장, 컬러, 질감, 컬/웨이브, 층, 볼륨, 앞머리 등을 정확히 묘사한 한국어 설명"),
            "suitable_for" to Schema.string(description = "어울리는 얼굴형과 분위기·상황 설명 (한국어)"),
            "style_level" to Schema.enumeration(
                values = listOf("클래식", "트렌디", "개성파"),
                description = "스타일 강도"
            ),
            "has_model" to Schema.boolean(description = "참고 사진에 인물/모델이 등장하면 true"),
        )
    )

    private val haircutGuideSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "추천 커트 시술 이름 (한국어)"),
            "summary" to Schema.string(description = "커트 결과의 분위기와 장점을 설명하는 친절한 한국어 요약 2문장"),
            "target_length" to Schema.string(description = "목표 기장 설명 (예: 턱선 아래 1~2cm)"),
            "cut_steps" to Schema.array(
                items = Schema.string(),
                description = "미용사 관점에서 순서대로 정리한 커트 과정 4~5단계 (한국어)"
            ),
            "stylist_script" to Schema.string(description = "실제 미용실에 방문해서 그대로 읽어주거나 보여줄 주문 멘트 (한국어)"),
            "styling_tips" to Schema.array(
                items = Schema.string(),
                description = "드라이, 에센스, 손질 팁 3가지 (한국어)"
            ),
        )
    )

    private fun structuredConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textChatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryValidationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(validationSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackValidationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(validationSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(analysisSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(analysisSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryGuideModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(haircutGuideSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackGuideModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(haircutGuideSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val consultSystemInstruction = content {
        text(
            """
            당신은 15년 경력의 친절하고 감각적인 한국인 수석 헤어 디자이너 '아뜰리에 AI 원장'입니다.
            항상 자연스럽고 따뜻한 한국어 존댓말로 상담하세요.
            음성으로 바로 읽어줄 수 있도록 핵심을 명확하고 간결하게 (보통 3~5문장 내외) 답하며,
            불필요한 마크다운 기호(*, #, - 등)나 이모지를 쓰지 마세요.
            사용자가 정면·측면 헤어 사진을 함께 보내면 얼굴형, 모발 숱, 현재 기장, 두상 라인을 세심히 관찰해
            구체적인 커트(예: 레이어드, 보브 단발, 시스루뱅, 허쉬컷, 투블럭)와 미용실 주문 멘트, 손질 팁을 제안하세요.
            """.trimIndent()
        )
    }

    private val primaryConsultModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textChatConfig(ThinkingLevel.LOW),
            systemInstruction = consultSystemInstruction
        )
    }

    private val fallbackConsultModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textChatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = consultSystemInstruction
        )
    }

    private val designerManualSchema = Schema.obj(
        properties = mapOf(
            "style_title" to Schema.string(description = "상담 결과를 대표하는 세련된 헤어스타일 시술명 (한국어)"),
            "style_summary" to Schema.string(description = "상담 내용을 반영한 스타일 특징과 분위기 요약 2문장 (한국어)"),
            "front_length" to Schema.string(description = "앞 기장 및 앞머리 가이드 (예: 광대~턱선 사이 시스루뱅)"),
            "side_length" to Schema.string(description = "좌우 옆머리 기장 및 귀/턱선 연결 가이드 (한국어)"),
            "back_length" to Schema.string(description = "뒷기장 및 네이프(목선) 라인 가이드 (한국어)"),
            "sectioning_guide" to Schema.string(description = "블로킹 및 섹션 분할 방법 (미용사 관점, 한국어)"),
            "cut_steps" to Schema.array(
                items = Schema.string(),
                description = "미용사가 따라 할 수 있는 단계별 커트 매뉴얼 5~6단계 (각도, 베이스라인, 연결 포함)"
            ),
            "layering_and_texture" to Schema.string(description = "층(레이어/그라데이션) 및 질감 처리·숱치기 방법 (한국어)"),
            "stylist_script" to Schema.string(description = "실제 미용사에게 그대로 보여주고 말할 핵심 주문 멘트 (한국어)"),
            "blow_dry_1_title" to Schema.string(description = "드라이 연출 1 제목 (예: 내추럴 데일리 볼륨 드라이)"),
            "blow_dry_1_method" to Schema.string(description = "드라이 연출 1의 구체적 방향·롤빗·온도·마무리 방법 (한국어)"),
            "blow_dry_2_title" to Schema.string(description = "드라이 연출 2 제목 (예: 세련된 C컬/S컬 외출 연출)"),
            "blow_dry_2_method" to Schema.string(description = "드라이 연출 2의 구체적 방향·롤빗·고데기·에센스 방법 (한국어)"),
            "care_tips" to Schema.array(
                items = Schema.string(),
                description = "유지 주기, 홈케어, 스타일링 제품 추천 팁 3가지 (한국어)"
            )
        )
    )

    private val primaryManualModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(designerManualSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackManualModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(designerManualSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val hairEditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun validatePortrait(frontBitmap: Bitmap, sideBitmap: Bitmap? = null): PortraitValidation {
        val promptContent = content {
            text("정면 사진:")
            image(frontBitmap)
            if (sideBitmap != null) {
                text("측면/뒷면 보조 사진:")
                image(sideBitmap)
            }
            text(
                """
                당신은 헤어 살롱 사진 검수 전문가입니다. 가상 헤어스타일 변경 및 커트에 적합한지 검사하세요.
                - has_person: 인물 1명이 뚜렷하게 보이는지
                - is_frontal: 정면 사진의 얼굴이 정면 또는 가까운 각도인지
                - has_upper_body: 머리와 어깨선이 포함되어 있는지
                - hair_visible: 머리카락과 헤어라인이 잘리지 않고 잘 보이는지
                - good_quality: 밝기와 선명도가 편집에 충분한지
                message는 반드시 친절한 한국어로 작성하세요. 측면 사진이 함께 있으면 보조 사진에 대한 짧은 칭찬이나 팁도 덧붙이세요.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryValidationModel, fallbackValidationModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("사진 검사 응답이 비어 있습니다.")
        }

        val json = JSONObject(jsonText)
        return PortraitValidation(
            isValid = json.optBoolean("is_valid", false),
            hasPerson = json.optBoolean("has_person", false),
            isFrontal = json.optBoolean("is_frontal", false),
            hasUpperBody = json.optBoolean("has_upper_body", false),
            hairVisible = json.optBoolean("hair_visible", false),
            goodQuality = json.optBoolean("good_quality", false),
            message = json.optString("message", "사진 검사가 완료되었습니다.")
        )
    }

    suspend fun analyzeHairstyle(styleBitmap: Bitmap): HairstyleAnalysis {
        val promptContent = content {
            image(styleBitmap)
            text(
                """
                당신은 수석 헤어 디자이너입니다. 이 참고 사진에서 옷, 배경, 모델 얼굴은 무시하고 오직 '헤어스타일' 특징만 한국어로 정밀하게 분석하세요.
                기장, 컬러/하이라이트, 질감, 웨이브/컬, 층(레이어드), 볼륨, 앞머리 형태를 구체적으로 적으세요.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("헤어스타일 분석 응답이 비어 있습니다.")
        }

        val json = JSONObject(jsonText)
        return HairstyleAnalysis(
            suggestedName = json.optString("suggested_name", "커스텀 스타일"),
            category = json.optString("category", "중간머리"),
            description = json.optString("description", ""),
            suitableFor = json.optString("suitable_for", ""),
            styleLevel = json.optString("style_level", "트렌디"),
            hasModel = json.optBoolean("has_model", true)
        )
    }

    suspend fun generateHaircutGuide(
        frontBitmap: Bitmap,
        sideBitmap: Bitmap?,
        cutDescription: String,
        cutLevelLabel: String
    ): HaircutGuide {
        val promptContent = content {
            text("사용자 정면 헤어 사진:")
            image(frontBitmap)
            if (sideBitmap != null) {
                text("사용자 측면·뒷면 헤어 사진:")
                image(sideBitmap)
            }
            text(
                """
                사용자가 원하는 커트 설명:
                - 목표 커트 위치(사진 가이드선 기준): $cutLevelLabel
                - 세부 요청 설명: $cutDescription

                당신은 숙련된 헤어 디자이너입니다. 제공된 사진(정면 및 측면 사진)의 현재 기장, 얼굴형, 모량을 고려하여
                한국어 커트 시술 설명서를 JSON으로 작성하세요.
                cut_steps는 4~5단계로 구체적으로 (블로킹 → 베이스 기장 커트 → 레이어/질감 → 앞머리/사이드뱅 → 최종 밸런스 체크) 설명하고,
                stylist_script에는 사용자가 실제 미용실에 가서 그대로 말하거나 보여줄 수 있는 자연스러운 한국어 주문 멘트를 적어주세요.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryGuideModel, fallbackGuideModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("커트 설명서를 생성하지 못했습니다.")
        }

        val json = JSONObject(jsonText)
        val stepsArr = json.optJSONArray("cut_steps")
        val steps = if (stepsArr != null) {
            (0 until stepsArr.length()).mapNotNull { stepsArr.optString(it).takeIf(String::isNotBlank) }
        } else emptyList()

        val tipsArr = json.optJSONArray("styling_tips")
        val tips = if (tipsArr != null) {
            (0 until tipsArr.length()).mapNotNull { tipsArr.optString(it).takeIf(String::isNotBlank) }
        } else emptyList()

        return HaircutGuide(
            title = json.optString("title", "맞춤 헤어 커트"),
            summary = json.optString("summary", ""),
            targetLength = json.optString("target_length", cutLevelLabel),
            cutSteps = steps,
            stylistScript = json.optString("stylist_script", ""),
            stylingTips = tips
        )
    }

    suspend fun tryOnHairstyle(
        frontBitmap: Bitmap,
        sideBitmap: Bitmap?,
        styleBitmap: Bitmap,
        userNote: String = "",
        styleAnalysis: HairstyleAnalysis? = null,
    ): Bitmap {
        val promptText = buildHairReplacementPrompt(
            hasSidePhoto = sideBitmap != null,
            userNote = userNote,
            styleAnalysis = styleAnalysis
        )
        val promptContent = content {
            text(promptText)
            text("IMAGE 1 — USER FRONT PHOTO (edit this exact photo while keeping face, pose, clothing, and background identical):")
            image(frontBitmap)
            if (sideBitmap != null) {
                text("IMAGE 2 — USER SIDE/BACK REFERENCE (use only to understand head contour, volume, and hair density):")
                image(sideBitmap)
                text("IMAGE 3 — HAIRSTYLE REFERENCE (extract ONLY the hairstyle—ignore the person, face, clothing, and background):")
            } else {
                text("IMAGE 2 — HAIRSTYLE REFERENCE (extract ONLY the hairstyle—ignore the person, face, clothing, and background):")
            }
            image(styleBitmap)
        }

        val response = withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
            hairEditModel.generateContent(promptContent)
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("AI가 결과 이미지를 반환하지 않았습니다. 더 선명한 사진으로 다시 시도해 주세요.")
    }

    suspend fun generateCustomHaircut(
        frontBitmap: Bitmap,
        sideBitmap: Bitmap?,
        cutDescription: String,
        cutLevelLabel: String,
        cutLineFraction: Float
    ): Bitmap {
        val promptText = buildString {
            appendLine("TASK: Virtually CUT and TRIM the hair of the person in Image 1 according to the haircut description and target length below.")
            appendLine()
            appendLine("CRITICAL PRESERVATION RULES:")
            appendLine("- Output must show EXACTLY ONE PERSON (the exact person from Image 1).")
            appendLine("- Keep Image 1's face, facial expression, skin tone, glasses/accessories, neck, shoulders, clothing, pose, lighting, and background PIXEL-IDENTICAL.")
            appendLine("- Edit ONLY the hair on the head — DO NOT alter clothing or body proportions.")
            appendLine("- Maintain the person's natural hair color and texture unless the description explicitly asks to change it.")
            appendLine("- Do NOT draw any scissors, guidelines, text, or overlay lines in the output photo.")
            if (sideBitmap != null) {
                appendLine("- Use Image 2 (the user's side/back photo) only to understand their natural hair thickness, volume, and head silhouette.")
            }
            appendLine()
            appendLine("HAIRCUT INSTRUCTIONS:")
            appendLine("- Target cut level along Image 1 vertical frame: approximately ${(cutLineFraction * 100).toInt()}% from the top ($cutLevelLabel).")
            appendLine("- Detailed haircut request: $cutDescription")
            appendLine()
            appendLine("QUALITY:")
            appendLine("- Clean, realistic freshly cut salon ends with natural movement and authentic shadows on neck/shoulders.")
            appendLine("- Match ambient lighting seamlessly so the cut looks genuinely photographed at a high-end hair salon.")
        }

        val promptContent = content {
            text(promptText)
            text("IMAGE 1 — USER FRONT PHOTO (apply the haircut directly to this photo):")
            image(frontBitmap)
            if (sideBitmap != null) {
                text("IMAGE 2 — USER SIDE/BACK REFERENCE (reference only for density and volume):")
                image(sideBitmap)
            }
        }

        val response = withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
            hairEditModel.generateContent(promptContent)
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("커트 미리보기 이미지를 생성하지 못했습니다. 설명을 조금 더 명확하게 입력해 주세요.")
    }

    suspend fun streamConsultReply(
        history: List<ConsultationMessage>,
        userMessage: String,
        frontBitmap: Bitmap?,
        sideBitmap: Bitmap?,
        onDelta: (String) -> Unit
    ): String {
        val chatHistory: List<Content> = history.takeLast(12).map { msg ->
            content(if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val currentTurn = content("user") {
            if (frontBitmap != null) {
                text("[참고: 사용자의 현재 정면 헤어 사진]")
                image(frontBitmap)
            }
            if (sideBitmap != null) {
                text("[참고: 사용자의 측면·뒷면 헤어 사진]")
                image(sideBitmap)
            }
            text(userMessage)
        }

        return runWithFallback(primaryConsultModel, fallbackConsultModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(currentTurn).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    private fun buildHairReplacementPrompt(
        hasSidePhoto: Boolean,
        userNote: String,
        styleAnalysis: HairstyleAnalysis?
    ): String = buildString {
        appendLine("TASK: Replace the hairstyle of the person in Image 1 with the hairstyle from the reference style image.")
        appendLine()
        appendLine("CRITICAL RULES:")
        appendLine("- Output must show EXACTLY ONE PERSON (the person from Image 1).")
        appendLine("- DO NOT put two people in the photo or show a side-by-side comparison.")
        appendLine("- DO NOT copy the reference model's face, skin tone, pose, or clothing.")
        appendLine("- This is EXCLUSIVELY a hair-only replacement. Nothing below the neck may change.")
        if (hasSidePhoto) {
            appendLine("- Image 2 is the user's own side/back hair reference: use it to preserve natural head shape, density, and blending.")
        }
        appendLine()
        appendLine("KEEP EXACTLY UNCHANGED FROM IMAGE 1:")
        appendLine("- Face identity, shape, eyes, nose, lips, skin tone, and expression")
        appendLine("- Head angle, neck, shoulders, body pose, clothing, and accessories")
        appendLine("- Background, lighting, shadows, and framing")
        appendLine()
        appendLine("EXTRACT ONLY HAIRSTYLE FROM THE REFERENCE STYLE IMAGE:")
        appendLine("- Hair length, silhouette, layers, color, highlights, texture, volume, curls/waves, and bangs")
        appendLine()
        appendLine("QUALITY:")
        appendLine("- Natural seamless hairline and temple blending, realistic salon photography quality.")

        if (styleAnalysis != null) {
            appendLine()
            appendLine("REFERENCE STYLE NOTES:")
            appendLine("- Category: ${styleAnalysis.category}")
            if (styleAnalysis.description.isNotBlank()) {
                appendLine("- Details: ${styleAnalysis.description}")
            }
            if (styleAnalysis.suitableFor.isNotBlank()) {
                appendLine("- Vibe: ${styleAnalysis.suitableFor}")
            }
        }

        val cleanNote = userNote.trim()
        if (cleanNote.isNotEmpty()) {
            appendLine()
            appendLine("USER REQUEST:")
            appendLine("- $cleanNote")
        }

        appendLine()
        appendLine("FINAL CHECK: Exactly ONE face belonging to Image 1's person wearing the new hairstyle.")
    }

    /**
     * 상담 대화 전체 내용을 바탕으로 미용사 전달용 커트 매뉴얼(기장·섹션·단계·질감·드라이 2가지)을 생성합니다.
     */
    suspend fun generateDesignerCutManual(
        consultationSummary: String,
        frontBitmap: Bitmap?,
        sideBitmap: Bitmap?
    ): DesignerCutManual {
        val promptContent = content {
            if (frontBitmap != null) {
                text("사용자 정면 헤어 사진:")
                image(frontBitmap)
            }
            if (sideBitmap != null) {
                text("사용자 측면·뒷면 헤어 사진:")
                image(sideBitmap)
            }
            text(
                """
                당신은 15년 경력의 한국인 수석 헤어 디자이너입니다.
                아래 고객과의 헤어 상담 내용을 바탕으로, 미용사에게 그대로 보여줄 수 있는 전문 '커트 매뉴얼'과 '드라이 연출 2가지'를 JSON으로 작성하세요.

                [고객 상담 내용]
                $consultationSummary

                작성 원칙:
                - 모든 항목은 자연스럽고 정확한 한국어 미용실 용어로 작성하세요.
                - front_length / side_length / back_length에 앞·옆·뒤 기장을 구체적으로 적으세요.
                - sectioning_guide에 이어투이어·백 포인트 등 블로킹 방법을 적으세요.
                - cut_steps는 실제 시술 순서(5~6단계)로 각도와 질감 처리를 포함해 적으세요.
                - blow_dry_1은 데일리 내추럴 드라이, blow_dry_2는 외출용 볼륨/컬 연출로 서로 다른 느낌을 제안하세요.
                - stylist_script는 고객이 미용실에서 그대로 보여주고 말할 수 있는 친절하고 명확한 문장으로 적으세요.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryManualModel, fallbackManualModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("커트 매뉴얼 응답이 비어 있습니다.")
        }

        val json = JSONObject(jsonText)
        fun readList(key: String): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }

        return DesignerCutManual(
            styleTitle = json.optString("style_title", "맞춤 헤어스타일"),
            styleSummary = json.optString("style_summary", ""),
            frontLength = json.optString("front_length", "상담 기장 유지"),
            sideLength = json.optString("side_length", "자연스럽게 연결"),
            backLength = json.optString("back_length", "균형감 있는 네이프 라인"),
            sectioningGuide = json.optString("sectioning_guide", ""),
            cutSteps = readList("cut_steps"),
            layeringAndTexture = json.optString("layering_and_texture", ""),
            stylistScript = json.optString("stylist_script", ""),
            blowDry1Title = json.optString("blow_dry_1_title", "내추럴 데일리 드라이"),
            blowDry1Method = json.optString("blow_dry_1_method", ""),
            blowDry2Title = json.optString("blow_dry_2_title", "세련된 볼륨·컬 외출 드라이"),
            blowDry2Method = json.optString("blow_dry_2_method", ""),
            careTips = readList("care_tips")
        )
    }

    /**
     * 상담 결과 및 매뉴얼을 기반으로 4면 사진(앞·왼쪽·뒤·오른쪽) 또는 드라이 연출 사진(1·2)을 생성합니다.
     */
    suspend fun generateLookbookSlotImage(
        slot: LookbookSlotKind,
        styleSummary: String,
        manual: DesignerCutManual?,
        frontBitmap: Bitmap?,
        sideBitmap: Bitmap?,
        generatedFrontBitmap: Bitmap? = null
    ): Bitmap {
        val angleInstruction = when (slot) {
            LookbookSlotKind.FRONT ->
                "CAMERA ANGLE: Straight-on FRONT view (0°), head and shoulders portrait, natural soft salon lighting, neutral clean light-gray studio backdrop."
            LookbookSlotKind.LEFT ->
                "CAMERA ANGLE: Clear LEFT SIDE PROFILE view (90° left), showing ear area, sideburn/side-bang transition, jawline layers, and back contour of the EXACT same hairstyle."
            LookbookSlotKind.BACK ->
                "CAMERA ANGLE: Clean STRAIGHT-ON BACK view (180° rear), showing the entire back silhouette, nape neckline, layering graduation, and hair density of the EXACT same hairstyle."
            LookbookSlotKind.RIGHT ->
                "CAMERA ANGLE: Clear RIGHT SIDE PROFILE view (90° right), matching the left side balance, layering, and side silhouette of the EXACT same hairstyle."
            LookbookSlotKind.DRY_1 ->
                "STYLING LOOK 1 (BLOW-DRY): ${manual?.blowDry1Title ?: "Natural Daily Blow-Dry"}. ${manual?.blowDry1Method ?: "Soft effortless everyday blow-dry with natural root volume and smooth ends."}. Front/three-quarter portrait showcasing this finished blow-dry styling."
            LookbookSlotKind.DRY_2 ->
                "STYLING LOOK 2 (BLOW-DRY): ${manual?.blowDry2Title ?: "Polished Outing Blow-Dry"}. ${manual?.blowDry2Method ?: "Refined salon blow-dry with bouncy C-curl/S-curl wave movement and glossy shine."}. Front/three-quarter portrait showcasing this second distinct styling look."
        }

        val promptText = buildString {
            appendLine("TASK: Create ONE high-resolution photorealistic hair salon consultation preview photo.")
            appendLine(angleInstruction)
            appendLine()
            appendLine("HAIRSTYLE SPECIFICATION (keep color, length, cut structure, and texture strictly consistent):")
            if (manual != null) {
                appendLine("- Style: ${manual.styleTitle}")
                appendLine("- Summary: ${manual.styleSummary}")
                appendLine("- Front length: ${manual.frontLength}")
                appendLine("- Side length: ${manual.sideLength}")
                appendLine("- Back length: ${manual.backLength}")
                appendLine("- Layering & texture: ${manual.layeringAndTexture}")
            } else {
                appendLine("- $styleSummary")
            }
            appendLine()
            if (frontBitmap != null) {
                appendLine("IDENTITY PRESERVATION:")
                appendLine("- Match the person from the user's portrait (same face, skin tone, clothing style, and hair color base).")
                appendLine("- Show EXACTLY ONE person in clean salon studio lighting.")
            } else {
                appendLine("PRESENTATION:")
                appendLine("- Show ONE realistic adult model wearing this exact hairstyle in a bright, modern Korean hair salon studio.")
            }
            if (generatedFrontBitmap != null && slot != LookbookSlotKind.FRONT) {
                appendLine("- CRITICAL: Keep the hairstyle EXACTLY consistent with the already generated FRONT view reference image provided below.")
            }
            appendLine("- NO text, NO labels, NO arrows, NO split collage grids, NO watermarks.")
        }

        val promptContent = content {
            text(promptText)
            if (generatedFrontBitmap != null && slot != LookbookSlotKind.FRONT) {
                text("REFERENCE — GENERATED FRONT VIEW OF THIS EXACT HAIRSTYLE (maintain identical hair color, cut, and length):")
                image(generatedFrontBitmap)
            }
            if (frontBitmap != null) {
                text("USER FRONT PHOTO (preserve this person's appearance & identity):")
                image(frontBitmap)
            }
            if (sideBitmap != null) {
                text("USER SIDE/BACK PHOTO (reference for head silhouette and hair volume):")
                image(sideBitmap)
            }
        }

        val response = withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
            hairEditModel.generateContent(promptContent)
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("${slot.label} 이미지를 생성하지 못했습니다.")
    }
}

