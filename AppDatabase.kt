package com.example.leaf.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import java.security.MessageDigest

@Database(
    entities = [
        UserEntity::class,
        ScanRecordEntity::class,
        AiModelHolderEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun scanHistoryDao(): ScanHistoryDao
    abstract fun aiModelHolderDao(): AiModelHolderDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cropguard_leaf.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun hashPassword(rawPassword: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest(rawPassword.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        suspend fun ensureSeeded(db: AppDatabase) {
            val userDao = db.userDao()
            if (userDao.countUsers() == 0) {
                userDao.insert(
                    UserEntity(
                        fullName = "Priyanshu Patro",
                        email = "priyanshupatro1710@gmail.com",
                        passwordHash = hashPassword("priyanshu"),
                        role = "ADMIN",
                        preferredState = "Madhya Pradesh"
                    )
                )
            }
        }
    }
}
