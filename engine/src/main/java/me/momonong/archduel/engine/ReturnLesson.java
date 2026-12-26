package me.momonong.archduel.engine;

import java.util.Locale;

/** I1. Paper trades in whole dollars, one fixed lot of 1,000 ETF units. */
public final class ReturnLesson {
    private ReturnLesson() {}

    public static final int LESSONS = 6, EXAM = 8;
    public static final int BOOKS = 1, PLAN = 2, MISSED = 3, LIMIT = 4, RISK = 5;
    public static final int CAPITAL = 100_000, UNITS = 1_000, END = 5;
    private static final String RULES = "各有 10 萬元，買 1,000 單位。現金無息，不加錢。買付 0.1%，賣付 0.2%，無其他費用。";

    public static String money(int amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    public static String comparison(int gap) {
        if (gap == 0) return "甲乙相同";
        return (gap > 0 ? "乙多 " : "甲多 ") + money(Math.abs(gap)) + " 元";
    }

    /** One quote per day after distribution. Zero as a repurchase price means no fill. */
    public static final class Market {
        public final int entry, sale, bid, exit, dividend;
        private final int[] quotes;

        public Market(int[] data) {
            this(data[0], data[1], data[2], data[3], data[4], data[5], data[6], data[7]);
        }

        Market(int entry, int sale, int bid, int exit, int dividend, int first, int second, int third) {
            this.entry = entry;
            this.sale = sale;
            this.bid = bid;
            this.exit = exit;
            this.dividend = dividend;
            quotes = new int[]{first, second, third};
        }

        public int[] budgets() { return new int[]{(sale - 2) * UNITS, (sale - 1) * UNITS, (sale + 1) * UNITS}; }
        public int[] limits() { return new int[]{sale - 2, sale - 1, sale}; }
        public int[] prices() { return new int[]{0, sale - 3, sale - 2, sale - 1}; }

        public int quote(int day) { return quotes[day - 1]; }

        public int fillDay(int days, int limit, int budget) {
            if (days < 1 || days > quotes.length) throw new IllegalArgumentException("days");
            for (int day = 1; day <= days; day++) {
                int price = quote(day);
                if (price <= limit && price * (UNITS + 1) <= budget) return day;
            }
            return 0;
        }

        public String event(int stage, int repurchase) {
            return switch (stage) {
                case 0 -> "起點 · 同一筆本金";
                case 1 -> "甲乙都以 " + entry + " 元買進";
                case 2 -> "乙以 " + sale + " 元全部賣出";
                case 3 -> "甲每單位領 " + dividend + " 元，乙空手";
                case 4 -> repurchase == 0 ? "期限到，乙仍持現金" : "乙以 " + repurchase + " 元買回";
                case END -> exit + " 元結算 · 持有者全賣";
                default -> throw new IllegalArgumentException("stage");
            };
        }

        public Account account(boolean active, int stage, int repurchase) {
            Account a = new Account();
            if (stage >= 1) a.trade(entry, true);
            if (stage >= 2 && active) a.trade(sale, false);
            if (stage >= 3) a.income = a.units * dividend;
            if (stage >= 4 && active && repurchase > 0) a.trade(repurchase, true);
            if (stage >= END && a.units > 0) a.trade(exit, false);
            return a;
        }

        public int gap(int repurchase) {
            return account(true, END, repurchase).cash() - account(false, END, repurchase).cash();
        }

        private LessonStep ask(int scene, String title, String body, String question,
                               String right, String wrong, String other, String hint, String explanation) {
            return new LessonStep(title, body, question, new String[]{right, wrong, other}, 0, hint,
                    explanation, scene, entry, sale, bid, exit, dividend, quote(1), quote(2), quote(3));
        }
    }

    public static final class Account {
        private int units, proceeds, fees, income;
        private String charges = "";

        private void trade(int price, boolean buy) {
            // 1,000 units × 0.1% on entry and 0.2% on exit.
            int fee = price * (buy ? 1 : 2);
            charges += (fees == 0 ? "" : " + ") + fee;
            fees += fee;
            units = buy ? UNITS : 0;
            proceeds += price * (buy ? -UNITS : UNITS);
        }

        public int units() { return units; }
        public int cash() { return CAPITAL + net(); }
        public int net() { return proceeds + income - fees; }
        public int proceeds() { return proceeds; }
        public int fees() { return fees; }
        public int income() { return income; }
        public String charges() { return charges; }
    }

    public static LessonStep step(boolean exam, int index, int variant) {
        if (index < 0 || index >= (exam ? EXAM : LESSONS)) throw new IllegalArgumentException("index");
        // Adjacent exam items must not disclose the next item's answer on settlement.
        int v = exam ? (variant + index) % 3 : 0;
        int shift = exam ? index + (variant / 3) % 5 : 0;
        int sale = 55 + 3 * v + shift;
        int entry = 50 + 2 * v + shift;
        int exit = sale + 2 + v;
        int distribution = 1 + v;
        int bid = (index == 2 || index == 5) ? 53 : 54;
        if (exam) bid = sale - new int[]{3, 1, 2}[v];
        int days = 1 + v;
        boolean rising = index == (exam ? 6 : 4);
        int[] quotes = rising ? new int[]{sale + 1, sale + 2, sale + 3} : new int[]{sale + 1, sale - v, sale - 2};
        if (exam && index == 4) {
            bid = sale - 1;
            quotes = new int[]{sale, sale, sale};
            quotes[days - 1] = bid;
        }
        Market m = new Market(entry, sale, bid, exit, distribution, quotes[0], quotes[1], quotes[2]);
        if (!exam) return lesson(index, m);
        int gap = m.gap(bid);
        int spread = (sale - bid) * UNITS;
        int loss = distribution * UNITS;
        int extra = sale * 2 + bid;
        int budget = bid * UNITS;
        int activeNet = m.account(true, END, bid).net();
        int[] drawdowns = {6000, 2000, 5000};
        int[] alternatives = {2000, 4000, 6000};
        String terms = "甲持有，乙在 " + sale + " 元先賣，配息後再以 " + bid + " 元買回。" + RULES;
        return switch (index) {
            case 0 -> m.ask(BOOKS, "先定問題", terms,
                    new String[]{"想知道換手比持有多賺多少，該算什麼？", "想知道乙自己的淨賺金額，該算什麼？",
                            "想知道甲每投入 1 元賺多少，該算什麼？"}[v],
                    new String[]{"乙期末現金減甲期末現金", "乙期末現金減起始本金", "甲淨賺除以起始本金"}[v],
                    "乙第一次賣出的金額", "兩次賣價的平均",
                    "比較對手、比較本金、每元報酬，分母和起點各不同。",
                    "兩人同本金、同期末且都已賣清。比較策略看兩本帳的差，算個人成績先扣本金，算報酬率再除以本金。");
            case 1 -> m.ask(BOOKS, "檢查收據", terms,
                    "哪一筆是乙中途多付的交易費？",
                    "賣 " + sale * 2 + " 元，買 " + bid + " 元",
                    "賣 " + sale + " 元，買 " + bid * 2 + " 元", "只付買入費 " + bid + " 元",
                    "對準中途兩張收據，賣出費率是買入的兩倍。",
                    "每筆都成交 1,000 單位。賣出付 " + sale * 2 + " 元，買回付 " + bid + " 元，額外共 " + extra + " 元。");
            case 2 -> m.ask(BOOKS, "結算日", terms, "扣完費用，乙比甲多賺或少賺多少？",
                    comparison(gap), comparison(spread - loss), comparison(spread - extra),
                    "乙省下的買回價差，要扣掉錯過的分配和多做兩筆的費用。",
                    "乙相對甲是 " + money(spread) + " − " + money(loss) + " − " + extra + " = " + money(gap) + " 元。");
            case 3 -> m.ask(BOOKS, "核對入帳時間", terms, "為什麼乙少領了 " + money(loss) + " 元？",
                    "確認分配資格時，乙已賣光", "期末賣價比買價高", "乙買回後要退還整筆配息",
                    "回到資格確認那一刻，看誰手上還有單位。",
                    "確認資格時，甲有 1,000 單位，每單位領 " + distribution + " 元。乙當時沒有，之後買回也不追補。");
            case 4 -> m.ask(LIMIT, "哪裡會失效？", "乙賣出後只等 " + days + " 天。報價到 " + bid
                            + " 元才買回 1,000 單位，含費上限 " + money(budget) + " 元。買入費 0.1%。到期當天剛好到價，此前都更高。",
                    "乙能照原規則買回嗎？", "不能，還差 " + bid + " 元買入費",
                    "可以，成交金額剛好夠", "可以，交易費等賣出再扣",
                    "含費上限同時涵蓋成交金額和買入費。",
                    "成交就要付 " + money(budget + bid) + " 元。即使帳戶還有現金，也不能超過自己事前訂的上限。");
            case 5 -> plan(m);
            case 6 -> missed(m);
            case 7 -> new LessonStep("兩張成績單", "兩種做法都用 10 萬元本金，淨賺相同。你最多能承受 3,000 元虧損。切換欄位比較兩份紀錄。",
                    "先篩掉曾超過虧損上限的做法，哪個還能進一步評估？",
                    new String[]{"只剩丙", "只剩乙", "兩者都超過"}, v,
                    "不要只看期末。切到「虧損」，分別核對途中最多虧多少。",
                    "乙用時較短，卻不一定適合。兩者淨賺相同，仍要比期間和途中風險。過去沒超過上限，也不保證未來。",
                    RISK, activeNet, v + 1, v + 2, drawdowns[v], alternatives[v]);
            default -> throw new IllegalArgumentException("index");
        };
    }

    private static LessonStep lesson(int index, Market m) {
        return switch (index) {
            case 0 -> m.ask(BOOKS, "55 賣、54 買，誰多賺？",
                    "先看中途換手是否值得。甲乙買同一檔模擬股票基金（ETF）。甲一直拿著，乙先賣光，配息後再買回。" + RULES,
                    "最後都賣清，誰手上的錢比較多？", "甲持有", "乙換手", "一樣多",
                    "乙省了每單位 1 元，也錯過每單位 1 元的現金分配。再看誰多付交易費。",
                    "甲賺 7,000 元價差，加配息 1,000 元、扣費 164 元，淨賺 7,836 元。乙價差 8,000 元，沒有配息、扣費 328 元，淨賺 7,672 元。");
            case 1 -> m.ask(BOOKS, "追蹤多出來的費用",
                    "每次按成交金額算費用。買進付千分之一，賣出付千分之二。甲乙最初買進和最後賣出的費用相同。",
                    "乙中途賣出又買回，額外花了幾元？", "164 元", "54 元", "328 元",
                    "只加乙獨有的兩筆。55,000 元賣出，54,000 元買回。",
                    "賣出付 55,000 × 0.2% = 110 元。買回付 54,000 × 0.1% = 54 元。兩筆合計 164 元，剛好是乙落後的金額。");
            case 2 -> m.ask(BOOKS, "只改買回價", "其他條件一樣，乙改在 53 元買回。每單位又便宜 1 元，買入費也少 1 元。",
                    "這次乙比甲多賺多少？", "837 元", "1,000 元", "2,000 元",
                    "先算賣 55、買 53 的差額，再扣掉漏領的 1,000 元和兩筆費用。",
                    "2,000 − 1,000 − 110 − 53 = 837 元。乙淨賺 8,673 元。試著調回 54 元，看看差額如何翻轉。");
            case 3 -> plan(m);
            case 4 -> missed(m);
            case 5 -> m.ask(BOOKS, "拿到成績單後", "甲乙從同一天比到同一天。乙有一段時間只拿現金，避開了下跌的可能，也可能錯過上漲。"
                            + "報酬率是淨賺除以本金，例如賺 1,000 元、投入 10 萬元，報酬率就是 1%。",
                    "為何不能憑 53 元買回的結果就說換手更好？",
                    "事前未必買得到，還要比期間和風險", "賺錢就表示每次都能買到低點", "只要配息，甲就一定贏",
                    "先想像你還站在賣出當天，並不知道接下來的價格。",
                    "同樣賺 1%，等一天或一年、途中曾跌 1% 或 20%，意義不同。比較同期的淨報酬，也要問能承受多少下跌或錯過多少上漲。");
            default -> throw new IllegalArgumentException("index");
        };
    }

    private static LessonStep plan(Market m) {
        // A preview needs the same market data as the locked question. Submission is
        // disabled until the learner commits a personal plan in ChapterProgress.
        return m.ask(PLAN, "先寫規則，再看後市",
                "乙已在 " + m.sale + " 元賣光。每天看一次報價，第一次符合價格和含費預算就買回 1,000 單位。買入費 0.1%。到期沒買到就保留現金。",
                "你會在什麼條件下買回？", "等待天數", "最高單價", "含費上限",
                "先決定期限，再選出價和最多願意投入的總額。", "按下鎖定，才能看到未來三天的報價。");
    }

    public static final class Plan {
        public final int days, limit, budget;

        public Plan(int days, int limit, int budget) {
            this.days = days;
            this.limit = limit;
            this.budget = budget;
        }

        LessonStep settle(LessonStep preview) {
            Market market = new Market(preview.data);
            if (days < 1 || days > 3 || !contains(market.limits(), limit) || !contains(market.budgets(), budget))
                throw new IllegalArgumentException("invalid plan");
            int day = market.fillDay(days, limit, budget);
            int price = day == 0 ? 0 : market.quote(day);
            StringBuilder why = new StringBuilder();
            for (int i = 1; i <= days; i++) {
                int quote = market.quote(i), total = quote * (UNITS + 1);
                why.append("第 ").append(i).append(" 天");
                if (quote > limit) why.append("超過限價。");
                else if (total > budget) why.append("含費要 ").append(money(total)).append(" 元，超過預算。");
                else {
                    why.append("兩項都符合，花 ").append(money(total)).append(" 元買回。");
                    break;
                }
            }
            if (day == 0) why.append("到期就保留現金。");
            why.append("期末和持有相比，").append(comparison(market.gap(price))).append("。");
            // Day 1 is above all selectable limits in these scenarios.
            return new LessonStep(preview.title, preview.body, "依照你鎖定的規則，哪天會買回？",
                new String[]{"不成交，保留現金", "第 2 天", "第 3 天"}, day == 0 ? 0 : day - 1,
                "先刪掉超過期限或限價的日子，再把每單位報價乘 1,001，就得到買入含費總額。",
                why.toString(), PLAN, preview.data);
        }

        private static boolean contains(int[] options, int value) {
            for (int option : options) if (option == value) return true;
            return false;
        }
    }

    private static LessonStep missed(Market m) {
        int net = m.account(true, END, 0).net();
        return m.ask(MISSED, "等不到低價", "乙在 " + m.sale + " 元賣光，等 3 天，只在 " + m.bid
                        + " 元以下（含）買回。每天報價都高於賣價。甲照常持有並領配息。" + RULES,
                "乙從最初買入到最後結算，共淨賺多少？",
                money(net) + " 元", money((m.sale - m.entry) * UNITS) + " 元", money(net + m.dividend * UNITS) + " 元",
                "乙只有最初買入和中途賣出。後來沒有持倉，不能再算配息或漲幅。",
                "乙賺價差 " + money((m.sale - m.entry) * UNITS) + " 元，扣買入 " + m.entry + " 元與賣出 " + 2 * m.sale
                        + " 元，淨賺 " + money(net) + " 元。空手期間漲價也不會增加現金。");
    }
}
