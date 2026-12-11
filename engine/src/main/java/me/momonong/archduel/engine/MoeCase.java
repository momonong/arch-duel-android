package me.momonong.archduel.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Replayable teaching trace with two ranks, four experts and twelve labeled tokens. */
public final class MoeCase {
    private MoeCase() {}

    public static final String ROUTER_CLUE = "moe.router";
    public static final String KERNEL_CLUE = "moe.kernels";
    public static final String LINK_CLUE = "moe.link";
    public static final String MEMORY_CLUE = "moe.memory";
    public static final String TOKENS_CLUE = "moe.tokens";
    public static final String PAPER_CLUE = "moe.paper";
    public static final int LATENCY_LIMIT_US = 650;
    public static final int REQUIRED_HITS = 10;
    private static final int RANKS = 2;
    private static final int EXPERTS = 4;
    private static final int HIDDEN = 4096;
    private static final int ELEMENT_BYTES = 2;
    private static final int LINK_BYTES_PER_US = 4096;
    private static final int ROUTER_US = 80;
    private static final int KERNEL_SETUP_US = 60;
    private static final int EXPERT_ROUTE_US = 24;
    private static final int COMBINE_US = 40;
    private static final long MIB = 1024L * 1024;
    private static final long SHARED_BYTES = 9 * 1024 * MIB;
    private static final long EXPERT_BYTES = 768 * MIB;
    private static final long SCRATCH_BYTES_PER_ROUTE = 4L * HIDDEN * ELEMENT_BYTES;
    private static final int BALANCE_PENALTY = 5;
    private static final int RANK_SCORE_STEP = 6;

    public enum Hypothesis {
        EXPERT_STRAGGLER("兩張 GPU 的專家工作不均，合併在等較慢的一張"),
        LINK("跨卡傳輸佔據關鍵路徑"),
        MEMORY("KV Cache 使顯存分配卡住");

        public final String label;
        Hypothesis(String label) { this.label = label; }
    }

    public enum Intervention {
        MOVE_EXPERTS("維持 Top‑2，改動專家放置"),
        LOWER_TOP_K("改成 Top‑1，減少每個 token 的路徑"),
        EVICT_CACHE("縮減 KV Cache，釋出顯存");

        public final String label;
        Intervention(String label) { this.label = label; }
    }

    public enum Placement {
        PACKED("集中放置", new int[]{0, 0, 0, 1}),
        SPREAD("分散放置", new int[]{0, 1, 0, 1});

        public final String label;
        private final int[] ranks;
        Placement(String label, int[] ranks) {
            this.label = label;
            this.ranks = ranks;
        }

        public String description() {
            StringBuilder left = new StringBuilder("GPU0");
            StringBuilder right = new StringBuilder("GPU1");
            for (int expert = 0; expert < ranks.length; expert++) {
                (ranks[expert] == 0 ? left : right).append(" E").append(expert);
            }
            return left + " · " + right;
        }
    }

    public enum Profile { FAST_LOCAL, BALANCED, QUALITY_REMOTE }

    public record Configuration(int topK, boolean balancing, Placement placement) {
        public Configuration {
            if (topK != 1 && topK != 2) throw new IllegalArgumentException("Top‑K must be 1 or 2");
            Objects.requireNonNull(placement, "placement");
        }

        public Profile profile() {
            if (topK == 1) return Profile.FAST_LOCAL;
            return balancing ? Profile.BALANCED : Profile.QUALITY_REMOTE;
        }

        public String encode() {
            return topK + "|" + (balancing ? 1 : 0) + "|" + placement.name();
        }

        public String summary() {
            return "Top‑" + topK + " · 均衡" + (balancing ? "開啟" : "關閉") + " · " + placement.label;
        }

        public static Configuration decode(String saved) {
            if (saved == null) return null;
            String[] fields = saved.split("\\|", -1);
            if (fields.length != 3 || !("1".equals(fields[0]) || "2".equals(fields[0]))
                    || !("0".equals(fields[1]) || "1".equals(fields[1]))) return null;
            for (Placement placement : Placement.values()) {
                if (placement.name().equals(fields[2])) {
                    return new Configuration(Integer.parseInt(fields[0]), "1".equals(fields[1]), placement);
                }
            }
            return null;
        }
    }

    public record Metrics(List<Integer> expertAssignments, List<Integer> rankAssignments,
                          int remoteRoutes, long transferBytes, int oneWayTransferUs,
                          int gpu0ComputeUs, int gpu1ComputeUs, int latencyUs,
                          long gpu0VramBytes, long gpu1VramBytes, int qualityHits, int sampleSize) {
        public int assignments() { return rankAssignments.get(0) + rankAssignments.get(1); }
        public long peakVramBytes() { return Math.max(gpu0VramBytes, gpu1VramBytes); }
    }

    public record Verdict(boolean unlocked, String explanation, String followUp) {}

    /** A submitted loadout and the result of replaying that exact loadout. */
    public record Replay(Configuration configuration, Metrics metrics) {
        public int lateByUs() { return Math.max(0, metrics.latencyUs() - LATENCY_LIMIT_US); }
        public int missingHits() { return Math.max(0, REQUIRED_HITS - metrics.qualityHits()); }
        public boolean cleared() { return lateByUs() == 0 && missingHits() == 0; }
    }

    public static Replay replay(Configuration configuration) {
        return new Replay(configuration, run(configuration));
    }

    private record Token(int homeRank, int expectedExpert, int[] preferences) {}

    private static Token token(int homeRank, int expectedExpert, int... preferences) {
        return new Token(homeRank, expectedExpert, preferences);
    }

    private static final List<Token> TRACE = Arrays.asList(
            token(0, 0, 0, 1, 2, 3),
            token(0, 1, 0, 1, 3, 2),
            token(0, 1, 1, 0, 3, 2),
            token(0, 0, 0, 1, 2, 3),
            token(0, 2, 2, 0, 1, 3),
            token(0, 1, 0, 1, 3, 2),
            token(1, 0, 0, 1, 2, 3),
            token(1, 0, 1, 0, 3, 2),
            token(1, 1, 0, 1, 2, 3),
            token(1, 1, 1, 0, 2, 3),
            token(1, 3, 3, 1, 0, 2),
            token(1, 2, 1, 2, 0, 3)
    );

    public static final Configuration BASELINE = new Configuration(2, false, Placement.PACKED);
    private static final Metrics BASELINE_METRICS = run(BASELINE);
    private static final List<CaseLibrary.Clue> CLUES = buildClues();

    public static List<CaseLibrary.Clue> clues() { return CLUES; }

    public static String modelNotes() {
        return "延遲 = 路由 " + ROUTER_US + " µs + 跨卡送出 + 較慢 GPU 的運算時間 + 跨卡送回 + 合併 "
                + COMBINE_US + " µs。每張有工作的卡有 " + KERNEL_SETUP_US + " µs 起動成本，每路運算 "
                + EXPERT_ROUTE_US + " µs。\n\n"
                + "往返傳輸 = 跨卡路數 × " + HIDDEN + " 個值 × " + ELEMENT_BYTES
                + " B × 2。模型頻寬為 " + LINK_BYTES_PER_US + " B/µs。\n\n"
                + "單卡顯存 = " + SHARED_BYTES / (1024 * MIB) + " GiB 共用基底與 KV Cache + 每個常駐專家 "
                + EXPERT_BYTES / MIB + " MiB + 每條路徑 " + SCRATCH_BYTES_PER_ROUTE / 1024 + " KiB 暫存。\n\n"
                + "路由依原排序給候選加上 " + RANK_SCORE_STEP + " 點階距。開啟均衡時，候選專家每接下過一條路再加 "
                + BALANCE_PENALTY + " 點代價。選代價最低的 K 個不同專家。命中是這批 token 選到標註目標專家的筆數。";
    }

    public static Verdict assess(Hypothesis hypothesis, Intervention action, String citation) {
        if (hypothesis == null || action == null) {
            return new Verdict(false, "推斷與行動都需要提交。", "先判斷關鍵路徑，再選擇要先驗證的改動。");
        }
        if (citation == null || citation.isEmpty()) {
            return new Verdict(false, "這次提交沒有引用 trace 段落。",
                    "哪一段同時記錄兩張 GPU 的完成時間與 combine 的開工時間？");
        }
        if (hypothesis == Hypothesis.LINK) {
            return new Verdict(false, "跨卡傳輸有成本，trace 也記錄了傳輸完成後的等待。",
                    "傳輸結束到 combine 開始相隔多久？這段時間正在執行什麼？");
        }
        if (hypothesis == Hypothesis.MEMORY) {
            return new Verdict(false, "顯存常駐量和因顯存而等待是兩件事。",
                    "能從 allocator 的 alloc_wait、retries 與 peak 三欄排除顯存阻塞嗎？");
        }
        if (PAPER_CLUE.equals(citation)) {
            return new Verdict(false, "文獻提供路由原理。這次事故的時間需要從 batch‑17 查證。",
                    "回到原始 trace，找出兩張 GPU 的完成時間和 combine 的開始時間。");
        }
        if (!KERNEL_CLUE.equals(citation)) {
            return new Verdict(false, "這段引用還無法把延誤定位到同一段 GPU 工作。",
                    "找出兩張 GPU 都完成的時間，以及 combine 要等到哪一刻才開始。");
        }
        if (action != Intervention.MOVE_EXPERTS) {
            return new Verdict(false, "引用支持兩張卡的運算時間不均。",
                    "哪個改動可保持 Top‑2，讓最忙的兩個專家分到不同 GPU，單獨檢驗你的推斷？");
        }
        return new Verdict(true, "兩張 GPU 同在 102 µs 開工，GPU1 在 186 µs 結束，combine 等到 GPU0 的 714 µs。"
                + "先保持原始路由，只改放置，就能檢驗等待來自哪裡。",
                "只改專家放置，能達到延遲目標又保住命中嗎？重播後比較兩張卡的工作量、顯存與跨卡傳輸。");
    }

    public static Metrics run(Configuration config) {
        int[] expertCounts = new int[EXPERTS];
        int[] rankCounts = new int[RANKS];
        int[] residents = new int[RANKS];
        int crossRank = 0;
        int hits = 0;
        for (int rank : config.placement().ranks) residents[rank]++;
        for (Token token : TRACE) {
            int selected = 0;
            for (int i = 0; i < config.topK(); i++) {
                int expert = chooseExpert(token, selected, expertCounts, config.balancing());
                selected |= 1 << expert;
                expertCounts[expert]++;
                int rank = config.placement().ranks[expert];
                rankCounts[rank]++;
                if (rank != token.homeRank()) crossRank++;
            }
            if ((selected & (1 << token.expectedExpert())) != 0) hits++;
        }
        int oneWayBytes = crossRank * HIDDEN * ELEMENT_BYTES;
        int oneWayUs = (oneWayBytes + LINK_BYTES_PER_US - 1) / LINK_BYTES_PER_US;
        int gpu0Us = computeUs(rankCounts[0]);
        int gpu1Us = computeUs(rankCounts[1]);
        int latencyUs = ROUTER_US + oneWayUs + Math.max(gpu0Us, gpu1Us) + oneWayUs + COMBINE_US;
        return new Metrics(counts(expertCounts), counts(rankCounts), crossRank, oneWayBytes * 2L, oneWayUs,
                gpu0Us, gpu1Us, latencyUs, memoryBytes(residents[0], rankCounts[0]),
                memoryBytes(residents[1], rankCounts[1]), hits, TRACE.size());
    }

    private static int chooseExpert(Token token, int selected, int[] counts, boolean balancing) {
        int bestExpert = -1;
        int bestCost = Integer.MAX_VALUE;
        for (int i = 0; i < EXPERTS; i++) {
            int expert = token.preferences()[i];
            if ((selected & (1 << expert)) != 0) continue;
            int cost = i * RANK_SCORE_STEP + (balancing ? counts[expert] * BALANCE_PENALTY : 0);
            if (cost < bestCost) {
                bestExpert = expert;
                bestCost = cost;
            }
        }
        return bestExpert;
    }

    private static int computeUs(int routes) {
        return routes == 0 ? 0 : KERNEL_SETUP_US + EXPERT_ROUTE_US * routes;
    }

    private static long memoryBytes(int residentExperts, int routes) {
        return SHARED_BYTES + EXPERT_BYTES * residentExperts + SCRATCH_BYTES_PER_ROUTE * routes;
    }

    private static List<Integer> counts(int[] values) {
        List<Integer> result = new ArrayList<>(values.length);
        for (int value : values) result.add(value);
        return Collections.unmodifiableList(result);
    }

    private static List<CaseLibrary.Clue> buildClues() {
        Metrics m = BASELINE_METRICS;
        int start = ROUTER_US + m.oneWayTransferUs();
        int ready0 = start + m.gpu0ComputeUs();
        int ready1 = start + m.gpu1ComputeUs();
        int combine = Math.max(ready0, ready1);
        return Collections.unmodifiableList(Arrays.asList(
                clue(ROUTER_CLUE, "router", "L01–L03", "路由計數",
                        "tokens=" + m.sampleSize() + "  top_k=2  balance=off\n"
                        + "hidden=" + HIDDEN + "  dtype=bf16  expert_hits=" + m.expertAssignments()
                        + "\n" + BASELINE.placement().description(), "router", "TopK", "專家放置"),
                clue(KERNEL_CLUE, "kernels", "L04–L07", "運算時間",
                        "GPU0  start=" + start + " µs  end=" + ready0 + " µs  routes=" + m.rankAssignments().get(0)
                        + "\nGPU1  start=" + start + " µs  end=" + ready1 + " µs  routes=" + m.rankAssignments().get(1)
                        + "\ncombine waits until " + combine + " µs\nbatch complete=" + m.latencyUs() + " µs",
                        "kernel", "GPU", "combine", "時間線"),
                clue(LINK_CLUE, "link", "L08–L10", "跨卡傳輸",
                        "dispatch " + ROUTER_US + "→" + start + " µs\nreturn " + combine + "→"
                        + (combine + m.oneWayTransferUs()) + " µs\nremote_routes=" + m.remoteRoutes()
                        + "  round_trip=" + m.transferBytes() + " B", "dispatch", "跨卡", "傳輸"),
                clue(MEMORY_CLUE, "allocator", "L11–L13", "顯存分配",
                        "GPU0  peak=" + m.gpu0VramBytes() + " B\nGPU1  peak=" + m.gpu1VramBytes()
                        + " B\ncapacity=16 GiB/GPU  alloc_wait=0 µs  retries=0", "KV Cache", "顯存", "allocator"),
                clue(TOKENS_CLUE, "token-route", "L14–L25", "逐筆專家排序",
                        tokenRows(), "token", "候選", "命中"),
                new CaseLibrary.Clue(PAPER_CLUE, "moe", "Shazeer et al. (2017) · arXiv:1701.06538", "摘要第 2 段",
                        "路由原理", Arrays.asList("MoE", "gate", "router", "稀疏路由"),
                        "“A trainable gating network determines a sparse combination of these experts to use for each example.”"
                        + "\n\n門控網路會依個別輸入挑選少數專家參與運算。在本案，Top‑K 控制每個 token 送往幾個專家。")));
    }

    private static CaseLibrary.Clue clue(String id, String file, String lines, String phenomenon,
                                         String excerpt, String... tags) {
        return new CaseLibrary.Clue(id, "moe", "trace/batch-17/" + file, lines, phenomenon, Arrays.asList(tags), excerpt);
    }

    private static String tokenRows() {
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < TRACE.size(); i++) {
            if (i > 0) rows.append('\n');
            Token token = TRACE.get(i);
            rows.append("t").append(i + 1).append("  gpu=").append(token.homeRank()).append("  rank=");
            for (int expert : token.preferences()) rows.append(expert);
            rows.append("  gold=E").append(token.expectedExpert());
        }
        return rows.toString();
    }
}
