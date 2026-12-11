package me.momonong.archduel.engine;

import org.junit.Test;

import java.util.Collections;
import java.util.Map;

import static me.momonong.archduel.engine.TutorialPractice.*;
import static org.junit.Assert.*;

public class TutorialPracticeTest {
    @Test public void citingAndSelectingAreSeparateFromSettlingARealDiagnosis() {
        Map<String, String> draft = diagnose(MoeCase.LINK_CLUE);
        assertTrue(canSubmit(2, draft));
        assertFalse(ready(2, draft));
        assertNull(moeVerdict(draft));
        Map<String, String> failed = apply(2, draft, MOE_SUBMIT, "yes");
        assertFalse(moeVerdict(failed).unlocked());
        assertFalse(ready(2, failed));
        Map<String, String> recited = apply(2, failed, MOE_CITATION, MoeCase.KERNEL_CLUE);
        assertNull(moeVerdict(recited));
        assertEquals(MoeCase.LINK_CLUE, failed.get(MOE_CITATION));
        assertTrue(ready(2, apply(2, recited, MOE_SUBMIT, "yes")));
    }

    @Test public void loadoutAndComparisonUseBothRealRunsAndRequireAnActualAdjustment() {
        Map<String, String> initial = Collections.emptyMap();
        assertEquals(initial, apply(3, initial, TEAM_LOAD, "yes"));
        Map<String, String> loaded = apply(3, solved(), TEAM_LOAD, "yes");
        assertEquals(TEAM_PRESET, teamConfiguration(loaded));
        assertFalse(ready(3, loaded));
        assertFalse(canSubmit(3, loaded));
        Map<String, String> adjusted = apply(3, loaded, TEAM_TOP_K, "1");
        assertTrue(canSubmit(3, adjusted));
        Map<String, String> compared = apply(3, adjusted, TEAM_COMPARE, "yes");
        TeamComparison pair = teamComparison(compared);
        assertEquals(508, pair.preset().metrics().latencyUs());
        assertEquals(360, pair.adjusted().metrics().latencyUs());
        assertEquals(7, pair.adjusted().metrics().qualityHits());
        assertTrue(ready(3, compared));
        assertNull(teamComparison(apply(3, compared, TEAM_BALANCE, "1")));
    }

    @Test public void marketTeachingAndDecisionPrecedeCostAndNoFutureIsCitable() {
        Map<String, String> team = compared();
        assertFalse(marketLearned(team));
        assertEquals(team, apply(4, team, MARKET_TRADE, "SELL"));
        assertTrue(clues(4).stream().noneMatch(clue -> clue.paragraph().contains("2024-08-05")));
        Map<String, String> read = apply(4, team, MARKET_LEARN, "yes");
        assertTrue(marketLearned(read));
        assertEquals(read, apply(4, read, MARKET_CITATION, "market-0805"));
        Map<String, String> draft = order(read, "market-0804", "PRESSURE", "SELL");
        assertTrue(canSubmit(4, draft));
        assertNull(marketResult(draft));
        assertTrue(costOptions(draft).isEmpty());
        Map<String, String> replayed = apply(4, draft, MARKET_SUBMIT, "yes");
        assertEquals(145, marketResult(replayed).slippageCents());
        assertEquals(58, marketResult(replayed).feeCents());
        assertFalse(ready(4, apply(4, replayed, MARKET_COST, "145")));
        Map<String, String> finished = apply(4, replayed, MARKET_COST, "203");
        assertTrue(ready(4, finished));
        assertNull(marketResult(apply(4, finished, MARKET_TRADE, "BUY")));
    }

    @Test public void marketProfitOrZeroCostAloneDoesNotProveUnderstanding() {
        Map<String, String> taught = apply(4, compared(), MARKET_LEARN, "yes");
        Map<String, String> bad = apply(4, order(taught, "market-chat", "PRESSURE", "SELL"),
                MARKET_SUBMIT, "yes");
        assertFalse(ready(4, apply(4, bad, MARKET_COST, "203")));
        Map<String, String> watch = apply(4, order(taught, "market-0804", "PRESSURE", "WATCH"),
                MARKET_SUBMIT, "yes");
        assertFalse(ready(4, apply(4, watch, MARKET_COST, "0")));
    }

    private static Map<String, String> diagnose(String citation) {
        Map<String, String> a = apply(2, Collections.emptyMap(), MOE_CITATION, citation);
        a = apply(2, a, MOE_HYPOTHESIS, "EXPERT_STRAGGLER");
        return apply(2, a, MOE_ACTION, "MOVE_EXPERTS");
    }

    private static Map<String, String> solved() {
        return apply(2, diagnose(MoeCase.KERNEL_CLUE), MOE_SUBMIT, "yes");
    }

    private static Map<String, String> compared() {
        Map<String, String> a = apply(3, solved(), TEAM_LOAD, "yes");
        a = apply(3, a, TEAM_TOP_K, "1");
        return apply(3, a, TEAM_COMPARE, "yes");
    }

    private static Map<String, String> order(Map<String, String> a, String citation, String judgment, String trade) {
        a = apply(4, a, MARKET_CITATION, citation);
        a = apply(4, a, MARKET_JUDGMENT, judgment);
        return apply(4, a, MARKET_TRADE, trade);
    }
}
