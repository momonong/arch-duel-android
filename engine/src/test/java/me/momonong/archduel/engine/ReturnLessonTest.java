package me.momonong.archduel.engine;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static me.momonong.archduel.engine.ReturnLesson.*;
import static org.junit.Assert.*;

public class ReturnLessonTest {
    private final Market example = new Market(step(false, 0, 0).data);

    @Test public void bothAccountsStartEqualAndOnlyTheHolderCollects() {
        for (boolean active : new boolean[]{false, true}) {
            assertEquals(100_000, example.account(active, 0, 54).cash());
            assertEquals(49_950, example.account(active, 1, 54).cash());
            assertEquals(1_000, example.account(active, 1, 54).units());
        }
        assertEquals(104_840, example.account(true, 2, 54).cash());
        assertEquals(0, example.account(true, 2, 54).units());
        assertEquals(0, example.account(true, 3, 54).income());
        assertEquals(50_950, example.account(false, 3, 54).cash());
        assertEquals(50_786, example.account(true, 4, 54).cash());
        assertEquals(1_000, example.account(true, 4, 54).units());
    }

    @Test public void aSingleDollarReversesTheWinner() {
        Market cheaper = new Market(step(false, 2, 0).data);
        assertEquals(54, example.bid);
        assertEquals(53, cheaper.bid);
        Account hold = example.account(false, END, example.bid);
        Account trade = example.account(true, END, example.bid);
        Account discounted = cheaper.account(true, END, cheaper.bid);
        assertEquals(107_836, hold.cash());
        assertEquals(107_672, trade.cash());
        assertEquals(108_673, discounted.cash());
        assertEquals("50 + 114", hold.charges());
        assertEquals("50 + 110 + 54 + 114", trade.charges());
        assertEquals("50 + 110 + 53 + 114", discounted.charges());
        assertEquals(-164, example.gap(54));
        assertEquals(837, cheaper.gap(53));
        for (Account book : new Account[]{hold, trade, discounted}) {
            assertEquals(0, book.units());
            assertEquals(book.proceeds() + book.income() - book.fees(), book.net());
        }
    }

    @Test public void waitingStopsAtExpiryAndBudgetIncludesFees() {
        Market market = new Market(step(false, 3, 0).data);
        assertEquals(0, market.fillDay(2, 54, 60_000));
        assertEquals(0, market.fillDay(3, 54, 53_052));
        assertEquals(3, market.fillDay(3, 54, 53_053));
        assertEquals(2, market.fillDay(3, 55, 55_055));
        assertEquals(3, market.fillDay(3, 55, 55_054));
        Account missed = market.account(true, END, 0);
        assertEquals("50 + 110", missed.charges());
        assertEquals(4_840, missed.net());
        assertEquals(0, missed.units());
        assertEquals(0, missed.income());
    }

    @Test public void eachPlanIsJudgedAgainstItsOwnLimitExpiryAndTotalCost() {
        for (int v = 0; v < 15; v++) {
            Market market = new Market(step(true, 5, v).data);
            for (int days = 1; days <= 3; days++) {
                for (int limit : market.limits()) {
                    for (int budget : market.budgets()) {
                        LessonStep task = Chapter.I1.step(true, 5, v, new Plan(days, limit, budget));
                        String expected = "不成交，保留現金";
                        for (int day = 1; day <= days; day++) {
                            int price = market.quote(day);
                            if (price <= limit && price * 1000 + price <= budget) {
                                expected = "第 " + day + " 天";
                                break;
                            }
                        }
                        assertEquals(expected, task.choices[task.correct]);
                        assertTrue(task.explanation.contains("期末"));
                    }
                }
            }
        }
    }

    @Test public void everyExamItemChangesAndReconcilesWithItsOwnFigures() {
        for (int i = 0; i < EXAM; i++) {
            Set<String> conditions = new HashSet<>();
            for (int variant = 0; variant < 3; variant++) {
                LessonStep s = step(true, i, variant);
                assertEquals(3, new HashSet<>(Arrays.asList(s.choices)).size());
                conditions.add(s.question + s.body + Arrays.toString(s.data));
                String answer = s.choices[s.correct];
                if (s.scene == RISK) {
                    assertEquals(s.data[3] <= 3000 ? "只剩乙" : s.data[4] <= 3000 ? "只剩丙" : "兩者都超過", answer);
                    continue;
                }
                Market m = new Market(s.data);
                if (i == 2) {
                    int difference = (m.sale - m.bid - m.dividend) * 1000 - 2 * m.sale - m.bid;
                    assertEquals(comparison(difference), answer);
                }
                if (s.scene == LIMIT) {
                    assertEquals(0, m.fillDay(3, m.bid, m.bid * 1000));
                    assertTrue(m.fillDay(3, m.bid, m.bid * 1001) > 0);
                }
                if (i == 6) {
                    assertEquals(0, m.fillDay(3, m.bid, CAPITAL));
                    assertEquals(money((m.sale - m.entry) * 1000 - m.entry - 2 * m.sale) + " 元", answer);
                }
            }
            assertEquals(3, conditions.size());
        }
    }
}
