package com.zhangtian1e.bluegenelocal

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zhangtian1e.bluegenelocal.data.local.AppDatabase
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.data.sample.SampleBank
import com.zhangtian1e.bluegenelocal.data.sample.SampleImporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SampleBankPersistenceTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val db = AppDatabase.get(app)
    private val repo = BankRepository(app)
    private val sampleId = SampleBank.manifest.id

    private suspend fun restoreSampleForOtherTests() {
        repo.deleteBank(sampleId)
        SampleImporter.ensure(db, freshInstall = true)
    }

    @Test
    fun freshInstallSeedsSampleBankAndDeletedBankIsNotResurrected() = runBlocking {
        try {
            repo.deleteBank(sampleId)

            // 全新安装首次冷启动：写入示例题库
            SampleImporter.ensure(db, freshInstall = true)
            val seeded = repo.bank(sampleId)
            assertNotNull("首次安装应写入内置示例题库", seeded)
            assertEquals(SampleBank.questions.size, seeded!!.questionCount)
            assertEquals(SampleBank.questions.size, db.questionDao().countByBank(sampleId))

            // 用户删除示例题库后再次冷启动（非首次安装）：不应凭空出现
            repo.deleteBank(sampleId)
            SampleImporter.ensure(db, freshInstall = false)
            assertNull("删除后的示例题库不应在冷启动时恢复", repo.bank(sampleId))
            assertEquals(0, db.questionDao().countByBank(sampleId))

            // 再启动一次也一样
            SampleImporter.ensure(db, freshInstall = false)
            assertNull(repo.bank(sampleId))

            // 示例题库仍存在时再次冷启动：保持不变，不重复写入
            SampleImporter.ensure(db, freshInstall = true)
            SampleImporter.ensure(db, freshInstall = false)
            assertEquals(SampleBank.questions.size, db.questionDao().countByBank(sampleId))
        } finally {
            restoreSampleForOtherTests()
        }
    }

    @Test
    fun existingOutdatedSampleBankStillGetsUpgraded() = runBlocking {
        try {
            repo.deleteBank(sampleId)
            SampleImporter.ensure(db, freshInstall = true)
            val current = repo.bank(sampleId)
            assertNotNull(current)

            // 模拟旧版本的内置题库：版本号更低且题目缺失
            db.bankDao().upsert(current!!.copy(version = 1, lastIndex = 3))
            db.questionDao().deleteByBank(sampleId)
            assertEquals(0, db.questionDao().countByBank(sampleId))

            // 非首次安装，但内置题库仍存在且版本落后：应覆盖升级（保持原有行为）
            SampleImporter.ensure(db, freshInstall = false)
            val upgraded = repo.bank(sampleId)
            assertNotNull("仍存在的旧版示例题库应被升级", upgraded)
            assertEquals(SampleBank.manifest.version, upgraded!!.version)
            assertEquals(SampleBank.questions.size, db.questionDao().countByBank(sampleId))
            assertEquals(-1, upgraded.lastIndex)
        } finally {
            restoreSampleForOtherTests()
        }
    }
}