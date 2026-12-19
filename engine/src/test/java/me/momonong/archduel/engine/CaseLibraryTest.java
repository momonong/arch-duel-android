package me.momonong.archduel.engine;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class CaseLibraryTest {
    private final CaseLibrary.Clue routing = new CaseLibrary.Clue("r", "moe", "router.log", "L12–L14",
            "排隊", Arrays.asList("Top-K", "熱點"), "同卡請求數 16，另外三組各 2。");
    private final List<CaseLibrary.Clue> corpus = Arrays.asList(routing,
            new CaseLibrary.Clue("m", "market", "撮合紀錄", "逐筆 §2", "撮合", Arrays.asList("熱點"), "當日成交量 16 張。"),
            new CaseLibrary.Clue("d", "moe", "電表", "讀值 §1", "供電", Arrays.asList("溫度"), "機房溫度正常。"));

    @Test public void lookupRetainsOriginalCitationAndCombinesScopeTagPhenomenonAndWords() {
        assertEquals(Arrays.asList(routing), CaseLibrary.search(corpus, "moe", "ＴＯＰ－Ｋ 請求", "排隊", "熱點"));
        assertTrue(CaseLibrary.search(corpus, "market", "top-k", "", "").isEmpty());
        assertTrue(CaseLibrary.search(corpus, "moe", "電表", "排隊", "").isEmpty());
        assertTrue(CaseLibrary.search(corpus, "moe", "未記載的設備", "", "").isEmpty());
        assertEquals(2, CaseLibrary.search(corpus, "", "", "", "熱點").size());
        assertEquals("L12–L14", CaseLibrary.search(corpus, "moe", "router.log", "", "").get(0).paragraph());
        assertEquals(Arrays.asList(routing), CaseLibrary.search(corpus, "ch4", "ＴＯＰ－Ｋ", "", ""));
        assertTrue(CaseLibrary.search(corpus, "tape", "top-k", "", "").isEmpty());
    }

    @Test public void directoryHasStableUniqueIdsAndRoutesForPlayableEntries() {
        Set<String> chapters = new HashSet<>(), lessons = new HashSet<>(), playable = new HashSet<>();
        for (CaseLibrary.Chapter c : CaseLibrary.chapters()) {
            assertTrue(chapters.add(c.id()));
            assertFalse(c.lessons().isEmpty());
            for (CaseLibrary.Lesson l : c.lessons()) {
                assertTrue(lessons.add(l.id()));
                if (l.playable()) playable.add(l.id());
            }
        }
        for (int n = 1; n <= 8; n++) assertTrue(chapters.contains("ch" + n));
        assertEquals(new HashSet<>(Arrays.asList("samples", "reduction", "baseline", "moe", "kv", "market", "friction",
                "spatial", "kernel", "skip", "detection", "oscillation", "institution", "valuation", "news-impact", "backtest", "drawdown")), playable);
        assertEquals("moe-router", CaseLibrary.lesson("moe").presetId());
    }

    @Test public void dataLessonsShareOneSceneButKeepSeparateStableIds() {
        for (String id : Arrays.asList("samples", "reduction", "baseline")) {
            CaseLibrary.Lesson lesson = CaseLibrary.lesson(id);
            assertEquals(id, lesson.id());
            assertTrue(lesson.playable());
            assertEquals("baseline", lesson.screenId());
        }
        assertEquals(DataCase.STARTER_PRESET.id(), CaseLibrary.lesson("baseline").presetId());
        assertEquals("spatial", CaseLibrary.lesson("spatial").screenId());
        assertEquals("", CaseLibrary.lesson("rnn").screenId());
        assertEquals("moe", CaseLibrary.lesson("moe").screenId());
    }

    @Test public void dataTopicTagAndSourceStillFilterWithinTheChapter() {
        CaseLibrary.Clue drift = new CaseLibrary.Clue("data-holdout", "baseline", "sample.tsv", "L4",
                "Drift", List.of("Holdout"), "驗證資料來自不同批次。");
        List<CaseLibrary.Clue> mixed = List.of(drift, routing);
        assertEquals(List.of(drift), CaseLibrary.search(mixed, "ch1", "sample.tsv 批次", " ＤＲＩＦＴ ", "ＨＯＬＤＯＵＴ"));
        assertTrue(CaseLibrary.search(mixed, "ch4", "sample.tsv", "", "").isEmpty());
        assertTrue(CaseLibrary.search(mixed, "ch1", "sample.tsv", "Drift", "CV").isEmpty());
    }

    @Test public void unifiedCorpusPreservesSourceTextAndUniqueIds() {
        List<CaseLibrary.Clue> all = CaseLibrary.corpus();
        assertEquals(all.size(), all.stream().map(CaseLibrary.Clue::id).distinct().count());
        assertFalse(DataCase.clues().isEmpty());
        assertEquals(DataCase.clues(), CaseLibrary.search(all, "ch1", "", "", ""));
        assertTrue(all.containsAll(MoeCase.clues()));
        assertTrue(all.containsAll(MarketCase.clues()));
        for (FieldMission mission : FieldMission.values()) {
            var sources = CaseLibrary.search(all, mission.id, "", "", "");
            assertEquals(2, sources.size());
            assertEquals(mission.sourceA, sources.get(0).source());
            assertEquals(mission.clueA, sources.get(0).excerpt());
            assertEquals(mission.sourceB, sources.get(1).source());
            assertEquals(mission.clueB, sources.get(1).excerpt());
        }
    }
}
