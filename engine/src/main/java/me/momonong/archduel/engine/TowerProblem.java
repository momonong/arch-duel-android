package me.momonong.archduel.engine;

import java.util.Arrays;
import java.util.Random;

/** Python function bodies. Each hole is an executable choice in TowerMachine, never an eval string. */
public enum TowerProblem {
    FIND("1-1", "走失的信標", "Array · Index",
        "巡林員需要座標。找出目標值第一次出現的索引，找不到交 -1。陣列由左到右從 0 編號。",
        "例如 [8, 6, 8] 找 8，交 0。值是石頭的能量，索引是它站的位置。",
        "遇到目標就停。迴圈結束仍沒找到，才交 -1。", "索引和值", "O(n) 時間 · O(1) 空間",
        "Why stop at the first match?", "I scan left to right. When I hit the target, no earlier index can match.",
        "a, target", "for i, x in enumerate(a):\n    if x == target:\n        return @\nreturn ~",
        "i|x|i + 1", "-1|0|len(a)"),
    PEAK("1-2", "霜谷最高峰", "Linear scan",
        "找到海拔最高的山峰，交出海拔值。至少一座山，整條路都可能低於海平面。",
        "例如 [-7, -2, -9] 的最高值是 -2。先讓第一座當紀錄保持者。",
        "每看完一座，best 都是目前見過的最大值。拿 0 起跑，在負海拔會出錯。", "全負數與初始值", "O(n) 時間 · O(1) 空間",
        "What does best represent?", "It is the maximum of the prefix I have visited. The first item is a valid starting point.",
        "a", "best = @\nfor x in a:\n    if ~:\n        best = x\nreturn best",
        "a[0]|0|abs(a[0])", "x > best|x < best|x > 0"),
    REMOVE("1-3", "清空礦車", "Remove Element",
        "把所有目標值移走，保留其餘礦石的順序。就地寫回原陣列前段，交出剩餘數量 k。",
        "例如 [4, 4, 7] 移走 4，將 7 寫到第 0 格，交 1。k 同時是下次要寫的位置。",
        "逐格刪除會反覆搬移後段。保留才寫，寫完才前進。往陣列最前面插入一顆則要搬動原來的 n 顆。", "寫入位置與保留條件", "O(n) 時間 · O(1) 額外空間",
        "Why can we overwrite a[k]?", "The write pointer never passes the reader. We only overwrite positions we already inspected.",
        "a, target", "k = 0\nfor x in a:\n    if @:\n        a[k] = x\n        k += 1\nreturn ~",
        "x != target|x == target|x > target", "k|len(a)|k - 1"),
    TRADE("1-4", "時序交易所", "Best Time to Buy and Sell Stock",
        "每格是一天的交換價。最多買賣一次，買在前、賣在後，交最大價差。無利可圖就交 0。",
        "例如 [9, 2, 6]，先買 2 再賣 6，得 4。不能回頭賣 9。先用兩名巡衛 i 和 j 試完合法日期。",
        "固定買日 i，賣日從 i + 1 出發。進階想法是一路維護歷史最低價，只掃一遍。", "買賣先後順序", "枚舉 O(n²) 時間 · O(1) 空間",
        "Can you solve this in one pass?", "Track the lowest price so far and update the best profit when selling today.",
        "a", "best = 0\nfor i in range(len(a)):\n    for j in range(@, len(a)):\n        best = max(best, ~)\nreturn best",
        "i + 1|0|i + 2", "a[j] - a[i]|a[i] - a[j]|a[j] + a[i]"),
    PAIRS("1-5", "雙生石像", "Two Sum · 枚舉",
        "找出兩顆能量和為目標的石頭。一定只有一組，交兩個不同索引，順序不限。",
        "例如 [6, 4, 6] 找 12，交 0,2。兩顆可以同值，每格只能用一次。",
        "內層從 i 的下一格開始，排除自己也避開反向重複。留意輸出是位置。", "同一格用兩次", "O(n²) 時間 · O(1) 額外空間",
        "How many pairs can you visit?", "Each new left index leaves one fewer partner. In the worst case I check n times n minus one divided by two pairs.",
        "a, target", "for i in range(len(a)):\n    for j in range(@, len(a)):\n        if a[i] + a[j] == target:\n            return [~]\nreturn []",
        "i + 1|i|i + 2", "i, j|a[i], a[j]|i, i"),
    BOOK("2-1", "失物登記簿", "Key → Value",
        "依序登記每位讀者的編號。查指定讀者最後出現的索引，沒有紀錄交 -1。",
        "例如 [7, 1, 7] 查 7，交 2。用讀者編號當字典的 key，最新座位是 value。",
        "同一個 key 再寫一次會更新舊座位。get 的第二個參數只在查不到時使用。", "字典鍵值對調", "平均 O(n) 時間 · O(n) 空間",
        "What happens when a key repeats?", "I replace its previous index. After the scan each key maps to its last position.",
        "a, target", "pos = {}\nfor i, x in enumerate(a):\n    @\nreturn pos.get(target, ~)",
        "pos[x] = i|pos[i] = x|pos[x] = x", "-1|0|len(a)"),
    DUPLICATE("2-2", "冒名的借書證", "Contains Duplicate",
        "有任何重複的編號就交 True，全部不同交 False。相同編號不一定相鄰。",
        "例如 [6, 8, 6]，最後一張已見過，交 True。集合 set 只記見過誰。",
        "先查、再加。只要一次命中就能提早結束，全部沒命中才能排除重複。", "集合與提前返回", "平均 O(n) 時間 · O(n) 空間",
        "Why a set instead of a map?", "I only need membership. No count or position is required.",
        "a", "seen = set()\nfor i, x in enumerate(a):\n    if @:\n        return True\n    seen.add(~)\nreturn False",
        "x in seen|x not in seen|i in seen", "x|i|abs(x)"),
    ANAGRAM("2-3", "重排的咒語", "Valid Anagram",
        "兩段小寫咒語可以只靠重排變成彼此嗎？每個字母的數量都得相同。交 True 或 False。",
        "例如「bee」和「ebb」有相同的字母種類，次數卻不同。用第一段存入，第二段逐個扣除。",
        "每個字母的餘額都要歸零。只看總和會讓不同字母的欠款互相抵銷。", "集合忽略次數", "平均 O(n + m) 時間 · 最多 26 個鍵",
        "Why is comparing the sets insufficient?", "Sets discard multiplicities. I count each letter and require every balance to be zero.",
        "s, t", "d = {}\nfor c in s:\n    d[c] = d.get(c, 0) + 1\nfor c in t:\n    d[c] = d.get(c, 0) @\nreturn ~",
        "- 1|+ 1|+ 0", "not any(d.values())|sum(d.values()) == 0|len(s) == len(t)"),
    TOP("2-4", "熱門禁書榜", "Top K Frequent Elements",
        "找出出現次數最多的 k 個書號，交書號，順序不限。名額邊界不會平手。",
        "例如 [9, 2, 9] 且 k = 1，交 9。先計次，再把同次數的書號放進同一桶。",
        "最多出現 n 次，所以建 n + 1 桶。從高頻往下收滿 k 本。書號再大也不影響桶數。", "書號與出現次數", "平均 O(n) 時間 · O(n) 空間",
        "Why can we avoid sorting?", "A count is bounded by the input size. I group keys by count and scan the buckets from high to low.",
        "a, k", "d = {}\nfor x in a:\n    d[x] = d.get(x, 0) + 1\nb = [[] for _ in range(len(a)+1)]\nfor x in d:\n    b[@].append(x)\nout = []\nfor bucket in ~:\n    out.extend(bucket)\nreturn out[:k]",
        "d[x]|1|len(a) - d[x]", "reversed(b)|b|b[:1]"),
    HASH("2-5", "石像再臨", "Two Sum · 記憶表",
        "兩顆石頭加總等於目標。唯一解、兩格不同，交兩個索引。這次限掃一遍。",
        "例如 [8, 5, 5] 找 10。看見第一個 5 時先查之前有沒有 5，沒找到才登記它。",
        "掃到 x 先查 target − x。表中只有更早的座位，即使兩個值相同也不會用到自己。", "補數與查表時機", "平均 O(n) 時間 · O(n) 空間",
        "Why do you check before inserting?", "My map only holds previous indices. Looking up the complement first prevents pairing an item with itself.",
        "a, target", "seen = {}\nfor i, x in enumerate(a):\n    need = @\n    if need in seen:\n        return [seen[need], i]\n    ~\nreturn []",
        "target - x|x - target|target + x", "seen[x] = i|seen[i] = x|seen[x] = x");

    public final String id, title, topic, prompt, example, insight, skill, cost, interview, response, params;
    private final String body;
    private final String[][] options;
    TowerProblem(String id, String title, String topic, String prompt, String example, String insight,
                 String skill, String cost, String interview, String response, String params, String body,
                 String a, String b) {
        this.id = id; this.title = title; this.topic = topic; this.prompt = prompt;
        this.example = example; this.insight = insight; this.skill = skill; this.cost = cost;
        this.interview = interview; this.response = response; this.params = params; this.body = body;
        options = new String[][]{a.split("[|]"), b.split("[|]")};
    }

    public String option(int slot, int index) { return options[slot][index]; }
    public String[] code(int a, int b) {
        return body.replace("@", a < 0 ? "〔A〕" : option(0, a))
                .replace("~", b < 0 ? "〔B〕" : option(1, b)).split("\n");
    }
    public int floor() { return id.charAt(0) - '0'; }
    public boolean boss() { return this == PAIRS || this == HASH; }
    public boolean bool() { return this == DUPLICATE || this == ANAGRAM; }
    public boolean list() { return boss() || this == TOP; }
    public TowerProblem next() {
        return ordinal() + 1 == values().length ? null : values()[ordinal() + 1];
    }
    public static TowerProblem find(String id) {
        for (TowerProblem p : values()) if (p.id.equals(id)) return p;
        return null;
    }

    public record Input(int[] values, int target, String other) {
        public String word() {
            StringBuilder s = new StringBuilder();
            for (int v : values) s.append((char) ('a' + v));
            return s.toString();
        }
        public String label(TowerProblem p) {
            if (p == ANAGRAM) return "s = " + word() + "   t = " + other;
            return "a = " + Arrays.toString(values) + (p == TOP ? "   k = " + target
                    : p.params.contains("target") ? "   target = " + target : "");
        }
    }
    private static Input input(int target, int... a) { return new Input(a, target, ""); }
    private static Input words(String s, String t) { return new Input(s.chars().map(c -> c - 'a').toArray(), 0, t); }

    /** Fixed adversarial cases supplement the visible, reproducible roll. */
    public Input[] checks() {
        return switch (this) {
            case FIND, BOOK -> new Input[]{input(8, 1, 8, 3, 8), input(2, 9), input(-4, -4), input(0)};
            case PEAK -> new Input[]{input(0, -4, -8, -2), input(0, 3, 1), input(0, 9), input(0, 0, 4, 4, 2)};
            case REMOVE -> new Input[]{input(7, 7, 7, 2, 9), input(3), input(8, 8, 8), input(0, -2, 3)};
            case TRADE -> new Input[]{input(0, 9, 4, 2), input(0, 4, 8), input(0, 6), input(0, 8, 1, 6, 2, 5)};
            case PAIRS, HASH -> new Input[]{input(8, 4, 1, 7), input(12, 6, 6), input(-2, 9, -5, 3),
                    input(0, 0, -2, 2), input(6, 1, 1, 2, 4)};
            case DUPLICATE -> new Input[]{input(0), input(0, -2, 2), input(0, 5, 9, 5), input(0, -7, -7), input(0, 7, 0, 1)};
            case ANAGRAM -> new Input[]{words("abb", "bba"), words("abb", "aab"), words("m", "mm"), words("a", "b")};
            case TOP -> new Input[]{input(1, 2, 4, 4), input(2, -5, -5, 2, 2, 4), input(1, 7), input(2, 8, 2, 8, 8, 7, 7)};
        };
    }
    public Input roll(int seed) {
        Random r = new Random(1009L * seed + 31L * ordinal());
        int x = 3 + r.nextInt(7), y = 11 + r.nextInt(8);
        int[] a = switch (this) {
            case FIND, BOOK -> new int[]{x, 0, y, x, -2};
            case PEAK -> new int[]{-x, -y, -1 - r.nextInt(9), -4, -3};
            case REMOVE -> new int[]{x, x, y, x, 1, -2};
            case TRADE -> new int[]{x, 1, y, 3, x};
            case PAIRS, HASH -> seed % 3 == 1 ? new int[]{x, x, 1, -2, 0} : new int[]{x, y, 0, -2, 1};
            case DUPLICATE -> new int[]{x, y, 0, seed % 2 == 0 ? x : -x, 1};
            case TOP -> new int[]{x, x, x, y, y, -1};
            case ANAGRAM -> new int[]{x, y, x, 0};
        };
        for (int i = a.length - 1; i > 0; i--) {
            int j = r.nextInt(i + 1), tmp = a[i]; a[i] = a[j]; a[j] = tmp;
        }
        if (this == ANAGRAM) return new Input(a, 0, "" + (char)('a' + y) + (char)('a' + x) + 'a'
                + (char)('a' + (seed % 2 == 0 ? x : y)));
        if (this == PAIRS || this == HASH) return input(seed % 3 == 1 ? 2 * x : x + y, a);
        if (this == TOP) return input(seed % 2 == 0 ? 2 : 1, a);
        if (this == REMOVE && seed % 2 == 1) return input(y, a);
        return input((this == FIND || this == BOOK) && seed % 4 == 3 ? -9 : x, a);
    }
}
