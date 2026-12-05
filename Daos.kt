package com.example.leaf.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Update
    suspend fun update(user: UserEntity)

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun findById(userId: Long): UserEntity?

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Query("UPDATE users SET role = :newRole WHERE id = :userId")
    suspend fun updateRole(userId: Long, newRole: String)
}

@Dao
interface ScanHistoryDao {
    @Insert
    suspend fun insert(scan: ScanRecordEntity): Long

    @Delete
    suspend fun delete(scan: ScanRecordEntity)

    @Query("DELETE FROM scan_history WHERE id = :scanId")
    suspend fun deleteById(scanId: Long)

    @Query("SELECT * FROM scan_history WHERE userId = :userId ORDER BY timestamp DESC")
    fun observeUserScans(userId: Long): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_history ORDER BY timestamp DESC")
    fun observeAllScans(): Flow<List<ScanRecordEntity>>

    @Query("SELECT COUNT(*) FROM scan_history WHERE userId = :userId")
    suspend fun countUserScans(userId: Long): Int

    @Query("SELECT * FROM scan_history WHERE userId = :userId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestUserScan(userId: Long): ScanRecordEntity?

    @Query("SELECT COUNT(*) FROM scan_history")
    suspend fun countAllScans(): Int
}

@Dao
interface AiModelHolderDao {
    @Insert
    suspend fun insert(model: AiModelHolderEntity): Long

    @Delete
    suspend fun delete(model: AiModelHolderEntity)

    @Query("SELECT * FROM ai_models ORDER BY isActive DESC, createdAt DESC")
    fun observeAllModels(): Flow<List<AiModelHolderEntity>>

    @Query("SELECT * FROM ai_models WHERE isActive = 1 LIMIT 1")
    fun observeActiveModel(): Flow<AiModelHolderEntity?>

    @Query("SELECT * FROM ai_models WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveModel(): AiModelHolderEntity?

    @Query("SELECT COUNT(*) FROM ai_models")
    suspend fun countModels(): Int

    @Query("DELETE FROM ai_models")
    suspend fun deleteAllModels()

    @Query("UPDATE ai_models SET isActive = 0")
    suspend fun clearAllActive()

    @Query("UPDATE ai_models SET isActive = 1 WHERE id = :modelId")
    suspend fun setActiveById(modelId: Long)

    @Transaction
    suspend fun activateModel(modelId: Long) {
        clearAllActive()
        setActiveById(modelId)
    }
}
