package ph.mabinay.mabigo.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import ph.mabinay.mabigo.core.database.entity.BarangayEntity
import ph.mabinay.mabigo.core.database.entity.PlaceEntity
import ph.mabinay.mabigo.core.database.entity.QueuedLocationEntity

@Dao
interface QueuedLocationDao {
    @Insert
    suspend fun insert(point: QueuedLocationEntity): Long

    /** Oldest first, so points reach the server in the order they were recorded. */
    @Query("SELECT * FROM queued_locations ORDER BY recorded_at ASC, id ASC LIMIT :limit")
    suspend fun oldest(limit: Int): List<QueuedLocationEntity>

    @Query("DELETE FROM queued_locations WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE queued_locations SET attempts = attempts + 1 WHERE id IN (:ids)")
    suspend fun markAttempt(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM queued_locations")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM queued_locations")
    suspend fun clear()
}

@Dao
interface BarangayDao {
    @Query("SELECT * FROM barangays ORDER BY name")
    fun observeAll(): Flow<List<BarangayEntity>>

    @Query("SELECT * FROM barangays WHERE name LIKE '%' || :query || '%' ORDER BY name LIMIT :limit")
    suspend fun search(query: String, limit: Int = 20): List<BarangayEntity>

    @Upsert
    suspend fun upsertAll(items: List<BarangayEntity>)

    @Query("DELETE FROM barangays")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(items: List<BarangayEntity>) {
        clear()
        upsertAll(items)
    }
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY name")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places WHERE name LIKE '%' || :query || '%' ORDER BY name LIMIT :limit")
    suspend fun search(query: String, limit: Int = 20): List<PlaceEntity>

    @Query("SELECT * FROM places WHERE barangay_id = :barangayId ORDER BY name")
    suspend fun inBarangay(barangayId: Long): List<PlaceEntity>

    @Upsert
    suspend fun upsertAll(items: List<PlaceEntity>)

    @Query("DELETE FROM places")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(items: List<PlaceEntity>) {
        clear()
        upsertAll(items)
    }
}
