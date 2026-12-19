package me.momonong.archduel.engine;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Stable chapter and paragraph IDs are used by offline saves. */
public final class CaseLibrary {
    private CaseLibrary() {}
    public enum Track { SYSTEMS, MARKET }
    public record Chapter(String id, Track track, String title, List<Lesson> lessons) {}
    public record Lesson(String id, String title, boolean playable, String presetId, String screenId) {
        public Lesson(String id, String title, boolean playable, String presetId) {
            this(id, title, playable, presetId, playable ? id : "");
        }
    }
    public record Clue(String id, String caseId, String source, String paragraph, String phenomenon,
                       List<String> tags, String excerpt) {
        public Clue { tags = Collections.unmodifiableList(new ArrayList<>(tags)); }
    }
    private static Lesson planned(String id, String title) { return new Lesson(id, title, false, ""); }
    private static Chapter chapter(String id, Track track, String title, Lesson... lessons) {
        return new Chapter(id, track, title, Collections.unmodifiableList(Arrays.asList(lessons)));
    }
    private static final List<Chapter> CHAPTERS = Collections.unmodifiableList(Arrays.asList(
        chapter("ch1", Track.SYSTEMS, "資料、降維與 Baseline",
            new Lesson("samples", "抽查原始樣本", true, "", "baseline"),
            new Lesson("reduction", "比較維度與降維", true, "", "baseline"),
            new Lesson("baseline", "驗證 Baseline", true, DataCase.STARTER_PRESET.id())),
        chapter("ch2", Track.SYSTEMS, "視覺骨幹與空間特徵",
            new Lesson("spatial", "Feature Map 的 H × W 與通道 C", true, ""),
            new Lesson("kernel", "3×3 堆疊、大核與感受野", true, ""),
            new Lesson("skip", "ResNet 殘差流與 U-Net 跳接", true, ""),
            new Lesson("detection", "物件偵測網格與 Detection Head", true, "")),
        chapter("ch3", Track.SYSTEMS, "Transformer 與現代 LLM",
            planned("rnn", "RNN 序列依賴與平行化"),
            planned("attention", "從 Q、K、V 到多頭注意力 MHA"),
            planned("norm", "Pre-LN、Post-LN 與 RMSNorm"),
            planned("causal", "Decoder-Only、因果遮罩與 RoPE 長上下文"),
            planned("swiglu", "SwiGLU 的門控前饋層")),
        chapter("ch4", Track.SYSTEMS, "混合專家架構 MoE",
            new Lesson("moe", "誰塞住了專家佇列？", true, "moe-router"),
            planned("expert-residency", "全量常駐顯存與跨節點通訊")),
        chapter("ch5", Track.SYSTEMS, "VLM 與多模態對齊",
            planned("patch", "ViT patchify 與 CLIP 對比對齊"),
            planned("bridge", "線性投影、Resampler 與 Q-Former"),
            planned("image-tokens", "高解析度 Token 膨脹與顯存、延遲")),
        chapter("ch6", Track.SYSTEMS, "推論瓶頸與 KV Cache",
            planned("prefill", "用 Roofline 比較 Prefill 算力與 Decode 頻寬"),
            new Lesson("kv", "KV Cache 容量戰", true, "batch-check"),
            planned("hbm", "HBM 與 SRAM 搬移、FlashAttention 與 GQA")),
        chapter("ch7", Track.SYSTEMS, "訓練帳本、壓縮與平行",
            planned("train-ledger", "權重、梯度、最佳化器與激活值帳本"),
            planned("finetune", "微調、精度與訓練成本"),
            planned("compress", "INT8、INT4、FP8 與離群值；剪枝與蒸餾"),
            planned("parallel", "TP、PP 與 ZeRO 的分工")),
        chapter("ch8", Track.SYSTEMS, "推論服務與 Agent 排障",
            planned("tool-loop", "Tool Schema、攔截、執行與 Observation 回灌"),
            planned("context", "Context 膨脹、壓縮與外部暫存"),
            planned("recover", "Checkpoint、Rollback 與人工介入"),
            planned("control", "Supervisor 與確定性 Workflow 的邊界"),
            planned("serving", "PagedAttention、Continuous Batching 與推測解碼"),
            planned("triage", "跨層混合問題診斷")),
        chapter("tape", Track.MARKET, "盤面與籌碼",
            new Lesson("market", "K 線收盤前後的賣壓", true, ""),
            new Lesson("oscillation", "超買、超賣與震盪", true, ""),
            new Lesson("institution", "三大法人買賣超與籌碼流向", true, "")),
        chapter("news", Track.MARKET, "基本面與消息面",
            new Lesson("valuation", "營收、毛利與估值體檢", true, ""),
            new Lesson("news-impact", "利多出盡與利空鈍化", true, "")),
        chapter("risk", Track.MARKET, "量化與風控",
            new Lesson("friction", "換手成本戰", true, ""),
            new Lesson("backtest", "拆解回測偏誤", true, ""),
            new Lesson("drawdown", "最大回撤與主線模型／MoE 裝備聯動", true, ""))
    ));
    public static List<Chapter> chapters() { return CHAPTERS; }
    public static Lesson lesson(String id) {
        for (Chapter c : CHAPTERS) for (Lesson l : c.lessons) if (l.id.equals(id)) return l;
        throw new IllegalArgumentException("Unknown lesson: " + id);
    }

    public static List<Clue> corpus() { return Corpus.CLUES; }

    private static final class Corpus {
        private static final List<Clue> CLUES = build();

        private static List<Clue> build() {
            List<Clue> entries = new ArrayList<>();
            entries.addAll(DataCase.clues());
            entries.addAll(MoeCase.clues());
            entries.addAll(MarketCase.clues());
            for (Mission mission : Mission.values()) entries.addAll(mission.clues());
            for (FieldMission mission : FieldMission.values()) {
                List<String> tags = mission == FieldMission.KV ? Arrays.asList("推論", "KV Cache", "容量")
                        : Arrays.asList("交易成本", "滑價", "換手");
                entries.add(new Clue(mission.id + "-source-0", mission.id, mission.sourceA, "紀錄 1",
                        mission.threat, tags, mission.clueA));
                entries.add(new Clue(mission.id + "-source-1", mission.id, mission.sourceB, "紀錄 2",
                        mission.threat, tags, mission.clueB));
            }
            return Collections.unmodifiableList(entries);
        }
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).trim();
    }

    /** Empty filters match all. Words are ANDed across a paragraph's original text and metadata. */
    public static List<Clue> search(List<Clue> corpus, String scope, String query, String phenomenon, String tag) {
        List<Clue> matches = new ArrayList<>();
        String[] words = normalize(query).split("\\s+");
        String topicFilter = normalize(phenomenon);
        String tagFilter = normalize(tag);
        List<String> scopedLessons = new ArrayList<>();
        scopedLessons.add(scope);
        for (Chapter chapter : CHAPTERS) {
            if (chapter.id.equals(scope)) for (Lesson lesson : chapter.lessons) scopedLessons.add(lesson.id);
        }
        for (Clue clue : corpus) {
            if (!scope.isEmpty() && !scopedLessons.contains(clue.caseId)) continue;
            if (!topicFilter.isEmpty() && !topicFilter.equals(normalize(clue.phenomenon))) continue;
            if (!tagFilter.isEmpty() && clue.tags.stream().noneMatch(value -> tagFilter.equals(normalize(value)))) continue;
            String text = normalize(clue.source + " " + clue.paragraph + " " + clue.phenomenon + " "
                    + String.join(" ", clue.tags) + " " + clue.excerpt);
            boolean found = true;
            for (String word : words) {
                if (!text.contains(word)) { found = false; break; }
            }
            if (found) matches.add(clue);
        }
        return Collections.unmodifiableList(matches);
    }
}
