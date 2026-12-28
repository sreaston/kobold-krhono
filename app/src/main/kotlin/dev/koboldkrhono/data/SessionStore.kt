package dev.koboldkrhono.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Every shot is written as it arrives, so nothing is lost if the app is closed mid-session. */
class SessionStore(context: Context) : SQLiteOpenHelper(context, "sessions.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE session (id INTEGER PRIMARY KEY, name TEXT NOT NULL, bb_g REAL NOT NULL)")
        db.execSQL(
            """CREATE TABLE shot (
                session_id INTEGER NOT NULL REFERENCES session(id) ON DELETE CASCADE,
                number INTEGER NOT NULL,
                time INTEGER NOT NULL,
                velocity_mps REAL NOT NULL,
                raw_rof INTEGER NOT NULL,
                excluded INTEGER NOT NULL,
                PRIMARY KEY (session_id, number)
            )""",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Newest first. */
    fun load(): List<Session> {
        val shots = HashMap<Long, MutableList<Shot>>()
        readableDatabase.rawQuery(
            "SELECT session_id, number, time, velocity_mps, raw_rof, excluded FROM shot ORDER BY number", null,
        ).use { c ->
            while (c.moveToNext()) {
                shots.getOrPut(c.getLong(0)) { mutableListOf() } +=
                    Shot(c.getInt(1), c.getLong(2), c.getDouble(3), c.getInt(4), c.getInt(5) != 0)
            }
        }
        return readableDatabase.rawQuery("SELECT id, name, bb_g FROM session ORDER BY id DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Session(c.getLong(0), c.getString(1), c.getDouble(2), shots[c.getLong(0)].orEmpty()))
                }
            }
        }
    }

    fun saveSession(session: Session) {
        val values = ContentValues().apply {
            put("name", session.name)
            put("bb_g", session.bbMassGrams)
        }
        // Not REPLACE: that would delete the row first and cascade to its shots.
        if (writableDatabase.update("session", values, "id = ?", arrayOf("${session.id}")) == 0) {
            values.put("id", session.id)
            writableDatabase.insertOrThrow("session", null, values)
        }
    }

    fun saveShot(sessionId: Long, shot: Shot) {
        val values = ContentValues().apply {
            put("session_id", sessionId)
            put("number", shot.number)
            put("time", shot.timeMillis)
            put("velocity_mps", shot.velocityMps)
            put("raw_rof", shot.rawRateOfFire)
            put("excluded", if (shot.excluded) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("shot", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteSession(id: Long) {
        writableDatabase.delete("session", "id = ?", arrayOf("$id"))
    }
}
