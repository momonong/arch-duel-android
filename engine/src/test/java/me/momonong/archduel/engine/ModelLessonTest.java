package me.momonong.archduel.engine;

import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static me.momonong.archduel.engine.ModelLesson.*;
import static org.junit.Assert.*;

public class ModelLessonTest {
    @Test public void maskingRenormalizesButChangingValuesPreservesWeights() {
        assertEquals(.5, secondWeight(false), 0);
        assertEquals(5, blend(2, 8, false), 0);
        assertEquals(0, secondWeight(true), 0);
        assertEquals(2, blend(2, 8, true), 0);
        assertEquals(7, blend(2, 12, false), 0);
        assertEquals(2, blend(2, 2, false), 0);
        for (int variant = 0; variant < 3; variant++) {
            LessonStep s = step(true, 3, variant);
            assertEquals(blend(s.data[0], s.data[1], s.data[2] == 1),
                Double.parseDouble(s.choices[s.correct]), 0);
        }
    }

    @Test public void eachCausalRowIncludesItsOwnKeyAndNoFutureKey() {
        for (int n = 3; n <= 5; n++) {
            for (int q = 1; q <= n; q++) {
                int count = 0;
                for (int k = 1; k <= n; k++) {
                    if (visible(q, k)) count++;
                }
                assertEquals(q, count);
                assertTrue(visible(q, q));
                assertFalse(visible(q, q + 1));
            }
        }
    }

    @Test public void onlyRelativeRotationChangesTheDotProductForThisPair() {
        assertEquals(.5, dot(3, 1), 1e-10);
        assertEquals(dot(3, 1), dot(4, 2), 1e-10);
        assertEquals(Math.sqrt(3) / 2, dot(3, 2), 1e-10);
        assertEquals(0, dot(4, 1), 1e-10);
        for (int v = 0; v < 3; v++) {
            LessonStep s = step(true, 4, v);
            assertEquals(Math.abs(angle(s.data[2]) - angle(s.data[3])) + "°", s.choices[s.correct]);
        }
    }

    @Test public void traceSeparatesRetrievalSelectionTruncationAndMisuse() {
        for (int item = 0; item < 6; item++) {
            String clause = subject(item) + exception(item);
            for (int outcome : new int[]{MISS, OMIT, CUT, MISUSE, OK}) {
                assertEquals(outcome != MISS, record(item, outcome, 0).contains(clause));
                assertEquals(outcome != MISS && outcome != OMIT, record(item, outcome, 1).contains(clause));
                assertEquals(outcome == OK || outcome == MISUSE, record(item, outcome, 2).contains(clause));
                assertTrue(record(item, outcome, 2).contains(query(item)));
                assertEquals(outcome == OK, record(item, outcome, 3).contains(clause));
            }
        }
        assertEquals(OMIT, step(true, 6, 2).data[1]);
        assertEquals(CUT, step(true, 7, 9999).data[1]);
        assertEquals(MISUSE, step(true, 8, 4).data[1]);
    }

    @Test public void eachExamItemHasThreeDistinctScenarios() {
        for (int index = 0; index < EXAM; index++) {
            Set<String> prompts = new HashSet<>();
            for (int v = 0; v < 3; v++) {
                LessonStep s = step(true, index, v);
                prompts.add(s.body + s.question + Arrays.toString(s.data));
                assertEquals(3, new HashSet<>(Arrays.asList(s.choices)).size());
            }
            assertEquals("item " + index, 3, prompts.size());
        }
    }
}
