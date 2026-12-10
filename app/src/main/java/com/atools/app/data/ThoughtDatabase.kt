package com.atools.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Plain SQLite storage for thoughts. A single synchronized helper instance
 * serializes all reads and writes.
 */
class ThoughtDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE thoughts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                content TEXT NOT NULL,
                photo_path TEXT,
                latitude REAL,
                longitude REAL,
                location_name TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_thoughts_created ON thoughts(created_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS thoughts")
        onCreate(db)
    }

    @Synchronized
    fun list(query: String? = null): List<Thought> {
        val result = mutableListOf<Thought>()
        val sql = StringBuilder("SELECT id, content, photo_path, latitude, longitude, location_name, created_at, updated_at FROM thoughts")
        val args: Array<String>?
        if (!query.isNullOrBlank()) {
            val like = "%${escapeLike(query)}%"
            sql.append(" WHERE content LIKE ? ESCAPE '\\' OR location_name LIKE ? ESCAPE '\\'")
            args = arrayOf(like, like)
        } else {
            args = null
        }
        sql.append(" ORDER BY created_at DESC")
        readableDatabase.rawQuery(sql.toString(), args).use { cursor ->
            while (cursor.moveToNext()) {
                result += cursor.toThought()
            }
        }
        return result
    }

    @Synchronized
    fun get(id: Long): Thought? {
        readableDatabase.rawQuery(
            "SELECT id, content, photo_path, latitude, longitude, location_name, created_at, updated_at FROM thoughts WHERE id = ?",
            arrayOf(id.toString()),
        ).use { cursor ->
            return if (cursor.moveToNext()) cursor.toThought() else null
        }
    }

    @Synchronized
    fun insert(thought: Thought): Long {
        val values = ContentValues().apply {
            put("content", thought.content)
            put("photo_path", thought.photoPath)
            put("latitude", thought.latitude)
            put("longitude", thought.longitude)
            put("location_name", thought.locationName)
            put("created_at", thought.createdAt)
            put("updated_at", thought.updatedAt)
        }
        return writableDatabase.insert("thoughts", null, values)
    }

    @Synchronized
    fun update(thought: Thought) {
        val values = ContentValues().apply {
            put("content", thought.content)
            put("photo_path", thought.photoPath)
            put("latitude", thought.latitude)
            put("longitude", thought.longitude)
            put("location_name", thought.locationName)
            put("updated_at", thought.updatedAt)
        }
        writableDatabase.update("thoughts", values, "id = ?", arrayOf(thought.id.toString()))
    }

    @Synchronized
    fun delete(id: Long) {
        writableDatabase.delete("thoughts", "id = ?", arrayOf(id.toString()))
    }

    @Synchronized
    fun deleteAll() {
        writableDatabase.delete("thoughts", null, null)
    }

    private fun android.database.Cursor.toThought(): Thought = Thought(
        id = getLong(0),
        content = getString(1) ?: "",
        photoPath = getString(2),
        latitude = if (isNull(3)) null else getDouble(3),
        longitude = if (isNull(4)) null else getDouble(4),
        locationName = getString(5),
        createdAt = getLong(6),
        updatedAt = getLong(7),
    )

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    companion object {
        private const val DB_NAME = "thoughts.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: ThoughtDatabase? = null

        fun get(context: Context): ThoughtDatabase =
            instance ?: synchronized(this) {
                instance ?: ThoughtDatabase(context).also { instance = it }
            }
    }
}
