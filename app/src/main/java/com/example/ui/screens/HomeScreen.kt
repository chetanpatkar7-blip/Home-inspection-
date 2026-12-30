package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Inspection
import com.example.data.InspectionStatus
import com.example.data.PhotoStorageManager
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatShortDate
import com.example.ui.state.UiState
import com.example.ui.theme.HazardCrimson
import com.example.ui.theme.MajorOrange
import com.example.ui.theme.MinorAmber
import com.example.ui.theme.PassTeal
import java.util.Date

private enum class HomeFilter(val label: String) {
    ALL("All"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
}

@Composable
fun HomeScreen(
    inspectionsState: UiState<List<Inspection>>,
    photoStorage: PhotoStorageManager,
    onOpenInspection: (Inspection) -> Unit,
    onCreateInspection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(HomeFilter.ALL) }

    when (inspectionsState) {
        UiState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            EmptyStatePanel(
                title = "Could not load inspections",
                body = inspectionsState.message,
                modifier = modifier,
            )
        }
        is UiState.Success -> {
            val allInspections = inspectionsState.data
            val filtered by remember(allInspections, searchQuery, selectedFilter) {
                derivedStateOf {
                    allInspections.filter { item ->
                        val matchesStatus = when (selectedFilter) {
                            HomeFilter.ALL -> true
                            HomeFilter.IN_PROGRESS -> item.parsedStatus == InspectionStatus.IN_PROGRESS
                            HomeFilter.COMPLETED -> item.parsedStatus == InspectionStatus.COMPLETED
                        }
                        val q = searchQuery.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            item.propertyAddress.lowercase().contains(q) ||
                            item.clientName.lowercase().contains(q) ||
                            item.reportNumber.lowercase().contains(q) ||
                            item.cityStateZip.lowercase().contains(q)
                        matchesStatus && matchesQuery
                    }
                }
            }

            val activeCount = allInspections.count { it.parsedStatus == InspectionStatus.IN_PROGRESS }
            val completedCount = allInspections.count { it.parsedStatus == InspectionStatus.COMPLETED }
            val totalDefects = allInspections.sumOf { it.criticalCount + it.majorCount + it.minorCount }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.home_title),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storage,
                                    contentDescription = null,
                                    tint = PassTeal,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.home_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val logoPainter = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.ic_fieldcheck_logo)
                        } else {
                            null
                        }
                        AsyncImage(
                            model = R.drawable.ic_fieldcheck_logo,
                            contentDescription = stringResource(R.string.app_name),
                            placeholder = logoPainter,
                            error = logoPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    }
                }

                // KPI Summary Strip
                item(key = "metrics") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricCard(
                            label = stringResource(R.string.home_stat_active),
                            value = activeCount.toString(),
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = stringResource(R.string.home_stat_defects),
                            value = totalDefects.toString(),
                            accent = HazardCrimson,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = stringResource(R.string.home_stat_completed),
                            value = completedCount.toString(),
                            accent = PassTeal,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Search & Filters (only when inspections exist or query active)
                if (allInspections.isNotEmpty() || searchQuery.isNotBlank()) {
                    item(key = "search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.home_search_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input"),
                        )
                    }

                    item(key = "filters") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HomeFilter.entries.forEach { filter ->
                                val selected = selectedFilter == filter
                                val count = when (filter) {
                                    HomeFilter.ALL -> allInspections.size
                                    HomeFilter.IN_PROGRESS -> activeCount
                                    HomeFilter.COMPLETED -> completedCount
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedFilter = filter },
                                    label = { Text("${filter.label} ($count)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                // Inspection cards or empty state
                if (allInspections.isEmpty()) {
                    item(key = "empty_initial") {
                        EmptyStatePanel(
                            title = stringResource(R.string.home_empty_title),
                            body = stringResource(R.string.home_empty_body),
                            illustrationRes = R.drawable.img_empty_inspections,
                            illustrationDesc = stringResource(R.string.home_empty_illustration_desc),
                            actionLabel = stringResource(R.string.home_new_inspection),
                            onAction = onCreateInspection,
                        )
                    }
                } else if (filtered.isEmpty()) {
                    item(key = "empty_filtered") {
                        EmptyStatePanel(
                            title = "No matching inspections",
                            body = "Try adjusting your search or status filter.",
                            icon = Icons.Rounded.Search,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { inspection ->
                        InspectionCard(
                            inspection = inspection,
                            photoStorage = photoStorage,
                            onClick = { onOpenInspection(inspection) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectionCard(
    inspection: Inspection,
    photoStorage: PhotoStorageManager,
    onClick: () -> Unit,
) {
    val coverFile = remember(inspection.coverPhotoPath) {
        photoStorage.resolvePhotoFile(inspection.coverPhotoPath)
    }
    val previewPainter = if (LocalInspectionMode.current && coverFile == null) {
        painterResource(R.drawable.img_property_cover)
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("inspection_card_${inspection.reportNumber}"),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Property thumbnail
                AsyncImage(
                    model = coverFile ?: R.drawable.img_property_cover,
                    contentDescription = inspection.propertyAddress,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = inspection.reportNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        StatusPill(status = inspection.parsedStatus)
                    }

                    Text(
                        text = inspection.propertyAddress,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (inspection.cityStateZip.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = inspection.cityStateZip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${inspection.clientName} • ${formatShortDate(Date(inspection.displayDateMillis))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open inspection",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            // Bottom severity tally bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SeverityDotCount(color = HazardCrimson, count = inspection.criticalCount, label = "Hazard")
                    SeverityDotCount(color = MajorOrange, count = inspection.majorCount, label = "Major")
                    SeverityDotCount(color = MinorAmber, count = inspection.minorCount, label = "Minor")
                    SeverityDotCount(color = PassTeal, count = inspection.satisfactoryCount, label = "Pass")
                }
                Text(
                    text = "${inspection.defectCount} logged",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SeverityDotCount(
    color: androidx.compose.ui.graphics.Color,
    count: Int,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (count > 0) color else color.copy(alpha = 0.28f)),
        )
        Text(
            text = "$count $label",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (count > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}
