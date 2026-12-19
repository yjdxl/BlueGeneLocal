package com.zhangtian1e.bluegenelocal.data.sample

import com.zhangtian1e.bluegenelocal.data.local.*
import com.zhangtian1e.bluegenelocal.data.model.QuestionJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 首次启动写入内置示例题库；版本号提升时覆盖更新内置题库并重置其刷题位置 */
object SampleImporter {
    suspend fun ensure(db: AppDatabase) = withContext(Dispatchers.IO) {
        val m = SampleBank.manifest
        val existing = db.bankDao().byKey(m.id)
        if (existing != null && existing.version >= m.version) return@withContext
        val json = Json { ignoreUnknownKeys = true }
        db.bankDao().upsert(BankEntity(
            bankKey = m.id, name = m.name, description = m.description, version = m.version,
            author = m.author, questionCount = SampleBank.questions.size,
            importedAt = existing?.importedAt ?: System.currentTimeMillis(),
            lastIndex = -1,
        ))
        db.questionDao().deleteByBank(m.id)
        db.questionDao().insertAll(SampleBank.questions.mapIndexed { i, q: QuestionJson ->
            QuestionEntity(
                bankKey = m.id, qid = q.id, seq = i, type = q.type,
                stem = q.stem, optionsJson = json.encodeToString(q.options),
                answerJson = json.encodeToString(q.answer), analysis = q.analysis,
            )
        })
    }
}
