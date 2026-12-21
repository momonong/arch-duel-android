package me.momonong.archduel

import me.momonong.archduel.engine.*
import org.junit.Assert.*
import org.junit.Test

class WorldGuideTest {
    @Test fun tasksChangeWithTheActionAndLeaveTheDecisionToThePlayer() {
        val start = FlowerMill.start()
        assertNotEquals(start.guide()?.task, start.sort(0).guide()?.task)
        val order = MillAudit.start()
        val checked = order.flag(0)
        assertNotEquals(order.guide(), checked.guide())
        assertNull(checked.fit(order.order()).submit().guide())
        val before = PortFund.start(1)
        assertTrue(before.guide()!!.task.contains(PortFund.RESERVE.toString()))
        assertNotEquals(before.guide(), before.lock(0).guide())
        assertEquals(before.guide(), before.help().guide())
    }

    @Test fun liftCluesUseTheActualHandEvenAfterReload() {
        var r = RuneVault.start()
        repeat(30) {
            r = r.newLift()
            while (r.stage() == RuneVault.Stage.CARGO) {
                val hint = requireNotNull(r.guide())
                assertTrue(hint.second.contains("${r.target()} − ${r.current()}"))
                assertFalse(hint.second.contains("＝"))
                assertEquals(hint, RuneVault.restore(r.encode()).guide())
                r = r.ask(r.target() - r.current())
            }
            assertTrue(r.guide()!!.task.contains("另一箱"))
            r = r.load(r.noted(r.target() - r.current()))
            assertNull(r.guide())
        }
    }
}
