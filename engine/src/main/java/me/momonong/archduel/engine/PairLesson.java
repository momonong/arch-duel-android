package me.momonong.archduel.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** D1. data[0] is the target (unused for streams). The other indices are the
 * one-based positions used on the board, so the labels also work in the trace. */
public final class PairLesson {
    private PairLesson() {}

    public static final int LESSONS = 6, EXAM = 9;
    public static final int PICK = 1, LOOP = 2, TABLE = 3, ALL = 4, STREAM = 5, BUCKET = 6, TESTS = 7, SET = 8;

    public static int pairCount(int n) { return n * (n - 1) / 2; }

    /** Walk the upper triangle in row order, without storing the list of pairs. */
    public static int[] pairAt(int n, int offset) {
        if (offset < 0 || offset >= pairCount(n)) throw new IndexOutOfBoundsException();
        int left = 1;
        while (offset >= n - left) {
            offset -= n - left;
            left++;
        }
        return new int[]{left, left + 1 + offset};
    }

    public static int sum(int[] data, int left, int right) {
        if (left == right || left < 1 || right < 1) throw new IllegalArgumentException();
        return data[left] + data[right];
    }

    /** Inputs for the bucket experiment contain distinct keys. Count prior
     * entries inspected when checking that each new key is absent. */
    public static final class Buckets {
        public final List<List<Integer>> positions = new ArrayList<>();
        public int last, total;

        public Buckets(int[] data, int through, boolean crowded) {
            int count = crowded ? 1 : data.length - 1;
            for (int i = 0; i < count; i++) positions.add(new ArrayList<>());
            for (int i = 1; i <= through; i++) {
                List<Integer> bucket = positions.get(data[i] % count);
                last = bucket.size();
                total += last;
                bucket.add(i);
            }
        }
    }

    public static int[] tickets(int sample) {
        return switch (sample) {
            case 0 -> new int[]{0};
            case 1 -> new int[]{0, 5};
            case 2 -> new int[]{0, 5, 2, 5};
            case 3 -> new int[]{0, 5, 5, 2};
            default -> throw new IllegalArgumentException();
        };
    }

    /** Replay a prefix. The lab can deliberately insert before looking up a key
     * to expose the self-match bug. All positions are retained for the ALL task. */
    public static final class Trace {
        public final Map<Integer, List<Integer>> seen = new LinkedHashMap<>();
        public final List<String> pairs = new ArrayList<>();
        public int key, match, firstRepeat;
        private Trace() {}
    }

    public static Trace trace(int[] data, int through, boolean stream, boolean writeFirst) {
        if (through < 0 || through >= data.length) throw new IndexOutOfBoundsException();
        Trace result = new Trace();
        for (int pos = 1; pos <= through; pos++) {
            int value = data[pos];
            result.key = stream ? value : data[0] - value;
            if (writeFirst) result.seen.computeIfAbsent(value, k -> new ArrayList<>()).add(pos);
            List<Integer> hits = result.seen.get(result.key);
            result.match = hits == null ? 0 : hits.get(0);
            if (hits != null) {
                if (stream) {
                    if (result.firstRepeat == 0) result.firstRepeat = pos;
                } else {
                    for (int i : hits) result.pairs.add("（" + i + "，" + pos + "）");
                }
            }
            if (!writeFirst) result.seen.computeIfAbsent(value, k -> new ArrayList<>()).add(pos);
        }
        return result;
    }

    public static LessonStep step(boolean exam, int index, int variant) {
        if (index < 0 || index >= (exam ? EXAM : LESSONS) || variant < 0 || variant > 9999)
            throw new IllegalArgumentException();
        if (!exam) return lesson(index);
        int v = variant % 3;
        int x = 5 + variant % 5;
        int n = 3 + v;
        switch (index) {
            case 0: {
                int[] data = {x * 2, x, x + 1, x, x + 3};
                if (v == 1) data[3] = x + 2;
                boolean values = v == 2;
                return new LessonStep("要交出什麼？",
                        "兩格相加須等於 " + data[0] + "，位置從 1 起算且不能重用。請交一對" +
                                (values ? "數值" : "位置") + "，找不到就交空白。",
                        "照這份規格，該交哪一張答案紙？",
                        new String[]{"位置 1、3", "空白", "數值 " + x + "、" + x}, v,
                        "先找有幾格能配，再看題目要抄格號還是格內的數。",
                        v == 1 ? "只有第一格是 " + x + "，其他數都更大。拿它自己湊和會重用位置。"
                                : "第 1、3 格都裝著 " + x + "。兩格不同，依規格抄下" + (values ? "格內的數。" : "格號。"),
                        PICK, data);
            }
            case 1: {
                int[] data = Arrays.copyOf(new int[]{1, x, 2, 7, 4, 6}, n + 1);
                return new LessonStep("何時可以說找不到？",
                        "有 " + n + " 格。只試不同位置，每對只算一次，沒有提早命中的機會。",
                        "全部試完，需要比幾次？",
                        new String[]{pairCount(n) + " 次", n * (n - 1) + " 次", pairCount(n - 1) + " 次"}, 0,
                        "固定左格，右格只往它右邊走。想想交換左右是否多出一對。",
                        n + " 格各有 " + (n - 1) + " 個搭檔。交換左右算到兩次，所以要除以 2，共 " +
                                pairCount(n) + " 次。", LOOP, data);
            }
            case 2:
                return new LessonStep("需要留下哪些資料？",
                        "由左到右讀，不能回頭。讀到一格就查還差的數。" +
                                new String[]{"只問能否湊成目標。", "要交任意一對位置。", "要逐一交出所有位置對。"}[v],
                        "用同樣的查法，表裡最少要記到哪一步？",
                        new String[]{"見過哪些值", "各值的一個位置", "各值的所有位置"}, v,
                        "查到數值時，想想還要不要指出它先前出現在哪幾格。",
                        new String[]{"只要回答有或沒有，集合就夠了。", "集合無法指出格號。每個值記一格，命中就能交一對。",
                                "前兩格相同，最後一格能和它們分別配對。覆蓋舊位置會漏交一對。"}[v],
                        new int[]{SET, TABLE, ALL}[v], x + 2, x, x, 2);
            case 3: {
                int[] data = {2 * x, 1, 2, 3};
                data[v + 1] = x;
                return new LessonStep("哪一格會誤報？",
                        "這次每格都先把自己的值與位置寫入，再查還差的數。任何命中都算成功。",
                        "第一次拿自己湊成目標的是哪一格？",
                        new String[]{"第 1 格", "第 2 格", "第 3 格"}, v,
                        "哪個值剛好是目標的一半？查它的時候，表裡已經有誰？",
                        "第 " + (v + 1) + " 格要找 " + x + "，剛寫進去的正是它自己。先查再寫就只看得到舊位置。",
                        TABLE, data);
            }
            case 4:
                return new LessonStep("資料變多後",
                        "這批數都不同，目標和為 1。用雜湊表掃一遍，碰到同一桶的資料就逐筆找。現在把資料量加倍，仍互異且無解。",
                        new String[]{"分桶均勻，平均每次查寫成本固定。總時間約為幾倍？",
                                "所有值都擠進同一桶，要逐筆確認新值沒出現過。大批資料的總時間約為幾倍？",
                                "每個值存一個位置。表內記錄數會變成幾倍？"}[v],
                        new String[]{"維持不變", "約 2 倍", "約 4 倍"}, v == 1 ? 2 : 1,
                        "分開算要處理幾筆、每筆要比幾次，以及表裡有幾筆。",
                        new String[]{"平均每格花固定時間，格數加倍，總時間也約加倍。",
                                "比對量是 0＋1＋…＋(n−1)，n 為格數。大量資料時，格數加倍，平方成本接近四倍。",
                                "各值不同，每格各留一筆。碰撞影響查找速度，沒有增加要記的格數。"}[v],
                        BUCKET, 1, x, x + 1, x + 2, x + 3);
            case 5: {
                int[] data = new int[n + 1];
                Arrays.fill(data, x);
                data[0] = x * 2;
                return new LessonStep("交件時間從哪來？",
                        "共 " + n + " 格，列出相加等於 " + data[0] + " 的全部不同位置對。對調左右只交一次，每寫一對花一拍，先不計查找。",
                        "光寫出答案，至少要幾拍？",
                        new String[]{"1 拍", pairCount(n) + " 拍", n * (n - 1) + " 拍"}, 1,
                        "一個值可能出現在好幾格。把最後一格分別接到前面各格。",
                        "任何兩格都能配，得寫 " + pairCount(n) + " 對。就算查找免費，逐一交件仍要花這麼久。",
                        ALL, data);
            }
            case 6: {
                int[] data = new int[][]{{0, x, 2, x, 4}, {0, x, 2, 3, 4}, {0, x, x, 2, 3}}[v];
                return new LessonStep("入口記錄",
                        "入口每次送來一個票號。每讀一筆就回報「從開門到現在，是否已有票號刷過兩次？」",
                        "第一次回報「有」是何時？",
                        new String[]{"第 3 筆", "一直沒有", "第 2 筆"}, v,
                        "相同票號可以隔著別人，也可能緊接著出現。",
                        v == 1 ? "四個票號都只刷一次，因此每次都回報沒有。"
                                : "票號 " + x + " 在第 " + (v == 0 ? 3 : 2) + " 筆再次出現，之後即使刷進新號也要回報有。",
                        STREAM, data);
            }
            case 7:
                return new LessonStep("接手下一筆",
                        "票號無法回讀，也沒有總筆數。換班後每來一筆都要回答「" +
                                new String[]{"這張和上一張相同嗎？", "這張以前刷過嗎？", "開門以來曾經重複嗎？"}[v] + "」",
                        "對任意一批票都要判對，哪份交接最精簡又足夠？",
                        new String[]{"只留最後票號", "只留不同票號的集合", "留集合和曾重複的記號"}, v,
                        "先想相隔幾筆還要不要比，再想遇到新票號時，先前的重複會不會影響回答。",
                        new String[]{"只比較相鄰兩筆，留最後一張即可。集合沒有記順序。",
                                "集合恰好保存前面出現過的所有票號。只問本筆，無須記得過去有沒有其他票重複。",
                                "集合保存以前所有票號。刷過 5、5 和只刷過 5 的集合相同，還要記下曾經重複，遇到新號也不能抹掉。"}[v],
                        STREAM, Arrays.copyOf(new int[]{0, x, 1, x, 4, 1}, n + 1));
            case 8:
                return new LessonStep("找出漏掉的測試",
                        "核對票號偵測器。空清單查詢應回「沒有」，每筆抵達後再回報至今是否曾重複。已知它" +
                                new String[]{"把第一筆就當成重複。", "只跟前一筆比較。", "遇到新號就忘了曾重複。"}[v],
                        "哪個最短測試能抓到這個錯誤？",
                        new String[]{"只刷一筆，應回沒有", "刷 5、2、5，最後應回有", "刷 5、5、2，最後應回有"}, v,
                        "先用空清單和單筆確認起點，再分開測「隔一筆再來」與「重複後接新號」。",
                        new String[]{"一筆沒有舊票可比。先寫後查會讓第一筆命中自己。",
                                "最後的 5 只跟 2 比就會漏掉首筆的 5，必須能查到更早的票號。",
                                "第二筆已經重複，第三筆的 2 雖是新號，仍應保留曾重複的記號。"}[v],
                        TESTS, tickets(0));
            default: throw new AssertionError();
        }
    }

    private static LessonStep lesson(int index) {
        return switch (index) {
            case 0 -> new LessonStep("先說清楚要交什麼",
                    "給你四個數，找兩格相加等於 6。本章要學會從交件規格選方法。格號從 1 開始，每格只能用一次，交一對位置，找不到就交空白。試點兩個 3。",
                    "這一列要交什麼？", new String[]{"位置 1、3", "數值 3、3", "位置 1、1"}, 0,
                    "看每個 3 上方的格號。數值相同，可以來自不同位置。",
                    "第 1、3 格的數值相加是 6。若拿掉其中一個 3，剩下三格湊不到 6，就交空白。", PICK, 6, 3, 4, 3, 8);
            case 1 -> new LessonStep("固定左格，移動右格",
                    "先試左格 1，右格依序走 2、3、4。再換左格 2 和 3。只往右找，四格共試 3＋2＋1＝6 對。現在在最右邊加一格，先預測再走一遍。",
                    "多了第 5 格，要多比幾次才列得完？", new String[]{"1 次", "4 次", "5 次"}, 1,
                    "只數含第 5 格的新配對，它能配幾個舊位置？",
                    "每個舊位置各多一個搭檔。n 格共比 n×(n−1)÷2 次，時間隨格數的平方成長。逐對檢查只要兩個指標，額外空間固定。",
                    LOOP, 6, 3, 4, 3, 8, 2);
            case 2 -> new LessonStep("用記憶省下重找",
                    "讀到 4 時，還差 6−4＝2。只問能否配對，用集合記見過哪些數。要交位置，就用雜湊表（Hash）按值找格號。先查再寫，表裡就只有左邊的格子。",
                    "讀到第 3 格的 3，查哪個值，會找到誰？",
                    new String[]{"查 3，找到第 1 格", "查 6，找不到", "查 3，找到自己"}, 0,
                    "先算目標減去手上的值，再找左邊是否出現過。",
                    "6−3＝3，先前的 3 在第 1 格。試換成先寫，第 1 格就會查到自己。每值留一個位置就能交出一對。",
                    TABLE, 6, 3, 4, 3, 8);
            case 3 -> new LessonStep("每次查表都一樣快嗎？",
                    "雜湊表把值分到不同桶子。分得均勻時，平均查寫一次只花固定時間，掃 n 格約花 n 份時間，最多留 n 筆。不同值擠進同一桶叫碰撞，這裡要逐筆比對。",
                    "如果不同的值全擠到同一桶，確認最後一個值沒出現過，要比幾個舊值？",
                    new String[]{"0 個", "1 個", "3 個"}, 2,
                    "數一數第 4 格左邊有幾個不同的值。",
                    "最後一次要比 3 個。一路比了 0＋1＋2＋3 個，這種最壞情況的總時間仍會隨格數的平方成長。", BUCKET, 1, 3, 4, 5, 6);
            case 4 -> new LessonStep("改成列出每一對",
                    "現在四格都是 3，目標仍是 6。每個值要記下所有舊位置。讀到第 3 格，就得同時交出（1，3）和（2，3）。每對只交一次。",
                    "把第 4 格也算進去，總共要寫幾對？", new String[]{"1 對", "3 對", "6 對"}, 2,
                    "每讀一格，能配的舊位置分別有 0、1、2、3 個。",
                    "共 6 對。若有 n 格、交 k 對，平均要花約 n＋k 份時間。表最多存 n 個位置，若保留全部答案，還要 k 對的空間。",
                    ALL, 6, 3, 3, 3, 3);
            case 5 -> new LessonStep("只看得到已經來的票",
                    "票號一筆筆進來。從空集合與「沒有重複」開始，先查本筆，見過就點亮記號，再把本筆加入集合。讀完第 i 筆，集合恰好含前 i 筆所有不同票號。",
                    "第 3 筆又是 3。第 4 筆換成 8，到目前曾重複嗎？",
                    new String[]{"有，記號仍亮著", "沒有，8 是新票", "要等下一筆"}, 0,
                    "「這筆見過嗎」與「曾經重複嗎」是兩個問題。",
                    "空清單與單筆都沒有重複。第 3 筆亮起的記號會保留。讀 n 筆平均花線性時間，集合只留不同票號，最多 n 個。",
                    STREAM, 0, 3, 4, 3, 8);
            default -> throw new AssertionError();
        };
    }
}
