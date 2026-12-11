package me.momonong.archduel.engine;

import static me.momonong.archduel.engine.Duel.*;

/** A short supply run. The traversed distances are sufficient to reconstruct the board and ledger. */
public final class Expedition {
    public enum Tile {
        BASE("出發基地", "帶隊穿過五個區段。", Stage.DIRTY_INPUT, Action.CLEAN, Allocation.RESERVE, 0, 0),
        DEPOT("冷資料倉", "回收乾淨樣本，釋放佇列並補充現金。", Stage.DIRTY_INPUT, Action.CLEAN, Allocation.RESERVE, -8, 8),
        EXCHANGE("競價中繼站", "承接急單獲得酬金，跟隨動能持倉承擔回檔。", Stage.BLIND_TEST, Action.BASELINE, Allocation.MOMENTUM, 8, 10),
        CAMP("資源補給站", "領取訓練配額，用適配器更新主幹以外的權重。", Stage.ADAPTATION, Action.ADAPTER, Allocation.RESERVE, -10, 14),
        GATE("逾時岔口", "工具失聯，啟動重試護欄與回撤保護。", Stage.RETRY_STORM, Action.GUARD, Allocation.PROTECT, 12, -5),
        PORT("交付港", "壓縮模型通過最後一段窄頻通道，交付獲得尾款。", Stage.BANDWIDTH, Action.COMPRESS, Allocation.REBALANCE, 0, 9);

        public final String title, story;
        public final Stage stage;
        public final Action action;
        public final Allocation allocation;
        public final int pressure, cash;
        Tile(String title, String story, Stage stage, Action action, Allocation allocation, int pressure, int cash) {
            this.title = title;
            this.story = story;
            this.stage = stage;
            this.action = action;
            this.allocation = allocation;
            this.pressure = pressure;
            this.cash = cash;
        }
    }

    public record Move(int steps, Tile destination, int pressure, int cash) {}
    public final int position;
    public final Duel duel;
    public final String trail;
    public static final int FINISH = Tile.PORT.ordinal();

    private Expedition(int position, Duel duel, String trail) {
        this.position = position;
        this.duel = duel;
        this.trail = trail;
    }

    public static Expedition start() { return new Expedition(0, Duel.start(), ""); }

    public Move preview(int steps) {
        if (duel.outcome != Outcome.ACTIVE) throw new IllegalStateException("遠征已結束");
        if (steps < 1 || steps > 2 || position + steps > FINISH) throw new IllegalArgumentException("無法抵達");
        Tile tile = Tile.values()[position + steps];
        int toll = steps == 2 ? 3 : 0;
        return new Move(steps, tile, tile.pressure, tile.cash - toll);
    }

    public Expedition travel(int steps) {
        Move move = preview(steps);
        Tile tile = move.destination;
        Duel next = duel.resolve(tile.stage, tile.action, tile.allocation, move.pressure, move.cash, tile == Tile.PORT);
        return new Expedition(position + steps, next, trail + steps);
    }

    public static Expedition restore(String trail) {
        if (trail.length() > FINISH) throw new IllegalArgumentException("路線過長");
        Expedition route = start();
        for (int i = 0; i < trail.length(); i++) route = route.travel(trail.charAt(i) - '0');
        return route;
    }
}
