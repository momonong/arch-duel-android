package me.momonong.archduel.engine;

import static org.junit.Assert.*;
import org.junit.Test;

public class FieldMissionTest {
    @Test public void kvRequiresBothDiagnosisAndCapacityWithEnoughThroughput() {
        assertEquals(64, FieldMission.kvMiB(1));
        for (int i = 0; i < 3; i++) {
            assertEquals(i == 1, FieldMission.KV.resolve(1, true, i).cleared());
            assertFalse(FieldMission.KV.resolve(0, false, i).cleared());
        }
    }
    @Test public void costRaidChargesBothSidesOnlyOnFilledOrders() {
        assertEquals(-16, FieldMission.WINDOWS.stream().mapToInt(FieldMission::netWindow).sum());
        assertEquals("3 筆成交 · 淨額 -16 點", FieldMission.FRICTION.resolve(0, true, 0).readout());
        assertEquals("1 筆成交 · 淨額 +18 點", FieldMission.FRICTION.resolve(1, true, 1).readout());
        assertTrue(FieldMission.FRICTION.resolve(0, true, 1).cleared());
        assertFalse(FieldMission.FRICTION.resolve(1, true, 2).cleared());
        assertFalse(FieldMission.FRICTION.resolve(1, false, 1).cleared());
    }
    @Test(expected = IllegalArgumentException.class) public void cannotDeployWithoutARealSource() {
        FieldMission.KV.resolve(-1, true, 1);
    }
}
