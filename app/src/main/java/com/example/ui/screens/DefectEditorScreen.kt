package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.DefectItem
import com.example.data.DefectSeverity
import com.example.data.PhotoStorageManager
import com.example.data.SystemCategory
import com.example.ui.components.PhotoAnnotatorDialog
import com.example.ui.components.icon
import com.example.ui.components.visuals
import kotlinx.coroutines.launch
import java.io.File

private data class QuickFindingTemplate(
    val title: String,
    val category: SystemCategory,
    val severity: DefectSeverity,
    val description: String,
    val recommendation: String,
    val costRange: String,
)

private val QUICK_TEMPLATES = listOf(
    QuickFindingTemplate(
        title = "Missing GFCI protection",
        category = SystemCategory.ELECTRICAL,
        severity = DefectSeverity.CRITICAL,
        description = "Outlet near water source lacks ground-fault circuit interrupter protection.",
        recommendation = "Install GFCI-protected receptacle or breaker by a licensed electrician.",
        costRange = "$150 – $350",
    ),
    QuickFindingTemplate(
        title = "Damaged roof flashing",
        category = SystemCategory.ROOFING,
        severity = DefectSeverity.MAJOR,
        description = "Lifted or corroded flashing observed at roof penetration/chimney junction.",
        recommendation = "Have a roofing contractor reseal or replace affected flashing to prevent water intrusion.",
        costRange = "$450 – $950",
    ),
    QuickFindingTemplate(
        title = "Minor active plumbing drip",
        category = SystemCategory.PLUMBING,
        severity = DefectSeverity.MAJOR,
        description = "Slow seepage visible beneath sink trap coupling during water test.",
        recommendation = "Tighten or replace compression washer and verify dry seal under pressure.",
        costRange = "$120 – $300",
    ),
    QuickFindingTemplate(
        title = "HVAC filter dirty / overdue",
        category = SystemCategory.HVAC,
        severity = DefectSeverity.MINOR,
        description = "Return air filter heavily loaded with dust restricting airflow.",
        recommendation = "Replace filter immediately and maintain a 90-day replacement schedule.",
        costRange = "$20 – $60",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefectEditorScreen(
    existingDefect: DefectItem?,
    photoStorage: PhotoStorageManager,
    isBusy: Boolean,
    onBack: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (
        title: String,
        category: SystemCategory,
        location: String,
        severity: DefectSeverity,
        description: String,
        recommendation: String,
        estimatedCostRange: String,
        photoPaths: List<String>,
        photoCaptions: List<String>,
        resolved: Boolean,
    ) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(existingDefect?.title.orEmpty()) }
    var category by remember { mutableStateOf(existingDefect?.parsedCategory ?: SystemCategory.ROOFING) }
    var location by remember { mutableStateOf(existingDefect?.location.orEmpty()) }
    var severity by remember { mutableStateOf(existingDefect?.parsedSeverity ?: DefectSeverity.MAJOR) }
    var description by remember { mutableStateOf(existingDefect?.description.orEmpty()) }
    var recommendation by remember { mutableStateOf(existingDefect?.recommendation.orEmpty()) }
    var costRange by remember { mutableStateOf(existingDefect?.estimatedCostRange.orEmpty()) }
    var resolved by remember { mutableStateOf(existingDefect?.resolved ?: false) }

    val photoPaths = remember {
        mutableStateListOf<String>().apply { addAll(existingDefect?.photoPaths.orEmpty()) }
    }
    val photoCaptions = remember {
        mutableStateListOf<String>().apply {
            val base = existingDefect?.photoCaptions.orEmpty()
            val pSize = existingDefect?.photoPaths?.size ?: 0
            for (i in 0 until pSize) {
                add(base.getOrElse(i) { "" })
            }
        }
    }

    var photoRefreshVersion by remember { mutableIntStateOf(0) }
    var annotatingFile by remember { mutableStateOf<String?>(null) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            scope.launch {
                photoStorage.finalizeCapturedFile(file).onSuccess { savedName ->
                    if (photoPaths.size < 10) {
                        photoPaths.add(savedName)
                        photoCaptions.add("")
                    }
                    statusError = null
                }.onFailure {
                    statusError = it.localizedMessage ?: "Failed to save captured photo."
                }
            }
        }
    }

    fun launchCamera() {
        if (photoPaths.size >= 10) {
            statusError = "Maximum of 10 photos per finding."
            return
        }
        val (file, uri) = photoStorage.createTempCameraUri()
        pendingCameraFile = file
        cameraLauncher.launch(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else statusError = context.getString(R.string.defect_camera_denied)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEach { uri ->
                    if (photoPaths.size < 10) {
                        photoStorage.importAndCompressUri(uri).onSuccess { savedName ->
                            photoPaths.add(savedName)
                            photoCaptions.add("")
                            statusError = null
                        }.onFailure {
                            statusError = it.localizedMessage ?: "Failed to import image."
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existingDefect == null) {
                            stringResource(R.string.defect_new_title)
                        } else {
                            "${existingDefect.code} • ${stringResource(R.string.defect_edit_title)}"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                actions = {
                    if (existingDefect != null && onDelete != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.defect_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                statusError = "Please enter a finding title."
                                return@Button
                            }
                            statusError = null
                            onSave(
                                title,
                                category,
                                location,
                                severity,
                                description,
                                recommendation,
                                costRange,
                                photoPaths.toList(),
                                photoCaptions.toList(),
                                resolved,
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("save_finding_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            statusError?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Quick templates when creating a new finding
            if (existingDefect == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "QUICK TEMPLATES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QUICK_TEMPLATES.forEach { tpl ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    title = tpl.title
                                    category = tpl.category
                                    severity = tpl.severity
                                    description = tpl.description
                                    recommendation = tpl.recommendation
                                    costRange = tpl.costRange
                                },
                                label = { Text(tpl.title) },
                            )
                        }
                    }
                }
            }

            // Photo Evidence Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PHOTO EVIDENCE (${photoPaths.size}/10)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Tap pencil to mark defect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchCamera()
                            else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("defect_camera_button"),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.defect_take_photo))
                    }
                    OutlinedButton(
                        onClick = {
                            if (photoPaths.size >= 10) {
                                statusError = "Maximum of 10 photos per finding."
                            } else {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("defect_gallery_button"),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.defect_pick_photo))
                    }
                }

                if (photoPaths.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        itemsIndexed(photoPaths) { idx, path ->
                            val file = remember(path, photoRefreshVersion) { photoStorage.resolvePhotoFile(path) }
                            val caption = photoCaptions.getOrElse(idx) { "" }
                            Column(
                                modifier = Modifier.width(176.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(132.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                                ) {
                                    if (file != null) {
                                        val request = remember(file, photoRefreshVersion) {
                                            ImageRequest.Builder(context)
                                                .data(file)
                                                .setParameter("v", photoRefreshVersion, memoryCacheKey = null)
                                                .crossfade(true)
                                                .build()
                                        }
                                        AsyncImage(
                                            model = request,
                                            contentDescription = "Inspection photo ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    // Top-right remove button
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .minimumInteractiveComponentSize()
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.68f))
                                            .clickable {
                                                photoStorage.deletePhoto(path)
                                                photoPaths.removeAt(idx)
                                                if (idx < photoCaptions.size) photoCaptions.removeAt(idx)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove photo",
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    // Bottom-left annotate button
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                            .minimumInteractiveComponentSize()
                                            .clickable { annotatingFile = path },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Draw,
                                                contentDescription = stringResource(R.string.defect_annotate),
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "Mark",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = caption,
                                    onValueChange = { updated ->
                                        while (photoCaptions.size <= idx) photoCaptions.add("")
                                        photoCaptions[idx] = updated
                                    },
                                    placeholder = { Text("Photo caption…", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            // Title & Location
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Finding Title *") },
                placeholder = { Text("e.g., Missing kickout flashing at stucco wall") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finding_title_input"),
            )

            // Severity Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SEVERITY CLASSIFICATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DefectSeverity.entries.forEach { sev ->
                        val v = sev.visuals()
                        val selected = severity == sev
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) v.containerColor else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) v.color else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { severity = sev }
                                .testTag("severity_option_${sev.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = v.icon,
                                    contentDescription = null,
                                    tint = v.color,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = sev.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) v.color else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // System Category Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "BUILDING SYSTEM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SystemCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            leadingIcon = {
                                Icon(cat.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location / Room") },
                    placeholder = { Text("Attic, Master Bath…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = costRange,
                    onValueChange = { costRange = it },
                    label = { Text("Est. Cost Range") },
                    placeholder = { Text("$300 – $700") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.9f),
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Observation Notes") },
                placeholder = { Text("Describe the exact condition observed…") },
                minLines = 3,
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finding_description_input"),
            )

            OutlinedTextField(
                value = recommendation,
                onValueChange = { recommendation = it },
                label = { Text("Recommended Action") },
                placeholder = { Text("e.g., Evaluate & repair by licensed electrician…") },
                minLines = 2,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            // Resolved toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mark as resolved", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Indicates repair was verified during re-inspection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = resolved, onCheckedChange = { resolved = it })
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    annotatingFile?.let { fileName ->
        PhotoAnnotatorDialog(
            fileName = fileName,
            photoStorage = photoStorage,
            onDismiss = { annotatingFile = null },
            onSaved = {
                annotatingFile = null
                photoRefreshVersion++
            },
        )
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Remove this finding?") },
            text = { Text("The finding and its attached photos will be deleted from this report.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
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
