package me.momonong.archduel.engine;

/** The two decisions drive the same simulation and save slots as earlier trials. */
public record TowerPlan(Choice first, Choice second) {
    public record Choice(String question, String a, String b, String c) {
        public String at(int index) {
            return switch (index) {
                case 0 -> a;
                case 1 -> b;
                case 2 -> c;
                default -> throw new IllegalArgumentException("Unknown decision");
            };
        }
    }
    public Choice choice(int slot) { return slot == 0 ? first : second; }

    /** Prefer the earliest single edit that can repair the plan, including reversed frequency buckets. */
    public static int retrySlot(TowerProblem problem, TowerLog log) {
        var input = problem.roll(log.seed());
        for (int i = 0; i < 3; i++) {
            if (TowerMachine.judge(problem, input, i, log.right()).ok()) return 0;
            if (TowerMachine.judge(problem, input, log.left(), i).ok()) return 1;
        }
        return 0;
    }

    public static String application(TowerProblem problem) {
        return switch (problem) {
            case FIND -> "從請求紀錄定位第一筆逾時。要回報位置，才能往前查發生了什麼。";
            case PEAK -> "找出一週中報酬最高的一天。即使每天都虧損，也要能找出損失最小的那天。";
            case REMOVE -> "模型上線前濾掉壞樣本。保留原始順序，才能和同批時間標記對齊。";
            case TRADE -> "檢查回測裡的買賣日期。先賣後買的價差，不能算進這種單次做多的獲利。";
            case PAIRS -> "在小批訂單中找出剛好湊成一筆入帳的兩筆交易。相同金額仍須來自不同訂單。";
            case BOOK -> "依請求編號找最新一次重試的紀錄。每次看到同一編號就更新位置。";
            case DUPLICATE -> "檢查訓練和測試集是否混入同一個樣本。先登記訓練集，再逐個查測試集的編號。";
            case ANAGRAM -> "核對資料重排前後的樣本編號與次數。只比總筆數會漏掉重複或遺失的資料。";
            case TOP -> "在模型服務的錯誤紀錄中，找出最常出現的幾種錯誤碼，優先排查。";
            case HASH -> "把小批對帳放大到一萬筆。用記憶體保存先前金額，省下重複的兩兩比較。";
        };
    }

    public static TowerPlan forRoom(TowerProblem p) {
        Choice missing = new Choice("全部查完都沒找到，交什麼？", "交 −1，代表不存在", "交 0，回到起點", "交出總格數");
        return switch (p) {
            case FIND -> new TowerPlan(
                new Choice("從左走，第一次遇到目標時停下。交什麼？", "交目前的位置編號", "交石頭的能量值", "交目前編號再加一"), missing);
            case PEAK -> new TowerPlan(
                new Choice("出發時用哪個高度當紀錄？", "第一座山的高度", "海平面 0", "第一座山的高度取絕對值"),
                new Choice("什麼時候改寫紀錄？", "新山比紀錄高", "新山比紀錄低", "新山高於海平面"));
            case REMOVE -> new TowerPlan(
                new Choice("從左往右搬，什麼礦石要寫回前段？", "保留所有不同於目標的值", "只留等於目標的值", "只留大於目標的值"),
                new Choice("每寫一顆就向右移一格。最後怎麼報數？", "報告寫入次數", "報告原來的總格數", "報告寫入次數減一"));
            case TRADE -> new TowerPlan(
                new Choice("固定買入日，從哪天開始試賣？", "買入的隔天", "整段行情的第一天", "買入後的第二天"),
                new Choice("怎麼算每筆價差，再與 0 比較取最大值？", "賣價減買價", "買價減賣價", "兩個價格相加"));
            case PAIRS -> new TowerPlan(
                new Choice("第一顆固定後，從哪裡開始找搭檔？", "從緊鄰的下一格開始", "從第一顆自己開始", "先跳過一格再找"),
                new Choice("兩顆合計剛好，交什麼？", "兩顆的位置編號", "兩顆的能量值", "第一顆的位置寫兩次"));
            case BOOK -> new TowerPlan(
                new Choice("每次遇到讀者都覆寫一筆，最後按讀者查表。怎麼登記？", "讀者編號 → 目前座位", "目前座位 → 讀者編號", "讀者編號 → 讀者編號"), missing);
            case DUPLICATE -> new TowerPlan(
                new Choice("拿到新證件，哪種情況就能判定有重複？", "編號已經在名冊", "編號還不在名冊", "目前位置已在名冊"),
                new Choice("繼續往下看之前，名冊要加什麼？", "加入證件編號", "加入證件的位置", "加入編號的絕對值"));
            case ANAGRAM -> new TowerPlan(
                new Choice("第一段每個字母都各記一筆。遇到第二段同一字母時？", "該字母減一", "該字母加一", "保持不動"),
                new Choice("最後怎麼判斷能重排？", "每個字母的餘額都是零", "全部餘額加總是零", "只看兩段長度一樣"));
            case TOP -> new TowerPlan(
                new Choice("數完每本書的出現次數，要放進幾號桶？", "桶號等於出現次數", "一律放入 1 號桶", "總格數減掉出現次數"),
                new Choice("怎麼拿到足夠的熱門書號？", "從大桶號往小桶號收", "從小桶號往大桶號收", "只取 0 號桶"));
            case HASH -> new TowerPlan(
                new Choice("從左走一次。每拿一顆，先查舊表裡哪個能量？", "目標減掉手上的能量", "手上的能量減目標", "目標加上手上的能量"),
                new Choice("沒命中才登記，之後要交兩個位置。怎麼存？", "能量 → 目前位置", "目前位置 → 能量", "能量 → 能量"));
        };
    }
}
