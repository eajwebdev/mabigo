package ph.mabinay.mabigo.core.database.repository

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ph.mabinay.mabigo.core.database.dao.BarangayDao
import ph.mabinay.mabigo.core.database.dao.PlaceDao
import ph.mabinay.mabigo.core.database.entity.toEntity
import ph.mabinay.mabigo.core.database.entity.toModel
import ph.mabinay.mabigo.core.model.AppConfig
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.MabiGoApi
import ph.mabinay.mabigo.core.network.map
import ph.mabinay.mabigo.core.network.safeApiCall
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * LGU config (`GET /config`) plus barangays and places cached in Room, so drop-off search
 * and the "nearest barangay" fallback work offline. Shared by both apps.
 */
interface LookupRepository {
    /** Last known config (defaults until [refreshConfig] succeeds). */
    val config: StateFlow<AppConfig>

    suspend fun refreshConfig(): ApiResult<AppConfig>

    /** Downloads barangays + places (needs a guest/driver token) and replaces the cache. */
    suspend fun refreshLists(): ApiResult<Unit>

    fun barangays(): Flow<List<Barangay>>

    /** Places first, then barangays, matching [query] (case-insensitive substring). */
    suspend fun searchDropOffs(query: String, limit: Int = 30): List<DropOff>

    /** Offline fallback for reverse geocoding. */
    suspend fun nearestBarangay(point: GeoPoint): Barangay?
}

@Singleton
class DefaultLookupRepository @Inject constructor(
    private val api: MabiGoApi,
    private val barangayDao: BarangayDao,
    private val placeDao: PlaceDao,
) : LookupRepository {

    private val _config = MutableStateFlow(AppConfig())
    override val config: StateFlow<AppConfig> = _config.asStateFlow()

    override suspend fun refreshConfig(): ApiResult<AppConfig> =
        safeApiCall { api.config().toModel() }.map { it.also { cfg -> _config.value = cfg } }

    override suspend fun refreshLists(): ApiResult<Unit> = safeApiCall {
        val now = System.currentTimeMillis()
        val barangays = api.barangays().data.map { it.toModel() }
        val places = api.places().data.map { it.toModel() }
        barangayDao.replaceAll(barangays.map { it.toEntity(now) })
        placeDao.replaceAll(places.map { it.toEntity(now) })
    }

    override fun barangays(): Flow<List<Barangay>> = barangayDao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun searchDropOffs(query: String, limit: Int): List<DropOff> {
        val q = query.trim()
        val places = (if (q.isEmpty()) placeDao.observeAll().first() else placeDao.search(q, limit))
            .map { DropOff.AtPlace(it.toModel()) }
        val barangays = (if (q.isEmpty()) barangayDao.observeAll().first() else barangayDao.search(q, limit))
            .map { DropOff.AtBarangay(it.toModel()) }
        return (places + barangays).take(limit)
    }

    override suspend fun nearestBarangay(point: GeoPoint): Barangay? =
        nearest(point, barangayDao.observeAll().first().map { it.toModel() })

    companion object {
        /** Equirectangular approximation: plenty for picking the closest barangay centre. */
        fun nearest(point: GeoPoint, barangays: List<Barangay>): Barangay? = barangays
            .filter { it.center != null }
            .minByOrNull { b ->
                val c = b.center!!
                val x = (c.longitude - point.longitude) * cos(Math.toRadians((c.latitude + point.latitude) / 2))
                val y = c.latitude - point.latitude
                sqrt(x * x + y * y)
            }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LookupModule {
    @Binds
    abstract fun bindLookupRepository(impl: DefaultLookupRepository): LookupRepository
}
