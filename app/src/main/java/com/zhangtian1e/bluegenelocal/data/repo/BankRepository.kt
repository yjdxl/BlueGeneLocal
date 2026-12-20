package com.zhangtian1e.bluegenelocal.data.repo

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.zhangtian1e.bluegenelocal.data.local.*
import com.zhangtian1e.bluegenelocal.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.random.Random

@Serializable
data class BackupRecord(
    val bankKey: String, val qid: String, val mode: String,
    val isCorrect: Boolean, val userAnswerJson: String, val ts: Long,
    /** 导出时所选的选项文本；恢复备份时按文本重新定位当前（可能已乱序）的选项。旧版备份无此字段。 */
    val selectedTexts: List<String> = emptyList(),
)
@Serializable
data class BackupWrong(val bankKey: String, val qid: String, val wrongCount: Int,
                       val correctStreak: Int, val resolved: Boolean, val lastTs: Long)
@Serializable
data class BackupMark(val bankKey: String, val qid: String, val ts: Long)

/** 某题最近一次已保存的作答，用于重新进入练习页时恢复界面。 */
data class SavedAnswer(val selected: List<String>, val isCorrect: Boolean)

@Serializable
data class BackupData(
    val app: String = "BlueGeneLocal",
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val records: List<BackupRecord> = emptyList(),
    val wrongs: List<BackupWrong> = emptyList(),
    val favorites: List<BackupMark> = emptyList(),
    val slashed: List<BackupMark> = emptyList(),
    val progress: Map<String, Int> = emptyMap(),
)

class BankRepository(private val context: Context) {
    private val db = AppDatabase.get(context)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    val banks: Flow<List<BankEntity>> = db.bankDao().observeAll()
    val wrongs: Flow<List<WrongEntity>> = db.wrongDao().observeActive()
    val favorites: Flow<List<FavoriteEntity>> = db.favDao().observeAll()

    fun slashesOf(bankKey: String) = db.slashDao().observeByBank(bankKey)
    fun questionsOf(bankKey: String) = db.questionDao().observeByBank(bankKey)

    // ---------- 题库读取 ----------
    suspend fun loadQuestions(bankKey: String): List<Question> = withContext(Dispatchers.IO) {
        db.questionDao().byBank(bankKey).map { it.toModel() }
    }

    suspend fun bank(bankKey: String): BankEntity? = db.bankDao().byKey(bankKey)

    private fun QuestionEntity.toModel() = Question(
        bankKey = bankKey, qid = qid, seq = seq,
        type = QuestionType.from(type), stem = stem,
        options = json.decodeFromString(optionsJson),
        answer = json.decodeFromString(answerJson),
        analysis = analysis,
    )

    suspend fun questionsByIds(bankKey: String, qids: Set<String>): List<Question> =
        loadQuestions(bankKey).filter { it.qid in qids }

    // ---------- ZIP 导入 ----------
    sealed class ImportResult {
        data class Success(val name: String, val count: Int) : ImportResult()
        data class Duplicate(val name: String) : ImportResult()
        data class Error(val message: String) : ImportResult()
    }

    /** @param overwrite 重复导入时 true=覆盖 false=跳过；首次导入忽略 */
    suspend fun importZip(uri: Uri, overwrite: Boolean): ImportResult = withContext(Dispatchers.IO) {
        try {
            val tmpDir = File(context.cacheDir, "import_${System.currentTimeMillis()}")
            tmpDir.mkdirs()
            // 解压（防 Zip Slip）
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val out = File(tmpDir, entry.name)
                        if (!out.canonicalPath.startsWith(tmpDir.canonicalPath)) {
                            return@withContext ImportResult.Error("非法的 ZIP 路径")
                        }
                        if (entry.isDirectory) out.mkdirs()
                        else {
                            out.parentFile?.mkdirs()
                            out.outputStream().use { zis.copyTo(it) }
                        }
                        entry = zis.nextEntry
                    }
                }
            } ?: return@withContext ImportResult.Error("无法读取文件")

            val manifestFile = File(tmpDir, "manifest.json")
            val questionsFile = File(tmpDir, "questions.json")
            if (!manifestFile.exists() || !questionsFile.exists()) {
                tmpDir.deleteRecursively()
                return@withContext ImportResult.Error("ZIP 中缺少 manifest.json 或 questions.json")
            }
            val manifest = json.decodeFromString<BankManifest>(manifestFile.readText())
            val list = json.decodeFromString<List<QuestionJson>>(questionsFile.readText())
            if (list.isEmpty()) {
                tmpDir.deleteRecursively()
                return@withContext ImportResult.Error("questions.json 中没有题目")
            }
            val exists = db.bankDao().byKey(manifest.id) != null
            if (exists && !overwrite) {
                tmpDir.deleteRecursively()
                return@withContext ImportResult.Duplicate(manifest.name)
            }

            db.bankDao().upsert(BankEntity(
                bankKey = manifest.id, name = manifest.name, description = manifest.description,
                version = manifest.version, author = manifest.author, questionCount = list.size,
                importedAt = System.currentTimeMillis(),
                lastIndex = if (exists) db.bankDao().byKey(manifest.id)?.lastIndex ?: -1 else -1,
            ))
            db.questionDao().deleteByBank(manifest.id)
            db.questionDao().insertAll(list.mapIndexed { i, q ->
                QuestionEntity(
                    bankKey = manifest.id, qid = q.id, seq = i, type = q.type.uppercase(),
                    stem = q.stem, optionsJson = json.encodeToString(q.options),
                    answerJson = json.encodeToString(q.answer), analysis = q.analysis,
                )
            })
            tmpDir.deleteRecursively()
            ImportResult.Success(manifest.name, list.size)
        } catch (e: Exception) {
            ImportResult.Error("导入失败：${e.message}")
        }
    }

    suspend fun deleteBank(bankKey: String) = withContext(Dispatchers.IO) {
        db.bankDao().delete(bankKey)
        db.questionDao().deleteByBank(bankKey)
    }

    // ---------- 答题与错题闭环 ----------
    suspend fun recordAnswer(bankKey: String, qid: String, mode: String,
                             isCorrect: Boolean, userAnswer: List<String>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.recordDao().insert(AnswerRecordEntity(
            bankKey = bankKey, qid = qid, mode = mode, isCorrect = isCorrect,
            userAnswerJson = json.encodeToString(userAnswer), ts = now,
        ))
        val old = db.wrongDao().find(bankKey, qid)
        if (!isCorrect) {
            db.wrongDao().upsert(WrongEntity(
                bankKey = bankKey, qid = qid,
                wrongCount = (old?.wrongCount ?: 0) + 1,
                correctStreak = 0, resolved = false, lastTs = now,
            ))
        } else if (old != null && !old.resolved) {
            db.wrongDao().upsert(old.copy(
                correctStreak = old.correctStreak + 1, resolved = true, lastTs = now,
            ))
        }
    }

    suspend fun saveLastIndex(bankKey: String, index: Int) = db.bankDao().updateLastIndex(bankKey, index)

    // ---------- 冷启动全局选项乱序 ----------

    /**
     * 把全部题库中所有题目的选项随机重排一次，并同步重映射正确答案与历史作答记录，
     * 使“靠选项位置记答案”失效，同时保证判分、练习恢复、错题本等仍指向原来的选项内容。
     * 每个选项数 ≥ 2 的题目都会得到与当前排列不同的新顺序（单选项题目保持不变）。
     *
     * @return 实际被重排的题目数量
     */
    suspend fun shuffleAllOptions(random: Random = Random.Default): Int = withContext(Dispatchers.IO) {
        db.withTransaction {
            val questions = db.questionDao().all()
            if (questions.isEmpty()) return@withTransaction 0

            val recordsByQuestion = db.recordDao().all().groupBy { it.bankKey to it.qid }
            val changedQuestions = ArrayList<QuestionEntity>()
            val changedRecords = ArrayList<AnswerRecordEntity>()

            for (q in questions) {
                val oldOptions = decodeStringList(q.optionsJson) ?: continue
                if (oldOptions.size < 2) continue
                val oldAnswer = decodeStringList(q.answerJson).orEmpty()

                // 随机洗牌，并保证新顺序与当前顺序不同，让每次冷启动都真正“乱序”。
                val identity = oldOptions.indices.toList()
                var perm: List<Int>
                do {
                    perm = identity.shuffled(random)
                } while (perm == identity)

                val newPosOfOld = IntArray(oldOptions.size)
                perm.forEachIndexed { newPos, oldPos -> newPosOfOld[oldPos] = newPos }

                changedQuestions += q.copy(
                    optionsJson = json.encodeToString(perm.map { oldOptions[it] }),
                    answerJson = json.encodeToString(remapLetters(oldAnswer, newPosOfOld)),
                )

                // 历史作答记录里的字母同样属于旧顺序，需要一起重映射，否则“你的答案”和练习恢复会错位。
                recordsByQuestion[q.bankKey to q.qid]?.forEach { record ->
                    val oldSelected = decodeStringList(record.userAnswerJson) ?: return@forEach
                    val newSelected = remapLetters(oldSelected, newPosOfOld)
                    if (newSelected != oldSelected) {
                        changedRecords += record.copy(userAnswerJson = json.encodeToString(newSelected))
                    }
                }
            }

            if (changedQuestions.isNotEmpty()) db.questionDao().updateAll(changedQuestions)
            if (changedRecords.isNotEmpty()) db.recordDao().updateAll(changedRecords)
            changedQuestions.size
        }
    }

    private fun decodeStringList(raw: String): List<String>? =
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()

    private fun letterIndex(raw: String): Int {
        val normalized = raw.trim().uppercase()
        return if (normalized.length == 1) normalized[0] - 'A' else -1
    }

    /**
     * 按“旧选项下标 → 新选项下标”的映射重写字母；超出选项范围的异常字母原样保留。
     * 结果去重并排序，便于展示“正确答案：A、C”。
     */
    private fun remapLetters(letters: List<String>, newPosOfOld: IntArray): List<String> =
        letters.map { raw ->
            val oldIndex = letterIndex(raw)
            if (oldIndex in newPosOfOld.indices) ('A' + newPosOfOld[oldIndex]).toString() else raw
        }.distinct().sorted()

    /** 每题只取同一练习类型下最新一条记录，避免历史作答覆盖后来的答案。 */
    suspend fun latestAnswers(bankKey: String, mode: String): Map<String, SavedAnswer> =
        withContext(Dispatchers.IO) {
            db.recordDao().byBankAndModeDesc(bankKey, mode)
                .groupBy { it.qid }
                .mapValues { (_, records) ->
                    val latest = records.first()
                    SavedAnswer(
                        selected = json.decodeFromString(latest.userAnswerJson),
                        isCorrect = latest.isCorrect,
                    )
                }
        }

    suspend fun answeredCount(bankKey: String): Int = db.recordDao().answeredCount(bankKey)

    suspend fun slashedIds(bankKey: String): Set<String> =
        db.slashDao().all().filter { it.bankKey == bankKey }.map { it.qid }.toSet()

    suspend fun favIds(bankKey: String): Set<String> =
        db.favDao().all().filter { it.bankKey == bankKey }.map { it.qid }.toSet()

    suspend fun activeWrongIds(bankKey: String): Set<String> =
        db.wrongDao().active().filter { it.bankKey == bankKey }.map { it.qid }.toSet()

    // ---------- 收藏 / 斩题 ----------
    suspend fun isFavorite(bankKey: String, qid: String) = db.favDao().exists(bankKey, qid)
    suspend fun toggleFavorite(bankKey: String, qid: String): Boolean {
        return if (db.favDao().exists(bankKey, qid)) {
            db.favDao().delete(bankKey, qid); false
        } else {
            db.favDao().insert(FavoriteEntity(bankKey, qid, System.currentTimeMillis())); true
        }
    }

    suspend fun isSlashed(bankKey: String, qid: String) = db.slashDao().exists(bankKey, qid)
    suspend fun toggleSlash(bankKey: String, qid: String): Boolean {
        return if (db.slashDao().exists(bankKey, qid)) {
            db.slashDao().delete(bankKey, qid); false
        } else {
            db.slashDao().insert(SlashEntity(bankKey, qid, System.currentTimeMillis())); true
        }
    }
    suspend fun unslash(bankKey: String, qid: String) = db.slashDao().delete(bankKey, qid)

    // ---------- 数据管理 ----------
    suspend fun clearRecords() = withContext(Dispatchers.IO) {
        db.recordDao().clear()
        db.wrongDao().clear()
        db.bankDao().all().forEach { db.bankDao().updateLastIndex(it.bankKey, -1) }
    }

    suspend fun exportBackup(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val questionMap = db.questionDao().all().associateBy { it.bankKey to it.qid }
            val data = BackupData(
                records = db.recordDao().all().map { record ->
                    val options = questionMap[record.bankKey to record.qid]
                        ?.let { decodeStringList(it.optionsJson) }.orEmpty()
                    val letters = decodeStringList(record.userAnswerJson).orEmpty()
                    val texts = letters.map { raw ->
                        val index = letterIndex(raw)
                        if (index in options.indices) options[index] else null
                    }
                    val selectedTexts = if (letters.isNotEmpty() && texts.all { it != null }) {
                        texts.filterNotNull()
                    } else emptyList()
                    BackupRecord(
                        record.bankKey, record.qid, record.mode, record.isCorrect,
                        record.userAnswerJson, record.ts, selectedTexts,
                    )
                },
                wrongs = db.wrongDao().all().map { BackupWrong(it.bankKey, it.qid, it.wrongCount, it.correctStreak, it.resolved, it.lastTs) },
                favorites = db.favDao().all().map { BackupMark(it.bankKey, it.qid, it.ts) },
                slashed = db.slashDao().all().map { BackupMark(it.bankKey, it.qid, it.ts) },
                progress = db.bankDao().all().associate { it.bankKey to it.lastIndex },
            )
            val text = Json { prettyPrint = true }.encodeToString(data)
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                ?: throw IllegalStateException("无法写入文件")
            data.records.size
        }
    }

    /**
     * 备份里的作答记录按“导出时所选的选项文本”重新定位到当前（可能已乱序）的选项位置；
     * 旧版备份没有该字段或文本匹配不到（题库已更新）时，退回使用备份中的原始字母。
     */
    private fun relocateUserAnswer(record: BackupRecord, question: QuestionEntity?): String {
        if (record.selectedTexts.isEmpty() || question == null) return record.userAnswerJson
        val options = decodeStringList(question.optionsJson) ?: return record.userAnswerJson
        val used = BooleanArray(options.size)
        val letters = ArrayList<String>()
        for (text in record.selectedTexts) {
            val index = options.indices.firstOrNull { !used[it] && options[it] == text }
                ?: return record.userAnswerJson
            used[index] = true
            letters += ('A' + index).toString()
        }
        return json.encodeToString(letters.sorted())
    }

    suspend fun importBackup(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                ?: throw IllegalStateException("无法读取文件")
            val data = json.decodeFromString<BackupData>(text)
            val questionMap = db.questionDao().all().associateBy { it.bankKey to it.qid }
            db.recordDao().clear()
            data.records.forEach {
                val userAnswerJson = relocateUserAnswer(it, questionMap[it.bankKey to it.qid])
                db.recordDao().insert(AnswerRecordEntity(bankKey = it.bankKey, qid = it.qid, mode = it.mode,
                    isCorrect = it.isCorrect, userAnswerJson = userAnswerJson, ts = it.ts))
            }
            db.wrongDao().clear()
            data.wrongs.forEach {
                db.wrongDao().upsert(WrongEntity(it.bankKey, it.qid, it.wrongCount, it.correctStreak, it.resolved, it.lastTs))
            }
            db.favDao().clear()
            data.favorites.forEach { db.favDao().insert(FavoriteEntity(it.bankKey, it.qid, it.ts)) }
            data.slashed.forEach { db.slashDao().insert(SlashEntity(it.bankKey, it.qid, it.ts)) }
            data.progress.forEach { (k, v) -> if (db.bankDao().byKey(k) != null) db.bankDao().updateLastIndex(k, v) }
            data.records.size
        }
    }
}
