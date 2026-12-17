package com.yiqiu.shirohaquiz.state

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpgradeGuardTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private fun prefs(id: String) = ctx.getSharedPreferences(id, 0)
    @Test fun upgradeRollbackAndRetry() {
        val p = prefs("shiroha_quiz_native")
        UpgradeGuard.clear(ctx)
        p.edit().clear().putString("banks","[]").putString("study_records","[{}]")
            .putLong("timestamp",99L).putStringSet("flags",setOf("A")).commit()
        UpgradeGuard.run(ctx,19) {}
        val before = p.all
        assertTrue(runCatching { UpgradeGuard.run(ctx,20) {
            p.edit().clear().commit()
            error("simulated")
        } }.isFailure)
        assertEquals(before,p.all)
        UpgradeGuard.run(ctx,20) { p.edit().putString("banks","[{}]").apply() }
        UpgradeGuard.run(ctx,20) {}
        assertEquals("[{}]",p.getString("banks",null))
        assertEquals("[{}]",p.getString("study_records",null))
        assertTrue(runCatching { UpgradeGuard.run(ctx,19) {} }.isFailure)
    }
    @Test fun interruptedUpgradeRecoversBeforeLoading() {
        UpgradeGuard.clear(ctx)
        prefs("quiz_upgrade_snapshot_1").edit().putString("study_records","[{}]").commit()
        prefs("quiz_upgrade_journal").edit().putInt("pending",1).putInt("entries",1).commit()
        val p = prefs("shiroha_quiz_native")
        p.edit().clear().putString("study_records","invalid").commit()
        UpgradeGuard.run(ctx,20) { assertEquals("[{}]", p.getString("study_records",null)) }
        UpgradeGuard.clear(ctx)
        assertTrue(prefs("quiz_upgrade_snapshot_1").all.isEmpty())
    }
    @Test fun malformedHistoryStopsBeforeRewrite() {
        UpgradeGuard.clear(ctx)
        val p = prefs("shiroha_quiz_native")
        p.edit().clear().putString("study_records","broken").commit()
        var called = false
        assertTrue(runCatching { UpgradeGuard.run(ctx,20) { called = true } }.isFailure)
        assertFalse(called)
        assertEquals("broken",p.getString("study_records",null))
    }
}
