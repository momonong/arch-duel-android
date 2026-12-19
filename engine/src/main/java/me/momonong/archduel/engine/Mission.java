package me.momonong.archduel.engine;

import java.util.*;

/** Authored briefs contain only evidence available before committing. Outcomes live in the replay engines. */
public enum Mission {
    SPATIAL("spatial", "2.1", "消失的刮痕", "取樣間距與特徵通道",
        "相機看見兩道刮痕，下游只報一道。要兩道全中、零誤報，輸出不得超過 64 B。",
        "4×4 格，從左上 (0,0) 開始。步長 stride 2 只讀偶數列與偶數欄。通道 C 是每個位置保存的數值個數，每值 2 B。",
        "探針單｜(1,1)、(2,2) 的 (S,M) 都是 (4,0)。判為刮痕須 S ≥ 3 且 |M| ≤ 1。反光 (1,2) 為 (4,4)。",
        "備品單｜多裝兩個通道能辨認白色印記，取樣位置和刮痕判別器維持原樣。", 0,
        "哪個因素會讓同一種刮痕只剩一道？", "通道不足|取樣跳過座標", 1,
        "步長 2 · 2 通道|步長 2 · 4 通道|步長 1 · 2 通道|步長 1 · 4 通道",
        "細網格偵察", "加通道只能補充已讀位置的特徵。縮短步長能保住小刮痕，代價是輸出變大。"),
    KERNEL("kernel", "2.2", "封條兩端", "感受野與運算量",
        "兩邊都有暗紋才要告警。A、B 都要命中，C、D 不得誤報。限制 32,000 次乘加。",
        "中心看左右各二格。A＝10001，B＝01010，C＝00001，D＝00000。逐格乘權重再加總，達 2 告警。每層成本 25 × 8 × 8 × 核寬²。",
        "庫存單｜膨脹率 2 只花一層 3×3 的成本，權重 10101，能跨到左右最遠端。",
        "脈衝試片｜一般小核 01110，連用兩次等效 12321，大核也是 12321。兩種距離都能用試片檢查。", 1,
        "為何外接範圍相同仍會漏報？", "中間的取樣路徑可能是空的|範圍相同必定有相同輸出", 0,
        "一層 3×3|一層 3×3 · 膨脹率 2|兩層 3×3|一層 5×5",
        "雙小核封條班", "近距離看 B，遠距離看 A。這批試片的雙小核保留兩條路徑，計算量也在限制內。"),
    SKIP("skip", "2.3", "接回消失的邊", "殘差相加與跨層拼接",
        "四層後梯度微弱，畫面也糊了。輸入梯度須在 0.5 到 2 之間，輪廓 IoU 至少 0.75，最多多留 16 個值。",
        "兩個測台互不影響。每層導數 0.1，末端梯度 1。輪廓兩排共八格，取值至少 0.5 就亮。IoU 是預測與真值的交集格數除以聯集格數。",
        "雙探針｜區塊加回原輸入會多一條導數 1 的路。解碼器接細邊 E 和眩光 G 後，每格為 0.25 + 0.75 × (E − G)。",
        "維修單｜有人只開過殘差就看到畫面變清楚。這次解碼台的輸入已凍結，無法從工單查到輪廓。", 0,
        "哪條線負責定位？", "區塊內的殘差相加|解碼端的跨尺度拼接", 1,
        "全部斷開|只開殘差|只開拼接|殘差和拼接都開",
        "殘差邊界工班", "相加讓局部導數從 0.1 變成 1.1。拼接補回輪廓位置，眩光格同時有 E、G，兩項會抵消。"),
    DETECTION("detection", "2.4", "一格兩張工單", "格子碰撞與偵測門檻",
        "M7 箱件有兩處缺陷，還有一次反光。找齊兩處、零誤報，每幀最多 32 個候選槽。",
        "64×32 影像。用中心座標各除以步長，無條件捨去得到格子。每格每幀只留最高分，再依門檻過濾。與同類真框 IoU 達 0.5 算命中。",
        "曝光單｜F32 的 C 中心 (31,14)，分數 0.72。提高門檻可減少低分告警。",
        "格子探針｜F31 的 A 裂紋 (12,11) 得 0.91，B 翹起 (11,4) 得 0.83。兩框寬高都是 6，步長 16 時共用一槽。", 1,
        "F31 在 0.70 就漏掉 B，該查哪裡？", "同格競爭先丟掉 B|門檻把 B 擋掉", 0,
        "步長 16 · 0.70|步長 16 · 0.80|步長 16 · 0.90|步長 8 · 0.70|步長 8 · 0.80|步長 8 · 0.90",
        "箱件定位與事件簿", "先讓 A、B 分格，再過濾 C。工單還要記下沒有缺陷框的事件。"),
    OSCILLATION("oscillation", "M1.2", "兩張超賣單", "震盪與跌勢",
        "試做區間反彈。兩次高低點都要重複，收盤在下緣以上 2 點內且 RSI < 30。現金 10,000，符合就買 50 股。",
        "船鐘收 108、106、107、103、101。貨潮收 110、108、109、105、103。用四段漲幅總和 ÷ 漲跌絕對值總和 × 100 算本關簡化 RSI。",
        "波段紀錄｜船鐘低 100 高 110 再低 100 高 110。貨潮高 120 低 112 再高 115 低 108。",
        "盤面快訊｜貨潮已經跌了很久，所以有更大的反彈空間。", 0,
        "兩盤 RSI 與覆核點", "都 11.11，船鐘跌破 100 要覆核|都 11.11，貨潮是穩定區間|都 88.89，追漲船鐘", 0,
        "買船鐘 50 股|買貨潮 50 股|保留現金", "區間判讀",
        "兩盤都漲 1、跌 8。貨潮高低點下移，光看超賣無法區分跌勢。船鐘跌破 100 就要重查區間。"),
    INSTITUTION("institution", "M1.3", "誰在買進", "法人淨額與價量",
        "持有 100 股，現金 5,200。若法人方向分歧、合計淨買縮小且量增價跌，依規則降到 50 股。",
        "霧港三日收盤 50、49、48，成交量 8千、1萬、1.5萬股。前兩日三大法人淨買 300、150 股。買進減賣出就是淨額。",
        "新聞標題｜外資淨買從 500 增加到 700 股。三大法人看法一致？",
        "當日明細｜外資買 2,400 賣 1,700，投信買 300 賣 800。自營商自行淨買 30、避險淨賣 130。", 1,
        "合計與方向", "淨買 700，一致買進|淨買 100，內部分歧|淨賣 100，內部分歧", 1,
        "加買 50 股|賣出 50 股|維持 100 股", "分歧警示",
        "700 − 500 − 100 = 100。淨買收窄，價格下跌、成交增加。不能單靠淨額判定誰造成價格變動。"),
    VALUATION("valuation", "M2.1", "營收創高之後", "毛利率與本益比",
        "霧港持有 50 股，現金 7,550。毛利率降至少 5 個百分點且本益比高於同業時，降到 25 股。",
        "毛利率＝(營收 − 成本) ÷ 營收。本益比＝股價 ÷ 近四季 EPS，市銷率改除以近四季每股營收。同業三數依序 54、4.50、22.50。",
        "季報與期間表｜營收 100 → 120，成本 60 → 84。收盤 49，四季 EPS 3.60、四季每股營收 21。",
        "盤後推播｜營收成長兩成。本季 EPS 0.80，若直接拿它算四季本益比會超過 60。", 0,
        "新毛利率、本益比及市銷率相對同業", "40%，兩者偏低|30%，兩者偏高|30%，本益比高、市銷率低", 2,
        "維持 50 股|買入 25 股|賣出 25 股", "財報比較",
        "毛利 40 → 36，毛利率 40% → 30%。本益比 13.61 高於 12，市銷率 2.33 低於 2.40。比較時要用相同期間。"),
    NEWS("news-impact", "M2.2", "鐘響後的公告", "預期落差與時點",
        "兩家公司 15:30 公告，16:00 下決策。以 10,000 現金試買一檔比原預期好的標的，限 50 股。",
        "霧港收盤 46 → 52 → 56，石埠 60 → 54 → 49。預期差採公告年增率減公告前預期，以百分點表示。",
        "新聞｜霧港訂單成長，石埠出貨衰退。兩句都來自今日公告。",
        "昨日 16:00 預期與今日公告｜霧港訂單預期 +30%，公告 +18%。石埠出貨預期 −18%，公告 −8%。", 1,
        "霧港與石埠的預期差", "−12、+10|+18、−8|+12、−10", 0,
        "買霧港 50 股|留現金|買石埠 50 股", "公告對照",
        "石埠雖然衰退，仍高於原預期 10 個百分點。這次的價格路徑符合落差方向，不能據此判定因果。"),
    BACKTEST("backtest", "M3.2", "倒流的獲利", "前視與倖存者偏誤",
        "驗證一個已封存的規則。D0 公告差達 +5 個百分點的每檔各買 50 股。初始 12,000，不因結果難看就刪樣本。",
        "D0 13:30 收盤，16:20 決策，隔天開盤成交。訓練窗已結束，不用驗證窗回頭修改門檻。",
        "D0 名單｜碼頭甲 16:10 公布 +8 個百分點，乙 16:15 公布 +7 個百分點。兩檔當時均可交易。",
        "績效匯出｜用 D+3 名單及修訂預期篩選，回填 D0 收盤成交。", 0,
        "哪一套能重現當時的決策？", "套期末名單，隔日開盤買|用原始名單與當時預期，隔日開盤買|用原始名單，當天收盤買", 1,
        "只買甲 50 股|甲、乙各買 50 股|取消驗證", "時序封條",
        "公告晚於收盤，D+3 的名單與修訂值也來得太晚。乙在末日收盤後才退出。排除乙會把負數變成獲利，這正是偏誤。"),
    DRAWDOWN("drawdown", "M3.3", "風暴前的峰值", "回撤與倉位覆核",
        "持有 100 股、現金 5,000。從峰值回落達 5% 時，下次開盤賣一半並暫停加碼。整段回放須守住 9% 回撤線。",
        "淨值＝現金 + 持股 × 收盤價。回撤＝(到目前為止的最高淨值 − 當下淨值) ÷ 最高淨值。",
        "手機摘要｜起始 10,000，到 D2 只少了 2%。",
        "收盤原帳與規則｜D0、D1、D2 收盤 50、54、48，期間沒有換手。觸發點以歷史高點計。", 1,
        "D2 回撤與觸發狀態", "2%，未觸發|6.12%，觸發|5.77%，觸發", 2,
        "賣 50 股並暫停加碼|保持 100 股|加買 50 股", "風控覆核",
        "D1 峰值 10,400，D2 為 9,800，已回落 5.77%。隔夜跳空仍會造成損失。期末獲利較高的路徑也可能違反規則。");

    public final String id, code, title, topic, objective, briefing, question, reward, lesson;
    public final List<String> evidence, hypotheses, actions;
    private final int source, diagnosis;
    Mission(String id, String code, String title, String topic, String objective, String briefing,
            String first, String second, int source, String question, String hypotheses, int diagnosis,
            String actions, String reward, String lesson) {
        this.id = id; this.code = code; this.title = title; this.topic = topic;
        this.objective = objective; this.briefing = briefing;
        this.evidence = Collections.unmodifiableList(Arrays.asList(first, second));
        this.source = source; this.question = question; this.diagnosis = diagnosis;
        this.hypotheses = Collections.unmodifiableList(Arrays.asList(hypotheses.split("[|]")));
        this.actions = Collections.unmodifiableList(Arrays.asList(actions.split("[|]")));
        this.reward = reward; this.lesson = lesson;
    }
    public static Mission find(String id) {
        for (Mission m : values()) if (m.id.equals(id)) return m;
        return null;
    }
    public boolean market() { return code.startsWith("M"); }
    public boolean sourceOk(int i) { return source == i; }
    public boolean diagnosisOk(int i) { return diagnosis == i; }
    public String sourceId(int i) { return id + "-report-" + i; }
    public List<CaseLibrary.Clue> clues() {
        List<CaseLibrary.Clue> clues = new ArrayList<>();
        for (int i = 0; i < evidence.size(); i++) {
            String[] row = evidence.get(i).split("｜");
            clues.add(new CaseLibrary.Clue(sourceId(i), id, row[0], code, title,
                    Arrays.asList(topic, market() ? "合成盤" : "影像"), row[1]));
        }
        return clues;
    }
    public boolean passed(int citation, int prediction, int action) {
        return sourceOk(citation) && diagnosisOk(prediction) && action >= 0 && action < actions.size()
                && (market() ? HarborReplay.play(this, action).compliant() : VisionReplay.play(this, action).pass());
    }
}
