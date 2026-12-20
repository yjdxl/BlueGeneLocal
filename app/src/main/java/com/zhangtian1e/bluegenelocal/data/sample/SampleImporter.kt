package com.zhangtian1e.bluegenelocal.data.sample

import com.zhangtian1e.bluegenelocal.data.local.*
import com.zhangtian1e.bluegenelocal.data.model.QuestionJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 冷启动时处理内置示例题库：
 * - 题库仍存在且内置版本有更新：覆盖更新（保持原有行为）；
 * - 题库不存在：仅首次安装（[ensure] 的 freshInstall = true）时写入；
 *   用户主动删除示例题库后，后续冷启动不再自动补回；
 * - 题库已是最新版本：不做任何处理。
 */
object SampleImporter {
    suspend fun ensure(db: AppDatabase, freshInstall: Boolean = false) = withContext(Dispatchers.IO) {
        val m = SampleBank.manifest
        val existing = db.bankDao().byKey(m.id)
        if (existing != null && existing.version >= m.version) return@withContext
        if (existing == null && !freshInstall) return@withContext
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
