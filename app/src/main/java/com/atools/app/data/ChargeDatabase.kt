package com.atools.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Plain SQLite storage for charging devices and their charge history.
 * Uses a single helper instance so all reads/writes are serialized.
 */
class ChargeDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE devices (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                photo_path TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE charge_records (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                device_id INTEGER NOT NULL,
                charged_at INTEGER NOT NULL,
                FOREIGN KEY(device_id) REFERENCES devices(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_charge_records_device ON charge_records(device_id, charged_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS charge_records")
        db.execSQL("DROP TABLE IF EXISTS devices")
        onCreate(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        db.execSQL("PRAGMA foreign_keys = ON")
    }

    @Synchronized
    fun listDevices(): List<ChargeDevice> {
        val sql = """
            SELECT d.id, d.name, d.photo_path, d.created_at, MAX(r.charged_at) AS last_charged_at
            FROM devices d
            LEFT JOIN charge_records r ON r.device_id = d.id
            GROUP BY d.id
        """.trimIndent()
        val result = mutableListOf<ChargeDevice>()
        readableDatabase.rawQuery(sql, null).use { cursor ->
            while (cursor.moveToNext()) {
                val last = if (cursor.isNull(4)) null else cursor.getLong(4)
                result += ChargeDevice(
                    id = cursor.getLong(0),
                    name = cursor.getString(1),
                    photoPath = cursor.getString(2),
                    createdAt = cursor.getLong(3),
                    lastChargedAt = last,
                )
            }
        }
        return result
    }

    @Synchronized
    fun getDevice(id: Long): ChargeDevice? {
        val sql = """
            SELECT d.id, d.name, d.photo_path, d.created_at, MAX(r.charged_at) AS last_charged_at
            FROM devices d
            LEFT JOIN charge_records r ON r.device_id = d.id
            WHERE d.id = ?
            GROUP BY d.id
        """.trimIndent()
        readableDatabase.rawQuery(sql, arrayOf(id.toString())).use { cursor ->
            if (!cursor.moveToNext()) return null
            return ChargeDevice(
                id = cursor.getLong(0),
                name = cursor.getString(1),
                photoPath = cursor.getString(2),
                createdAt = cursor.getLong(3),
                lastChargedAt = if (cursor.isNull(4)) null else cursor.getLong(4),
            )
        }
    }

    @Synchronized
    fun addDevice(name: String, photoPath: String?, createdAt: Long): Long {
        val values = ContentValues().apply {
            put("name", name)
            put("photo_path", photoPath)
            put("created_at", createdAt)
        }
        return writableDatabase.insert("devices", null, values)
    }

    @Synchronized
    fun updateDevice(id: Long, name: String, photoPath: String?) {
        val values = ContentValues().apply {
            put("name", name)
            put("photo_path", photoPath)
        }
        writableDatabase.update("devices", values, "id = ?", arrayOf(id.toString()))
    }

    @Synchronized
    fun deleteDevice(id: Long) {
        writableDatabase.delete("devices", "id = ?", arrayOf(id.toString()))
    }

    @Synchronized
    fun addCharge(deviceId: Long, chargedAt: Long): Long {
        val values = ContentValues().apply {
            put("device_id", deviceId)
            put("charged_at", chargedAt)
        }
        return writableDatabase.insert("charge_records", null, values)
    }

    @Synchronized
    fun listCharges(deviceId: Long): List<ChargeRecord> {
        val result = mutableListOf<ChargeRecord>()
        readableDatabase.query(
            "charge_records",
            arrayOf("id", "device_id", "charged_at"),
            "device_id = ?",
            arrayOf(deviceId.toString()),
            null,
            null,
            "charged_at DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += ChargeRecord(cursor.getLong(0), cursor.getLong(1), cursor.getLong(2))
            }
        }
        return result
    }

    companion object {
        private const val DB_NAME = "charge_devices.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: ChargeDatabase? = null

        fun get(context: Context): ChargeDatabase =
            instance ?: synchronized(this) {
                instance ?: ChargeDatabase(context).also { instance = it }
            }
    }
}
