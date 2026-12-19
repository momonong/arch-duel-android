package me.momonong.archduel.engine;

import java.util.*;
import static me.momonong.archduel.engine.TowerProblem.*;

/** Players construct valid adversarial input, not a fixed answer. Each digit indexes a tile. */
public record Counterexample(TowerProblem problem, int left, int right, String constraint, String clue) {
    public record Trial(boolean valid, boolean broke, String tip, TowerProblem.Input input,
                        TowerMachine.Result result, String expected) {}
    private static final int[] TILES = {-2, 0, 1, 2, 3, 4};
    public static Counterexample of(TowerProblem p) {
        return switch (p) {
            case FIND -> new Counterexample(p, 0, 1, "找 4，找不到應交 −1。", "它把沒找到和第一格混在一起了。");
            case PEAK -> new Counterexample(p, 1, 0, "找最高值。", "起始值不一定是陣列的一員。");
            case REMOVE -> new Counterexample(p, 2, 0, "移除所有 2，其他值保留。", "比目標更小的值應該留下嗎？");
            case TRADE -> new Counterexample(p, 1, 0, "非負價格，先買後賣。", "想像一直下跌的行情。");
            case PAIRS -> new Counterexample(p, 1, 0, "目標 4，恰有一對不同位置的解。", "讓一格看似可以和自己配對。");
            case BOOK -> new Counterexample(p, 1, 0, "查編號 4 的最後座位，沒有交 −1。", "如果編號比座位數還大呢？");
            case DUPLICATE -> new Counterexample(p, 0, 2, "判斷是否有重複值。", "負數的正負號可能在登記時消失。");
            case ANAGRAM -> new Counterexample(p, 0, 1, "拼出 s，與 t = aba 比較能否重排。", "總數相同還要核對每個字母。");
            case TOP -> new Counterexample(p, 0, 1, "只取一個最常見的值，第一名不可平手。", "讓最常見和最少見的是不同值。");
            case HASH -> new Counterexample(p, 0, 1, "目標 4，恰有一對不同位置的解。", "字典存的是座位還是能量？");
        };
    }
    public String[] tiles() {
        if (problem == ANAGRAM) return new String[]{"a","b","c"};
        if (problem == TRADE) return new String[]{"0","1","2","3","4"};
        return new String[]{"-2","0","1","2","3","4"};
    }
    public String display(String draft) {
        String[] keys = tiles();
        List<String> text = new ArrayList<>();
        if (draft.matches("[0-" + (keys.length - 1) + "]{0,6}")) {
            for (char c : draft.toCharArray()) text.add(keys[c - '0']);
        }
        return problem == ANAGRAM ? String.join("", text) : text.toString();
    }
    public Trial test(String draft) {
        if (!draft.matches("[0-" + (tiles().length - 1) + "]{1,6}"))
            return invalid("選一到六格，建一筆合法輸入。");
        int[] a = new int[draft.length()];
        for (int i = 0; i < a.length; i++) {
            int key = draft.charAt(i) - '0';
            a[i] = problem == ANAGRAM || problem == TRADE ? key : TILES[key];
        }
        int target = problem == TOP ? 1 : problem == REMOVE ? 2 : 4;
        if (problem.boss()) {
            int solutions = 0;
            for (int i = 0; i < a.length; i++) for (int j = i + 1; j < a.length; j++)
                if (a[i] + a[j] == target) solutions++;
            if (solutions != 1) return invalid("目前有 " + solutions + " 組解。必須剛好有一對不同位置能湊成 4。");
        }
        if (problem == TOP) {
            Map<Integer,Integer> counts = new HashMap<>();
            for (int x : a) counts.put(x, counts.getOrDefault(x, 0) + 1);
            if (Collections.frequency(counts.values(), Collections.max(counts.values())) != 1)
                return invalid("第一名平手了，再多放一本。");
        }
        Input input = new Input(a, target, problem == ANAGRAM ? "aba" : "");
        String expected = TowerMachine.expected(problem, input);
        var actual = TowerMachine.run(problem, input, left, right);
        boolean broke = problem.list() ? !TowerMachine.predict(problem, input, actual.value()) : !expected.equals(actual.display());
        String tip = !broke ? "這一筆剛好能過。再換個條件。" : draft.length() == 1
                ? "找到反例！一格已經是最短輸入。" : "找到反例！能再縮短並符合限制嗎？";
        return new Trial(true, broke, tip, input, actual, expected);
    }
    private Trial invalid(String tip) { return new Trial(false, false, tip, null, null, ""); }
}
