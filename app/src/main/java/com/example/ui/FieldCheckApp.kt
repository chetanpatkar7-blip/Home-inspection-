package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DefectItem
import com.example.data.Inspection
import com.example.ui.screens.DefectEditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InspectionDetailScreen
import com.example.ui.screens.InspectionFormDialog
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReportPreviewScreen
import com.example.ui.screens.ReportsLibraryScreen
import com.example.ui.state.FieldCheckViewModel
import com.example.ui.state.UiState
import java.io.File

private enum class RootTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    INSPECTIONS(R.string.nav_inspections, Icons.Rounded.HomeWork, Icons.Outlined.HomeWork),
    REPORTS(R.string.nav_reports, Icons.Rounded.PictureAsPdf, Icons.Outlined.PictureAsPdf),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person),
}

private sealed interface AppRoute {
    data object Tabs : AppRoute
    data class InspectionDetail(val inspectionId: String) : AppRoute
    data class DefectEditor(val inspectionId: String, val defect: DefectItem?) : AppRoute
    data class PdfPreview(val file: File, val sourceInspectionId: String?) : AppRoute
}

@Composable
fun FieldCheckApp(viewModel: FieldCheckViewModel) {
    val inspectionsState by viewModel.inspectionsState.collectAsStateWithLifecycle()
    val defectsState by viewModel.defectsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val reports by viewModel.generatedReports.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isGeneratingPdf by viewModel.isGeneratingPdf.collectAsStateWithLifecycle()

    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(RootTab.INSPECTIONS) }
    var route by remember { mutableStateOf<AppRoute>(AppRoute.Tabs) }

    var showInspectionForm by remember { mutableStateOf(false) }
    var editingInspection by remember { mutableStateOf<Inspection?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val allInspections = (inspectionsState as? UiState.Success)?.data.orEmpty()
    val defaultCityState = (profileState as? UiState.Success)?.data?.defaultCityState.orEmpty()

    // Fullscreen child routes (with proper BackHandler inside each screen)
    when (val r = route) {
        is AppRoute.PdfPreview -> {
            val sourceInspection = allInspections.firstOrNull { it.id == r.sourceInspectionId }
            val currentDefects = (defectsState as? UiState.Success)?.data.orEmpty()
            ReportPreviewScreen(
                pdfFile = r.file,
                photoStorage = viewModel.photoStorage,
                onBack = {
                    route = if (r.sourceInspectionId != null && sourceInspection != null) {
                        AppRoute.InspectionDetail(r.sourceInspectionId)
                    } else {
                        AppRoute.Tabs
                    }
                },
                onRegenerate = if (sourceInspection != null) {
                    {
                        viewModel.generatePdfReport(sourceInspection, currentDefects) { refreshed ->
                            route = AppRoute.PdfPreview(refreshed, sourceInspection.id)
                        }
                    }
                } else null,
                onShowMessage = { msg ->
                    android.widget.Toast.makeText(
                        context,
                        msg,
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                },
            )
            return
        }
        is AppRoute.DefectEditor -> {
            val currentDefects = (defectsState as? UiState.Success)?.data.orEmpty()
            val nextCodeNum = (currentDefects.size) + 1
            DefectEditorScreen(
                existingDefect = r.defect,
                photoStorage = viewModel.photoStorage,
                isBusy = isBusy,
                onBack = { route = AppRoute.InspectionDetail(r.inspectionId) },
                onDelete = r.defect?.let { existing ->
                    {
                        viewModel.deleteDefect(r.inspectionId, existing) {
                            route = AppRoute.InspectionDetail(r.inspectionId)
                        }
                    }
                },
                onSave = { title, cat, loc, sev, desc, rec, cost, paths, captions, resolved ->
                    viewModel.saveDefect(
                        inspectionId = r.inspectionId,
                        existingDefect = r.defect,
                        title = title,
                        systemCategory = cat,
                        location = loc,
                        severity = sev,
                        description = desc,
                        recommendation = rec,
                        estimatedCostRange = cost,
                        photoPaths = paths,
                        photoCaptions = captions,
                        resolved = resolved,
                        nextCodeNumber = nextCodeNum,
                        onSaved = { route = AppRoute.InspectionDetail(r.inspectionId) },
                    )
                },
            )
            return
        }
        is AppRoute.InspectionDetail -> {
            val inspection = allInspections.firstOrNull { it.id == r.inspectionId }
            if (inspection != null) {
                InspectionDetailScreen(
                    inspection = inspection,
                    defectsState = defectsState,
                    photoStorage = viewModel.photoStorage,
                    isGeneratingPdf = isGeneratingPdf,
                    onBack = {
                        viewModel.selectInspection(null)
                        route = AppRoute.Tabs
                    },
                    onEditProperty = {
                        editingInspection = inspection
                        showInspectionForm = true
                    },
                    onToggleStatus = { viewModel.toggleInspectionStatus(inspection) },
                    onDeleteInspection = {
                        viewModel.deleteInspection(inspection.id) {
                            route = AppRoute.Tabs
                        }
                    },
                    onAddDefect = {
                        route = AppRoute.DefectEditor(inspection.id, null)
                    },
                    onEditDefect = { defect ->
                        route = AppRoute.DefectEditor(inspection.id, defect)
                    },
                    onToggleResolved = { defect ->
                        viewModel.toggleDefectResolved(inspection.id, defect)
                    },
                    onGeneratePdf = { defects ->
                        viewModel.generatePdfReport(inspection, defects) { file ->
                            route = AppRoute.PdfPreview(file, inspection.id)
                        }
                    },
                )
            } else {
                route = AppRoute.Tabs
            }
        }
        AppRoute.Tabs -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 680.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (currentTab == RootTab.INSPECTIONS) {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingInspection = null
                                    showInspectionForm = true
                                },
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                text = { Text(stringResource(R.string.home_new_inspection)) },
                                modifier = Modifier.testTag("fab_new_inspection"),
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                RootTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            if (tab == RootTab.REPORTS) viewModel.refreshReportsList()
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useRail) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                RootTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            if (tab == RootTab.REPORTS) viewModel.refreshReportsList()
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            val constrainedModifier = Modifier.widthIn(max = 760.dp)
                            when (currentTab) {
                                RootTab.INSPECTIONS -> HomeScreen(
                                    inspectionsState = inspectionsState,
                                    photoStorage = viewModel.photoStorage,
                                    onOpenInspection = { insp ->
                                        viewModel.selectInspection(insp.id)
                                        route = AppRoute.InspectionDetail(insp.id)
                                    },
                                    onCreateInspection = {
                                        editingInspection = null
                                        showInspectionForm = true
                                    },
                                    modifier = constrainedModifier,
                                )
                                RootTab.REPORTS -> ReportsLibraryScreen(
                                    reports = reports,
                                    photoStorage = viewModel.photoStorage,
                                    onOpenReport = { file ->
                                        viewModel.openExistingReport(file)
                                        route = AppRoute.PdfPreview(
                                            File(file.absolutePath),
                                            file.inspectionIdHint.takeIf { it.isNotBlank() },
                                        )
                                    },
                                    onDeleteReport = { viewModel.deleteGeneratedReport(it) },
                                    modifier = constrainedModifier,
                                )
                                RootTab.PROFILE -> ProfileScreen(
                                    profileState = profileState,
                                    isBusy = isBusy,
                                    onSaveProfile = { name, comp, lic, phone, email, city ->
                                        viewModel.saveProfile(name, comp, lic, phone, email, city)
                                    },
                                    modifier = constrainedModifier,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInspectionForm) {
        InspectionFormDialog(
            existingInspection = editingInspection,
            defaultCityState = defaultCityState,
            photoStorage = viewModel.photoStorage,
            isBusy = isBusy,
            onDismiss = {
                showInspectionForm = false
                editingInspection = null
            },
            onSave = { address, cityZip, client, email, type, year, sqft, weather, temp, summary, cover ->
                val existing = editingInspection
                if (existing == null) {
                    viewModel.createInspection(
                        propertyAddress = address,
                        cityStateZip = cityZip,
                        clientName = client,
                        clientEmail = email,
                        propertyType = type,
                        yearBuilt = year,
                        squareFeet = sqft,
                        weather = weather,
                        temperatureF = temp,
                        summaryNotes = summary,
                        coverPhotoPath = cover,
                        onCreated = { newId ->
                            showInspectionForm = false
                            route = AppRoute.InspectionDetail(newId)
                        },
                    )
                } else {
                    viewModel.updateInspection(
                        inspectionId = existing.id,
                        propertyAddress = address,
                        cityStateZip = cityZip,
                        clientName = client,
                        clientEmail = email,
                        propertyType = type,
                        yearBuilt = year,
                        squareFeet = sqft,
                        weather = weather,
                        temperatureF = temp,
                        summaryNotes = summary,
                        coverPhotoPath = cover,
                        onSaved = {
                            showInspectionForm = false
                            editingInspection = null
                        },
                    )
                }
            },
        )
    }
}
