package me.momonong.archduel.engine;

/** Synthetic document traces and one-head calculations for A1. All positions are one-based. */
public final class ModelLesson {
    private ModelLesson() {}

    public static final int LESSONS = 7, EXAM = 10;
    public static final int TRACE = 0, FLOW = 1, BLOCK = 2, MIX = 3, GRID = 4, ROTARY = 5;
    public static final int OMIT = 0, CUT = 1, MISUSE = 2, OK = 3, MISS = 4;
    public static final int BASE = 0, HIDE = 1, RAISE = 2, EQUALIZE = 3;

    public static boolean visible(int query, int key) {
        return key <= query;
    }

    /** Equal scaled scores. Masked keys are excluded before normalization. */
    public static double secondWeight(boolean masked) {
        return masked ? 0 : 0.5;
    }

    public static double blend(int a, int b, boolean masked) {
        double w = secondWeight(masked);
        return a * (1 - w) + b * w;
    }

    /** A single rotary pair of initially aligned unit vectors, 30 degrees per step. */
    public static int angle(int position) {
        return (position - 1) * 30;
    }

    public static double dot(int q, int k) {
        return Math.cos(Math.toRadians(angle(q) - angle(k)));
    }

    public static String subject(int item) {
        return switch (item) {
            case 0 -> "交換生";
            case 1 -> "旁聽生";
            case 2 -> "休學生";
            case 3 -> "訪客";
            case 4 -> "校友";
            case 5 -> "校外生";
            default -> throw new IllegalArgumentException("case " + item);
        };
    }

    public static String exception(int item) {
        return switch (item % 3) {
            case 0 -> "須另送審";
            case 1 -> "須附證明";
            default -> "須先登記";
        };
    }

    public static String query(int item) {
        return subject(item) + (item < 3 ? "可申請嗎？" : "可入館嗎？");
    }

    /** Retrieved, selected, actually sent, generated. One retrieval path, no other context. */
    public static String record(int item, int outcome, int stage) {
        String general = item < 3 ? "學生可申請。" : "在校生可入館。";
        String appendix = subject(item) + exception(item) + "。";
        if (stage == 3) return outcome == OK ? appendix : (item < 3 ? "可直接申請。" : "可直接入館。");
        boolean include = outcome != MISS && !(outcome == OMIT && stage >= 1) && !(outcome == CUT && stage == 2);
        return (stage == 2 ? query(item) + "\n" : "") + general + (include ? "\n附錄　" + appendix : "");
    }

    public static LessonStep step(boolean exam, int index, int variant) {
        if (!exam) return lesson(index);
        int v = variant % 3;
        return switch (index) {
            case 0 -> architecture(v);
            case 1 -> block(v);
            case 2 -> grid(3 + v, 2 + v);
            case 3 -> mix(2 + 2 * v, 10 + 4 * v, v == 1);
            case 4 -> rotary(v);
            case 5 -> limit(v);
            case 6, 7, 8 -> diagnosis(index - 6, (v + index - 6) % 3, v);
            case 9 -> library(v);
            default -> throw new IllegalArgumentException("exam " + index);
        };
    }

    private static LessonStep lesson(int index) {
        return switch (index) {
            case 0 -> new LessonStep("交換生能直接申請嗎？",
                "這章要找出系統在哪一步漏了例外。檢索先找回原文，再挑段落、裁到長度上限，最後才送給模型。點各站對照這次成功的問答。",
                "下次只把附錄從選文移除，哪件事一定會發生？",
                new String[]{"資料庫刪除附錄", "模型輸入少了例外", "模型必定答錯"}, 1,
                "看選文的下一站。挑走一段，會改到資料庫嗎？",
                "原文仍在，模型這次收不到那條例外。就算猜對，也不能說看過附錄。切到「漏選」對照。", TRACE, 0, OK);
            case 1 -> new LessonStep("同一句話，哪裡看得見？",
                "把附錄切成四個小片段，每片叫一個 token。雙向編碼器能讀左右文，適合做搜尋表示。因果解碼器只讀自己和前文，用來猜下一片。",
                "站在「須」，改成因果解碼器，還能直接讀到「審」嗎？",
                new String[]{"不能，審在右側", "能，因為同一句", "能，只要字夠短"}, 0,
                "由左往右生成時，右邊的字已經寫出來了嗎？",
                "第 2 格只能讀到第 1、2 格。再試「編碼＋解碼」的交叉注意力。答案能讀完整來源，仍不能偷看未來答案。", FLOW, 0);
            case 2 -> new LessonStep("沿著一格追到底",
                "嵌入把每個 token 換成一排數字。這個解碼區塊在每個分支前先做正規化，叫 pre-norm。點各站，追蹤第 3 格何時收到別格的資訊。",
                "同一層裡，哪一步會直接讀其他位置的內容？",
                new String[]{"遮罩注意力", "逐格前饋", "逐格正規化"}, 0,
                "留意進入第 3 格的線，哪些來自別格？",
                "Q 是提問，K 拿來比對，V 提供內容。注意力依比對結果混合可見的 V。前饋與兩次殘差相加都在各格內完成。", BLOCK, 0);
            case 3 -> new LessonStep("兩段原文各占多少？",
                "只看一個注意力頭。Q 和兩個 K 的縮放分數都是 0。softmax 把同分的兩段平分，各占一半。取 V 的一個分量，2 和 8 混合得到 5。",
                "如果只遮住附錄，這一格輸出多少？",
                new String[]{"1", "2", "5"}, 1,
                "被遮的段落不參與分配。剩下的權重總共仍是 1。",
                "一般辦法獨占 100%，輸出為 2。再打開附錄，只把 8 換成 12，結果變 7。權重仍各半，無法單憑這個頭判定最後引用。", MIX, 2, 8, 0, HIDE, 1);
            case 4 -> new LessonStep("每一行都在問一次",
                "4 個 token 各有 6 個數。分成 2 個頭，每頭每格用 3 個數。每個頭都讓 4 個提問逐一比對 4 個位置，得到一張 4 × 4 分數表。",
                "套上因果遮罩後，第 3 行還有幾個位置可讀？",
                new String[]{"2 個", "3 個", "4 個"}, 1,
                "沿第 3 行由左往右，算到自己就停。",
                "前兩格加自己共 3 格。右上角是未來位置，分頭改變向量寬度，每頭仍有完整的 4 行與 4 欄。", GRID, 4, 3, 0);
            case 5 -> new LessonStep("位置怎麼改變比對？",
                "RoPE 把 Q、K 的成對分量依位置旋轉。圖中兩支單位箭頭起初同向，每格轉 30°。夾角越小，這次比對的內積越大。",
                "Q 和 K 一起向右移一格，內積會怎麼變？",
                new String[]{"變大", "不變", "變小"}, 1,
                "看兩支箭頭的夾角，別只看其中一支的方向。",
                "兩支都多轉 30°，角度差相同，內積不變。試著只移動 K，觀察相對位置如何改變分數。", ROTARY, 3, 1, 4, 2);
            case 6 -> new LessonStep("附錄消失在哪一站？",
                "附錄還在資料庫，系統卻說能直接申請。比對同一次請求的四份紀錄。只要檢索結果已有附錄，就能排除這一步漏找。",
                "這一次，附錄在哪兩站之間消失？",
                new String[]{"資料庫到檢索", "檢索到選文", "選文到實際輸入"}, 2,
                "先找到最後一份仍含「須另送審」的文字。",
                "裁切前有，送入時沒了。切換漏選、截斷和誤用，三次錯答一樣，第一處差異卻各不相同。", TRACE, 0, CUT);
            default -> throw new IllegalArgumentException("lesson " + index);
        };
    }

    private static LessonStep architecture(int v) {
        String[] task = {"只要產生供搜尋用的表示，每個詞都要能讀左右文，無須生成器。", "只用單一序列的前綴，逐步預測下一個 token。", "先完整編碼附錄，再讓答案透過交叉注意力讀取它。"};
        String[] reason = {"雙向讀取能讓開頭的詞也帶上後文。", "因果遮罩保留前文與自己，阻擋未來答案。", "來源和輸出分開，輸出能讀整份已編碼來源。"};
        return new LessonStep("替附錄挑一條路", task[v], "哪一種資訊流符合要求？",
            new String[]{"雙向編碼器", "單一因果解碼器", "編碼器加解碼器"}, v,
            "先找出誰需要讀誰，再看來源和輸出是否分開。", reason[v], FLOW, 1);
    }

    private static LessonStep block(int v) {
        String[] task = {"第 3 格剛收到其他位置的資訊。", "把每一格各自送進同一個小網路做非線性變換。", "這一站把分支結果加回原本的那一格。"};
        String[] reason = {"遮罩允許這一格從前文收集內容。", "前饋網路逐格運算，這一步沒有跨格讀取。", "兩條同位置的路在殘差相加時會合。"};
        return new LessonStep("辨認解碼區塊", task[v], "哪個操作符合這筆觀察？",
            new String[]{"遮罩注意力", "前饋層", "殘差相加"}, v,
            "分清跨位置、逐格改寫和把兩條路加起來。", reason[v], BLOCK, 1);
    }

    private static LessonStep grid(int n, int row) {
        return new LessonStep("數出可讀的位置", n + " 個 token，各 6 維，分成 2 頭。套用因果遮罩，位置從 1 開始。",
            "單頭分數表多大？第 " + row + " 行能讀幾格？",
            new String[]{n + " × " + n + "，" + row + " 格", n + " × 6，" + n + " 格", n + " × " + n + "，" + (row - 1) + " 格"}, 0,
            "兩軸是提問和來源的位置。計數時也包含自己。",
            "每頭各有 " + n + " 個提問、" + n + " 個來源。第 " + row + " 行能讀第 1 到 " + row + " 格。", GRID, n, row, 1);
    }

    private static LessonStep mix(int a, int b, boolean masked) {
        int avg = (a + b) / 2;
        return new LessonStep("這一格收到多少？", "兩段的 V 分量是 " + a + " 和 " + b + "，縮放分數都是 0。" + (masked ? "遮住附錄。" : "兩段都可讀。"),
            "混合後，圖中的 V 分量會是多少？", new String[]{"" + a, "" + avg, "" + b}, masked ? 0 : 1,
            "先去掉不可見的位置，再分配總共 100% 的權重。",
            masked ? "只有一般辦法可讀，所以輸出是 " + a + "。" : "兩段同分，各取一半。(" + a + " + " + b + ") ÷ 2 = " + avg + "。",
            MIX, a, b, masked ? 1 : 0, BASE, 0);
    }

    private static LessonStep rotary(int v) {
        String[] move = {"兩支都往右移一格", "只讓 K 向右移一格", "只讓 Q 向右移一格"};
        int q = v == 1 ? 3 : 4;
        int k = v == 2 ? 1 : 2;
        return new LessonStep("兩支箭頭", "Q 在第 3 格，K 在第 1 格，每格轉 30°。保持內容固定，" + move[v] + "。",
            "這對單位箭頭的新夾角是多少？", new String[]{"60°", "30°", "90°"}, v,
            "從兩個新位置相差幾格開始算。", "相差 " + (q - k) + " 格，每格相差 30°。共同旋轉不改變夾角。", ROTARY, 3, 1, q, k);
    }

    private static LessonStep limit(int v) {
        int b = 8 + 2 * v;
        int[] operation = {RAISE, HIDE, EQUALIZE};
        String[] change = {"只把附錄的 V 改大 4。", "只把附錄遮起來。", "只把附錄的 V 改成跟一般辦法相同。"};
        String[] results = {"權重不變，輸出增加 2", "一般辦法占 100%", "混合值等於 2"};
        String[] reason = {"分數沒變，兩段仍各半。混合值增加 2。", "遮住附錄後，一般辦法獨占權重，輸出是 2。", "兩個 V 相同時，即使改變權重，混合值也一樣。"};
        return new LessonStep("能從一個頭看出什麼？", "原本兩段可見且同分。" + change[v], "下列哪個推論成立？",
            new String[]{results[v], "最後答案一定引用附錄", "這個頭的輸出變成 0"}, 0,
            "分開考慮分數、V 和整個模型產生的答案。", reason[v] + "單頭無法證明最終答案引用哪一段。", MIX, 2, b, 0, operation[v], 0);
    }

    private static LessonStep diagnosis(int outcome, int item, int variation) {
        String[] question = {"哪兩份紀錄能定位這次錯答？", "最後在哪份紀錄中還看得到例外？", "哪個查核結果能解釋錯答，也能排除漏檢？"};
        String[][] evidence = {
            {"檢索與選文", "選文與實際輸入", "實際輸入與輸出"},
            {"檢索結果", "裁切前的選文", "實際輸入"},
            {"找到了，挑段卻捨棄", "挑到了，裁切卻移除", "送到了，答案卻沒遵守"}
        };
        String[] reason = {"檢索結果與選文一比，附錄在挑段時就消失。", "選文與送入內容一比，長度裁切移除了附錄。", "實際輸入與輸出一比，例外已送達，答案仍套用錯規則。"};
        return new LessonStep("追查" + subject(item) + "的申請", query(item) + " 附錄規定" + exception(item) + "。這次檢索後依序選文、裁切，再送入模型。",
            question[variation], evidence[variation], outcome,
            "逐站找出例外最後還在的地方。", reason[outcome] + "這次確實找回附錄，可排除漏檢。", TRACE, item, outcome);
    }

    private static LessonStep library(int v) {
        int item = 3 + v;
        int outcome = new int[]{MISS, CUT, MISUSE}[v];
        String[] reason = {"檢索結果沒有附錄，請先查搜尋。", "檢索已找到，裁切才丟失例外。", "內容送達卻答錯，應核對回答是否遵循例外。"};
        return new LessonStep("圖書館來電", subject(item) + "入館" + exception(item) + "，客服卻一律放行。這次只有圖中一條資料路徑。",
            "下一步優先檢查哪裡？", new String[]{"搜尋為何沒找回附錄", "裁切時怎麼保留例外", "回答怎麼使用已收到的規則"}, v,
            "資料庫裡有這條規定。這次回傳的原文也有嗎？", reason[v], TRACE, item, outcome);
    }
}
