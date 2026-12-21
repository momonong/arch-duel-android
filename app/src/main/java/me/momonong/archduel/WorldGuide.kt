package me.momonong.archduel

import me.momonong.archduel.engine.FlowerMill
import me.momonong.archduel.engine.MillAudit
import me.momonong.archduel.engine.PortFund
import me.momonong.archduel.engine.RuneVault
import me.momonong.archduel.engine.RuneVault.Stage

/** A direction never spends a hint. The optional clues explain the method, not the answer. */
internal data class WorldGuide(val task: String, val first: String, val second: String)
internal fun FlowerMill.guide(): WorldGuide? = when (stage()) {
    FlowerMill.Stage.SORT -> WorldGuide("第 ${sorted()+1} 朵，照花瓣長短分箱。",
        "先看花瓣的長度，暫時遮住箱色。", "胸花別在衣襟，捧花握在手裡。哪一種需要長花瓣？")
    FlowerMill.Stage.EQUIP, FlowerMill.Stage.TRIAL -> WorldGuide(
        if (lens() == null) "試裝感測器，找出換批後還能用的線索。" else "比對舊貨成績，決定要不要送出新貨。",
        "先排除分箱後才會知道的資訊。", if (lot() == 0) "假如店員把外箱全換了，花店拿什麼決定用途？"
        else "想像兩個同樣高的瓶子，一個只裝半瓶。怎麼分辨規格？")
    FlowerMill.Stage.REPORT -> if (passed()) null else WorldGuide("點錯箱的貨，找出原因再重跑。",
        "看同一件貨在兩條線的去向。", "兩條線都能分好舊貨嗎？再比哪條線到了新貨仍符合訂單。")
}

internal fun MillAudit.guide(): WorldGuide? = if (submitted()) null else when {
    flagged() < 0 -> WorldGuide("攔下舊機器會送錯的那一件。", "先只看第一件，依客戶要求想出它該去哪一箱。",
        "再套一次舊機器的規則。兩次箱號相同就往下看，直到兩邊不同。")
    lens() == null -> WorldGuide("替三件貨選一個共用感測器。", "想想客戶是根據什麼來分 A、B 箱。", "把候選讀值低的送 A、高的送 B，逐件核對客戶要求。")
    else -> WorldGuide("核對攔下的貨與新規則，再啟動產線。", "被攔下的貨應該只有舊機器會送錯。",
        "用同一個感測器再推一次剩下兩件，看看有沒有一件會分錯。")
}

internal fun PortFund.guide(): WorldGuide? = when {
    done() -> null
    reviewing() -> WorldGuide("對照收盤結果，再保留原單。", "收盤賺錢時，薪水也可能曾經有危險。",
        "試算另一個份數，比較最壞餘額有沒有低於 ${PortFund.RESERVE} 金。原單不會變。")
    else -> WorldGuide("第 ${day()+1} 天，選份數守住 ${PortFund.RESERVE} 金薪水。",
        "能承受的損失是現金扣掉薪水。也要記得全週交足 ${PortFund.QUOTA} 份。",
        "每份最多跌 ${downside()} 金，再加買、賣各一金。乘上打算買的份數，和可承受的損失比較。")
}

internal fun RuneVault.guide(): WorldGuide? = when (stage()) {
    Stage.PAIR -> WorldGuide(if (first() < 0 || second() >= 0) "選兩顆石頭，合計 ${target()} 點。"
        else "手上有 ${values()[first()]} 點，再選另一顆。", "先固定一顆，只找它缺的部分。",
        "目標減掉第一顆的點數。剩下的石頭裡找不到，就換一顆當起點。")
    Stage.SLATE, Stage.CARGO -> WorldGuide("目標 ${target()}，手上 ${current()}。查還缺多少。",
        "石板上方是要找的數字，下方是它以前出現的位置。", "先算 ${target()} − ${current()}，點上方是這個數字的格子。空格也能查。")
    Stage.PICKUP -> WorldGuide("照石板的紀錄搬另一箱。", "先找出搭檔的重量，再讀它下方的箱號。",
        "兩箱可以同重，但箱號必須不同。已在梯內的那箱不能再搬。")
    else -> null
}
