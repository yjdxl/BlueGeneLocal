package com.zhangtian1e.bluegenelocal.data.model

import kotlinx.serialization.Serializable

/** 题型：仅支持纯文字单选 / 多选 */
enum class QuestionType(val label: String) {
    SINGLE("单选题"), MULTIPLE("多选题");

    companion object {
        fun from(raw: String): QuestionType = when {
            raw.equals("MULTIPLE", ignoreCase = true) -> MULTIPLE
            else -> SINGLE
        }
    }
}

/** 题库清单 manifest.json */
@Serializable
data class BankManifest(
    /** 题库唯一标识，重复导入同一 id 时按用户选择覆盖或跳过 */
    val id: String,
    val name: String,
    val version: Int = 1,
    val description: String = "",
    val author: String = "",
)

/** questions.json 中的单题。
 * stem/options/analysis 均为纯文字（不含 HTML、公式与图片）。
 * answer：SINGLE 为 ["A"]；MULTIPLE 为 ["A","C"]（全部正确字母）。
 */
@Serializable
data class QuestionJson(
    val id: String,
    val type: String,
    val stem: String,
    val options: List<String> = emptyList(),
    val answer: List<String> = emptyList(),
    val analysis: String = "",
)

/** 运行时题目模型 */
data class Question(
    val bankKey: String,
    val qid: String,
    val seq: Int,
    val type: QuestionType,
    val stem: String,
    val options: List<String>,
    val answer: List<String>,
    val analysis: String,
)

/** 判分工具 */
object Judge {
    /** 选项题判分：user 为选中的字母列表 */
    fun judgeOptions(type: QuestionType, user: List<String>, answer: List<String>): Boolean {
        val expect = answer.map { it.trim().uppercase() }.sorted()
        val actual = user.map { it.trim().uppercase() }.sorted()
        return expect == actual
    }

    fun optionLetters(count: Int): List<String> = (0 until count).map { ('A' + it).toString() }
}
