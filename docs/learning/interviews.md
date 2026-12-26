# 外商技術面試｜從零推導到獨立應答

[課程總綱](README.md) · [模型與系統](ai.md) · [舊版試煉塔對照](../content-design/tower.md)

沿用 D1 至 D10 的 44 個練習。D1 後即可穿插 D7。手機用圖解、口述與反例練推理，電腦另做限時實作。主要題庫用來選題和查缺，解題時先隱藏標籤。學習者可用熟悉的語言，不另安排語法闖關。

**驗收分開記。** 能手推、能獨立寫出程式與測試、能設計系統、能用英文回答追問，各自需要換題證據。章末依[共用方式](README.md#assessment)逐題追問，最後再用[動態規劃](#dp)與[系統設計](#systems)兩題做交叉檢查。

<a id="d1"></a>

## D1　從零讀懂一題，再寫出慢解

從零開始。手機畫格子和指標，不要求先選程式語言。從這裡開始，每題都練一次口述。

### 01　定義輸入和輸出

把 3、4、3、8 排成一列。目標和為 6，要交數值還是位置？位置可重用嗎？沒有答案怎麼辦？

### 02　先列出所有可能

從四格列出六對不同位置。若多一格，會多幾對？用比較次數理解時間與空間複雜度。

### 03　記住已經見過的值

用集合判斷存在，用雜湊表保存位置。把「查」與「寫」對調，找出會讓自己配對自己的輸入。

### 04　讓規格改變解法

把回傳一對改成全部配對。拿全相同的輸入估答案數量，為什麼連輸出本身也要算時間？

**交出第一題可檢查的推理**

換成串流輸入，問「到此刻是否出現重複值」。定義讀完第 i 筆後表裡必須保存的資訊，給兩個邊界測試。

先示範怎麼做，再拿掉圖上的提示。能從規格推得資料結構，說出平均和最壞情況的差別，才進下一組。

延伸閱讀　[MIT 6.006｜Lecture notes](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/pages/lecture-notes/) · [NeetCode 150](https://neetcode.io/practice/practice/neetcode150) · [LeetCode｜Top Interview 150](https://leetcode.com/studyplan/top-interview-150/)

## D2　何時能放心丟掉一段搜尋？

接 D1。把每次移動指標的理由講完整，尤其要找出使解法失效的反例。

### 01　排序與區間

手排合併排序，畫出每層的工作量。用排好序的會議區間合併重疊，端點相等時算不算相撞？

### 02　雙指標

排序後從兩端找和，說明和太小時為何能丟掉左端。還要原始位置，排序前要保留什麼？

### 03　前綴和與滑動視窗

畫出一段的總和。先用正數找最短達標區間，再加入負數。縮左邊一定讓總和變小嗎？

### 04　字串的有效範圍

把目標字串改成含兩個 A，逐步追蹤缺幾個字。視窗仍合法時為何能繼續縮小？

### 05　二分搜尋

寫出搜尋區間的定義，在重複值中找第一個達標位置。把問題換成「最小可行容量」，哪個判斷要單調？

**沒有題型標籤的兩題**

給一題可排序的配對和一題不能改順序的連續區間。請各寫一個可行解和一個看似合理卻會錯的解。

離開畫面後能自己畫回指標，說明未搜尋區域和停止條件。優先練會證明，每一輪再提高速度。

延伸閱讀　[MIT 6.006｜Lecture notes](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/pages/lecture-notes/) · [NeetCode 150](https://neetcode.io/practice/practice/neetcode150) · [LeetCode｜Top Interview 150](https://leetcode.com/studyplan/top-interview-150/)

## D3　資料結構究竟省掉什麼？

接 D1。先列出需要支援的操作，再比較最壞、平均與攤銷成本。

### 01　堆疊與佇列

手推括號匹配和依先後處理任務。把資料改成「下一個較大的值」，哪幾項能從堆疊永久移除？

### 02　鏈結串列

反轉三個節點，標出換箭頭前要保留的參照。改成可能有環的輸入，快慢指標何時相遇？

### 03　堆積與優先佇列

讓分數逐筆進來，只保留最大的 K 個。為什麼應讓保留項中最小的在頂端？K 改變時能否還原？

### 04　組合結構

設計最近最少使用快取。用雜湊表定位節點，再用雙向鏈結串列維持順序。容量為零怎麼辦？

**從解題走向元件設計**

畫出 get 與 put 的介面、資料狀態和失敗條件。連續更新同一個鍵再插入新鍵，哪個項目被淘汰？

能用小測試證明兩種結構始終一致。後續系統設計會把單機快取改成多台服務共享。

延伸閱讀　[MIT 6.006｜Lecture notes](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/pages/lecture-notes/) · [NeetCode 150](https://neetcode.io/practice/practice/neetcode150) · [LeetCode｜Top Interview 150](https://leetcode.com/studyplan/top-interview-150/)

## D4　搜尋路徑和相依順序

接 D2、D3。先學會展開所有選擇，再找可剪枝與可重用的子問題。

### 01　遞迴與回溯

列出選與不選的決策樹。標明每次返回要復原什麼。重複值會帶來哪些重複解？

### 02　樹與字首樹

手推走訪順序，設計每個子樹回傳的資料。字典查前綴時，什麼結構可以共享字首？

### 03　廣度與深度搜尋

用同一張圖找最少步數和連通區。改掉標記已訪問的時機，哪些節點會重複排隊？

### 04　相依與連通

安排有先後限制的工作。加入一條環，如何發現無法完成？改成只問動態合併後是否同組，試用並查集。

### 05　最短路與貪心

把邊由等成本改成不同非負成本，比較 BFS 和 Dijkstra。再加入負邊，哪個已經確定的判斷可能失效？

**選方法以前先問限制**

給一張包含轉乘費與站數的路線圖。最少站和最低費可能不同。若限制最多轉乘兩次，狀態還要記什麼？

要說明節點、邊、走訪順序和時間空間成本。能辨認「同一地點、不同剩餘額度」才算準備好進 DP。

延伸閱讀　[MIT 6.006｜Lecture notes](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/pages/lecture-notes/) · [NeetCode 150](https://neetcode.io/practice/practice/neetcode150) · [LeetCode｜Top Interview 150](https://leetcode.com/studyplan/top-interview-150/)

## D5　動態規劃一．自己想出狀態

接 D4。把暴力解畫成樹，只有未來可選動作和成本都相同的歷史才可共用結果。

### 01　貪心的反例

面額 1、3、4 湊 6。最大面額優先要三枚，兩枚 3 就夠。改成「選最多場互不重疊會議」，最早結束為何可行？

### 02　重複子問題

從剩餘金額 6 往下畫。圈出兩條路都會遇到的剩餘金額。加上每枚只能用一次後，還能直接合併嗎？

### 03　記憶化與填表

定義零元與無解。先遞迴查表，再按相依順序由小到大填。用狀態數乘每個狀態的工作量估成本。

### 04　一維狀態的含義

改成不可選相鄰項的最大總和。對照「前 i 個最佳」與「一定以 i 結尾」，哪個能直接代表全題答案？

### 05　取回一組解

在表中記住從何處來。先只交最優值，再交選了哪些項目。若只留最近兩格，怎麼還原？

**拿走現成的遞推式**

換成跳格要付費且有禁入格，終點必須精準抵達。請自行交出狀態、轉移、初值、順序、原題答案和成本。

先用小規模窮舉核對。能說明為何沒有遺漏、為何不會循環，才把表壓小。練習下方的[工作排程變化題](#dp)。

延伸閱讀　[MIT 6.006｜Lecture notes](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/pages/lecture-notes/) · [MIT 6.006｜Lecture 17](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/665523227a175e9e9ce26ea8d3e5b51c_MIT6_006S20_lec17.pdf) · [LeetCode 322｜Coin Change](https://leetcode.com/problems/coin-change/)

## D6　動態規劃二．限制變了怎麼改

接 D5。每次只改一項限制，直到能自己判斷是否要多一維。

### 01　背包和使用次數

同一件物品重量為 2，容量為 4。對照只能拿一次與可重複拿，先畫兩列，再解釋一列時的迴圈方向。

### 02　兩個序列

從兩段文字的前綴定義最長共同子序列。相等與不相等時各能從哪幾格轉移？怎樣找回字串？

### 03　編輯距離

換成最小更正次數，加入刪除、插入與替換。空字串那一行怎麼填？改成不同操作代價後再算一次。

### 04　多一個狀態

路徑中容許免付一次。只記到達某位置的最低成本，有可能用掉未來更有價值的機會嗎？給出反例。

### 05　區間和成本上限

在一段算式選最後切點，按長度填表。比較背包的 O(nW) 和區間枚舉的 O(n³)。容量數值極大時哪裡出問題？

**兩題交錯測試**

一題要傳回實際編輯步驟，一題是單次使用的資源分配。先辨認狀態，再看是否需要 DP，禁止先看分類。

能從空白紙重新推導、寫出可執行解與小例對照。區間進階題可延後，樹形、位元遮罩 DP 依面試需求再開。

延伸閱讀　[MIT 6.006｜Lecture notes](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/pages/lecture-notes/) · [MIT 6.006｜Lecture 17](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/665523227a175e9e9ce26ea8d3e5b51c_MIT6_006S20_lec17.pdf) · [LeetCode 322｜Coin Change](https://leetcode.com/problems/coin-change/) · [LeetCode 72｜Edit Distance](https://leetcode.com/problems/edit-distance/)

## D7　系統設計一．從需求到資料流

D1 後可平行開始。先設計多人文件搜尋，不用等所有演算法學完。

### 01　釐清需求與規模

先問誰能看、可接受多舊、多快算好。從日查詢數估平均和尖峰每秒請求，分清服務延遲與資料新鮮度。

### 02　介面與資料模型

畫上傳、查狀態、搜尋和撤銷四個介面。定義文件、版本、使用者和授權。哪個存放處有最終決定權？

### 03　資料庫和索引

拿查詢樣式決定關聯表和索引。比對原文儲存、關鍵詞索引和快取的用途。新增資料要付哪幾次寫入？

### 04　走完一讀一寫

追蹤網路逾時、負載平衡、服務與資料庫。新文件正在建索引，查詢應該顯示什麼？如何判斷完成？

**白板上交最小系統**

先畫單機可行版，再把尖峰提高十倍。明確指出第一個擴充位置、判斷依據和新增的風險。

必須能從一個請求說到資料寫在哪裡，並提出量測。只列出一串服務名稱，還不能證明會設計。

延伸閱讀　[Microsoft｜Technical interviewing](https://careers.microsoft.com/v2/global/en/hiring-tips/technical-interviewing.html) · [Amazon｜SDE II interview prep](https://www.amazon.jobs/content/en/how-we-hire/sde-ii-interview-prep) · [Microsoft Learn｜Cache-Aside](https://learn.microsoft.com/en-us/azure/architecture/patterns/cache-aside)

## D8　系統設計二．故障時還能相信嗎？

接 D7。沿用同一套文件系統，把故障逐一加進去。

### 01　分區、複寫和一致性

按租戶分區，再讓一個大租戶占半數流量。複寫延遲時，搜尋排序和權限檢查能容許同樣的舊資料嗎？

### 02　背景工作與重試

上傳成功但回應遺失，佇列又送出同一工作。用操作識別、唯一約束與版本檢查避免重複或舊版覆蓋。

### 03　快取與授權

更改文件權限，追蹤快取、索引和原始資料的時間差。即使快取仍命中，哪一層必須拒絕？

### 04　限流與觀測

讓下游變慢，畫出重試如何放大流量。設定時限、排隊上限、退避、降級，選出能提早發現壅塞的量測。

**一次陌生需求變更**

改成多人共用的訊息通知服務。有人離線，發送逾時，有人取消訂閱。哪些狀態可以沿用、哪些要重設？

能提出失敗路徑、修復次序與資料核對方法。延伸到跨區與共識之前，先能解釋單區的每個選擇。

延伸閱讀　[Google SRE｜Handling Overload](https://sre.google/sre-book/handling-overload/) · [Microsoft｜Technical interviewing](https://careers.microsoft.com/v2/global/en/hiring-tips/technical-interviewing.html) · [Amazon｜SDE II interview prep](https://www.amazon.jobs/content/en/how-we-hire/sde-ii-interview-prep) · [Microsoft Learn｜Cache-Aside](https://learn.microsoft.com/en-us/azure/architecture/patterns/cache-aside)

## D9　系統設計三．加入機器學習

接 D7、D8。可先拿給定分數作答，再用 A5 和 A8 的實驗深化模型面。

### 01　定義預測問題

把「搜尋更好」換成可量的檢索任務。誰提供標註？沒有點擊是沒看到、沒興趣，還是不相關？

### 02　資料與訓練

畫出事件、標註、資料版本和時間切分。離線模型用到了事後才知道的欄位，如何查出線上差異？

### 03　線上推論

先縮小候選再重排，估每秒需評分的項目。分配檢索、排隊與推論的延遲預算，設計模型超時的替代路徑。

### 04　模型生命週期

畫出舊版和新版並行的試驗。分開觀測相關性、授權錯誤、回應時間與成本。哪些異常要立即停止？

**同一題做第二次設計**

用 D7 的文件搜尋加入重排。說明服務資料流多了哪些元件，模型錯了與服務掛了如何分辨。用下方的[系統設計題](#systems)估算。

AI 線交的是方法和實驗證據，這裡要當場畫出整個服務，在新限制下重新估算並說服面試官。

延伸閱讀　[Full Stack Deep Learning](https://fullstackdeeplearning.com/course/2022/) · [Microsoft Learn｜RAG](https://learn.microsoft.com/en-us/azure/architecture/ai-ml/guide/rag/rag-solution-design-and-evaluation-guide) · [AWS｜Model Customization](https://amazon.jobs/en/jobs/10585967/forward-deployed-engineer-model-customization-and-optimization-aws-forward-deployed-engineering) · [Microsoft｜Technical interviewing](https://careers.microsoft.com/v2/global/en/hiring-tips/technical-interviewing.html)

## D10　完整模擬面試與專案深挖

分別驗收演算法、系統設計、專案表達。以下四次是排練，完整面試另計時間。

### 01　無標籤演算法題

讀題後先問規格，展示慢解，再講不變量和反例。用熟悉語言落實，跑空輸入、最小案例和壓力測試。

### 02　白板設計

從文件搜尋換到轉錄工作排程。先估容量，途中加入取消、重送和人工修改。如何避免舊工作覆寫新結果？

### 03　專案與行為題

選一個真實案例。說清楚需求分歧、你的責任、放棄的方案和驗證結果。團隊做的部分分開講。

### 04　英文追問與弱點修復

用英文在 90 秒解釋方案，再回答 What would change your decision? 依失分原因換一題，隔幾天再試。

**三份獨立證據**

建議各做一次 45 分鐘程式實作、45 分鐘系統設計及 15 分鐘英文專案追問。再換陌生題。時間是練習設定。

手機推理通過可先往下學。只交偽碼，程式實作仍待驗。少了一種證據，就只補那一種，不用重刷所有題。

延伸閱讀　[Microsoft｜Technical interviewing](https://careers.microsoft.com/v2/global/en/hiring-tips/technical-interviewing.html) · [Amazon｜SDE II interview prep](https://www.amazon.jobs/content/en/how-we-hire/sde-ii-interview-prep)

<a id="dp"></a>

## 綜合題一　同樣的輸入，要不要多記一個狀態？

每個工作各有耗時和價值，時間預算 4。第一輪每個工作最多做一次，第二輪可以重複。目標是總價值最高，容許剩餘時間。

| 工作 | 耗時 | 價值 | 可否略過 |
| --- | --- | --- | --- |
| 甲 | 2 | 3 | 可以 |
| 乙 | 3 | 4 | 可以 |
| 丙 | 4 | 5 | 可以 |

### 逐列畫出相依關係

第一列為沒工作可選，容量從 0 到 4。以「前 i 個、容量 c」定義表格。兩種規格取用甲後，各應回到哪一列？

### 先在紙上跑，再上機

寫出兩輪答案、最佳選擇、初值和時間空間。壓成一列後，容量由小到大走，哪一輪會錯？找出第一個錯格。

### 陌生變形

現在要求剛好用滿 4，但只剩乙。如何區分無解和最佳價值是零？再要求傳回一組工作，還能只留最後一列嗎？

### 交件

不看分類完成程式，和小輸入窮舉結果核對。用英文解釋為什麼切換方向。作答後再[核對推理](#answers)。

延伸閱讀　[MIT 6.006｜Lecture notes](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/pages/lecture-notes/) · [MIT 6.006｜Lecture 17](https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/665523227a175e9e9ce26ea8d3e5b51c_MIT6_006S20_lec17.pdf) · [LeetCode 322｜Coin Change](https://leetcode.com/problems/coin-change/)

<a id="systems"></a>

## 綜合題二　白板上加一個重排模型

同一個文件搜尋服務分兩輪設計。第一輪只能用一般搜尋，第二輪加入相關性模型。以下都是面試練習的假設值。

| 輸入 | 數量 | 輸入 | 數量 |
| --- | --- | --- | --- |
| 每日查詢 | 864 萬 | 尖峰倍率 | 10 倍 |
| 每次候選 | 200 篇 | 回傳 | 10 篇 |
| 全程 p95 | 250 毫秒 | 重排預算 | 60 毫秒 |

### 一輪．先讓服務可靠

估平均和尖峰每秒查詢。畫出查詢、文件更新及撤銷授權的資料流。快取有副本、索引慢一分鐘時，誰決定能否讀取？

### 二輪．再讓結果更好

每秒要評多少候選？畫出標註、切分、重排與推論超時後的路徑。線下名次進步，線上卻更常放棄，如何查證？

### 追加限制

一個模型實例每秒穩定評 5 萬組查詢和文件。先算零餘裕下限，再要求可承受一台離線、其餘利用率不超過八成。

### 交件

兩張架構圖、一份試算和一段故障說明。模型打分很快能否證明整體達標？作答後再[核對推理](#answers)。

延伸閱讀　[Google SRE｜Handling Overload](https://sre.google/sre-book/handling-overload/) · [Microsoft｜Technical interviewing](https://careers.microsoft.com/v2/global/en/hiring-tips/technical-interviewing.html) · [Microsoft Learn｜Cache-Aside](https://learn.microsoft.com/en-us/azure/architecture/patterns/cache-aside)

<a id="answers"></a>

## 核對推理

### 綜合題一　上一列還是這一列

不取就沿用上一列。取用則加上剩餘容量的最佳值，單次查上一列，選丙得 5。重複查本列，選兩次甲得 6。一列壓縮時單次倒序，重複正序。單次若正序，第一件就會在容量 4 誤得 6。

### 綜合題一　寫完後的追問

可留容量時空集合為 0。必須用滿則除容量零外先標無解，只有乙無法用滿。時間 O(nW)，只求值用 O(W) 空間，還原可留決策表或重算。W 是整數容量，數值很大時要換方法。

### 綜合題二　容量與延遲分開核對

平均 100、尖峰 1,000 次查詢每秒。尖峰每秒評 20 萬組，理論至少 4 台。每台按 4 萬組規劃，需 5 台加 1 台備援，共 6 台。仍要量整段 p95。授權先確認，降級不得繞過。
