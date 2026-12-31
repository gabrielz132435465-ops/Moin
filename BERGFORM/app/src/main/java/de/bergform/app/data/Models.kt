package de.bergform.app.data

import androidx.room.*

@Entity(tableName = "rides", indices = [Index(value = ["sourceId"], unique = true)])
data class RideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val title: String,
    val startedAt: Long,
    val durationSeconds: Long,
    val distanceMeters: Double,
    val elevationGainMeters: Double,
    val avgSpeedKmh: Double,
    val avgPowerWatts: Double? = null,
    val avgCadenceRpm: Double? = null,
    val motorAssisted: Boolean = false,
    val source: String = "manual",
    val trackJson: String = "[]"
)

@Entity(tableName = "climb_attempts")
data class ClimbAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attemptedAt: Long,
    val durationSeconds: Long,
    val avgHeartRate: Int? = null,
    val notes: String = ""
)

@Dao interface RideDao {
    @Query("SELECT * FROM rides ORDER BY startedAt DESC") suspend fun all(): List<RideEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(ride: RideEntity): Long
    @Delete suspend fun delete(ride: RideEntity)
    @Query("UPDATE rides SET motorAssisted = :assisted WHERE id = :id") suspend fun setMotorAssisted(id: Long, assisted: Boolean)
}

@Dao interface AttemptDao {
    @Query("SELECT * FROM climb_attempts ORDER BY attemptedAt DESC") suspend fun all(): List<ClimbAttemptEntity>
    @Insert suspend fun insert(attempt: ClimbAttemptEntity)
    @Delete suspend fun delete(attempt: ClimbAttemptEntity)
}

@Database(entities = [RideEntity::class, ClimbAttemptEntity::class], version = 1, exportSchema = true)
abstract class BergformDatabase : RoomDatabase() {
    abstract fun rides(): RideDao
    abstract fun attempts(): AttemptDao
}
