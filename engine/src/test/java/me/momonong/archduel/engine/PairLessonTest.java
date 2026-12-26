package me.momonong.archduel.engine;

import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class PairLessonTest {
    @Test public void fourTilesProduceSixPairsAndANewTileAddsFourMore() {
        int[] example = PairLesson.step(false, 0, 0).data;
        assertArrayEquals(new int[]{6, 3, 4, 3, 8}, example);
        assertEquals(6, PairLesson.sum(example, 1, 3));
        assertThrows(IllegalArgumentException.class, () -> PairLesson.sum(example, 1, 1));
        for (int n = 1; n <= 5; n++) {
            int visited = 0;
            for (int i = 1; i < n; i++) {
                for (int j = i + 1; j <= n; j++) {
                    assertArrayEquals(new int[]{i, j}, PairLesson.pairAt(n, visited++));
                }
            }
            assertEquals(visited, PairLesson.pairCount(n));
        }
        assertEquals(6, PairLesson.pairCount(4));
        assertEquals(4, PairLesson.pairCount(5) - PairLesson.pairCount(4));
        assertThrows(IndexOutOfBoundsException.class, () -> PairLesson.pairAt(4, 6));
    }

    @Test public void lookupExcludesTheCurrentPositionAndKeepsEveryEarlierHit() {
        int[] data = PairLesson.step(false, 2, 0).data;
        assertEquals(0, PairLesson.trace(data, 1, false, false).match);
        assertEquals(1, PairLesson.trace(data, 1, false, true).match);
        PairLesson.Trace trace = PairLesson.trace(data, 3, false, false);
        assertEquals(3, trace.key);
        assertEquals(1, trace.match);
        assertEquals(Arrays.asList(1, 3), trace.seen.get(3));
        assertFalse(trace.seen.containsKey(8));
        assertEquals(Arrays.asList("（1，3）"), trace.pairs);
        int[] equal = PairLesson.step(false, 4, 0).data;
        assertEquals(Arrays.asList("（1，2）", "（1，3）", "（2，3）", "（1，4）", "（2，4）", "（3，4）"),
                PairLesson.trace(equal, 4, false, false).pairs);
    }

    @Test public void bucketCollisionChangesComparisonsWithoutChangingHowManyValuesAreStored() {
        int[] keys = PairLesson.step(false, 3, 0).data;
        for (int read = 0; read <= 4; read++) {
            PairLesson.Buckets spread = new PairLesson.Buckets(keys, read, false);
            PairLesson.Buckets crowded = new PairLesson.Buckets(keys, read, true);
            assertEquals(0, spread.total);
            assertEquals(Math.max(0, read - 1), crowded.last);
            assertEquals(PairLesson.pairCount(read), crowded.total);
            assertEquals(read, crowded.positions.get(0).size());
            assertEquals(read, spread.positions.stream().mapToInt(bucket -> bucket.size()).sum());
        }
    }

    @Test public void emptySingletonSeparatedAndAdjacentTicketsPinBothStreamInvariants() {
        int[] expectedFirst = {0, 0, 3, 2};
        for (int i = 0; i < expectedFirst.length; i++) {
            int[] data = PairLesson.tickets(i);
            Set<Integer> distinct = new HashSet<>();
            for (int end = 0; end < data.length; end++) {
                if (end > 0) distinct.add(data[end]);
                PairLesson.Trace t = PairLesson.trace(data, end, true, false);
                assertEquals(distinct, t.seen.keySet());
                assertEquals(end < expectedFirst[i] ? 0 : expectedFirst[i], t.firstRepeat);
            }
        }
        assertEquals(1, PairLesson.trace(PairLesson.tickets(1), 1, true, true).firstRepeat);
        PairLesson.Trace afterNewTicket = PairLesson.trace(PairLesson.tickets(3), 3, true, false);
        assertEquals(0, afterNewTicket.match);
        assertEquals(2, afterNewTicket.firstRepeat);
    }

    @Test public void eachExamChangesTheTaskOrInputAndAlwaysOffersThreeDifferentChoices() {
        for (int i = 0; i < PairLesson.EXAM; i++) {
            Set<String> conditions = new HashSet<>();
            // Both variant cycles (3 task forms and 5 values) repeat after 15.
            for (int variant = 0; variant < 15; variant++) {
                LessonStep step = PairLesson.step(true, i, variant);
                assertEquals(3, new HashSet<>(Arrays.asList(step.choices)).size());
                assertFalse(step.hint.isBlank());
                assertFalse(step.explanation.isBlank());
                if (variant < 3) conditions.add(step.body + step.question + Arrays.toString(step.data));
                int[] data = step.data;
                int n = data.length - 1;
                String answer = step.choices[step.correct];
                switch (i) {
                    case 0 -> {
                        boolean solved = !PairLesson.trace(data, n, false, false).pairs.isEmpty();
                        String expected = step.body.contains("一對數值") ? "數值 " + data[1] + "、" + data[3] : "位置 1、3";
                        assertEquals(solved ? expected : "空白", answer);
                    }
                    case 1 -> assertEquals(PairLesson.pairCount(n) + " 次", answer);
                    case 2 -> {
                        assertEquals(new int[]{PairLesson.SET, PairLesson.TABLE, PairLesson.ALL}[step.correct], step.scene);
                        assertEquals(2, PairLesson.trace(data, n, false, false).pairs.size());
                    }
                    case 3 -> {
                        assertTrue(PairLesson.trace(data, n, false, false).pairs.isEmpty());
                        int pos = step.correct + 1;
                        assertEquals(pos, PairLesson.trace(data, pos, false, true).match);
                    }
                    case 4 -> assertEquals(step.question.contains("同一桶") ? "約 4 倍" : "約 2 倍", answer);
                    case 5 -> assertEquals(PairLesson.trace(data, n, false, false).pairs.size() + " 拍", answer);
                    case 6 -> {
                        int first = PairLesson.trace(data, n, true, false).firstRepeat;
                        assertEquals(first == 0 ? "一直沒有" : "第 " + first + " 筆", answer);
                    }
                    case 7 -> assertEquals(step.body.contains("上一張") ? 0 : step.body.contains("以前刷過") ? 1 : 2, step.correct);
                    case 8 -> assertEquals(step.body.contains("第一筆") ? 0 : step.body.contains("前一筆") ? 1 : 2, step.correct);
                    default -> fail("Uncovered exam index " + i);
                }
            }
            assertEquals(3, conditions.size());
        }
    }
}
