package me.momonong.archduel.engine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import me.momonong.archduel.engine.CaseLibrary.Clue;

/** Offline, deterministic replay. The archived data and simulated execution have separate provenance. */
public final class MarketCase {
    private MarketCase() {}

    public static final int START_CASH_CENTS = 200_000;
    public static final int START_UNITS = 2;
    public static final int SLIPPAGE_BP = 25;
    public static final int FEE_BP = 10;
    public static final String ARCHIVE = MarketSnapshot.ARCHIVE;
    public static final String ARCHIVE_SHA256 = MarketSnapshot.SHA256;
    public static final String ARCHIVE_LICENSE = "CC BY-NC-SA 4.0";
    public static final String DATA_TERMS = "https://github.com/binance/binance-public-data/blob/master/TERMS_AND_CONDITIONS.md";
    public static final String DATA_LICENSE = "https://creativecommons.org/licenses/by-nc-sa/4.0/";

    private static final String CASE_ID = "market";
    private static final String COMMENT = "market-chat";
    private static final String SCHEMA = "market-schema";
    private static final String SOURCE = "Binance Vision 現貨";
    private static final int DECISION_ROW_COUNT = 4;
    private static final List<Candle> VISIBLE = MarketSnapshot.CANDLES.subList(0, DECISION_ROW_COUNT);
    private static final List<Candle> OUTCOME = MarketSnapshot.CANDLES.subList(DECISION_ROW_COUNT, MarketSnapshot.CANDLES.size());

    public record Candle(String date, int openCents, int highCents, int lowCents, int closeCents,
                         double volumeBtc, double takerBuyBtc) {
        public int dayMoveBp() {
            return (int)Math.round((closeCents - openCents) * 10_000.0 / openCents);
        }

        public int sellShareBp() {
            return (int)Math.round((volumeBtc - takerBuyBtc) / volumeBtc * 10_000);
        }

        public String clueId() {
            return CASE_ID + "-" + date.substring(5).replace("-", "");
        }
    }

    public enum Judgment {
        PRESSURE("賣壓仍在，留意下行"),
        REVERSAL("已轉多，跌勢結束"),
        INSUFFICIENT("現有線索不足以確認反轉");

        public final String label;
        Judgment(String label) { this.label = label; }
    }

    public enum Trade {
        SELL("賣出 0.01 BTC", -1), WATCH("觀望，保留原部位", 0), BUY("買入 0.01 BTC", 1);

        public final String label;
        final int unitChange;
        Trade(String label, int unitChange) {
            this.label = label;
            this.unitChange = unitChange;
        }
    }

    public enum TeamProfile {
        NONE("自行檢查"), FAST_LOCAL("本機 Top‑1"), BALANCED("均衡 Top‑2"), QUALITY_REMOTE("原排序 Top‑2");

        public final String label;
        TeamProfile(String label) { this.label = label; }
    }

    public record Decision(String citation, Judgment judgment, Trade trade, TeamProfile profile) {
        public Decision {
            if (!isCitation(citation)) throw new IllegalArgumentException("先引用當下能取得的線索");
            Objects.requireNonNull(judgment);
            Objects.requireNonNull(trade);
            Objects.requireNonNull(profile);
        }

        public String encode() {
            return String.join("|", "1", citation, judgment.name(), trade.name(), profile.name());
        }
    }

    public static Decision restore(String encoded) {
        String[] parts = encoded.split("\\|", -1);
        if (parts.length != 5 || !parts[0].equals("1")) return null;
        try {
            return new Decision(parts[1], Judgment.valueOf(parts[2]), Trade.valueOf(parts[3]),
                    TeamProfile.valueOf(parts[4]));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public record Mark(Candle candle, int equityCents, int drawdownBp) {}
    public record Result(int startEquityCents, int referenceCents, int fillPriceCents, int slippageCents,
                         int feeCents, int cashCents, int units, int drawdownBp, List<Mark> marks) {
        public int pnlCents() { return marks.get(marks.size() - 1).equityCents() - startEquityCents; }
    }
    public record Check(String label, boolean verified, String detail) {}

    public record Tape(List<Candle> rows, int focusIndex, int knownCount, boolean settled) {
        public Candle focus() { return rows.get(focusIndex); }
        public boolean canCite() { return !settled; }
    }

    public static List<Candle> visible() { return VISIBLE; }

    /** A saved, valid decision is the only input that opens the next four UTC sessions. */
    public static Tape tape(Decision decision, String focusDate) {
        boolean settled = decision != null;
        List<Candle> rows = settled ? MarketSnapshot.CANDLES : VISIBLE;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).date.equals(focusDate)) return new Tape(rows, i, DECISION_ROW_COUNT, settled);
        }
        int focus = settled ? DECISION_ROW_COUNT : DECISION_ROW_COUNT - 1;
        return new Tape(rows, focus, DECISION_ROW_COUNT, settled);
    }

    public static int startEquityCents() {
        return START_CASH_CENTS + markValue(VISIBLE.get(DECISION_ROW_COUNT - 1).closeCents, START_UNITS);
    }

    public static List<Clue> clues() {
        List<Clue> clues = new ArrayList<>();
        for (Candle candle : VISIBLE) {
            boolean green = candle.closeCents > candle.openCents;
            clues.add(new Clue(candle.clueId(), CASE_ID, SOURCE, candle.date + " UTC 日 K",
                    green ? "價量分歧" : "下行賣壓",
                    Arrays.asList("BTCUSDT", "主動賣出", "OHLCV", green ? "收高" : "收低"),
                    String.format(Locale.ROOT,
                            "開 %,.2f、高 %,.2f、低 %,.2f、收 %,.2f USDT。成交量 %,.5f BTC，主動買入 %,.5f BTC，推得主動賣出占 %.2f%%。",
                            candle.openCents / 100.0, candle.highCents / 100.0, candle.lowCents / 100.0,
                            candle.closeCents / 100.0, candle.volumeBtc, candle.takerBuyBtc, candle.sellShareBp() / 100.0)));
        }
        clues.add(new Clue(SCHEMA, CASE_ID, "Binance Vision 官方資料說明", "SPOT／Klines",
                "資料來源", Arrays.asList("OHLCV", "欄位", "UTC", "BTCUSDT"),
                "原欄位「Open time」、「Volume」、「Taker buy base asset volume」。本月檔為現貨日 K，時間為 Unix 毫秒，"
                        + "價格以 USDT 計，總成交量和主動買入量以 BTC 計。資料規格見 https://github.com/binance/binance-public-data#klines。"));
        clues.add(new Clue(COMMENT, CASE_ID, "情境備忘（虛構）", "收盤前工作桌",
                "市場耳語", Arrays.asList("傳聞", "反轉"),
                "有人說「前幾天收過紅盤，跌勢應該結束」。這則情境備忘沒有原始成交量或委託資料。"));
        return Collections.unmodifiableList(clues);
    }

    public static boolean isCitation(String citation) {
        return COMMENT.equals(citation) || SCHEMA.equals(citation) || citedCandle(citation) != null;
    }

    public static boolean supports(String citation, Judgment judgment) {
        Candle candle = citedCandle(citation);
        if (candle == null) return false;
        return switch (judgment) {
            case PRESSURE -> candle.closeCents < candle.openCents && candle.sellShareBp() > 5_000;
            case REVERSAL -> false;
            case INSUFFICIENT -> true;
        };
    }

    /** Team profiles choose which checks run on the cited observation and decision-time rows. */
    public static List<Check> verify(TeamProfile profile, String citation) {
        if (profile == TeamProfile.NONE || !isCitation(citation)) return Collections.emptyList();
        List<Check> checks = new ArrayList<>();
        Candle candle = citedCandle(citation);
        boolean valid = candle != null && candle.lowCents <= Math.min(candle.openCents, candle.closeCents)
                && candle.highCents >= Math.max(candle.openCents, candle.closeCents)
                && candle.takerBuyBtc >= 0 && candle.takerBuyBtc <= candle.volumeBtc && candle.volumeBtc > 0;
        checks.add(new Check("原始欄位", valid, valid
                ? candle.date + " UTC，價格以 USDT、量以 BTC 計。開收位於高低區間，主動買入量小於總成交量。"
                : "引用缺少可核對的 OHLCV 與主動買入欄位。"));
        if (profile != TeamProfile.FAST_LOCAL) {
            int index = VISIBLE.indexOf(candle);
            Candle prior = index > 0 ? VISIBLE.get(index - 1) : null;
            boolean comparable = prior != null
                    && LocalDate.parse(prior.date).plusDays(1).equals(LocalDate.parse(candle.date));
            checks.add(new Check("相鄰 UTC 日", comparable, comparable
                    ? String.format(Locale.ROOT, "%s → %s 收盤 %,.2f → %,.2f USDT，兩日主動賣出占比 %.2f%% → %.2f%%。",
                            prior.date, candle.date, prior.closeCents / 100.0, candle.closeCents / 100.0,
                            prior.sellShareBp() / 100.0, candle.sellShareBp() / 100.0)
                    : "所引片段缺少同一交易對的前一日比較。"));
        }
        if (profile == TeamProfile.QUALITY_REMOTE) {
            Candle counterexample = VISIBLE.get(0);
            boolean conflicts = counterexample.closeCents > counterexample.openCents && counterexample.sellShareBp() > 5_000;
            checks.add(new Check("反證", conflicts, String.format(Locale.ROOT,
                    "%s 價格收高，主動賣出仍占 %.2f%%。單看 K 線顏色可能讀錯主動成交方向。",
                    counterexample.date, counterexample.sellShareBp() / 100.0)));
        }
        return Collections.unmodifiableList(checks);
    }

    public static Result replay(Decision decision) {
        int reference = OUTCOME.get(0).openCents;
        int units = START_UNITS + decision.trade.unitChange;
        int fill = 0;
        int slippage = 0;
        int fee = 0;
        int cash = START_CASH_CENTS;
        if (decision.trade != Trade.WATCH) {
            int impact = (int)Math.round(reference * SLIPPAGE_BP / 10_000.0);
            fill = reference + decision.trade.unitChange * impact;
            int notional = markValue(fill, 1);
            slippage = markValue(impact, 1);
            fee = (int)Math.round(notional * FEE_BP / 10_000.0);
            cash -= decision.trade.unitChange * notional + fee;
        }
        int startEquity = startEquityCents();
        int high = startEquity;
        int largestDrawdown = 0;
        List<Mark> marks = new ArrayList<>();
        for (Candle row : OUTCOME) {
            int equity = cash + markValue(row.closeCents, units);
            high = Math.max(high, equity);
            int drawdown = (int)Math.round((high - equity) * 10_000.0 / high);
            largestDrawdown = Math.max(largestDrawdown, drawdown);
            marks.add(new Mark(row, equity, drawdown));
        }
        return new Result(startEquity, reference, fill, slippage, fee, cash, units, largestDrawdown,
                Collections.unmodifiableList(marks));
    }

    /** Units are hundredths of BTC. The ledger rounds each position value to a cent of USDT. */
    private static int markValue(int centsPerBtc, int units) {
        return (int)Math.round(centsPerBtc * units / 100.0);
    }

    private static Candle citedCandle(String citation) {
        for (Candle candle : VISIBLE) {
            if (candle.clueId().equals(citation)) return candle;
        }
        return null;
    }
}
