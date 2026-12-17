package com.bartku.portsidemobile.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [HostEntity::class], version = 1, exportSchema = true)
abstract class PortsideDatabase : RoomDatabase() {
    abstract fun hostDao(): HostDao

    companion object {
        private const val DATABASE_NAME = "portside.db"

        fun create(context: Context): PortsideDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PortsideDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
