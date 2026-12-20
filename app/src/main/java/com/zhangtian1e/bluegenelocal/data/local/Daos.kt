package com.zhangtian1e.bluegenelocal.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BankDao {
    @Query("SELECT * FROM banks ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<BankEntity>>

    @Query("SELECT * FROM banks ORDER BY importedAt DESC")
    suspend fun all(): List<BankEntity>

    @Query("SELECT * FROM banks WHERE bankKey = :key")
    suspend fun byKey(key: String): BankEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bank: BankEntity)

    @Query("UPDATE banks SET lastIndex = :idx WHERE bankKey = :key")
    suspend fun updateLastIndex(key: String, idx: Int)

    @Query("DELETE FROM banks WHERE bankKey = :key")
    suspend fun delete(key: String)
}

@Dao
interface QuestionDao {
    @Query("SELECT * FROM questions")
    suspend fun all(): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE bankKey = :key ORDER BY seq ASC")
    suspend fun byBank(key: String): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE bankKey = :key ORDER BY seq ASC")
    fun observeByBank(key: String): Flow<List<QuestionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<QuestionEntity>)

    @Update
    suspend fun updateAll(list: List<QuestionEntity>)

    @Query("DELETE FROM questions WHERE bankKey = :key")
    suspend fun deleteByBank(key: String)

    @Query("SELECT COUNT(*) FROM questions WHERE bankKey = :key")
    suspend fun countByBank(key: String): Int
}

@Dao
interface RecordDao {
    @Insert
    suspend fun insert(record: AnswerRecordEntity)

    @Update
    suspend fun updateAll(list: List<AnswerRecordEntity>)

    @Query("SELECT * FROM answer_records")
    suspend fun all(): List<AnswerRecordEntity>

    @Query("SELECT * FROM answer_records WHERE bankKey = :key AND mode = :mode ORDER BY ts DESC, id DESC")
    suspend fun byBankAndModeDesc(key: String, mode: String): List<AnswerRecordEntity>

    @Query("SELECT COUNT(DISTINCT qid) FROM answer_records WHERE bankKey = :key")
    suspend fun answeredCount(key: String): Int

    @Query("SELECT COUNT(DISTINCT qid) FROM answer_records")
    suspend fun answeredCountGlobal(): Int

    @Query("DELETE FROM answer_records")
    suspend fun clear()
}

@Dao
interface WrongDao {
    @Query("SELECT * FROM wrong_questions WHERE resolved = 0 AND correctStreak < 1 ORDER BY lastTs DESC")
    fun observeActive(): Flow<List<WrongEntity>>

    @Query("SELECT * FROM wrong_questions WHERE resolved = 0 AND correctStreak < 1 ORDER BY lastTs DESC")
    suspend fun active(): List<WrongEntity>

    @Query("SELECT * FROM wrong_questions WHERE bankKey = :bankKey AND qid = :qid")
    suspend fun find(bankKey: String, qid: String): WrongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WrongEntity)

    @Query("SELECT * FROM wrong_questions")
    suspend fun all(): List<WrongEntity>

    @Query("DELETE FROM wrong_questions")
    suspend fun clear()
}

@Dao
interface FavDao {
    @Query("SELECT * FROM favorites ORDER BY ts DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites")
    suspend fun all(): List<FavoriteEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE bankKey = :bankKey AND qid = :qid)")
    suspend fun exists(bankKey: String, qid: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE bankKey = :bankKey AND qid = :qid")
    suspend fun delete(bankKey: String, qid: String)

    @Query("DELETE FROM favorites")
    suspend fun clear()
}

@Dao
interface SlashDao {
    @Query("SELECT * FROM slashed")
    suspend fun all(): List<SlashEntity>

    @Query("SELECT * FROM slashed WHERE bankKey = :bankKey")
    fun observeByBank(bankKey: String): Flow<List<SlashEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM slashed WHERE bankKey = :bankKey AND qid = :qid)")
    suspend fun exists(bankKey: String, qid: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SlashEntity)

    @Query("DELETE FROM slashed WHERE bankKey = :bankKey AND qid = :qid")
    suspend fun delete(bankKey: String, qid: String)
}
