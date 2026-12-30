package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.UUID
import kotlin.random.Random

class InspectionRepository(
    private val database: FieldCheckDatabase,
) {
    private val dao = database.dao()

    fun observeProfile(): Flow<InspectorProfile?> = dao.observeProfile()

    suspend fun saveProfile(
        displayName: String,
        companyName: String,
        licenseNumber: String,
        phone: String,
        email: String,
        defaultCityState: String,
    ): Result<Unit> = runCatching {
        dao.upsertProfile(
            InspectorProfile(
                id = 1,
                displayName = displayName.trim().take(100),
                companyName = companyName.trim().take(120),
                licenseNumber = licenseNumber.trim().take(60),
                phone = phone.trim().take(40),
                email = email.trim().take(120),
                defaultCityState = defaultCityState.trim().take(100),
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
    }

    fun observeInspections(): Flow<List<Inspection>> = dao.observeInspections()

    suspend fun createInspection(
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
    ): Result<String> = runCatching {
        val address = propertyAddress.trim().take(180)
        val client = clientName.trim().take(120)
        require(address.isNotEmpty()) { "Property address is required." }
        require(client.isNotEmpty()) { "Client name is required." }

        val now = System.currentTimeMillis()
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val reportNum = "FC-$year-${Random.nextInt(1000, 9999)}"
        val id = UUID.randomUUID().toString()

        dao.insertInspection(
            Inspection(
                id = id,
                reportNumber = reportNum,
                propertyAddress = address,
                cityStateZip = cityStateZip.trim().take(120),
                clientName = client,
                clientEmail = clientEmail.trim().take(120),
                propertyType = propertyType.name,
                yearBuilt = yearBuilt?.coerceIn(1700L, 2100L),
                squareFeet = squareFeet?.coerceIn(0L, 200000L),
                weather = weather.trim().take(80),
                temperatureF = temperatureF?.coerceIn(-60L, 140L),
                status = InspectionStatus.IN_PROGRESS.name,
                summaryNotes = summaryNotes.trim().take(2000),
                coverPhotoPath = coverPhotoPath.trim(),
                createdAtMillis = now,
                updatedAtMillis = now,
            )
        )
        id
    }

    suspend fun updateInspection(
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
    ): Result<Unit> = runCatching {
        val existing = dao.getInspectionById(inspectionId) ?: error("Inspection not found.")
        val address = propertyAddress.trim().take(180)
        val client = clientName.trim().take(120)
        require(address.isNotEmpty()) { "Property address is required." }
        require(client.isNotEmpty()) { "Client name is required." }

        dao.updateInspection(
            existing.copy(
                propertyAddress = address,
                cityStateZip = cityStateZip.trim().take(120),
                clientName = client,
                clientEmail = clientEmail.trim().take(120),
                propertyType = propertyType.name,
                yearBuilt = yearBuilt?.coerceIn(1700L, 2100L),
                squareFeet = squareFeet?.coerceIn(0L, 200000L),
                weather = weather.trim().take(80),
                temperatureF = temperatureF?.coerceIn(-60L, 140L),
                summaryNotes = summaryNotes.trim().take(2000),
                coverPhotoPath = coverPhotoPath.trim(),
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun updateInspectionStatus(inspectionId: String, status: InspectionStatus): Result<Unit> =
        runCatching {
            dao.updateInspectionStatus(inspectionId, status.name, System.currentTimeMillis())
        }

    suspend fun deleteInspection(inspectionId: String): Result<List<String>> = runCatching {
        // Return local photo filenames so caller can delete files from disk cleanly
        val photosToDelete = mutableListOf<String>()
        database.withTransaction {
            val insp = dao.getInspectionById(inspectionId)
            if (insp != null && insp.coverPhotoPath.isNotBlank()) {
                photosToDelete.add(insp.coverPhotoPath)
            }
            dao.getDefectsForInspection(inspectionId).forEach { def ->
                photosToDelete.addAll(def.photoPaths)
            }
            dao.deleteInspectionById(inspectionId)
        }
        photosToDelete
    }

    fun observeDefects(inspectionId: String): Flow<List<DefectItem>> =
        dao.observeDefectsForInspection(inspectionId).map { list ->
            list.sortedWith(
                compareBy<DefectItem> { it.parsedSeverity.sortOrder }
                    .thenBy { it.createdAtMillis }
            )
        }

    suspend fun saveDefect(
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
    ): Result<String> = runCatching {
        val cleanTitle = title.trim().take(140)
        require(cleanTitle.isNotEmpty()) { "Finding title is required." }

        val boundedPaths = photoPaths.take(10)
        val boundedCaptions = photoCaptions.take(boundedPaths.size).map { it.trim().take(200) }
            .let { list ->
                if (list.size < boundedPaths.size) list + List(boundedPaths.size - list.size) { "" }
                else list
            }

        val now = System.currentTimeMillis()
        val defectId = existingDefect?.id ?: UUID.randomUUID().toString()
        val code = existingDefect?.code ?: "DEF-${nextCodeNumber.coerceAtLeast(1).toString().padStart(2, '0')}"

        database.withTransaction {
            dao.upsertDefect(
                DefectItem(
                    id = defectId,
                    inspectionId = inspectionId,
                    code = code,
                    title = cleanTitle,
                    systemCategory = systemCategory.name,
                    location = location.trim().take(120),
                    severity = severity.name,
                    description = description.trim().take(2000),
                    recommendation = recommendation.trim().take(1000),
                    estimatedCostRange = estimatedCostRange.trim().take(60),
                    photoPaths = boundedPaths,
                    photoCaptions = boundedCaptions,
                    resolved = resolved,
                    createdAtMillis = existingDefect?.createdAtMillis ?: now,
                    updatedAtMillis = now,
                )
            )
            recomputeCountsInTx(inspectionId, now)
        }
        defectId
    }

    suspend fun toggleDefectResolved(inspectionId: String, defectId: String, resolved: Boolean): Result<Unit> =
        runCatching {
            val now = System.currentTimeMillis()
            dao.updateDefectResolved(defectId, resolved, now)
        }

    suspend fun deleteDefect(inspectionId: String, defect: DefectItem): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteDefectById(defect.id)
            recomputeCountsInTx(inspectionId, now)
        }
    }

    private suspend fun recomputeCountsInTx(inspectionId: String, updatedAt: Long) {
        val all = dao.getDefectsForInspection(inspectionId)
        val counts = DefectSummaryCounts.fromDefects(all)
        dao.updateInspectionCounts(
            id = inspectionId,
            total = counts.total,
            critical = counts.critical,
            major = counts.major,
            minor = counts.minor,
            satisfactory = counts.satisfactory,
            updatedAt = updatedAt,
        )
    }
}
