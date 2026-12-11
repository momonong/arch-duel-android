package me.momonong.archduel.engine;

/** Introductions use only information available before the player's decision. */
public enum MissionBrief {
    EXPERTS("moe", false, "兩張卡，一個截止時間", "MoE 會為每個 token 選出少數專家。一批請求要等最後一張卡完成才能合併。",
            "盯住完成時間", "長時間等待可能來自運算、搬運或佇列。調查兩張 GPU 及跨卡連線，找出最能區分原因的原始紀錄。"),
    CACHE("kv", false, "記住已經讀過的 token", "每層注意力都保存先前 token 的 Key 與 Value，後續解碼可直接讀取。",
            "併發要付出顯存", "讀取每條請求的長度與 KV 形狀，找出容量與同時服務數之間的取捨。"),
    CANDLES("market", true, "讀一根日 K", "實體連接開盤與收盤，影線記錄當日高低。單看顏色只知道收盤相對於開盤的位置。",
            "把價格和成交放在一起", "比較相鄰日的成交量與主動賣出占比，再判讀買賣壓力。下單前只看得到截點之前的日 K。"),
    COST("friction", true, "一筆往返有兩側", "買進與賣出都會產生滑價及手續費。1 bp 是本金的萬分之一。",
            "毛利能否留下來", "用窗口提供的毛利扣除兩側摩擦，再決定接受哪些成交窗口。");
    public final String id, title, concept, question, briefing;
    public final boolean market;
    MissionBrief(String id, boolean market, String title, String concept, String question, String briefing) {
        this.id = id; this.market = market; this.title = title; this.concept = concept;
        this.question = question; this.briefing = briefing;
    }
}
