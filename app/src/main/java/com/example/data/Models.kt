package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class PropertyType(val label: String) {
    SINGLE_FAMILY("Single Family"),
    CONDO("Condominium"),
    TOWNHOUSE("Townhouse"),
    MULTI_FAMILY("Multi-Family"),
    COMMERCIAL("Commercial"),
    ;

    companion object {
        fun fromRaw(raw: String?): PropertyType =
            entries.firstOrNull { it.name == raw } ?: SINGLE_FAMILY
    }
}

enum class InspectionStatus(val label: String) {
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    ;

    companion object {
        fun fromRaw(raw: String?): InspectionStatus =
            entries.firstOrNull { it.name == raw } ?: IN_PROGRESS
    }
}

enum class SystemCategory(val label: String, val shortCode: String) {
    ROOFING("Roofing", "ROF"),
    EXTERIOR("Exterior", "EXT"),
    STRUCTURAL("Structural", "STR"),
    ELECTRICAL("Electrical", "ELC"),
    PLUMBING("Plumbing", "PLB"),
    HVAC("HVAC", "HVC"),
    INTERIOR("Interior", "INT"),
    INSULATION("Insulation & Attic", "INS"),
    APPLIANCES("Appliances", "APP"),
    SAFETY("Fire & Safety", "SAF"),
    ;

    companion object {
        fun fromRaw(raw: String?): SystemCategory =
            entries.firstOrNull { it.name == raw } ?: INTERIOR
    }
}

enum class DefectSeverity(val label: String, val pdfTag: String, val sortOrder: Int) {
    CRITICAL("Safety Hazard", "CRITICAL", 0),
    MAJOR("Major Defect", "MAJOR", 1),
    MINOR("Minor / Repair", "MINOR", 2),
    INFO("Maintenance Note", "INFO", 3),
    SATISFACTORY("Satisfactory", "PASS", 4),
    ;

    companion object {
        fun fromRaw(raw: String?): DefectSeverity =
            entries.firstOrNull { it.name == raw } ?: MINOR
    }
}

@Entity(tableName = "inspector_profile")
data class InspectorProfile(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "",
    val companyName: String = "",
    val licenseNumber: String = "",
    val phone: String = "",
    val email: String = "",
    val defaultCityState: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "inspections")
data class Inspection(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val reportNumber: String = "",
    val propertyAddress: String = "",
    val cityStateZip: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val propertyType: String = PropertyType.SINGLE_FAMILY.name,
    val yearBuilt: Long? = null,
    val squareFeet: Long? = null,
    val weather: String = "",
    val temperatureF: Long? = null,
    val status: String = InspectionStatus.IN_PROGRESS.name,
    val summaryNotes: String = "",
    val coverPhotoPath: String = "",
    val defectCount: Int = 0,
    val criticalCount: Int = 0,
    val majorCount: Int = 0,
    val minorCount: Int = 0,
    val satisfactoryCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    val parsedPropertyType: PropertyType get() = PropertyType.fromRaw(propertyType)
    val parsedStatus: InspectionStatus get() = InspectionStatus.fromRaw(status)
    val displayDateMillis: Long get() = updatedAtMillis.takeIf { it > 0L } ?: createdAtMillis
}

@Entity(
    tableName = "defects",
    foreignKeys = [
        ForeignKey(
            entity = Inspection::class,
            parentColumns = ["id"],
            childColumns = ["inspectionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("inspectionId")],
)
data class DefectItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val inspectionId: String,
    val code: String = "DEF-01",
    val title: String = "",
    val systemCategory: String = SystemCategory.INTERIOR.name,
    val location: String = "",
    val severity: String = DefectSeverity.MINOR.name,
    val description: String = "",
    val recommendation: String = "",
    val estimatedCostRange: String = "",
    val photoPaths: List<String> = emptyList(),
    val photoCaptions: List<String> = emptyList(),
    val resolved: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    val parsedCategory: SystemCategory get() = SystemCategory.fromRaw(systemCategory)
    val parsedSeverity: DefectSeverity get() = DefectSeverity.fromRaw(severity)
}

data class DefectSummaryCounts(
    val total: Int = 0,
    val critical: Int = 0,
    val major: Int = 0,
    val minor: Int = 0,
    val satisfactory: Int = 0,
) {
    companion object {
        fun fromDefects(defects: List<DefectItem>): DefectSummaryCounts {
            var critical = 0
            var major = 0
            var minor = 0
            var satisfactory = 0
            for (d in defects) {
                when (d.parsedSeverity) {
                    DefectSeverity.CRITICAL -> critical++
                    DefectSeverity.MAJOR -> major++
                    DefectSeverity.MINOR, DefectSeverity.INFO -> minor++
                    DefectSeverity.SATISFACTORY -> satisfactory++
                }
            }
            return DefectSummaryCounts(
                total = defects.size,
                critical = critical,
                major = major,
                minor = minor,
                satisfactory = satisfactory,
            )
        }
    }
}

data class GeneratedReportFile(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val inspectionIdHint: String,
)
