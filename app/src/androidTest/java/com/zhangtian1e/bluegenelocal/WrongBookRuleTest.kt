package com.zhangtian1e.bluegenelocal

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zhangtian1e.bluegenelocal.data.local.AppDatabase
import com.zhangtian1e.bluegenelocal.data.local.WrongEntity
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WrongBookRuleTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val db = AppDatabase.get(app)
    private val repo = BankRepository(app)

    @Test
    fun singleCorrectRemovesWrongAndLaterWrongReAddsIt() = runBlocking {
        val key = "wrong-rule-${System.nanoTime()}"
        val qid = "q1"
        try {
            repo.recordAnswer(key, qid, "wrong", false, listOf("A"))
            assertTrue(qid in repo.activeWrongIds(key))

            repo.recordAnswer(key, qid, "wrong", true, listOf("B"))
            val removed = db.wrongDao().find(key, qid)
            assertNotNull(removed)
            assertEquals(1, removed!!.correctStreak)
            assertTrue(removed.resolved)
            assertFalse(qid in repo.activeWrongIds(key))

            repo.recordAnswer(key, qid, "wrong", false, listOf("A"))
            val restored = db.wrongDao().find(key, qid)
            assertNotNull(restored)
            assertFalse(restored!!.resolved)
            assertEquals(0, restored.correctStreak)
            assertTrue(qid in repo.activeWrongIds(key))
        } finally {
            db.wrongDao().upsert(WrongEntity(key, qid, 0, 1, true, System.currentTimeMillis()))
        }
    }

    @Test
    fun legacySingleCorrectEntryIsExcludedByNewRule() = runBlocking {
        val key = "wrong-legacy-${System.nanoTime()}"
        val qid = "q1"
        try {
            // 旧版“连对 2 次移出”可能留下 correctStreak=1、resolved=false 的数据。
            db.wrongDao().upsert(WrongEntity(key, qid, 1, 1, false, System.currentTimeMillis()))

            assertFalse(qid in repo.activeWrongIds(key))
            assertTrue(repo.wrongs.first().none { it.bankKey == key && it.qid == qid })
        } finally {
            db.wrongDao().upsert(WrongEntity(key, qid, 1, 1, true, System.currentTimeMillis()))
        }
    }
}
