package me.momonong.archduel.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A deterministic match. Cash is included in equity; drawdown is in basis points. */
public final class Duel {
    public enum Action {
        CLEAN("清洗資料與篩選特徵", "剔除噪聲，提升資料品質", 6, 4, 8),
        BASELINE("建立統計基線", "低成本驗證模型是否偏移", 4, 1, 11),
        COMPRESS("壓縮推論模型", "釋放頻寬，犧牲少量精度", 8, 18, -4),
        GUARD("重試與狀態護欄", "限制重試，隔離失敗請求", 9, 3, 6),
        ADAPTER("低精度局部微調", "凍結主幹，只訓練適配器", 6, 3, 12),
        FULL_TUNE("全精度微調", "更新全部權重，可適應較深的偏移", 11, 3, 21);

        public final String label, hint;
        public final int cost;
        private final int relief, resilience;

        Action(String label, String hint, int cost, int relief, int resilience) {
            this.label = label;
            this.hint = hint;
            this.cost = cost;
            this.relief = relief;
            this.resilience = resilience;
        }
    }

    public enum Allocation {
        RESERVE("穩健保本緩衝", "最多變現 7 點，補充營運現金"),
        MOMENTUM("趨勢動能配置", "最多加碼 8 點，放大漲跌"),
        REBALANCE("分散再平衡", "將現金與持倉調回各半"),
        PROTECT("回撤保護控管", "付 2 點保費，限制持倉漲跌");

        public final String label, hint;

        Allocation(String label, String hint) {
            this.label = label;
            this.hint = hint;
        }
    }

    public enum Stage {
        DIRTY_INPUT("髒資料湧入", "資料品質", "感測資料出現缺值與重複欄位，前處理佇列開始堆積。市場小幅回暖。",
                Action.CLEAN, "缺值與冗餘特徵", 22, 6, 8),
        BLIND_TEST("盲測分布偏移", "模型驗證", "訓練分數穩定，盲測誤差卻持續上升。市場同步回檔。",
                Action.BASELINE, "盲測分布偏移", 22, 8, -12),
        BANDWIDTH("頻寬告急", "推論瓶頸", "尖峰請求塞滿傳輸通道，大模型開始逾時。市場出現反彈。",
                Action.COMPRESS, "頻寬不足", 26, 4, 16),
        RETRY_STORM("重試風暴", "Agent 容錯", "外部工具間歇失敗，重複呼叫放大流量。市場急跌，現金吃緊。",
                Action.GUARD, "連鎖重試", 31, 8, -20),
        ADAPTATION("記憶體爭奪戰", "訓練適應", "新樣本含非線性交互作用。訓練槽只有 48 MiB；顯存溢出會排擠線上推論。",
                Action.ADAPTER, "任務偏移", 20, 9, 4);

        public final String title, category, description;
        private final Action counter;
        private final String threat;
        public final int pressure;
        final int erosion, market;

        Stage(String title, String category, String description, Action counter, String threat,
              int pressure, int erosion, int market) {
            this.title = title;
            this.category = category;
            this.description = description;
            this.counter = counter;
            this.threat = threat;
            this.pressure = pressure;
            this.erosion = erosion;
            this.market = market;
        }
    }

    public enum Outcome { ACTIVE, HELD, OVERLOADED, BANKRUPT }

    public record Stats(int load, int resilience, int cash, int equity, int peakEquity, int maxDrawdownBp) {}
    public record Report(Stage stage, Action action, Allocation allocation, Stats before, Stats after,
                         int incoming, int defended, String modelReason, String fundReason) {}
    private record Funds(int cash, int equity, String reason) {}

    public final Stats stats;
    public final Outcome outcome;
    public final List<Report> history;
    private static final List<Stage> ORIGINAL = immutableList(Stage.DIRTY_INPUT, Stage.BLIND_TEST, Stage.BANDWIDTH, Stage.RETRY_STORM);
    private static final List<Stage> CAMPAIGN = immutableList(Stage.DIRTY_INPUT, Stage.BLIND_TEST, Stage.BANDWIDTH, Stage.ADAPTATION, Stage.RETRY_STORM);
    private static final List<Action> ORIGINAL_ACTIONS = immutableList(Action.CLEAN, Action.BASELINE, Action.COMPRESS, Action.GUARD);
    private static final List<Action> TRAINING_ACTIONS = immutableList(Action.ADAPTER, Action.FULL_TUNE, Action.BASELINE, Action.COMPRESS);
    public final boolean legacy;
    public int roundCount() { return legacy ? ORIGINAL.size() : CAMPAIGN.size(); }

    public List<Action> actions(Stage stage) {
        if (!legacy && stage == Stage.ADAPTATION) return TRAINING_ACTIONS;
        return ORIGINAL_ACTIONS;
    }

    private Duel(Stats stats, Outcome outcome, List<Report> history, boolean legacy) {
        this.legacy = legacy;
        this.stats = stats;
        this.outcome = outcome;
        this.history = Collections.unmodifiableList(history);
    }

    public static Duel start() {
        return start(false);
    }

    /** A v0.1 save finishes with its original balance and sequence. */
    public static Duel start(boolean legacy) {
        return new Duel(new Stats(32, 44, 50, 100, 100, 0), Outcome.ACTIVE, Collections.emptyList(), legacy);
    }

    public Stage stage() {
        if (outcome != Outcome.ACTIVE) throw new IllegalStateException("對戰已結束");
        return (legacy ? ORIGINAL : CAMPAIGN).get(history.size());
    }

    public Duel settle(Action action, Allocation allocation) {
        Stage stage = stage();
        return resolve(stage, action, allocation, 0, 0, history.size() + 1 == roundCount());
    }

    public record Defense(int incoming, int relief, int resilience, int actionCost, boolean countered, String detail) {}
    public record TrainingMemory(int weights, int gradients, int optimizer, int activations) {
        public int total() { return weights + gradients + optimizer + activations; }
    }

    public Defense forecast(Stage stage, Action action) {
        if (!actions(stage).contains(action)) throw new IllegalArgumentException("本關無此行動");
        boolean countered = action == stage.counter || (stage == Stage.ADAPTATION && action == Action.FULL_TUNE);
        int incoming = stage.pressure;
        int relief = action.relief + (countered ? 12 : 0) + (stats.resilience >= 65 ? 4 : 0);
        int stability = action.resilience - stage.erosion + (countered ? 8 : 0);
        int cost = action.cost;
        String detail = "";
        if (!legacy) {
            switch (stage) {
                case DIRTY_INPUT -> detail = countered ? "剔除缺值與冗餘特徵，下一場盲測的偏移傷害減半。" : "噪聲將隨資料流進入盲測。";
                case BLIND_TEST -> {
                    boolean clean = history.stream().anyMatch(r -> r.stage == Stage.DIRTY_INPUT && r.action == Action.CLEAN);
                    if (clean) stability += stage.erosion / 2;
                    detail = (clean ? "資料健檢使偏移傷害減半。" : "未經清洗的訊號承受完整偏移。")
                            + (action == Action.BASELINE ? "低算力基線以保留集檢查過擬合。" : "");
                }
                case BANDWIDTH -> {
                    int bytes = action == Action.COMPRESS ? 8 : 24;
                    int ticks = (bytes + 11) / 12;
                    incoming += (ticks - 1) * 6;
                    detail = "推論權重搬移 " + bytes + " MiB，以每拍 12 MiB 需 " + ticks + " 拍。"
                            + (action == Action.COMPRESS ? "量化誤差扣 4 點穩健度。" : "等待的每拍增加 6 點負載。");
                }
                case ADAPTATION -> {
                    if (action == Action.ADAPTER || action == Action.FULL_TUNE) {
                        TrainingMemory memory = action == Action.ADAPTER ? new TrainingMemory(8, 2, 4, 8) : new TrainingMemory(12, 12, 24, 16);
                        int spill = Math.max(0, memory.total() - 48);
                        incoming += spill / 2;
                        detail = "權重 " + memory.weights + "、梯度 " + memory.gradients + "、最佳化器 " + memory.optimizer
                                + "、激活 " + memory.activations + "，合計 " + memory.total() + "/48 MiB。"
                                + (spill > 0 ? "溢出搬移增加 " + spill / 2 + " 點負載。" : "凍結主幹節省記憶體，但可調參數較少。");
                    } else if (action == Action.BASELINE) {
                        stability -= 8;
                        detail = "線性基線省算力，但無法擬合交互作用，穩健度再扣 8 點。";
                    } else detail = "只壓縮推論，未學習新分布。";
                }
                case RETRY_STORM -> {
                    int retries = action == Action.GUARD ? 2 : 6;
                    int steps = retries + (action == Action.GUARD ? 1 : 0);
                    incoming += 2 * retries;
                    cost += steps;
                    detail = (action == Action.GUARD ? "保存檢查點後只重試失敗步驟，上限 2 次。" : "重跑整條工具鏈，觸發 6 次重試。")
                            + "執行 " + steps + " 步，額外花費 " + steps + "。";
                }
            }
        }
        return new Defense(incoming, relief, stability, cost, countered, detail);
    }

    // Route events use the same settlement, liquidity and drawdown rules as the campaign.
    Duel resolve(Stage stage, Action action, Allocation allocation, int eventPressure, int eventCash, boolean finish) {
        if (outcome != Outcome.ACTIVE) throw new IllegalStateException("對戰已結束");
        Objects.requireNonNull(allocation);
        Defense defense = forecast(stage, action);
        int incoming = defense.incoming + eventPressure;
        int load = score(stats.load + incoming - defense.relief);
        int resilience = score(stats.resilience + defense.resilience);
        int operatingCost = load >= 72 ? 8 : 3;
        int revenue = defense.countered ? 8 : 2;
        Funds funds = allocate(allocation, stage.market, stats.cash + eventCash + revenue - defense.actionCost - operatingCost);
        int peak = Math.max(stats.peakEquity, funds.equity);
        int drawdown = ((peak - funds.equity) * 10_000 + peak / 2) / peak;
        Stats after = new Stats(load, resilience, funds.cash, funds.equity, peak,
                Math.max(stats.maxDrawdownBp, drawdown));
        String modelReason = action.label + (defense.countered ? "化解" : "未能直接化解") + stage.threat
                + (defense.countered ? "，額外卸載 12 點。" : "，壓力持續。")
                + defense.detail + "行動花費 " + defense.actionCost + "，營運花費 " + operatingCost + "，服務收入 " + revenue + "。";
        List<Report> rounds = new ArrayList<>(history);
        rounds.add(new Report(stage, action, allocation, stats, after, incoming, defense.relief, modelReason, funds.reason));
        Outcome end = Outcome.ACTIVE;
        if (after.cash == 0) end = Outcome.BANKRUPT;
        else if (after.load == 100) end = Outcome.OVERLOADED;
        else if (finish) end = Outcome.HELD;
        return new Duel(after, end, rounds, legacy);
    }

    private Funds allocate(Allocation allocation, int market, int cash) {
        int invested = stats.equity - stats.cash;
        int trade; // Positive buys holdings, negative sells them.
        int returnPercent = market;
        switch (allocation) {
            case RESERVE -> trade = -Math.min(invested, 7);
            case MOMENTUM -> {
                trade = Math.min(Math.max(cash, 0), 8);
                returnPercent = market * 3 / 2;
            }
            case REBALANCE -> {
                trade = Math.max(0, (cash + invested) / 2) - invested;
                returnPercent = market * 2 / 3;
            }
            case PROTECT -> {
                cash -= 2;
                trade = 0;
                returnPercent = Math.max(-3, Math.min(6, market));
            }
            default -> throw new AssertionError(allocation);
        }
        int friction = legacy ? 0 : (Math.abs(trade) + 7) / 8;
        cash -= trade + friction;
        invested += trade;
        int gain = invested * returnPercent / 100;
        int equity = Math.max(0, cash + invested + gain);
        String move = trade > 0 ? "加碼 " + trade : trade < 0 ? "變現 " + -trade : "維持持倉";
        String reason = allocation.label + "，" + move + (allocation == Allocation.PROTECT ? "、支付保費 2" : "")
                + (legacy ? "" : "，換手摩擦 " + friction) + "。持倉報酬 " + returnPercent + "%，損益 " + (gain > 0 ? "+" : "") + gain + "。";
        return new Funds(Math.max(0, cash), equity, reason);
    }

    @SafeVarargs
    private static <T> List<T> immutableList(T... items) {
        return Collections.unmodifiableList(java.util.Arrays.asList(items));
    }

    private static int score(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
