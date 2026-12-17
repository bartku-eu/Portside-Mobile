package com.bartku.portsidemobile.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [HostEntity::class, SnippetEntity::class, KnownHostEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class PortsideDatabase : RoomDatabase() {
    abstract fun hostDao(): HostDao
    abstract fun snippetDao(): SnippetDao
    abstract fun knownHostDao(): KnownHostDao

    companion object {
        private const val DATABASE_NAME = "portside.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE hosts ADD COLUMN relayHostId INTEGER")
                db.execSQL("ALTER TABLE hosts ADD COLUMN relayCommand TEXT NOT NULL DEFAULT 'wakeonlan {mac}'")
                db.execSQL("ALTER TABLE hosts ADD COLUMN powerSleepCommand TEXT NOT NULL DEFAULT 'sudo systemctl suspend'")
                db.execSQL("ALTER TABLE hosts ADD COLUMN powerRebootCommand TEXT NOT NULL DEFAULT 'sudo systemctl reboot'")
                db.execSQL("ALTER TABLE hosts ADD COLUMN powerPoweroffCommand TEXT NOT NULL DEFAULT 'sudo poweroff'")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS snippets (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "command TEXT NOT NULL, " +
                        "requiresEnter INTEGER NOT NULL" +
                        ")",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS known_hosts (" +
                        "host TEXT NOT NULL, " +
                        "port INTEGER NOT NULL, " +
                        "algorithm TEXT NOT NULL, " +
                        "fingerprint TEXT NOT NULL, " +
                        "publicKey TEXT NOT NULL, " +
                        "addedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(host, port)" +
                        ")",
                )
            }
        }

        fun create(context: Context): PortsideDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PortsideDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
