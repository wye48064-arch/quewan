package io.legado.app.spike.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [SpikeItem::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun spikeDao(): SpikeDao
}
