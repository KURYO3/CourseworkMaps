package ua.kpi.mapapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import ua.kpi.mapapp.data.local.converter.PoiAlertConverters
import ua.kpi.mapapp.data.local.converter.RouteConverters
import ua.kpi.mapapp.data.local.dao.PoiCacheDao
import ua.kpi.mapapp.data.local.dao.RouteDao
import ua.kpi.mapapp.data.local.dao.SavedPlaceDao
import ua.kpi.mapapp.data.local.dao.SearchHistoryDao
import ua.kpi.mapapp.data.local.dao.UserDao
import ua.kpi.mapapp.data.local.entity.PoiCacheEntity
import ua.kpi.mapapp.data.local.entity.RouteEntity
import ua.kpi.mapapp.data.local.entity.SavedPlaceEntity
import ua.kpi.mapapp.data.local.entity.SearchHistoryEntity
import ua.kpi.mapapp.data.local.entity.UserEntity

@Database(
    entities = [
        UserEntity::class,
        SavedPlaceEntity::class,
        SearchHistoryEntity::class,
        RouteEntity::class,
        PoiCacheEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class, RouteConverters::class, PoiAlertConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun routeDao(): RouteDao
    abstract fun poiCacheDao(): PoiCacheDao

    companion object {
        private const val DB_NAME = "mapapp.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}