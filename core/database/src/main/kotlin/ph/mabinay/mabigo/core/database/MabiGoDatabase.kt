package ph.mabinay.mabigo.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ph.mabinay.mabigo.core.database.dao.BarangayDao
import ph.mabinay.mabigo.core.database.dao.PlaceDao
import ph.mabinay.mabigo.core.database.dao.QueuedLocationDao
import ph.mabinay.mabigo.core.database.entity.BarangayEntity
import ph.mabinay.mabigo.core.database.entity.PlaceEntity
import ph.mabinay.mabigo.core.database.entity.QueuedLocationEntity
import javax.inject.Singleton

@Database(
    entities = [QueuedLocationEntity::class, BarangayEntity::class, PlaceEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class MabiGoDatabase : RoomDatabase() {
    abstract fun queuedLocationDao(): QueuedLocationDao
    abstract fun barangayDao(): BarangayDao
    abstract fun placeDao(): PlaceDao

    companion object {
        const val NAME = "mabigo.db"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MabiGoDatabase =
        Room.databaseBuilder(context, MabiGoDatabase::class.java, MabiGoDatabase.NAME)
            // Cached data (barangays / places) can be re-downloaded; queued points are short-lived.
            // TODO(migrations): add real migrations once the app is in users' hands.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides fun provideQueuedLocationDao(db: MabiGoDatabase): QueuedLocationDao = db.queuedLocationDao()

    @Provides fun provideBarangayDao(db: MabiGoDatabase): BarangayDao = db.barangayDao()

    @Provides fun providePlaceDao(db: MabiGoDatabase): PlaceDao = db.placeDao()
}
