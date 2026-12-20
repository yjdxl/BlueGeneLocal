package com.zhangtian1e.bluegenelocal.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "banks")
data class BankEntity(
    @PrimaryKey val bankKey: String,
    val name: String,
    val description: String,
    val version: Int,
    val author: String,
    val questionCount: Int,
    val importedAt: Long,
    /** 顺序练习模式记忆到的题目序号（seq），-1 表示未开始 */
    val lastIndex: Int = -1,
)

@Entity(tableName = "questions")
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankKey: String,
    val qid: String,
    val seq: Int,
    val type: String,
    val stem: String,
    val optionsJson: String,
    val answerJson: String,
    val analysis: String,
)

@Entity(tableName = "answer_records")
data class AnswerRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankKey: String,
    val qid: String,
    /** practice / exam / wrong */
    val mode: String,
    val isCorrect: Boolean,
    val userAnswerJson: String,
    val ts: Long,
)

@Entity(tableName = "wrong_questions", primaryKeys = ["bankKey", "qid"])
data class WrongEntity(
    val bankKey: String,
    val qid: String,
    val wrongCount: Int,
    val correctStreak: Int,
    /** true 表示已移出错题本（答对 1 次） */
    val resolved: Boolean,
    val lastTs: Long,
)

@Entity(tableName = "favorites", primaryKeys = ["bankKey", "qid"])
data class FavoriteEntity(
    val bankKey: String,
    val qid: String,
    val ts: Long,
)

@Entity(tableName = "slashed", primaryKeys = ["bankKey", "qid"])
data class SlashEntity(
    val bankKey: String,
    val qid: String,
    val ts: Long,
)
