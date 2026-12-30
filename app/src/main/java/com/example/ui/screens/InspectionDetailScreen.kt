package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DefectItem
import com.example.data.DefectSeverity
import com.example.data.DefectSummaryCounts
import com.example.data.Inspection
import com.example.data.InspectionStatus
import com.example.data.PhotoStorageManager
import com.example.data.SystemCategory
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SeverityBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.icon
import com.example.ui.components.visuals
import com.example.ui.state.UiState
import com.example.ui.theme.HazardCrimson
import com.example.ui.theme.MajorOrange
import com.example.ui.theme.MinorAmber
import com.example.ui.theme.PassTeal
import com.example.ui.theme.SlateNavy900

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectionDetailScreen(
    inspection: Inspection,
    defectsState: UiState<List<DefectItem>>,
    photoStorage: PhotoStorageManager,
    isGeneratingPdf: Boolean,
    onBack: () -> Unit,
    onEditProperty: () -> Unit,
    onToggleStatus: () -> Unit,
    onDeleteInspection: () -> Unit,
    onAddDefect: () -> Unit,
    onEditDefect: (DefectItem) -> Unit,
    onToggleResolved: (DefectItem) -> Unit,
    onGeneratePdf: (List<DefectItem>) -> Unit,
) {
    BackHandler(onBack = onBack)

    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<SystemCategory?>(null) }

    val defects = (defectsState as? UiState.Success)?.data.orEmpty()
    val counts = remember(defects) { DefectSummaryCounts.fromDefects(defects) }
    val filteredDefects by remember(defects, selectedCategory) {
        derivedStateOf {
            if (selectedCategory == null) defects
            else defects.filter { it.parsedCategory == selectedCategory }
        }
    }

    val coverFile = remember(inspection.coverPhotoPath) {
        photoStorage.resolvePhotoFile(inspection.coverPhotoPath)
    }
    val previewPainter = if (LocalInspectionMode.current && coverFile == null) {
        painterResource(R.drawable.img_property_cover)
    } else {
        null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = inspection.reportNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = inspection.propertyAddress,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onEditProperty) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.detail_edit_property))
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More actions")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (inspection.parsedStatus == InspectionStatus.COMPLETED)
                                            stringResource(R.string.detail_reopen)
                                        else stringResource(R.string.detail_mark_complete)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (inspection.parsedStatus == InspectionStatus.COMPLETED)
                                            Icons.Rounded.Refresh
                                        else Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onToggleStatus()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_delete_inspection), color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showDeleteConfirm = true
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onGeneratePdf(defects) },
                        enabled = !isGeneratingPdf,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("generate_pdf_button"),
                    ) {
                        if (isGeneratingPdf) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Building…")
                        } else {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.detail_generate_pdf))
                        }
                    }
                    Button(
                        onClick = onAddDefect,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_finding_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.detail_add_defect))
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Cover Banner
            item(key = "cover") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
                ) {
                    AsyncImage(
                        model = coverFile ?: R.drawable.img_property_cover,
                        contentDescription = stringResource(R.string.detail_cover_photo_desc),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, SlateNavy900.copy(alpha = 0.85f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        StatusPill(status = inspection.parsedStatus)
                        Text(
                            text = inspection.propertyAddress,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        val meta = buildString {
                            if (inspection.cityStateZip.isNotBlank()) append(inspection.cityStateZip)
                            if (inspection.cityStateZip.isNotBlank()) append(" • ")
                            append("Client: ${inspection.clientName}")
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.86f),
                        )
                    }
                }
            }

            // Live Severity Tally Strip
            item(key = "severity_matrix") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniCountTile("Hazard", counts.critical, HazardCrimson, Modifier.weight(1f))
                    MiniCountTile("Major", counts.major, MajorOrange, Modifier.weight(1f))
                    MiniCountTile("Minor", counts.minor, MinorAmber, Modifier.weight(1f))
                    MiniCountTile("Pass", counts.satisfactory, PassTeal, Modifier.weight(1f))
                }
            }

            // Property specs pill bar
            item(key = "specs") {
                val specs = buildList {
                    add(inspection.parsedPropertyType.label)
                    inspection.yearBuilt?.let { add("Built $it") }
                    inspection.squareFeet?.let { add("$it sq ft") }
                    if (inspection.weather.isNotBlank()) {
                        add(inspection.temperatureF?.let { t -> "${inspection.weather}, ${t}°F" } ?: inspection.weather)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    specs.forEach { chipText ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Text(
                                text = chipText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            // Category filter chips
            if (defects.isNotEmpty()) {
                item(key = "category_chips") {
                    val activeCategories = defects.map { it.parsedCategory }.distinct()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${defects.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                        activeCategories.forEach { cat ->
                            val cCount = defects.count { it.parsedCategory == cat }
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                leadingIcon = {
                                    Icon(cat.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("${cat.label} ($cCount)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }
            }

            // Findings List
            when (defectsState) {
                UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "err") {
                        Text(defectsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    if (defects.isEmpty()) {
                        item(key = "no_defects") {
                            EmptyStatePanel(
                                title = stringResource(R.string.detail_no_defects_title),
                                body = stringResource(R.string.detail_no_defects_body),
                                icon = Icons.Rounded.PhotoCamera,
                                actionLabel = stringResource(R.string.detail_add_defect),
                                onAction = onAddDefect,
                            )
                        }
                    } else {
                        items(filteredDefects, key = { it.id }) { defect ->
                            DefectFindingCard(
                                defect = defect,
                                photoStorage = photoStorage,
                                onClick = { onEditDefect(defect) },
                                onToggleResolved = { onToggleResolved(defect) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this inspection?") },
            text = { Text("All findings and attached photos for ${inspection.propertyAddress} will be removed from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteInspection()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun MiniCountTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (count > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DefectFindingCard(
    defect: DefectItem,
    photoStorage: PhotoStorageManager,
    onClick: () -> Unit,
    onToggleResolved: () -> Unit,
) {
    val visuals = defect.parsedSeverity.visuals()
    val accentColor = if (defect.resolved) PassTeal else visuals.color

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("defect_card_${defect.code}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // Left color-coded severity stripe
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = defect.code,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = defect.parsedCategory.icon(),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = defect.parsedCategory.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SeverityBadge(severity = defect.parsedSeverity, resolved = defect.resolved)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = defect.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                textDecoration = if (defect.resolved) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (defect.location.isNotBlank()) {
                            Text(
                                text = defect.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    IconButton(onClick = onToggleResolved) {
                        Icon(
                            imageVector = if (defect.resolved) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (defect.resolved) "Mark unresolved" else "Mark resolved",
                            tint = if (defect.resolved) PassTeal else MaterialTheme.colorScheme.outline,
                        )
                    }
                }

                if (defect.description.isNotBlank()) {
                    Text(
                        text = defect.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (defect.photoPaths.isNotEmpty() || defect.estimatedCostRange.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            defect.photoPaths.take(4).forEach { path ->
                                val file = remember(path) { photoStorage.resolvePhotoFile(path) }
                                if (file != null) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = "Defect photo thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                }
                            }
                            if (defect.photoPaths.size > 4) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "+${defect.photoPaths.size - 4}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        if (defect.estimatedCostRange.isNotBlank()) {
                            Text(
                                text = defect.estimatedCostRange,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
