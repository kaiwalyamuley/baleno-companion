package com.baleno.companion.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Trip::class, TrackPoint::class, MaintenanceItem::class, FuelEntry::class],
    version = 1,
    // Two editions build in parallel and would race on the same schema JSON file.
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trips(): TripDao
    abstract fun points(): TrackPointDao
    abstract fun maintenance(): MaintenanceDao
    abstract fun fuel(): FuelDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "baleno.db")
                // WAL survives sudden power loss (ignition off) far better than the rollback journal.
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
