package ua.kpi.mapapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ua.kpi.mapapp.data.local.entity.SavedPlaceEntity

@Dao
interface SavedPlaceDao {

    @Query("SELECT * FROM saved_places WHERE user_id = :userId ORDER BY created_at DESC")
    fun observeAll(userId: Long): Flow<List<SavedPlaceEntity>>

    @Query("SELECT COUNT(*) FROM saved_places WHERE user_id = :userId")
    fun observeCount(userId: Long): Flow<Int>

    @Query(
        """SELECT EXISTS(SELECT 1 FROM saved_places
           WHERE user_id = :userId AND latitude = :lat AND longitude = :lon)"""
    )
    fun observeIsSaved(userId: Long, lat: Double, lon: Double): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(place: SavedPlaceEntity): Long

    @Query("DELETE FROM saved_places WHERE id = :id AND user_id = :userId")
    suspend fun deleteById(userId: Long, id: Long)

    @Query("DELETE FROM saved_places WHERE user_id = :userId AND latitude = :lat AND longitude = :lon")
    suspend fun deleteByCoordinates(userId: Long, lat: Double, lon: Double)
}
