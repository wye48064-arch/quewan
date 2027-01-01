package io.legado.app.spike

import android.content.Context
import androidx.room.Room
import io.legado.app.spike.data.AppDatabase

/** 证明 room-runtime 生成代码可被正常编译引用。 */
object SpikeDbFactory {
    fun open(context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "spike.db").build()
}
