package ua.kpi.mapapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ua.kpi.mapapp.data.local.entity.RouteEntity

@Dao
interface RouteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoute(route: RouteEntity)

    @Query(
        """
        SELECT * FROM routes 
        WHERE (:userId IS NULL AND user_id IS NULL) OR user_id = :userId 
        ORDER BY timestamp DESC 
        LIMIT 20
        """
    )
    fun getRecentRoutes(userId: Long?): Flow<List<RouteEntity>>

    @Query(
        """
        SELECT * FROM routes 
        WHERE is_favorite = 1 AND user_id = :userId
        ORDER BY timestamp DESC
        """
    )
    fun getFavoriteRoutes(userId: Long): Flow<List<RouteEntity>>

    @Query(
        """
        UPDATE routes SET is_favorite = :favorite 
        WHERE id = :routeId AND user_id = :userId
        """
    )
    suspend fun updateFavoriteStatus(routeId: String, userId: Long, favorite: Boolean)

    @Query(
        """
        DELETE FROM routes 
        WHERE id = :routeId AND ((:userId IS NULL AND user_id IS NULL) OR user_id = :userId)
        """
    )
    suspend fun deleteRouteById(routeId: String, userId: Long?)
}