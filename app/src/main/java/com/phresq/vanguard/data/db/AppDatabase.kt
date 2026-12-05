package com.phresq.vanguard.data.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Offline-first persistence. Room deferred (no KSP for Kotlin 2.4.x) — exact schema preserved. */
data class EmergencyLogEntity(
    val id: Long = 0, val timestamp: Long, val eventType: String,
    val details: String, val synced: Boolean = false,
)
data class MedicalIdEntity(
    val id: Int = 1, val fullName: String, val bloodType: String, val allergies: String,
    val medications: String, val emergencyContactName: String, val emergencyContactPhone: String,
    val encryptedIvHex: String, val encryptedDataHex: String,
)
data class MeshMessageQueueEntity(
    val id: Long = 0, val recipientHash: String, val payloadJson: String,
    val timestamp: Long, val retryCount: Int = 0,
)

class AppDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context, "phresq_offline.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE emergency_logs(id INTEGER PRIMARY KEY AUTOINCREMENT, timestamp INTEGER, eventType TEXT, details TEXT, synced INTEGER DEFAULT 0)""")
        db.execSQL("""CREATE TABLE medical_id(id INTEGER PRIMARY KEY, fullName TEXT, bloodType TEXT, allergies TEXT, medications TEXT, emergencyContactName TEXT, emergencyContactPhone TEXT, encryptedIvHex TEXT, encryptedDataHex TEXT)""")
        db.execSQL("""CREATE TABLE mesh_queue(id INTEGER PRIMARY KEY AUTOINCREMENT, recipientHash TEXT, payloadJson TEXT, timestamp INTEGER, retryCount INTEGER DEFAULT 0)""")
        db.execSQL("""CREATE TABLE barangays(id TEXT PRIMARY KEY, name TEXT, municipality TEXT, province TEXT, region TEXT, latitude REAL, longitude REAL)""")
        db.execSQL("CREATE INDEX idx_barangay_name ON barangays(name)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        // Non-destructive: never drop user data. Ensure tables/columns exist.
        onCreate(db)
        if (old < 2) try { db.execSQL("ALTER TABLE medical_id ADD COLUMN encryptedIvHex TEXT") } catch (_: Exception) {}
        if (old < 2) try { db.execSQL("ALTER TABLE medical_id ADD COLUMN encryptedDataHex TEXT") } catch (_: Exception) {}
    }

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: AppDatabase(context.applicationContext).also { INSTANCE = it }
        }
    }

    fun insertLog(log: EmergencyLogEntity) = writableDatabase.insert("emergency_logs", null, ContentValues().apply {
        put("timestamp", log.timestamp); put("eventType", log.eventType)
        put("details", log.details); put("synced", if (log.synced) 1 else 0)
    })

    fun allLogs(): List<EmergencyLogEntity> = query("emergency_logs", "SELECT * FROM emergency_logs ORDER BY timestamp DESC") { c ->
        EmergencyLogEntity(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getInt(4) == 1)
    }

    fun medicalId(): MedicalIdEntity? = query("medical_id", "SELECT * FROM medical_id WHERE id=1") { c ->
        MedicalIdEntity(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
            c.getString(5), c.getString(6), c.getString(7), c.getString(8))
    }?.firstOrNull()

    fun saveMedicalId(m: MedicalIdEntity) = writableDatabase.insertWithOnConflict("medical_id", null, ContentValues().apply {
        put("id", 1); put("fullName", m.fullName); put("bloodType", m.bloodType)
        put("allergies", m.allergies); put("medications", m.medications)
        put("emergencyContactName", m.emergencyContactName); put("emergencyContactPhone", m.emergencyContactPhone)
        put("encryptedIvHex", m.encryptedIvHex); put("encryptedDataHex", m.encryptedDataHex)
    }, SQLiteDatabase.CONFLICT_REPLACE)

    fun queuedMessages(): List<MeshMessageQueueEntity> = query("mesh_queue", "SELECT * FROM mesh_queue ORDER BY timestamp ASC") { c ->
        MeshMessageQueueEntity(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), c.getInt(4))
    }

    fun enqueue(m: MeshMessageQueueEntity) = writableDatabase.insert("mesh_queue", null, ContentValues().apply {
        put("recipientHash", m.recipientHash); put("payloadJson", m.payloadJson)
        put("timestamp", m.timestamp); put("retryCount", m.retryCount)
    })

    fun deleteMessage(id: Long) { writableDatabase.delete("mesh_queue", "id=?", arrayOf(id.toString())) }

    fun wipeAll() {
        writableDatabase.delete("emergency_logs", null, null)
        writableDatabase.delete("medical_id", null, null)
        writableDatabase.delete("mesh_queue", null, null)
    }

    fun barangayCount(): Int = query("barangays", "SELECT COUNT(*) FROM barangays") { it.getInt(0) }.firstOrNull() ?: 0

    fun seedTransaction(list: List<BarangaySeed>) {
        writableDatabase.beginTransaction()
        try {
            list.forEach { b -> seedBarangay(b.id, b.name, b.municipality, b.province, b.region, b.lat, b.lon) }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }

    data class BarangaySeed(val id: String, val name: String, val municipality: String,
        val province: String, val region: String, val lat: Double, val lon: Double)

    fun seedBarangay(id: String, name: String, municipality: String, province: String, region: String, lat: Double, lon: Double) {
        writableDatabase.insertWithOnConflict("barangays", null, ContentValues().apply {
            put("id", id); put("name", name); put("municipality", municipality)
            put("province", province); put("region", region); put("latitude", lat); put("longitude", lon)
        }, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun searchBarangay(q: String, limit: Int = 50): List<BarangayRow> = query(
        "barangays", "SELECT * FROM barangays WHERE name LIKE ? OR municipality LIKE ? OR province LIKE ? ORDER BY name LIMIT $limit",
        arrayOf("%$q%", "%$q%", "%$q%"),
    ) { c -> BarangayRow(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getDouble(5), c.getDouble(6)) }

    private fun <T> query(table: String, sql: String, args: Array<String>? = null, map: (Cursor) -> T): List<T> {
        val out = mutableListOf<T>()
        readableDatabase.rawQuery(sql, args)?.use { c -> while (c.moveToNext()) out.add(map(c)) }
        return out
    }
}

data class BarangayRow(
    val id: String, val name: String, val municipality: String, val province: String,
    val region: String, val latitude: Double, val longitude: Double,
)
