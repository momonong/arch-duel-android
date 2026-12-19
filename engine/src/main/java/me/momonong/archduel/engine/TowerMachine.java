package me.momonong.archduel.engine;

import java.util.*;
import me.momonong.archduel.engine.TowerProblem.Input;
import static me.momonong.archduel.engine.TowerProblem.*;

/** Bounded interpreter for the two sockets of each lesson. All traces replay offline. */
public final class TowerMachine {
    public record Frame(int line, int i, int j, int work, String state, String note) {}
    public record Result(String value, String prefix, List<Frame> frames) {
        public String display() { return value + (prefix.isEmpty() ? "" : "，前段 " + prefix); }
    }
    public record Verdict(int passed, int total, Input input, Result run, String expected) {
        public boolean ok() { return passed == total; }
    }
    private final List<Frame> frames = new ArrayList<>();
    private int work;
    private void step(int line, int i, int j, String state, String note) {
        frames.add(new Frame(line, i, j, work, state, note));
    }
    private Result finish(int line, Object value) { return finish(line, value, ""); }
    private Result finish(int line, Object value, String prefix) {
        String answer = value instanceof Boolean ? ((boolean)value ? "True" : "False") : value.toString();
        step(line, -1, -1, "return " + answer, prefix.isEmpty() ? "函式回傳，停止執行。" : "只驗收前段 " + prefix);
        return new Result(answer, prefix, Collections.unmodifiableList(frames));
    }

    public static Result run(TowerProblem p, Input in, int left, int right) {
        if (left < 0 || right < 0 || left > 2 || right > 2) throw new IllegalArgumentException("Invalid program");
        return new TowerMachine().execute(p, in, left, right);
    }

    private Result execute(TowerProblem p, Input in, int l, int r) {
        int[] a = in.values().clone();
        int n = a.length, t = in.target();
        Map<Integer, Integer> d = new LinkedHashMap<>();
        switch (p) {
            case FIND:
                for (int i = 0; i < n; i++) {
                    work++;
                    step(1, i, -1, "i = " + i + "   x = " + a[i], "取出座位與能量。");
                    step(2, i, -1, a[i] + " == " + t, a[i] == t ? "找到，進入回傳。" : "還沒找到，繼續走。");
                    if (a[i] == t) return finish(3, l == 0 ? i : l == 1 ? a[i] : i + 1);
                }
                return finish(4, r == 0 ? -1 : r == 1 ? 0 : n);
            case PEAK: {
                int best = l == 0 ? a[0] : l == 1 ? 0 : Math.abs(a[0]);
                step(1, 0, -1, "best = " + best, "設定起點，注意全負數。");
                for (int i = 0; i < n; i++) {
                    int x = a[i];
                    work++;
                    step(2, i, -1, "x = " + x + "   best = " + best, "讀取下一個高度。");
                    boolean change = r == 0 ? x > best : r == 1 ? x < best : x > 0;
                    step(3, i, -1, "best = " + best, change ? "符合條件，準備覆寫。" : "條件不成立，保留紀錄。");
                    if (change) {
                        best = x;
                        step(4, i, -1, "best = " + best, "更新紀錄。");
                    }
                }
                return finish(5, best);
            }
            case REMOVE: {
                int k = 0;
                step(1, -1, 0, "k = 0", "k 指向下一個寫入位置。");
                for (int i = 0; i < n; i++) {
                    int x = a[i];
                    work++;
                    step(2, i, k, "x = " + x + "   k = " + k, "讀取位置 i，寫入位置 k。");
                    boolean keep = l == 0 ? x != t : l == 1 ? x == t : x > t;
                    step(3, i, k, "x = " + x, keep ? "保留並寫回。" : "跳過，k 不動。");
                    if (keep) {
                        a[k] = x;
                        step(4, i, k, "a = " + Arrays.toString(a), "將 " + x + " 寫到索引 " + k);
                        k++;
                        step(5, i, k, "k = " + k, "寫入位置往前一步。");
                    }
                }
                return finish(6, r == 0 ? k : r == 1 ? n : k - 1, Arrays.toString(Arrays.copyOf(a, k)));
            }
            case TRADE:
            case PAIRS: {
                int best = 0;
                boolean trade = p == TRADE;
                if (trade) step(1, -1, -1, "best = 0", "允許不交易。");
                for (int i = 0; i < n; i++) {
                    step(trade ? 2 : 1, i, -1, "i = " + i, trade ? "固定買日。" : "固定第一顆。");
                    int start = l == 0 ? i + 1 : l == 1 ? (trade ? 0 : i) : i + 2;
                    for (int j = start; j < n; j++) {
                        work++;
                        step(trade ? 3 : 2, i, j, "i = " + i + "   j = " + j, j <= i ? "警告，第二格應在第一格後方。" : "試這一對。");
                        if (trade) {
                            int diff = r == 0 ? a[j] - a[i] : r == 1 ? a[i] - a[j] : a[j] + a[i];
                            best = Math.max(best, diff);
                            step(4, i, j, "best = " + best, "這一對算出 " + diff);
                        } else {
                            int sum = a[i] + a[j];
                            step(3, i, j, "sum = " + sum, sum == t ? "等於目標。" : "還沒命中。");
                            if (sum == t) return finish(4, r == 0 ? Arrays.asList(i, j) :
                                    r == 1 ? Arrays.asList(a[i], a[j]) : Arrays.asList(i, i));
                        }
                    }
                }
                return finish(5, trade ? best : "[]");
            }
            case BOOK:
            case HASH:
            case DUPLICATE: {
                Set<Integer> seen = new LinkedHashSet<>();
                step(1, -1, -1, p == DUPLICATE ? "set()" : "{}", "從空白紀錄開始。");
                for (int i = 0; i < n; i++) {
                    int x = a[i];
                    work++;
                    step(2, i, -1, "i = " + i + "   x = " + x, "讀取這格。");
                    if (p == DUPLICATE) {
                        boolean hit = l == 0 ? seen.contains(x) : l == 1 ? !seen.contains(x) : seen.contains(i);
                        step(3, i, -1, "seen = " + seen, hit ? "條件成立，準備回傳。" : "繼續登記。");
                        if (hit) return finish(4, true);
                        seen.add(r == 0 ? x : r == 1 ? i : Math.abs(x));
                        step(5, i, -1, "seen = " + seen, "更新集合。");
                    } else {
                        if (p == HASH) {
                            int need = l == 0 ? t - x : l == 1 ? x - t : t + x;
                            step(3, i, -1, "need = " + need, "計算要查的鍵。");
                            step(4, i, d.containsKey(need) ? d.get(need) : -1, "seen = " + d,
                                    d.containsKey(need) ? "命中，讀出舊座位。" : "未命中，才登記本格。");
                            if (d.containsKey(need)) return finish(5, Arrays.asList(d.get(need), i));
                        }
                        int mode = p == HASH ? r : l;
                        d.put(mode == 1 ? i : x, mode == 0 ? i : x);
                        step(p == HASH ? 6 : 3, i, -1, (p == HASH ? "seen" : "pos") + " = " + d, "鍵在左，值在右。");
                    }
                }
                if (p == BOOK) return finish(4, d.getOrDefault(t, r == 0 ? -1 : r == 1 ? 0 : n));
                return p == HASH ? finish(7, "[]") : finish(6, false);
            }
            case ANAGRAM: {
                Map<Character, Integer> freq = new LinkedHashMap<>();
                step(1, -1, -1, "d = {}", "每個字母各有一個帳戶。");
                for (int pass = 0; pass < 2; pass++) {
                    String word = pass == 0 ? in.word() : in.other();
                    for (int i = 0; i < word.length(); i++) {
                        char c = word.charAt(i);
                        work++;
                        step(2 + pass * 2, pass == 0 ? i : -1, -1, (pass == 0 ? "s" : "t") + "[" + i + "] = " + c, "讀取字母。");
                        int delta = pass == 0 || l == 1 ? 1 : l == 0 ? -1 : 0;
                        freq.put(c, freq.getOrDefault(c, 0) + delta);
                        step(3 + pass * 2, pass == 0 ? i : -1, -1, "d = " + freq, "更新 " + c + " 的餘額。");
                    }
                }
                return finish(6, r == 0 ? freq.values().stream().allMatch(v -> v == 0)
                        : r == 1 ? freq.values().stream().mapToInt(Integer::intValue).sum() == 0 : n == in.other().length());
            }
            case TOP: {
                step(1, -1, -1, "d = {}", "建立次數表。");
                for (int i = 0; i < n; i++) {
                    work++;
                    step(2, i, -1, "x = " + a[i], "讀取書號。");
                    d.put(a[i], d.getOrDefault(a[i], 0) + 1);
                    step(3, i, -1, "d = " + d, "出現次數加一。");
                }
                List<List<Integer>> buckets = new ArrayList<>();
                for (int i = 0; i <= n; i++) buckets.add(new ArrayList<>());
                step(4, -1, -1, "len(b) = " + (n + 1), "準備分桶。");
                for (int x : d.keySet()) {
                    int idx = l == 0 ? d.get(x) : l == 1 ? 1 : n - d.get(x);
                    work++;
                    step(5, -1, -1, "x = " + x, "走訪不同書號。");
                    buckets.get(idx).add(x);
                    step(6, -1, -1, "b[" + idx + "] = " + buckets.get(idx), "放入桶中。");
                }
                List<Integer> out = new ArrayList<>();
                step(7, -1, -1, "out = []", "開始收集。");
                for (int j = 0; j <= (r == 2 ? 0 : n); j++) {
                    int idx = r == 0 ? n - j : j;
                    work++;
                    step(8, -1, -1, "b[" + idx + "] = " + buckets.get(idx), "依指定方向讀桶。");
                    out.addAll(buckets.get(idx));
                    step(9, -1, -1, "out = " + out, "附加整桶書號。");
                }
                return finish(10, out.subList(0, Math.min(t, out.size())));
            }
            default: throw new AssertionError(p);
        }
    }

    // The oracle intentionally uses different algorithms from the snippets under test.
    static String expected(TowerProblem p, Input in) {
        int[] a = in.values();
        int t = in.target();
        List<Integer> values = new ArrayList<>();
        for (int x : a) values.add(x);
        switch (p) {
            case FIND: return "" + values.indexOf(t);
            case BOOK: return "" + values.lastIndexOf(t);
            case PEAK: return "" + Collections.max(values);
            case REMOVE:
                values.removeIf(x -> x == t);
                return values.size() + "，前段 " + values;
            case TRADE:
                int low = a[0], best = 0;
                for (int x : a) {
                    best = Math.max(best, x - low);
                    low = Math.min(low, x);
                }
                return "" + best;
            case PAIRS:
            case HASH:
                for (int j = 1; j < a.length; j++) {
                    int i = values.subList(0, j).indexOf(t - a[j]);
                    if (i >= 0) return Arrays.asList(i, j).toString();
                }
                return "[]";
            case DUPLICATE:
                return new HashSet<>(values).size() < values.size() ? "True" : "False";
            case ANAGRAM:
                char[] left = in.word().toCharArray(), right = in.other().toCharArray();
                Arrays.sort(left); Arrays.sort(right);
                return Arrays.equals(left, right) ? "True" : "False";
            case TOP:
                List<Integer> keys = new ArrayList<>(new LinkedHashSet<>(values));
                keys.sort(Comparator.comparingInt(x -> -Collections.frequency(values, x)));
                return keys.subList(0, t).toString();
            default: throw new AssertionError(p);
        }
    }

    private static String sorted(String s) {
        String[] numbers = s.replace("[", "").replace("]", "").replace("，", ",").trim().split("[,\\s]+", -1);
        Arrays.sort(numbers);
        return Arrays.toString(numbers);
    }

    public static boolean predict(TowerProblem p, Input in, String guess) {
        String answer = expected(p, in).split("，")[0];
        if (p.list()) return sorted(answer).equals(sorted(guess));
        return answer.equalsIgnoreCase(guess.trim());
    }

    public static Verdict judge(TowerProblem p, Input roll, int left, int right) {
        List<Input> tests = new ArrayList<>();
        tests.add(roll);
        Collections.addAll(tests, p.checks());
        Result visible = null;
        for (int i = 0; i < tests.size(); i++) {
            Input input = tests.get(i);
            Result result = run(p, input, left, right);
            if (i == 0) visible = result;
            String answer = expected(p, input);
            if (p.list() ? !predict(p, input, result.value()) : !answer.equals(result.display()))
                return new Verdict(i, tests.size(), input, result, answer);
        }
        return new Verdict(tests.size(), tests.size(), roll, visible, expected(p, roll));
    }
}
