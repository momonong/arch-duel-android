package me.momonong.archduel.engine;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class MoeCaseTest {
    @Test
    public void baselineTraceAccountsForEveryAssignmentAndTiming() {
        MoeCase.Metrics m = MoeCase.run(MoeCase.BASELINE);
        assertEquals(Arrays.asList(10, 11, 2, 1), m.expertAssignments());
        assertEquals(Arrays.asList(23, 1), m.rankAssignments());
        assertEquals(24, m.assignments());
        assertEquals(11, m.remoteRoutes());
        assertEquals(180_224, m.transferBytes());
        assertEquals(22, m.oneWayTransferUs());
        assertEquals(612, m.gpu0ComputeUs());
        assertEquals(84, m.gpu1ComputeUs());
        assertEquals(776, m.latencyUs());
        assertEquals(11_520L * 1024 * 1024 + 736 * 1024, m.peakVramBytes());
        assertEquals(12, m.qualityHits());

        CaseLibrary.Clue kernel = MoeCase.clues().stream()
                .filter(clue -> clue.id().equals(MoeCase.KERNEL_CLUE)).findFirst().get();
        assertEquals("moe", kernel.caseId());
        assertEquals("trace/batch-17/kernels", kernel.source());
        assertEquals("L04–L07", kernel.paragraph());
        assertTrue(kernel.excerpt().contains("GPU0  start=102 µs  end=714 µs"));
        assertTrue(kernel.excerpt().contains("GPU1  start=102 µs  end=186 µs"));
        assertTrue(kernel.excerpt().contains("combine waits until 714 µs"));
    }

    @Test
    public void diagnosisInterventionAndSourceAreIndependentlyRequired() {
        MoeCase.Hypothesis expert = MoeCase.Hypothesis.EXPERT_STRAGGLER;
        MoeCase.Intervention move = MoeCase.Intervention.MOVE_EXPERTS;
        assertFalse(MoeCase.assess(expert, move, "").unlocked());
        assertFalse(MoeCase.assess(expert, move, "moe.link").unlocked());
        assertFalse(MoeCase.assess(expert, null, MoeCase.KERNEL_CLUE).unlocked());

        MoeCase.Verdict wrongCause = MoeCase.assess(MoeCase.Hypothesis.LINK, move, MoeCase.KERNEL_CLUE);
        MoeCase.Verdict wrongAction = MoeCase.assess(expert, MoeCase.Intervention.LOWER_TOP_K, MoeCase.KERNEL_CLUE);
        assertFalse(wrongCause.unlocked());
        assertFalse(wrongAction.unlocked());
        assertNotEquals(wrongCause.followUp(), wrongAction.followUp());
        assertTrue(wrongCause.followUp().contains("傳輸"));
        assertTrue(wrongAction.followUp().contains("Top‑2"));

        MoeCase.Verdict accepted = MoeCase.assess(expert, move, MoeCase.KERNEL_CLUE);
        assertTrue(accepted.unlocked());
        assertTrue(accepted.followUp().contains("顯存"));
    }

    @Test
    public void publishedPaperIsSearchableAndCannotVerifyTheIncident() {
        CaseLibrary.Clue paper = CaseLibrary.search(MoeCase.clues(), "moe", "1701.06538 gate", "", "").get(0);
        assertEquals(MoeCase.PAPER_CLUE, paper.id());
        assertEquals("摘要第 2 段", paper.paragraph());
        assertTrue(paper.excerpt().contains("trainable gating network"));

        MoeCase.Verdict attempt = MoeCase.assess(MoeCase.Hypothesis.EXPERT_STRAGGLER,
                MoeCase.Intervention.MOVE_EXPERTS, paper.id());
        assertFalse(attempt.unlocked());
        assertTrue(attempt.followUp().contains("原始 trace"));
    }

    @Test
    public void alternateExpertPlacementChangesTimingMemoryAndTransferOnTheSameTrace() {
        MoeCase.Metrics base = MoeCase.run(MoeCase.BASELINE);
        MoeCase.Metrics spread = MoeCase.run(new MoeCase.Configuration(2, false, MoeCase.Placement.SPREAD));
        assertEquals(base.expertAssignments(), spread.expertAssignments());
        assertEquals(base.qualityHits(), spread.qualityHits());
        assertEquals(Arrays.asList(12, 12), spread.rankAssignments());
        assertEquals(508, spread.latencyUs());
        assertEquals(163_840, spread.transferBytes());
        assertEquals(10_752L * 1024 * 1024 + 384 * 1024, spread.peakVramBytes());
    }

    @Test
    public void topKAndBalancingChangeMeasuredTradeoffsWithoutDroppingRoutes() {
        MoeCase.Metrics topOne = MoeCase.run(new MoeCase.Configuration(1, false, MoeCase.Placement.SPREAD));
        MoeCase.Metrics balanced = MoeCase.run(new MoeCase.Configuration(2, true, MoeCase.Placement.PACKED));
        assertEquals(12, topOne.assignments());
        assertEquals(7, topOne.qualityHits());
        assertEquals(49_152, topOne.transferBytes());
        assertEquals(360, topOne.latencyUs());
        assertEquals(Arrays.asList(6, 8, 6, 4), balanced.expertAssignments());
        assertEquals(24, balanced.assignments());
        assertEquals(8, balanced.qualityHits());
        assertEquals(196_608, balanced.transferBytes());
        assertEquals(708, balanced.latencyUs());
    }

    @Test
    public void everyConfigurationConservesTokenRoutesAndMapsToAStableTeamProfile() {
        for (int k = 1; k <= 2; k++) {
            for (boolean balanced : Arrays.asList(false, true)) {
                for (MoeCase.Placement placement : MoeCase.Placement.values()) {
                    MoeCase.Configuration config = new MoeCase.Configuration(k, balanced, placement);
                    MoeCase.Metrics m = MoeCase.run(config);
                    assertEquals(k * m.sampleSize(), m.assignments());
                    assertEquals(m.assignments(), m.expertAssignments().stream().mapToInt(Integer::intValue).sum());
                    assertEquals(16_384L * m.remoteRoutes(), m.transferBytes());
                    assertTrue(m.qualityHits() >= 0 && m.qualityHits() <= m.sampleSize());
                    assertEquals(k == 1 ? MoeCase.Profile.FAST_LOCAL
                                    : balanced ? MoeCase.Profile.BALANCED : MoeCase.Profile.QUALITY_REMOTE,
                            config.profile());
                    assertEquals(config, MoeCase.Configuration.decode(config.encode()));
                }
            }
        }
    }

    @Test
    public void missingOrInvalidTeamSnapshotsDoNotCreateConfigurations() {
        assertNull(MoeCase.Configuration.decode(""));
        assertNull(MoeCase.Configuration.decode("2|1"));
        assertNull(MoeCase.Configuration.decode("3|0|PACKED"));
        assertNull(MoeCase.Configuration.decode("2|2|SPREAD"));
        assertNull(MoeCase.Configuration.decode("2|1|UNKNOWN"));
        assertEquals("Top‑2 · 均衡開啟 · 分散放置",
                MoeCase.Configuration.decode("2|1|SPREAD").summary());
    }

    @Test
    public void battleChecksLatencyAndAccuracyIndependentlyOnTheSameTrace() {
        MoeCase.Replay baseline = MoeCase.replay(MoeCase.BASELINE);
        assertFalse(baseline.cleared());
        assertEquals(126, baseline.lateByUs());
        assertEquals(0, baseline.missingHits());

        MoeCase.Replay fast = MoeCase.replay(new MoeCase.Configuration(1, false, MoeCase.Placement.SPREAD));
        assertFalse(fast.cleared());
        assertEquals(0, fast.lateByUs());
        assertEquals(3, fast.missingHits());

        MoeCase.Replay balanced = MoeCase.replay(new MoeCase.Configuration(2, true, MoeCase.Placement.PACKED));
        assertFalse(balanced.cleared());
        assertEquals(58, balanced.lateByUs());
        assertEquals(2, balanced.missingHits());

        MoeCase.Configuration spread = new MoeCase.Configuration(2, false, MoeCase.Placement.SPREAD);
        MoeCase.Replay cleared = MoeCase.replay(spread);
        assertTrue(cleared.cleared());
        assertEquals(spread, cleared.configuration());
        assertEquals(508, cleared.metrics().latencyUs());
        assertEquals(12, cleared.metrics().qualityHits());
    }
}
