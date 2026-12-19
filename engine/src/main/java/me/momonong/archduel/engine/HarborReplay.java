package me.momonong.archduel.engine;

import java.util.*;

/** Synthetic fills use tenths of a point. Fees and slippage are each 0.10 per share per side. */
public record HarborReplay(List<Integer> path, int cash, int shares, int fee, int slip, int drawdownBp,
                           int trough, boolean compliant, String fills) {
    public int net() { return path.get(path.size() - 1) - path.get(0); }
    public int gross() { return net() + fee + slip; }
    public static String points(int amount) {
        return amount % 10 == 0 ? String.valueOf(amount / 10) : String.format(Locale.ROOT, "%.1f", amount / 10.0);
    }
    public String risk() { return String.format(Locale.ROOT, "%.2f%%", drawdownBp / 100.0); }
    public String summary() { return "淨額 " + points(net()) + " · 最大回撤 " + risk(); }
    public static String terms(Mission m) {
        return "每股每次手續費 0.10、滑價 0.10。次日開盤成交，" + switch (m) {
            case DRAWDOWN -> "兩日後按收盤估值。";
            case VALUATION, INSTITUTION -> "第三日收盤估值，不平倉。";
            default -> "第三日收盤賣出。";
        };
    }

    public static HarborReplay play(Mission m, int action) {
        if (action < 0 || action >= m.actions.size()) throw new IllegalArgumentException("Invalid order");
        Ledger l = new Ledger(m == Mission.BACKTEST ? 12000 : 10000);
        boolean policy;
        switch (m) {
            case OSCILLATION:
                if (action == 0) l.roundTrip("船鐘", 102, 100, 106, 108);
                if (action == 1) l.roundTrip("貨潮", 103, 100, 96, 98);
                policy = action == 0;
                break;
            case INSTITUTION:
                l.adjust(5200, 100, new int[]{50,-50,0}[action], 475, 46, 45, 49);
                policy = l.shares == 50;
                break;
            case VALUATION:
                l.adjust(7550, 50, new int[]{0,25,-25}[action], 480, 47, 44, 46);
                policy = l.shares == 25;
                break;
            case NEWS:
                if (action == 0) l.roundTrip("霧港", 54, 52, 48, 50);
                if (action == 2) l.roundTrip("石埠", 50, 50, 49, 53);
                policy = action == 2;
                break;
            case BACKTEST:
                if (action != 2) l.roundTrip("甲", 100, 98, 102, 108);
                if (action == 1) l.roundTrip("乙", 100, 96, 92, 88);
                policy = action == 1;
                break;
            case DRAWDOWN:
                l.path.add(104000);
                l.path.add(98000);
                l.adjust(5000, 100, new int[]{-50,0,50}[action], 470, 43, 56);
                policy = l.shares == 50;
                break;
            default: throw new IllegalArgumentException("Not a harbor mission");
        }
        int peak = 0, worst = 0, index = 0;
        for (int i = 0; i < l.path.size(); i++) {
            int mark = l.path.get(i);
            peak = Math.max(peak, mark);
            int bp = (int) Math.round((peak - mark) * 10000.0 / peak);
            if (bp > worst) { worst = bp; index = i; }
        }
        if (m == Mission.DRAWDOWN && worst > 900) policy = false;
        return new HarborReplay(Collections.unmodifiableList(l.path), l.cash, l.shares, l.traded, l.traded,
                worst, index, policy, l.fills.isEmpty() ? "無交易，維持現金。" : l.fills);
    }

    private static final class Ledger {
        final List<Integer> path = new ArrayList<>();
        int cash, shares, traded;
        String fills = "";
        Ledger(int start) { cash = start * 10; path.add(cash); }

        void adjust(int before, int held, int delta, int open, int... close) {
            traded = Math.abs(delta);
            shares = held + delta;
            cash = before * 10 - delta * open - traded * 2;
            path.add(cash + shares * open);
            for (int price : close) path.add(cash + shares * price * 10);
            fills = "開 " + points(open) + "，收 " + Arrays.toString(close) + "。";
        }

        void roundTrip(String name, int open, int... closes) {
            // Independent lots settled on the same clock. Sum changes relative to initial equity.
            if (path.size() == 1) for (int i = 0; i < closes.length + 2; i++) path.add(path.get(0));
            traded += 100;
            path.set(1, path.get(1) - 100);
            int gain = 0;
            for (int i = 0; i < closes.length; i++) {
                gain = (closes[i] - open) * 500;
                path.set(i + 2, path.get(i + 2) + gain - 100);
            }
            cash += gain - 200;
            path.set(path.size() - 1, cash);
            fills += name + "開 " + open + "，收 " + Arrays.toString(closes) + "。";
        }
    }
}
