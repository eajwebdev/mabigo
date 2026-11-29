package ph.mabinay.mabigo.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.Place

/**
 * Driver GPS points waiting to be sent to `POST /driver/location` (offline-first queue).
 * Rows are deleted only after the API confirms the batch.
 */
@Entity(tableName = "queued_locations", indices = [Index("recorded_at")])
data class QueuedLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lat: Double,
    val lng: Double,
    @ColumnInfo(name = "accuracy_m") val accuracyMeters: Float?,
    @ColumnInfo(name = "bearing_deg") val bearingDegrees: Float?,
    @ColumnInfo(name = "speed_mps") val speedMetersPerSecond: Float?,
    @ColumnInfo(name = "recorded_at") val recordedAtMillis: Long,
    /** Set while on a trip so the server stores it as a ride breadcrumb. */
    @ColumnInfo(name = "ride_id") val rideId: Long? = null,
    val attempts: Int = 0,
)

fun LocationFix.toQueuedEntity(rideId: Long? = null) = QueuedLocationEntity(
    lat = point.latitude,
    lng = point.longitude,
    accuracyMeters = accuracyMeters,
    bearingDegrees = bearingDegrees,
    speedMetersPerSecond = speedMetersPerSecond,
    recordedAtMillis = timeMillis,
    rideId = rideId,
)

/** Cached barangay list (drop-off search, offline fallback for reverse geocoding). */
@Entity(tableName = "barangays", indices = [Index("name")])
data class BarangayEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val lat: Double?,
    val lng: Double?,
    @ColumnInfo(name = "updated_at") val updatedAtMillis: Long,
)

fun BarangayEntity.toModel() = Barangay(
    id = id,
    name = name,
    center = if (lat != null && lng != null) GeoPoint(lat, lng) else null,
)

fun Barangay.toEntity(now: Long) = BarangayEntity(id, name, center?.latitude, center?.longitude, now)

/** Cached landmarks / places for drop-off search. */
@Entity(tableName = "places", indices = [Index("name"), Index("barangay_id")])
data class PlaceEntity(
    @PrimaryKey val id: Long,
    val name: String,
    @ColumnInfo(name = "barangay_id") val barangayId: Long?,
    val category: String?,
    val lat: Double,
    val lng: Double,
    @ColumnInfo(name = "barangay_name") val barangayName: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAtMillis: Long,
)

fun PlaceEntity.toModel() = Place(id, name, barangayId, category, GeoPoint(lat, lng), barangayName)

fun Place.toEntity(now: Long) = PlaceEntity(id, name, barangayId, category, point.latitude, point.longitude, barangayName, now)
