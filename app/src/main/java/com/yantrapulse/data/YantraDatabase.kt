package com.yantrapulse.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.yantrapulse.dsp.BaselineProfile
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.reasoning.DiagnosticReport
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "appliances")
data class ApplianceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val categoryName: String,
    val ratedRpm: Float? = null,
    val modelInfo: String? = null,
    val lastHealthScore: Int? = null,
    val lastScannedAtMs: Long? = null,
    val hasBaseline: Boolean = false
)

@Entity(tableName = "baseline_profiles")
data class BaselineProfileEntity(
    @PrimaryKey val applianceId: Long,
    val baselineJson: String,
    val capturedAtMs: Long
)

@Entity(tableName = "scan_records")
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val applianceId: Long,
    val applianceName: String,
    val categoryName: String,
    val scannedAtMs: Long,
    val healthScore: Int,
    val primaryFaultName: String,
    val urgencyName: String,
    val measuredRpm: Float,
    val imuRms: Float,
    val diagnosisJson: String,
    val summaryEn: String,
    val summaryHi: String,
    val reportJson: String = ""
)

@Dao
interface YantraDao {
    @Query("SELECT * FROM appliances ORDER BY COALESCE(lastScannedAtMs, id) DESC")
    fun observeAppliances(): Flow<List<ApplianceEntity>>

    @Query("SELECT * FROM appliances WHERE id = :id")
    suspend fun getAppliance(id: Long): ApplianceEntity?

    @Query("SELECT COUNT(*) FROM appliances")
    suspend fun countAppliances(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppliance(entity: ApplianceEntity): Long

    @Query("UPDATE appliances SET lastHealthScore = :score, lastScannedAtMs = :ts WHERE id = :id")
    suspend fun updateApplianceHealth(id: Long, score: Int, ts: Long)

    @Query("UPDATE appliances SET hasBaseline = :has WHERE id = :id")
    suspend fun updateApplianceBaselineFlag(id: Long, has: Boolean)

    @Query("UPDATE appliances SET ratedRpm = :rpm, modelInfo = :model WHERE id = :id")
    suspend fun updateApplianceNameplate(id: Long, rpm: Float?, model: String?)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBaseline(entity: BaselineProfileEntity)

    @Query("SELECT * FROM baseline_profiles WHERE applianceId = :applianceId")
    suspend fun getBaseline(applianceId: Long): BaselineProfileEntity?

    @Insert
    suspend fun insertScan(record: ScanRecordEntity): Long

    @Query("SELECT * FROM scan_records WHERE applianceId = :applianceId ORDER BY scannedAtMs DESC")
    fun observeScansForAppliance(applianceId: Long): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records ORDER BY scannedAtMs DESC LIMIT 30")
    fun observeRecentScans(): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records WHERE id = :scanId")
    suspend fun getScan(scanId: Long): ScanRecordEntity?
}

@Database(
    entities = [ApplianceEntity::class, BaselineProfileEntity::class, ScanRecordEntity::class],
    version = 2,
    exportSchema = false
)
abstract class YantraDatabase : RoomDatabase() {
    abstract fun yantraDao(): YantraDao

    companion object {
        @Volatile
        private var INSTANCE: YantraDatabase? = null

        fun getInstance(context: Context): YantraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YantraDatabase::class.java,
                    "yantrapulse.db"
                ).fallbackToDestructiveMigration()
                    .build().also { INSTANCE = it }
            }
        }
    }
}

class YantraRepository(private val dao: YantraDao) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAppliances(): Flow<List<ApplianceEntity>> = dao.observeAppliances()
    fun observeRecentScans(): Flow<List<ScanRecordEntity>> = dao.observeRecentScans()
    fun observeScansForAppliance(applianceId: Long): Flow<List<ScanRecordEntity>> =
        dao.observeScansForAppliance(applianceId)

    suspend fun ensureDefaultAppliances() {
        if (dao.countAppliances() == 0) {
            dao.upsertAppliance(
                ApplianceEntity(
                    name = "Demo USB Desk Fan",
                    categoryName = MachineCategory.FAN.name,
                    ratedRpm = 1450f,
                    modelInfo = "Brushless Stage Demo Fan"
                )
            )
            dao.upsertAppliance(
                ApplianceEntity(
                    name = "Home Borewell Pump",
                    categoryName = MachineCategory.WATER_PUMP.name,
                    ratedRpm = 2880f,
                    modelInfo = "1 HP Centrifugal Monoblock"
                )
            )
        }
    }

    suspend fun createOrGetAppliance(name: String, category: MachineCategory, ratedRpm: Float? = null): ApplianceEntity {
        val id = dao.upsertAppliance(
            ApplianceEntity(name = name, categoryName = category.name, ratedRpm = ratedRpm)
        )
        return dao.getAppliance(id)!!
    }

    suspend fun getAppliance(id: Long): ApplianceEntity? = dao.getAppliance(id)

    suspend fun updateNameplate(applianceId: Long, ratedRpm: Float?, modelInfo: String?) {
        dao.updateApplianceNameplate(applianceId, ratedRpm, modelInfo)
    }

    suspend fun saveBaseline(profile: BaselineProfile) {
        dao.saveBaseline(
            BaselineProfileEntity(
                applianceId = profile.applianceId,
                baselineJson = json.encodeToString(profile),
                capturedAtMs = profile.capturedAtMs
            )
        )
        dao.updateApplianceBaselineFlag(profile.applianceId, true)
    }

    suspend fun loadBaseline(applianceId: Long): BaselineProfile? {
        val entity = dao.getBaseline(applianceId) ?: return null
        return runCatching { json.decodeFromString<BaselineProfile>(entity.baselineJson) }.getOrNull()
    }

    suspend fun saveScan(
        applianceId: Long,
        applianceName: String,
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        imuRms: Float,
        summaryEn: String,
        summaryHi: String,
        report: DiagnosticReport? = null
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertScan(
            ScanRecordEntity(
                applianceId = applianceId,
                applianceName = applianceName,
                categoryName = category.name,
                scannedAtMs = now,
                healthScore = diagnosis.healthScore,
                primaryFaultName = diagnosis.primaryFault.name,
                urgencyName = diagnosis.urgency.name,
                measuredRpm = diagnosis.evidence.measuredRpm,
                imuRms = imuRms,
                diagnosisJson = json.encodeToString(diagnosis),
                summaryEn = summaryEn,
                summaryHi = summaryHi,
                reportJson = report?.let { json.encodeToString(it) } ?: ""
            )
        )
        dao.updateApplianceHealth(applianceId, diagnosis.healthScore, now)
        return id
    }

    suspend fun loadScanDiagnosis(scanId: Long): Triple<ScanRecordEntity, ScanDiagnosis, DiagnosticReport?>? {
        val rec = dao.getScan(scanId) ?: return null
        val diag = runCatching { json.decodeFromString<ScanDiagnosis>(rec.diagnosisJson) }.getOrNull()
            ?: return null
        val report = rec.reportJson.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString<DiagnosticReport>(it) }.getOrNull()
        }
        return Triple(rec, diag, report)
    }
}
