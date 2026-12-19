package com.zhangtian1e.bluegenelocal.ui.mine

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/**
 * 把 assets 内置的《题库 ZIP 制作规范》复制到缓存共享目录，
 * 通过 FileProvider 调起系统分享面板（可发送到微信/保存到网盘等）。
 */
fun shareQuestionBankSpec(context: Context) {
    runCatching {
        val out = File(context.cacheDir, "shared/BlueGeneLocal_题库ZIP制作规范.md")
        out.parentFile?.mkdirs()
        context.assets.open("question_bank_spec.md").use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
        val send = Intent(Intent.ACTION_SEND).apply {
            // 以文件形式分享（微信会作为文档发送，而不是粘贴为文本）
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "BlueGeneLocal 题库 ZIP 制作规范")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "分享题库制作规范"))
    }.onFailure {
        Toast.makeText(context, "分享失败：${it.message}", Toast.LENGTH_SHORT).show()
    }
}
