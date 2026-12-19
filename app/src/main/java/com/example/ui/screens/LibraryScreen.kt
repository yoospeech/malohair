package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.EDITABLE_CATEGORIES
import com.example.data.HairstyleEntity
import com.example.data.SALON_CATEGORIES
import com.example.ui.AnalysisUiState
import com.example.ui.SalonViewModel
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.HairstyleImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: SalonViewModel,
    onSelectAndOpenStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hairstyles by viewModel.hairstyles.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedStyle by viewModel.selectedStyle.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val autoDescribeState by viewModel.autoDescribeState.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var showAddSheet by remember { mutableStateOf(false) }
    var styleToDelete by remember { mutableStateOf<HairstyleEntity?>(null) }

    val filtered = remember(hairstyles, selectedCategory, query) {
        hairstyles.filter { item ->
            val catMatch = selectedCategory == "전체" || item.category.equals(selectedCategory, ignoreCase = true)
            val queryMatch = query.isBlank() ||
                item.name.contains(query, ignoreCase = true) ||
                item.description.contains(query, ignoreCase = true) ||
                item.category.contains(query, ignoreCase = true)
            catMatch && queryMatch
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.resetAutoDescribe()
                    showAddSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_custom_style_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add_style))
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.styles_title), style = MaterialTheme.typography.headlineLarge)
                Text(
                    stringResource(R.string.styles_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search_styles_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "검색 지우기")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("styles_search_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                CategoryFilterRow(
                    categories = SALON_CATEGORIES,
                    selectedCategory = selectedCategory,
                    onSelect = viewModel::selectCategory
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                            Text(stringResource(R.string.empty_styles_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.empty_styles_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 158.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { style ->
                            LibraryHairstyleCard(
                                style = style,
                                isSelected = selectedStyle?.id == style.id,
                                onSelect = {
                                    viewModel.selectStyle(style)
                                    onSelectAndOpenStudio()
                                },
                                onAnalyze = { viewModel.analyzeHairstyle(style) },
                                onDelete = if (style.isCustom) ({ styleToDelete = style }) else null
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showAddSheet = false }, sheetState = sheetState) {
            AddCustomStyleSheetContent(
                autoDescribeState = autoDescribeState,
                onAutoDescribe = viewModel::autoDescribeCustomStyle,
                onSave = { name, category, desc, uri ->
                    viewModel.addCustomHairstyle(name, category, desc, uri) {
                        showAddSheet = false
                        onSelectAndOpenStudio()
                    }
                },
                onCancel = { showAddSheet = false }
            )
        }
    }

    styleToDelete?.let { style ->
        AlertDialog(
            onDismissRequest = { styleToDelete = null },
            title = { Text(stringResource(R.string.dialog_delete_style_title)) },
            text = { Text(stringResource(R.string.dialog_delete_style_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteCustomHairstyle(style); styleToDelete = null }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { styleToDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (analysisState !is AnalysisUiState.Idle) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAnalysis,
            title = {
                Text(
                    when (val state = analysisState) {
                        is AnalysisUiState.Success -> state.styleName
                        else -> stringResource(R.string.action_analyze_style)
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                when (val state = analysisState) {
                    is AnalysisUiState.Loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("AI로 기장·질감·컬러를 분석하는 중…")
                    }
                    is AnalysisUiState.Success -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                Text(state.analysis.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(state.analysis.styleLevel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                        Text(state.analysis.description, style = MaterialTheme.typography.bodyMedium)
                        if (state.analysis.suitableFor.isNotBlank()) {
                            Text("어울리는 얼굴형/분위기: ${state.analysis.suitableFor}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    is AnalysisUiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                    else -> Unit
                }
            },
            confirmButton = { TextButton(onClick = viewModel::dismissAnalysis) { Text(stringResource(R.string.action_close)) } }
        )
    }
}

@Composable
private fun LibraryHairstyleCard(
    style: HairstyleEntity,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onAnalyze: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("library_style_${style.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (isSelected) 4.dp else 1.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.84f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            ) {
                HairstyleImage(style.drawableName, style.customImagePath, style.name, Modifier.fillMaxSize())
                if (style.isCustom) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    ) {
                        Text(stringResource(R.string.badge_custom), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "선택됨", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 6.dp)) {
                Text(style.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(style.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("적용하기", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row {
                        IconButton(onClick = onAnalyze) {
                            Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.action_analyze_style), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                        if (onDelete != null) {
                            IconButton(onClick = onDelete) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomStyleSheetContent(
    autoDescribeState: AnalysisUiState,
    onAutoDescribe: (Uri, (com.example.data.HairstyleAnalysis) -> Unit) -> Unit,
    onSave: (String, String, String, Uri) -> Unit,
    onCancel: () -> Unit
) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("중간머리") }
    var description by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selectedUri = uri
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.add_style_title), style = MaterialTheme.typography.headlineSmall)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center
        ) {
            if (selectedUri != null) {
                AsyncImage(model = selectedUri, contentDescription = "선택된 참고 사진", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(stringResource(R.string.action_pick_reference), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (selectedUri != null) {
            FilledTonalButton(
                onClick = {
                    val uri = selectedUri ?: return@FilledTonalButton
                    onAutoDescribe(uri) { result ->
                        if (name.isBlank()) name = result.suggestedName
                        if (EDITABLE_CATEGORIES.contains(result.category)) category = result.category
                        description = result.description
                    }
                },
                enabled = autoDescribeState !is AnalysisUiState.Loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (autoDescribeState is AnalysisUiState.Loading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI가 분석 중…")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_auto_describe))
                }
            }
            if (autoDescribeState is AnalysisUiState.Error) {
                Text(autoDescribeState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.label_style_name)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        CategoryFilterRow(categories = EDITABLE_CATEGORIES, selectedCategory = category, onSelect = { category = it })

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(stringResource(R.string.label_style_description)) },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_cancel)) }
            Button(
                onClick = { val uri = selectedUri ?: return@Button; onSave(name.trim(), category, description.trim(), uri) },
                enabled = selectedUri != null && name.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.action_add)) }
        }
    }
}
