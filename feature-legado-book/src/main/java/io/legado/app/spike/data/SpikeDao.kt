package io.legado.app.spike.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface SpikeDao {
    @Query("SELECT * FROM spike_item")
    fun all(): List<SpikeItem>

    @Insert
    fun insert(item: SpikeItem)
}
