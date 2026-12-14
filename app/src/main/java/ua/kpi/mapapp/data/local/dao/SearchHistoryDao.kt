package ua.kpi.mapapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import ua.kpi.mapapp.data.local.entity.SearchHistoryEntity

@Dao
interface SearchHistoryDao {

    @Query(
        """SELECT * FROM search_history WHERE user_id = :userId
           ORDER BY searched_at DESC LIMIT :limit"""
    )
    fun observeRecent(userId: Long, limit: Int): Flow<List<SearchHistoryEntity>>

    @Insert
    suspend fun insert(item: SearchHistoryEntity): Long

    @Query("DELETE FROM search_history WHERE user_id = :userId AND place_name = :placeName")
    suspend fun deleteByPlace(userId: Long, placeName: String)

    @Query(
        """DELETE FROM search_history WHERE user_id = :userId AND id NOT IN (
               SELECT id FROM search_history WHERE user_id = :userId
               ORDER BY searched_at DESC LIMIT :keep)"""
    )
    suspend fun trim(userId: Long, keep: Int)

    @Query("DELETE FROM search_history WHERE user_id = :userId")
    suspend fun clear(userId: Long)

    // В одній транзакції видаляємо дублікат, додаємо новий запис і прибираємо старі.
    @Transaction
    suspend fun addAndTrim(item: SearchHistoryEntity, keep: Int) {
        deleteByPlace(item.userId, item.placeName)
        insert(item)
        trim(item.userId, keep)
    }
}
