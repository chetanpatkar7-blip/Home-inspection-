package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

class StringListConverters {
    @TypeConverter
    fun fromList(list: List<String>?): String {
        val arr = JSONArray()
        list.orEmpty().forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.optString(idx, "") }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Dao
interface FieldCheckDao {

    // Inspector Profile
    @Query("SELECT * FROM inspector_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<InspectorProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: InspectorProfile)

    // Inspections
    @Query("SELECT * FROM inspections ORDER BY updatedAtMillis DESC")
    fun observeInspections(): Flow<List<Inspection>>

    @Query("SELECT * FROM inspections WHERE id = :id LIMIT 1")
    suspend fun getInspectionById(id: String): Inspection?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInspection(inspection: Inspection)

    @Update
    suspend fun updateInspection(inspection: Inspection)

    @Query("UPDATE inspections SET status = :status, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateInspectionStatus(id: String, status: String, updatedAt: Long)

    @Query(
        """
        UPDATE inspections 
        SET defectCount = :total,
            criticalCount = :critical,
            majorCount = :major,
            minorCount = :minor,
            satisfactoryCount = :satisfactory,
            updatedAtMillis = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateInspectionCounts(
        id: String,
        total: Int,
        critical: Int,
        major: Int,
        minor: Int,
        satisfactory: Int,
        updatedAt: Long,
    )

    @Query("DELETE FROM inspections WHERE id = :id")
    suspend fun deleteInspectionById(id: String)

    // Defects
    @Query("SELECT * FROM defects WHERE inspectionId = :inspectionId ORDER BY createdAtMillis ASC")
    fun observeDefectsForInspection(inspectionId: String): Flow<List<DefectItem>>

    @Query("SELECT * FROM defects WHERE inspectionId = :inspectionId")
    suspend fun getDefectsForInspection(inspectionId: String): List<DefectItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDefect(defect: DefectItem)

    @Query("UPDATE defects SET resolved = :resolved, updatedAtMillis = :updatedAt WHERE id = :defectId")
    suspend fun updateDefectResolved(defectId: String, resolved: Boolean, updatedAt: Long)

    @Query("DELETE FROM defects WHERE id = :defectId")
    suspend fun deleteDefectById(defectId: String)
}

@Database(
    entities = [InspectorProfile::class, Inspection::class, DefectItem::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(StringListConverters::class)
abstract class FieldCheckDatabase : RoomDatabase() {
    abstract fun dao(): FieldCheckDao

    companion object {
        @Volatile
        private var instance: FieldCheckDatabase? = null

        fun getInstance(context: Context): FieldCheckDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FieldCheckDatabase::class.java,
                    "fieldcheck_local.db",
                ).build().also { instance = it }
            }
    }
}
