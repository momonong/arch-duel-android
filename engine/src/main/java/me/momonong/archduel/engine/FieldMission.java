package me.momonong.archduel.engine;

import java.util.List;
import java.util.Arrays;
import java.util.Collections;

/** Two short offline encounters. Every figure is from a fixed teaching scenario. */
public enum FieldMission {
    KV("kv", "KV Cache 容量戰", "快取溢位", "讓至少 3 條請求同時解碼，守住 192 MiB 的 KV 空間。",
        "容量快照", "壓測記錄",
        "16 層 × 4 個 KV heads × 64 維，K 與 V 都是 FP16。每條請求 4,096 tokens。",
        "4 路解碼共占 256 MiB，超過 192 MiB 預算；算力利用率只有 41%。",
        "哪個資源先耗盡？", "KV Cache 容量", "GPU 算力", "併發排程器", Arrays.asList("2 路解碼", "3 路解碼", "4 路解碼")),
    FRICTION("friction", "換手成本戰", "雙邊摩擦", "在三個交易窗口內完成正淨收益。每次往返使用相同本金。",
        "成交費率", "窗口毛利",
        "這組教學撮合每一側收 10 bp 手續費，加 5 bp 滑價。1 bp 是本金的萬分之一。",
        "教學盤的 A、B、C 窗口分別提供 12、48、14 bp 毛利。各筆本金 10,000 點，三窗獨立。",
        "哪些差價值得出手？", "毛利須高於來回成本", "有正價差就進場", "下單規則", Arrays.asList("進入所有窗口", "只進入高於成本的窗口", "全程觀望"));

    public final String id, title, threat, objective, sourceA, sourceB, clueA, clueB, question, supported, distractor, slot;
    public final List<String> choices;
    FieldMission(String id, String title, String threat, String objective, String sourceA, String sourceB,
                 String clueA, String clueB, String question, String supported, String distractor, String slot, List<String> choices) {
        this.id = id; this.title = title; this.threat = threat; this.objective = objective;
        this.sourceA = sourceA; this.sourceB = sourceB; this.clueA = clueA; this.clueB = clueB;
        this.question = question; this.supported = supported; this.distractor = distractor; this.slot = slot;
        this.choices = Collections.unmodifiableList(choices);
    }
    public static final int KV_BUDGET_MIB = 192;
    public static final int ROUND_TRIP_BP = 2 * (10 + 5);
    public static final List<Integer> WINDOWS = Collections.unmodifiableList(Arrays.asList(12, 48, 14));
    public static int kvMiB(int concurrency) { return (16 * 4 * 64 * 2 * 2 * 4096 / (1 << 20)) * concurrency; }
    public static int netWindow(int grossBp) { return grossBp - ROUND_TRIP_BP; }
    public record Outcome(boolean cleared, String readout, String detail) {}
    public Outcome resolve(int citation, boolean diagnosed, int pick) {
        if (citation < 0 || citation > 1 || pick < 0 || pick >= choices.size()) {
            throw new IllegalArgumentException("Unknown source or module selection");
        }
        // Either observed trace can be cited. Diagnosis and the actual deployed action must both work.
        if (this == KV) {
            int lanes = pick + 2;
            int size = kvMiB(lanes);
            boolean fits = size <= KV_BUDGET_MIB;
            String measured = lanes + " 路 · " + size + " / " + KV_BUDGET_MIB + " MiB";
            String detail = !fits ? "容量超出 " + (size - KV_BUDGET_MIB) + " MiB，請求無法全數配置。"
                    : lanes < 3 ? "容量足夠，但只服務兩條請求，未達三路吞吐目標。" : "三條請求各占 64 MiB，剛好用完快取預算。";
            return new Outcome(diagnosed && fits && lanes >= 3, measured, diagnosed ? detail : detail + " 對照兩段記錄，再辨認最先耗盡的資源。");
        }
        int net = 0, filled = 0;
        for (int gross : WINDOWS) {
            if (pick == 0 || (pick == 1 && gross > ROUND_TRIP_BP)) { net += netWindow(gross); filled++; }
        }
        String readout = filled + " 筆成交 · 淨額 " + (net > 0 ? "+" : "") + net + " 點";
        String detail = "每筆往返扣 " + ROUND_TRIP_BP + " 點。" + (filled == 0 ? "本次沒有成交。" :
                "本次共扣 " + filled * ROUND_TRIP_BP + " 點。") + (diagnosed ? "" : " 判讀時要算進買賣兩側的支出。");
        return new Outcome(diagnosed && net > 0, readout, detail);
    }
}
