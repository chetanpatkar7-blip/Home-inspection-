package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DefectItem
import com.example.data.DefectSeverity
import com.example.data.GeneratedReportFile
import com.example.data.Inspection
import com.example.data.InspectionRepository
import com.example.data.InspectionStatus
import com.example.data.InspectorProfile
import com.example.data.PhotoStorageManager
import com.example.data.PropertyType
import com.example.data.SystemCategory
import com.example.pdf.PdfReportGenerator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class FieldCheckViewModel(
    private val repository: InspectionRepository,
    val photoStorage: PhotoStorageManager,
    private val pdfGenerator: PdfReportGenerator,
) : ViewModel() {

    private val _selectedInspectionId = MutableStateFlow<String?>(null)
    val selectedInspectionId: StateFlow<String?> = _selectedInspectionId.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _generatedReports = MutableStateFlow<List<GeneratedReportFile>>(emptyList())
    val generatedReports: StateFlow<List<GeneratedReportFile>> = _generatedReports.asStateFlow()

    private val _activePdfFile = MutableStateFlow<File?>(null)
    val activePdfFile: StateFlow<File?> = _activePdfFile.asStateFlow()

    private val _isGeneratingPdf = MutableStateFlow(false)
    val isGeneratingPdf: StateFlow<Boolean> = _isGeneratingPdf.asStateFlow()

    val profileState: StateFlow<UiState<InspectorProfile?>> = repository.observeProfile()
        .map<InspectorProfile?, UiState<InspectorProfile?>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "Unable to load inspector profile.")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val inspectionsState: StateFlow<UiState<List<Inspection>>> = repository.observeInspections()
        .map<List<Inspection>, UiState<List<Inspection>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.localizedMessage ?: "Unable to load inspections.")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val defectsState: StateFlow<UiState<List<DefectItem>>> = _selectedInspectionId
        .flatMapLatest { inspId ->
            if (inspId.isNullOrBlank()) {
                flowOf<UiState<List<DefectItem>>>(UiState.Success(emptyList()))
            } else {
                repository.observeDefects(inspId)
                    .map<List<DefectItem>, UiState<List<DefectItem>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Unable to load findings.")) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    init {
        refreshReportsList()
    }

    fun selectInspection(inspectionId: String?) {
        _selectedInspectionId.value = inspectionId
    }

    fun refreshReportsList() {
        _generatedReports.value = photoStorage.listGeneratedReports()
    }

    fun openExistingReport(file: GeneratedReportFile) {
        _activePdfFile.value = File(file.absolutePath)
    }

    fun deleteGeneratedReport(file: GeneratedReportFile) {
        if (photoStorage.deleteReport(file.fileName)) {
            refreshReportsList()
            _events.tryEmit("Deleted ${file.fileName}")
        }
    }

    fun saveProfile(
        displayName: String,
        companyName: String,
        licenseNumber: String,
        phone: String,
        email: String,
        defaultCityState: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveProfile(
                displayName = displayName,
                companyName = companyName,
                licenseNumber = licenseNumber,
                phone = phone,
                email = email,
                defaultCityState = defaultCityState,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Inspector profile saved locally") },
                onFailure = { _events.tryEmit(it.localizedMessage ?: "Could not save profile") },
            )
        }
    }

    fun createInspection(
        propertyAddress: String,
        cityStateZip: String,
        clientName: String,
        clientEmail: String,
        propertyType: PropertyType,
        yearBuilt: Long?,
        squareFeet: Long?,
        weather: String,
        temperatureF: Long?,
        summaryNotes: String,
        coverPhotoPath: String,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createInspection(
                propertyAddress = propertyAddress,
                cityStateZip = cityStateZip,
                clientName = clientName,
                clientEmail = clientEmail,
                propertyType = propertyType,
                yearBuilt = yearBuilt,
                squareFeet = squareFeet,
                weather = weather,
                temperatureF = temperatureF,
                summaryNotes = summaryNotes,
                coverPhotoPath = coverPhotoPath,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { id ->
                    _selectedInspectionId.value = id
                    _events.tryEmit("Inspection saved on device")
                    onCreated(id)
                },
                onFailure = {
                    _events.tryEmit(it.localizedMessage ?: "Could not create inspection")
                },
            )
        }
    }

    fun updateInspection(
        inspectionId: String,
        propertyAddress: String,
        cityStateZip: String,
        clientName: String,
        clientEmail: String,
        propertyType: PropertyType,
        yearBuilt: Long?,
        squareFeet: Long?,
        weather: String,
        temperatureF: Long?,
        summaryNotes: String,
        coverPhotoPath: String,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateInspection(
                inspectionId = inspectionId,
                propertyAddress = propertyAddress,
                cityStateZip = cityStateZip,
                clientName = clientName,
                clientEmail = clientEmail,
                propertyType = propertyType,
                yearBuilt = yearBuilt,
                squareFeet = squareFeet,
                weather = weather,
                temperatureF = temperatureF,
                summaryNotes = summaryNotes,
                coverPhotoPath = coverPhotoPath,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Property details updated")
                    onSaved()
                },
                onFailure = {
                    _events.tryEmit(it.localizedMessage ?: "Could not update inspection")
                },
            )
        }
    }

    fun toggleInspectionStatus(inspection: Inspection) {
        val nextStatus = if (inspection.parsedStatus == InspectionStatus.COMPLETED) {
            InspectionStatus.IN_PROGRESS
        } else {
            InspectionStatus.COMPLETED
        }
        viewModelScope.launch {
            val result = repository.updateInspectionStatus(inspection.id, nextStatus)
            result.fold(
                onSuccess = {
                    _events.tryEmit(
                        if (nextStatus == InspectionStatus.COMPLETED) "Marked inspection completed"
                        else "Inspection reopened"
                    )
                },
                onFailure = { _events.tryEmit(it.localizedMessage ?: "Status update failed") },
            )
        }
    }

    fun deleteInspection(inspectionId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteInspection(inspectionId)
            _isBusy.value = false
            result.fold(
                onSuccess = { photoPaths ->
                    photoPaths.forEach { photoStorage.deletePhoto(it) }
                    if (_selectedInspectionId.value == inspectionId) {
                        _selectedInspectionId.value = null
                    }
                    _events.tryEmit("Inspection deleted")
                    onDeleted()
                },
                onFailure = {
                    _events.tryEmit(it.localizedMessage ?: "Failed to delete inspection")
                },
            )
        }
    }

    fun saveDefect(
        inspectionId: String,
        existingDefect: DefectItem?,
        title: String,
        systemCategory: SystemCategory,
        location: String,
        severity: DefectSeverity,
        description: String,
        recommendation: String,
        estimatedCostRange: String,
        photoPaths: List<String>,
        photoCaptions: List<String>,
        resolved: Boolean,
        nextCodeNumber: Int,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveDefect(
                inspectionId = inspectionId,
                existingDefect = existingDefect,
                title = title,
                systemCategory = systemCategory,
                location = location,
                severity = severity,
                description = description,
                recommendation = recommendation,
                estimatedCostRange = estimatedCostRange,
                photoPaths = photoPaths,
                photoCaptions = photoCaptions,
                resolved = resolved,
                nextCodeNumber = nextCodeNumber,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(if (existingDefect == null) "Finding saved" else "Finding updated")
                    onSaved()
                },
                onFailure = {
                    _events.tryEmit(it.localizedMessage ?: "Failed to save finding")
                },
            )
        }
    }

    fun toggleDefectResolved(inspectionId: String, defect: DefectItem) {
        viewModelScope.launch {
            val result = repository.toggleDefectResolved(inspectionId, defect.id, !defect.resolved)
            result.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not update finding")
            }
        }
    }

    fun deleteDefect(inspectionId: String, defect: DefectItem, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteDefect(inspectionId, defect)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    defect.photoPaths.forEach { photoStorage.deletePhoto(it) }
                    _events.tryEmit("Finding removed")
                    onDeleted()
                },
                onFailure = {
                    _events.tryEmit(it.localizedMessage ?: "Failed to remove finding")
                },
            )
        }
    }

    fun generatePdfReport(
        inspection: Inspection,
        defects: List<DefectItem>,
        onReady: (File) -> Unit,
    ) {
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val profile = (profileState.value as? UiState.Success)?.data
                ?: InspectorProfile(displayName = "Licensed Home Inspector")
            val result = pdfGenerator.generateReport(inspection, defects, profile)
            _isGeneratingPdf.value = false
            result.fold(
                onSuccess = { file ->
                    _activePdfFile.value = file
                    refreshReportsList()
                    onReady(file)
                },
                onFailure = {
                    _events.tryEmit(it.localizedMessage ?: "Failed to generate PDF report")
                },
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
