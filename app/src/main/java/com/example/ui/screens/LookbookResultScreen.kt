package com.example.ui.screens

import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DesignerCutManual
import com.example.data.LookbookSlotKind
import com.example.data.SlotImageState
import com.example.ui.SalonViewModel
import java.util.Locale

/**
 * 상담 결과 전체 포트폴리오 화면:
 * 1) 4면 헤어뷰 (앞 · 왼쪽 · 뒤 · 오른쪽)
 * 2) 드라이 연출 2장 (데일리 · 외출용)
 * 3) 미용사 전달용 커트 매뉴얼 (큰글씨 보기 · 공유 · 음성 읽어주기)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookbookResultScreen(
    viewModel: SalonViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lookbook by viewModel.lookbookState.collectAsStateWithLifecycle()
    var zoomedSlot by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }
    var showLargeManual by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.KOREAN
                ttsReady = true
            }
        }
        engine
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = lookbook.manual?.styleTitle ?: "맞춤 헤어 포트폴리오",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Text(
                            text = "4면 + 드라이 2장 + 커트 매뉴얼 (${lookbook.readyCount}/6장 완료)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("lookbook_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    lookbook.manual?.let { manual ->
                        IconButton(
                            onClick = { viewModel.shareDesignerManualText(manual) },
                            modifier = Modifier.testTag("lookbook_share_manual_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "커트 매뉴얼 공유")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 섹션 1: 4면 헤어뷰 (앞 · 왼쪽 · 뒤 · 오른쪽)
                item {
                    SectionCard(
                        badge = "4면 뷰",
                        title = "앞 · 왼쪽 · 뒤 · 오른쪽 미리보기",
                        subtitle = "각 사진을 누르면 크게 확대하거나 갤러리에 저장할 수 있습니다."
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LookbookImageTile(
                                    kind = LookbookSlotKind.FRONT,
                                    state = lookbook.slots[LookbookSlotKind.FRONT] ?: SlotImageState.Idle,
                                    onTapZoom = { bmp -> zoomedSlot = LookbookSlotKind.FRONT.label to bmp },
                                    onRetry = { viewModel.retryLookbookSlot(LookbookSlotKind.FRONT) },
                                    onSave = viewModel::saveBitmapToGallery,
                                    modifier = Modifier.weight(1f)
                                )
                                LookbookImageTile(
                                    kind = LookbookSlotKind.LEFT,
                                    state = lookbook.slots[LookbookSlotKind.LEFT] ?: SlotImageState.Idle,
                                    onTapZoom = { bmp -> zoomedSlot = LookbookSlotKind.LEFT.label to bmp },
                                    onRetry = { viewModel.retryLookbookSlot(LookbookSlotKind.LEFT) },
                                    onSave = viewModel::saveBitmapToGallery,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LookbookImageTile(
                                    kind = LookbookSlotKind.BACK,
                                    state = lookbook.slots[LookbookSlotKind.BACK] ?: SlotImageState.Idle,
                                    onTapZoom = { bmp -> zoomedSlot = LookbookSlotKind.BACK.label to bmp },
                                    onRetry = { viewModel.retryLookbookSlot(LookbookSlotKind.BACK) },
                                    onSave = viewModel::saveBitmapToGallery,
                                    modifier = Modifier.weight(1f)
                                )
                                LookbookImageTile(
                                    kind = LookbookSlotKind.RIGHT,
                                    state = lookbook.slots[LookbookSlotKind.RIGHT] ?: SlotImageState.Idle,
                                    onTapZoom = { bmp -> zoomedSlot = LookbookSlotKind.RIGHT.label to bmp },
                                    onRetry = { viewModel.retryLookbookSlot(LookbookSlotKind.RIGHT) },
                                    onSave = viewModel::saveBitmapToGallery,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 섹션 2: 드라이 연출 2장
                item {
                    SectionCard(
                        badge = "드라이 2종",
                        title = "드라이 & 손질 연출 미리보기",
                        subtitle = "데일리와 외출용, 두 가지 다른 드라이 연출을 비교해 보세요."
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LookbookImageTile(
                                    kind = LookbookSlotKind.DRY_1,
                                    state = lookbook.slots[LookbookSlotKind.DRY_1] ?: SlotImageState.Idle,
                                    onTapZoom = { bmp ->
                                        zoomedSlot = (lookbook.manual?.blowDry1Title ?: "드라이 연출 1") to bmp
                                    },
                                    onRetry = { viewModel.retryLookbookSlot(LookbookSlotKind.DRY_1) },
                                    onSave = viewModel::saveBitmapToGallery
                                )
                                lookbook.manual?.let { m ->
                                    Text(m.blowDry1Title, style = MaterialTheme.typography.titleSmall)
                                    Text(m.blowDry1Method, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LookbookImageTile(
                                    kind = LookbookSlotKind.DRY_2,
                                    state = lookbook.slots[LookbookSlotKind.DRY_2] ?: SlotImageState.Idle,
                                    onTapZoom = { bmp ->
                                        zoomedSlot = (lookbook.manual?.blowDry2Title ?: "드라이 연출 2") to bmp
                                    },
                                    onRetry = { viewModel.retryLookbookSlot(LookbookSlotKind.DRY_2) },
                                    onSave = viewModel::saveBitmapToGallery
                                )
                                lookbook.manual?.let { m ->
                                    Text(m.blowDry2Title, style = MaterialTheme.typography.titleSmall)
                                    Text(m.blowDry2Method, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                // 섹션 3: 미용사 전달용 커트 매뉴얼
                item {
                    SectionCard(
                        badge = "커트 매뉴얼",
                        title = "미용사님께 보여드릴 시술 매뉴얼",
                        subtitle = "블로킹, 기장, 단계별 커트 각도·질감과 주문 멘트를 한눈에 보여줍니다."
                    ) {
                        when {
                            lookbook.manualLoading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(vertical = 12.dp)
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                                    Text("상담 내용을 바탕으로 커트 매뉴얼을 작성 중입니다…", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            lookbook.manualError != null -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(lookbook.manualError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                    FilledTonalButton(onClick = viewModel::retryDesignerManual) {
                                        Text("매뉴얼 다시 생성")
                                    }
                                }
                            }
                            lookbook.manual != null -> {
                                val manual = lookbook.manual!!
                                DesignerManualContent(
                                    manual = manual,
                                    isSpeaking = isSpeaking,
                                    onToggleSpeak = {
                                        if (isSpeaking) {
                                            tts.stop()
                                            isSpeaking = false
                                        } else if (ttsReady) {
                                            val script = "${manual.styleTitle}. ${manual.styleSummary}. " +
                                                "미용실 주문 멘트입니다. ${manual.stylistScript}. " +
                                                "커트 순서는 ${manual.cutSteps.joinToString(". ")}"
                                            tts.speak(script, TextToSpeech.QUEUE_FLUSH, null, "manual_tts")
                                            isSpeaking = true
                                        }
                                    },
                                    onShowLarge = { showLargeManual = true },
                                    onShare = { viewModel.shareDesignerManualText(manual) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 사진 크게 보기 다이얼로그
    zoomedSlot?.let { (title, bitmap) ->
        Dialog(
            onDismissRequest = { zoomedSlot = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0812))
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f)) {
                        Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                    IconButton(
                        onClick = { zoomedSlot = null },
                        modifier = Modifier.background(Color.White.copy(alpha = 0.2f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "닫기", tint = Color.White)
                    }
                }
                Button(
                    onClick = { viewModel.saveBitmapToGallery(bitmap) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 44.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("사진첩에 저장")
                }
            }
        }
    }

    // "미용사님께 보여주기" 전체화면 큰글씨 매뉴얼 다이얼로그
    if (showLargeManual && lookbook.manual != null) {
        val m = lookbook.manual!!
        Dialog(
            onDismissRequest = { showLargeManual = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("디자이너 시술 요청서", style = MaterialTheme.typography.headlineSmall)
                        IconButton(onClick = { showLargeManual = false }) {
                            Icon(Icons.Default.Close, contentDescription = "닫기")
                        }
                    }
                    HorizontalDivider()
                    LazyColumn(
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text(m.styleTitle, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(m.styleSummary, style = MaterialTheme.typography.bodyLarge)
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("원하는 스타일 요청 멘트", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text("\"${m.stylistScript}\"", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                        item {
                            Text("목표 기장", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("• 앞: ${m.frontLength}", style = MaterialTheme.typography.bodyLarge)
                            Text("• 옆: ${m.sideLength}", style = MaterialTheme.typography.bodyLarge)
                            Text("• 뒤: ${m.backLength}", style = MaterialTheme.typography.bodyLarge)
                        }
                        item {
                            Text("블로킹 & 섹션", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(m.sectioningGuide, style = MaterialTheme.typography.bodyLarge)
                        }
                        item {
                            Text("단계별 커트 매뉴얼", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(8.dp))
                            m.cutSteps.forEachIndexed { idx, step ->
                                Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
                            }
                        }
                        item {
                            Text("층 & 질감 처리", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(m.layeringAndTexture, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    badge: String,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun LookbookImageTile(
    kind: LookbookSlotKind,
    state: SlotImageState,
    onTapZoom: (Bitmap) -> Unit,
    onRetry: () -> Unit,
    onSave: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.8f)
                .clip(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                is SlotImageState.Idle -> {
                    Text(kind.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is SlotImageState.Loading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        Text(
                            "${kind.label}\n생성 중…",
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is SlotImageState.Ready -> {
                    Image(
                        bitmap = state.bitmap.asImageBitmap(),
                        contentDescription = kind.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onTapZoom(state.bitmap) }
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            kind.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    IconButton(
                        onClick = { onSave(state.bitmap) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "저장", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                is SlotImageState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            "${kind.label}\n생성 실패",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        TextButton(onClick = onRetry) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("재시도", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesignerManualContent(
    manual: DesignerCutManual,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onShowLarge: () -> Unit,
    onShare: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(manual.styleTitle, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Text(manual.styleSummary, style = MaterialTheme.typography.bodyMedium)

        // 기장 3분할 요약
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LengthPill("앞", manual.frontLength, Modifier.weight(1f))
            LengthPill("옆", manual.sideLength, Modifier.weight(1f))
            LengthPill("뒤", manual.backLength, Modifier.weight(1f))
        }

        // 미용실 주문 멘트 강조 박스
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("미용실 주문 멘트", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("\"${manual.stylistScript}\"", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (manual.sectioningGuide.isNotBlank()) {
            Text("블로킹 · 섹션", style = MaterialTheme.typography.titleSmall)
            Text(manual.sectioningGuide, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        HorizontalDivider()

        Text("단계별 커트 과정", style = MaterialTheme.typography.titleSmall)
        manual.cutSteps.forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
        }

        if (manual.layeringAndTexture.isNotBlank()) {
            Text("층 & 질감 처리", style = MaterialTheme.typography.titleSmall)
            Text(manual.layeringAndTexture, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (manual.careTips.isNotEmpty()) {
            HorizontalDivider()
            Text("유지 & 홈케어 팁", style = MaterialTheme.typography.titleSmall)
            manual.careTips.forEach { tip ->
                Text("• $tip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 하단 액션 버튼들: 미용사 보여주기(큰글씨) / 음성 듣기 / 공유
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onShowLarge,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("show_stylist_large_button")
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("미용사 보여주기", maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
            FilledTonalButton(
                onClick = onToggleSpeak,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isSpeaking) "중지" else "듣기", maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onShare,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.9f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun LengthPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
    }
}
