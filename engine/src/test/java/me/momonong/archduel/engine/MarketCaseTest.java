package me.momonong.archduel.engine;

import org.junit.Test;

import static me.momonong.archduel.engine.MarketCase.*;
import static org.junit.Assert.*;

public class MarketCaseTest {
    @Test public void usesExchangeRowsAndHidesFutureUntilReplay() {
        assertEquals(4, visible().size());
        assertEquals("2024-08-04", visible().get(3).date());
        assertEquals(5_816_100, visible().get(3).closeCents());
        assertEquals(5_396, visible().get(3).sellShareBp());
        assertEquals(4, replay(order(Trade.WATCH)).marks().size());
        assertEquals("2024-08-05", replay(order(Trade.WATCH)).marks().get(0).candle().date());
        assertEquals(4_900_000, replay(order(Trade.WATCH)).marks().get(0).candle().lowCents());
    }

    @Test public void scoutingFocusCannotExposeOrCiteAFutureSessionBeforeAnOrder() {
        var hidden = tape(null, "2024-08-05");
        assertEquals(4, hidden.rows().size());
        assertEquals("2024-08-04", hidden.focus().date());
        assertTrue(hidden.canCite());
        var scouted = tape(null, "2024-08-01");
        assertEquals("market-0801", scouted.focus().clueId());

        var restored = restore("1|market-0804|PRESSURE|WATCH|NONE");
        var revealed = tape(restored, "2024-08-05");
        assertEquals(8, revealed.rows().size());
        assertEquals(4, revealed.knownCount());
        assertEquals(4_900_000, revealed.focus().lowCents());
        assertFalse(revealed.canCite());
        assertEquals("market-0804", restored.citation());
        assertNull(restore("1|market-0805|PRESSURE|WATCH|NONE"));
    }

    @Test public void sellsAtNextOpenWithAdverseSlippageAndFees() {
        var result = replay(order(Trade.SELL));
        assertEquals(5_816_100, result.referenceCents());
        assertEquals(5_801_560, result.fillPriceCents());
        assertEquals(145, result.slippageCents());
        assertEquals(58, result.feeCents());
        assertEquals(257_958, result.cashCents());
        assertEquals(1, result.units());
        assertEquals(319_644, result.marks().get(3).equityCents());
        assertEquals(137, result.drawdownBp());
    }

    @Test public void watchingKeepsExistingPositionWithoutTradingCosts() {
        var result = replay(order(Trade.WATCH));
        assertEquals(0, result.fillPriceCents());
        assertEquals(0, result.feeCents());
        assertEquals(0, result.slippageCents());
        assertEquals(2, result.units());
        assertEquals(308_038, result.marks().get(0).equityCents());
        assertEquals(262, result.drawdownBp());
    }

    @Test public void buyingPaysHigherFillAndLeavesCashForTheRestOfReplay() {
        var result = replay(order(Trade.BUY));
        assertEquals(5_830_640, result.fillPriceCents());
        assertEquals(141_636, result.cashCents());
        assertEquals(3, result.units());
        assertEquals(303_692, result.marks().get(0).equityCents());
        assertEquals(399, result.drawdownBp());
    }

    @Test public void evidenceDistinguishesSellPressureFromTheColorOfOneCandle() {
        assertTrue(supports("market-0804", Judgment.PRESSURE));
        assertFalse(supports("market-0801", Judgment.REVERSAL));
        assertTrue(supports("market-0801", Judgment.INSUFFICIENT));
        assertFalse(supports("market-chat", Judgment.PRESSURE));
        assertFalse(supports("market-0805", Judgment.PRESSURE));
    }

    @Test public void teamRechecksActualClueAndCannotChangeMarketOutcomes() {
        var none = verify(TeamProfile.NONE, "market-0804");
        var fast = verify(TeamProfile.FAST_LOCAL, "market-0804");
        var balanced = verify(TeamProfile.BALANCED, "market-0804");
        var quality = verify(TeamProfile.QUALITY_REMOTE, "market-0804");
        assertTrue(none.isEmpty());
        assertEquals(1, fast.size());
        assertEquals(2, balanced.size());
        assertEquals(3, quality.size());
        assertTrue(quality.get(2).detail().contains("52.49%"));
        assertFalse(verify(TeamProfile.FAST_LOCAL, "market-chat").get(0).verified());
        var unassisted = replay(order(Trade.SELL));
        var assisted = replay(new Decision("market-0804", Judgment.PRESSURE, Trade.SELL, TeamProfile.QUALITY_REMOTE));
        assertEquals(unassisted, assisted);
    }

    @Test public void findsExchangeFieldReferenceWithoutLeakingFutureRows() {
        var hits = CaseLibrary.search(clues(), "market", "taker buy base asset volume", "資料來源", "");
        assertEquals(1, hits.size());
        assertEquals("market-schema", hits.get(0).id());
        assertTrue(isCitation(hits.get(0).id()));
        assertTrue(hits.get(0).excerpt().contains("BTC"));
        assertTrue(CaseLibrary.search(clues(), "market", "2024-08-05", "", "").isEmpty());
    }

    @Test public void savesOneImmutableDecisionIncludingPublishedTeamProfile() {
        var decision = new Decision("market-0804", Judgment.PRESSURE, Trade.SELL, TeamProfile.BALANCED);
        assertEquals(decision, restore(decision.encode()));
        assertNull(restore("1|market-0805|PRESSURE|SELL|BALANCED"));
        assertNull(restore("1|market-0804|PRESSURE|SELL|MOE_CHANGED"));
        assertNull(restore("2|market-0804|PRESSURE|SELL|BALANCED"));
    }

    private Decision order(Trade trade) {
        return new Decision("market-0804", Judgment.PRESSURE, trade, TeamProfile.NONE);
    }
}
