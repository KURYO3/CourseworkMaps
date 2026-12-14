package ua.kpi.mapapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ua.kpi.mapapp.data.local.entity.PoiCacheEntity

@Dao
interface PoiCacheDao {

    @Query("SELECT * FROM cached_pois ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<PoiCacheEntity>>

    @Query(
        """
        SELECT * FROM cached_pois
        WHERE latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLon AND :maxLon
        ORDER BY updated_at DESC
        """
    )
    suspend fun getInBounds(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<PoiCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<PoiCacheEntity>)

    @Query("DELETE FROM cached_pois WHERE id = :poiId")
    suspend fun deleteById(poiId: String)

    @Query("DELETE FROM cached_pois WHERE updated_at < :thresholdMillis")
    suspend fun deleteOlderThan(thresholdMillis: Long)
}