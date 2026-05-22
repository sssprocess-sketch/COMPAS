package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_locations")
data class SavedLocation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val bearing: Float,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface LocationDao {
    @Query("SELECT * FROM saved_locations ORDER BY timestamp DESC")
    fun getAllLocations(): Flow<List<SavedLocation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: SavedLocation)

    @Delete
    suspend fun deleteLocation(location: SavedLocation)

    @Query("DELETE FROM saved_locations WHERE id = :id")
    suspend fun deleteLocationById(id: Int)
}

@Database(entities = [SavedLocation::class], version = 1, exportSchema = false)
abstract class LocationDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao

    companion object {
        @Volatile
        private var INSTANCE: LocationDatabase? = null

        fun getDatabase(context: Context): LocationDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LocationDatabase::class.java,
                    "location_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class LocationRepository(private val locationDao: LocationDao) {
    val allLocations: Flow<List<SavedLocation>> = locationDao.getAllLocations()

    suspend fun insert(location: SavedLocation) {
        locationDao.insertLocation(location)
    }

    suspend fun delete(location: SavedLocation) {
        locationDao.deleteLocation(location)
    }

    suspend fun deleteById(id: Int) {
        locationDao.deleteLocationById(id)
    }
}
