package me.momonong.archduel.engine;

import org.junit.Test;
import static me.momonong.archduel.engine.FlowerMill.*;
import static org.junit.Assert.*;

public class FlowerMillTest {
    private FlowerMill trained() {
        FlowerMill mill = start();
        for (int i : new int[]{0, 1, 1, 0, 1, 0}) mill = mill.sort(i);
        assertEquals(Stage.EQUIP, mill.stage());
        return mill;
    }

    @Test public void aCorrectFirstChoiceStillShowsWhatTheShortcutWouldHaveCost() {
        FlowerMill first = trained().fit(Lens.LENGTH).ship();
        for (FlowerMill good : new FlowerMill[]{ first, first.next().fit(Lens.WEIGHT).ship() }) {
            FlowerMill shortcut = good.comparison();
            assertEquals(good.lot(), shortcut.lot());
            assertEquals(6, shortcut.trainingHits());
            assertTrue(shortcut.hits() < good.hits());
            assertEquals(6, shortcut.comparison().hits());
            assertEquals(0, good.failures());
            for (int i = 0; i < SIZE; i++) assertEquals(good.arrival(i), shortcut.arrival(i));
        }
    }

    @Test public void eachNewOrderRequiresBothFindingTheBadParcelAndFixingTheRule() {
        MillAudit a = MillAudit.start();
        java.util.Set<String> answers = new java.util.HashSet<>();
        for (int n = 0; n < 96; n++) {
            assertEquals(a, a.submit());
            int wrong = a.wrongParcel();
            assertTrue(wrong >= 0 && wrong < 3);
            assertEquals(2, a.hits(a.oldLens()));
            assertFalse(a.independent());
            int solutions = 0;
            for (Lens sensor : Lens.values()) for (int i = 0; i < 3; i++) {
                MillAudit draft = a.flag(i).fit(sensor);
                assertEquals(draft, MillAudit.restore(draft.encode()));
                MillAudit done = draft.submit();
                assertEquals(done, MillAudit.restore(done.encode()));
                assertTrue(done.submitted());
                assertEquals(done, done.flag((i + 1) % 3).fit(Lens.BOX));
                assertEquals(i == wrong && sensor == a.order(), done.independent());
                if (done.independent()) {
                    answers.add(sensor + "/" + i);
                    assertEquals(3, done.hits(sensor));
                    solutions++;
                }
            }
            assertEquals(1, solutions);
            MillAudit next = a.flag(wrong).fit(a.oldLens()).submit().next();
            assertNotEquals(a.order(), next.order());
            a = next;
        }
        assertEquals(9, answers.size());
    }

    @Test public void incompleteOrBrokenAuditsNeverGrantCredit() {
        MillAudit a = MillAudit.start();
        assertEquals(a, MillAudit.restore("A,3,BOX,-1,1"));
        assertEquals(a, MillAudit.restore("A,9999999999,BOX,0,1"));
        assertEquals(a, MillAudit.restore("A,3,BOX,3,1"));
        assertEquals(a, MillAudit.restore(null));
        assertFalse(a.fit(Lens.STAMP).submit().submitted());
        assertFalse(a.flag(0).submit().submitted());
        assertEquals(a, a.flag(-1).flag(3).fit(null));
    }

    @Test public void aMissKeepsTheSameFlowerAndDoesNotTeachABadLabel() {
        FlowerMill m = start().sort(1);
        assertTrue(m.missed());
        assertEquals(0, m.sorted());
        assertEquals(1, restore(m.encode()).sort(0).sorted());
        assertEquals(Stage.SORT, m.fit(Lens.LENGTH).stage());
    }

    @Test public void aPerfectTrainingScoreMayFailAfterRepacking() {
        FlowerMill boxes = trained().fit(Lens.BOX);
        assertEquals(6, boxes.trainingHits());
        assertEquals(Stage.TRIAL, boxes.stage());
        assertEquals(2, boxes.ship().hits());
        assertFalse(boxes.ship().passed());
        FlowerMill repair = restore(boxes.ship().encode()).next().fit(Lens.LENGTH).ship();
        assertEquals(6, repair.hits());
        assertTrue(repair.passed());
        assertEquals(1, repair.failures());
    }

    @Test public void aStampMadeAfterSortingCannotLabelLiveGoods() {
        FlowerMill stamps = trained().fit(Lens.STAMP).ship();
        assertEquals(6, stamps.trainingHits());
        assertEquals(0, stamps.hits());
        for (int i = 0; i < 6; i++) assertEquals(-1, stamps.prediction(i));
        assertEquals(0, stamps.next().lot());
    }

    @Test public void theNewSupplierRequiresASecondIndependentChoice() {
        FlowerMill lot = trained().fit(Lens.LENGTH).ship().next();
        assertEquals(1, lot.lot());
        assertEquals(Stage.EQUIP, lot.stage());
        assertFalse(lot.fit(Lens.LENGTH).ship().passed());
        FlowerMill done = lot.fit(Lens.WEIGHT).ship();
        assertTrue(done.complete());
        assertEquals(done, restore(done.encode()));
        assertEquals(start(), restore("broken"));
    }
}
