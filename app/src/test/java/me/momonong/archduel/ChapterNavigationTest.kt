package me.momonong.archduel

import me.momonong.archduel.engine.CaseLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterNavigationTest {
    @Test fun onlyNewProfilesAutoStartTheTutorial() {
        assertEquals(true, shouldAutoStartTutorial(active = false, seenBefore = false, hasProfile = false))
        assertEquals(false, shouldAutoStartTutorial(active = false, seenBefore = false, hasProfile = true))
        assertEquals(false, shouldAutoStartTutorial(active = true, seenBefore = false, hasProfile = false))
        assertEquals(false, shouldAutoStartTutorial(active = false, seenBefore = true, hasProfile = false))
    }

    @Test fun freshInstallOpensLobby() {
        val navigation = ChapterNavigation.restore("", "", false, false)
        assertEquals(ChapterScreen.LOBBY, navigation.screen)
        assertNull(navigation.recent)
    }

    @Test fun legacySaveStillOpensThePreviouslyActiveMode() {
        val duel = ChapterNavigation.restore("", "", false, true)
        val expedition = ChapterNavigation.restore("", "", true, true)
        assertEquals(ChapterScreen.DUEL, duel.screen)
        assertEquals(ChapterScreen.EXPEDITION, expedition.screen)
    }

    @Test fun returningToLobbyKeepsLatestCaseAcrossRestart() {
        val start = ChapterNavigation.restore("moe", "", false, true)
        val lobby = start.open(ChapterScreen.MARKET).open(ChapterScreen.LOBBY)
        assertEquals(ChapterScreen.LOBBY, lobby.screen)
        assertEquals(ChapterScreen.MARKET, lobby.recent)
        val restored = ChapterNavigation.restore(lobby.screen.id, lobby.recent!!.id, false, true)
        assertEquals(lobby, restored)
    }

    @Test fun unknownRecentCannotHideAnActiveMode() {
        val active = ChapterNavigation.restore("expedition", "invalid", false, false)
        assertEquals(ChapterScreen.EXPEDITION, active.screen)
        assertEquals(ChapterScreen.EXPEDITION, active.recent)
    }

    @Test fun towerReopensWithoutReplacingCampaignShortcut() {
        val lobby = ChapterNavigation(ChapterScreen.LOBBY, ChapterScreen.BASELINE)
        val tower = lobby.open(ChapterScreen.TOWER)
        assertEquals(ChapterScreen.BASELINE, tower.recent)
        val resumed = ChapterNavigation.restore("tower", "baseline", false, false)
        assertEquals(tower, resumed)
        assertEquals(lobby, resumed.open(ChapterScreen.LOBBY))
    }

    @Test fun playableWorldsResumeWithoutDisplacingTheLastCampaignCase() {
        val home = ChapterNavigation(ChapterScreen.LOBBY, ChapterScreen.KV)
        for (id in listOf("flower-mill", "port-fund", "rune-vault")) {
            val restored = ChapterNavigation.restore(id, "kv", false, false)
            assertEquals(id, restored.screen.id)
            assertEquals(home.open(restored.screen), restored)
            assertEquals(home, restored.open(ChapterScreen.LOBBY))
        }
    }

    @Test fun fieldChaptersHaveSeparatePersistentRoutes() {
        val kv = ChapterNavigation.restore("kv", "", false, false)
        val friction = kv.open(ChapterScreen.FRICTION).open(ChapterScreen.LOBBY)
        assertEquals(ChapterScreen.KV, kv.screen)
        assertEquals(ChapterScreen.FRICTION, friction.recent)
        assertEquals(ChapterScreen.FRICTION, ChapterScreen.fromId("friction"))
    }

    @Test fun everyPlayableLessonCanOpenFromItsMapEntry() {
        val playable = CaseLibrary.chapters().flatMap { it.lessons() }.filter { it.playable() }
        assertEquals(setOf("samples", "reduction", "baseline", "moe", "kv", "market", "friction",
                "spatial", "kernel", "skip", "detection", "oscillation", "institution", "valuation", "news-impact", "backtest", "drawdown"),
            playable.map { it.id() }.toSet())
        assertEquals(playable.map { it.screenId() }, playable.map { ChapterScreen.fromId(it.screenId())?.id })
    }

    @Test fun dataChapterRetainsTheSharedScreenOnReturnAndRestart() {
        val lobby = ChapterNavigation.restore("baseline", "moe", false, false).open(ChapterScreen.LOBBY)
        assertEquals(ChapterScreen.BASELINE, lobby.recent)
        assertEquals(lobby, ChapterNavigation.restore("cases", "baseline", false, false))
    }
}
