package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.EqubCashier
import com.example.data.model.PaymentLog
import kotlinx.coroutines.flow.Flow

@Dao
interface CashierDao {
    @Query("SELECT * FROM cashiers ORDER BY createdAt ASC")
    fun observeAllCashiers(): Flow<List<EqubCashier>>

    @Query("SELECT * FROM cashiers ORDER BY createdAt ASC")
    suspend fun getAllCashiersOnce(): List<EqubCashier>

    @Query("SELECT * FROM cashiers WHERE id = :id LIMIT 1")
    suspend fun getCashierById(id: Long): EqubCashier?

    @Query("SELECT * FROM cashiers WHERE LOWER(TRIM(username)) = LOWER(TRIM(:username)) LIMIT 1")
    suspend fun findByUsername(username: String): EqubCashier?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCashier(cashier: EqubCashier): Long

    @Update
    suspend fun updateCashier(cashier: EqubCashier)

    @Delete
    suspend fun deleteCashier(cashier: EqubCashier)
}

@Dao
interface PaymentLogDao {
    @Query("SELECT * FROM payment_logs ORDER BY timestamp DESC")
    fun observeAllLogs(): Flow<List<PaymentLog>>

    @Query("SELECT * FROM payment_logs ORDER BY timestamp DESC")
    suspend fun getAllLogsOnce(): List<PaymentLog>

    @Insert
    suspend fun insertLog(log: PaymentLog): Long

    @Insert
    suspend fun insertLogs(logs: List<PaymentLog>)
}
