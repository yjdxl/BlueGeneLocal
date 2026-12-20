package com.zhangtian1e.bluegenelocal.data.startup

import android.content.Context
import android.util.Log
import com.zhangtian1e.bluegenelocal.data.local.AppDatabase
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.data.sample.SampleImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * 进程级冷启动任务：同一个应用进程内只执行一次（Activity 重建不会重复执行，进程被杀后重新打开会再次执行）。
 *
 * 1. 首次安装时写入内置示例题库 / 已有内置题库时按内置版本升级（不会恢复用户已删除的示例题库）；
 * 2. 对全部题库中的所有题目做一次全局选项随机乱序。
 *
 * 界面在读取任何题库数据前先 [await] 本任务，避免乱序进行到一半时页面读到旧顺序。
 */
object AppStartup {
    private const val TAG = "BlueGeneLocal"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var task: Deferred<Unit>? = null

    fun ensureStarted(context: Context): Deferred<Unit> {
        task?.let { return it }
        return synchronized(this) {
            task ?: scope.async {
                val appContext = context.applicationContext
                try {
                    // 必须在打开数据库前判断：首次安装时数据库文件还不存在。
                    val freshInstall = !appContext.getDatabasePath(AppDatabase.NAME).exists()
                    SampleImporter.ensure(AppDatabase.get(appContext), freshInstall = freshInstall)
                    val shuffled = BankRepository(appContext).shuffleAllOptions()
                    Log.i(TAG, "冷启动全局选项乱序完成：$shuffled 题")
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    // 乱序失败不阻塞进入应用；保留原有数据，下次冷启动会再次尝试。
                    Log.e(TAG, "冷启动全局选项乱序失败", t)
                }
                Unit
            }.also { task = it }
        }
    }

    suspend fun await(context: Context) {
        ensureStarted(context).await()
    }
}