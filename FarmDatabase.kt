package com.ah.virtualphonefarm.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction

/** Last server snapshot, one row per resource, for read-only display while offline. */
@Entity(tableName = "snapshots")
data class Snapshot(
    @PrimaryKey val kind: String,
    val server: String,
    val json: String,
)

@Dao
abstract class SnapshotDao {
    @Query("SELECT * FROM snapshots WHERE server = :server")
    abstract suspend fun load(server: String): List<Snapshot>

    @Query("DELETE FROM snapshots")
    abstract suspend fun clear()

    @Insert
    abstract suspend fun insert(rows: List<Snapshot>)

    @Transaction
    open suspend fun replace(rows: List<Snapshot>) {
        clear()
        insert(rows)
    }
}

@Database(entities = [Snapshot::class], version = 1, exportSchema = false)
abstract class FarmDatabase : RoomDatabase() {
    abstract fun snapshots(): SnapshotDao
}
