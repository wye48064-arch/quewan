package io.legado.app.spike.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "spike_item")
data class SpikeItem(
    @PrimaryKey val id: Long = 0,
    val title: String,
)
