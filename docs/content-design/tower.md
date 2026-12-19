# 演算法試煉塔 0F–2F

第一次玩可以從 0F 的寶箱開始，或在 1-1 按「讓守衛帶我逐行跑一次」。先在小例子學會看索引和值，再思考如何讓程式處理沒看過的輸入。所有遊戲資料、判題和存檔留在本機。下列網址只供想在原站獨立寫程式的玩家參考。

| 關卡 | 練習與追問 | 延伸練習 |
| --- | --- | --- |
| 1-1 走失的信標 | 第一個符合的位置，找不到該交什麼？ | 陣列、索引 |
| 1-2 霜谷最高峰 | 初始值取 0 能通過全負數嗎？ | 線性掃描 |
| 1-3 清空礦車 | 檢查回傳長度及原陣列前段。本關另要求保留順序。 | [LeetCode 27](https://leetcode.com/problems/remove-element/) |
| 1-4 時序交易所 | 先枚舉合法日期，再試著只記住到目前為止的最低價。 | [LeetCode 121](https://leetcode.com/problems/best-time-to-buy-and-sell-stock/) |
| 1-5 雙生石像 | 兩格不能相同。最壞要比較幾對？ | [LeetCode 1](https://leetcode.com/problems/two-sum/) |
| 2-1 失物登記簿 | 讀者編號重複，字典該保留什麼？ | 鍵、值與覆寫 |
| 2-2 冒名的借書證 | 檢查集合與新增元素的順序。 | [NeetCode](https://neetcode.io/problems/duplicate-integer/question) · [LeetCode 217](https://leetcode.com/problems/contains-duplicate/) |
| 2-3 重排的咒語 | 小寫字母的種類相同，次數也相同嗎？ | [NeetCode](https://neetcode.io/problems/is-anagram/question) · [LeetCode 242](https://leetcode.com/problems/valid-anagram/) |
| 2-4 熱門禁書榜 | 以出現次數分桶，思考桶數上限和名額邊界。 | [NeetCode](https://neetcode.io/problems/top-k-elements-in-list/question) · [LeetCode 347](https://leetcode.com/problems/top-k-frequent-elements/) |
| 2-5 石像再臨 | 查詢補數和寫入目前索引哪個先做？若不能用字典呢？ | [NeetCode](https://neetcode.io/problems/two-integer-sum/question) · [LeetCode 1](https://leetcode.com/problems/two-sum/) |

## 如何練習

1. **預測**　先舉出輸出。雙生石像要求兩個索引，熱門禁書榜要求書號，這兩題都接受不同順序。
2. **驗證**　補兩格 Python 函式，送出後用同一套邏輯跑目前輸入及 4–5 筆隱藏測資。錯了就逐行回放第一個反例。程式可前進、後退或自動播放。
3. **反例**　通關後換你出測資。用 1–6 格拼出會讓另一段錯誤程式失敗的合法輸入。試著把它縮到最短，解釋為何錯誤。
4. **轉移**　換一批數字重練，花 45 秒用英文說明解法、邊界和成本。最後遮住遊戲範本，試著在原站獨立從空白函式寫起。

## 判定與存檔

一星代表預測正確，二星代表基本題通過完整測資，三星代表通過變化題，四星代表變化題首次無錯且未用提示或示範。地圖保存每關最佳表現和錯誤次數。兩枚秘印各自檢查時間、空間限制。示範、口說自評與外站提交不會自動取得額外星星。

遊戲的 Python 模擬限定於題內片段，沒有下載或執行外部程式碼。逐步回放的計次只計指定迴圈，首領的檢查額度另以最壞配對數或查詢次數計。雜湊表每次查詢採平均常數時間。題面、數值、情境和教學流程為本作設計。
