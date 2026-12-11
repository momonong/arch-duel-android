# ArchDuel 0.7.0

ArchDuel 是可離線遊玩的原生 Android 戰術遊戲。在大廳的森林營地、港口市集、遺跡前哨切換主線討伐、賺錢副本及其他／實驗。關卡內可按頂部「章節」返回地圖。各關分別保存線索、配置與結果。新玩家首次進入營地出貨教學，升級後會接續既有進度。

用 Android 手機開啟[官方下載頁](https://momonong.me/archduel/)，或從 Momonong Home 首頁的「生活」分類進入。實際可下載的版本見[正式版本清單](https://momonong.me/archduel/version.json)。

## 演算法試煉塔 0F

從章節大廳的深藍色試煉塔進入。先打開五個寶箱找鑰匙，再讓守衛示範最壞情況。拖動資料量滑桿比較四種工作量，試背兩種背包，最後回答一題英文面試題。完成後可換一批寶箱再挑戰，或用 45 秒口說練習對照參考答案。

「暫停並回大廳」會留下試煉進度與上次的正式關卡捷徑。摺疊裝置展開後左欄是任務，右欄可操作。判定、計數與進度格式見 [TowerTrial.java](engine/src/main/java/me/momonong/archduel/engine/TowerTrial.java)。

## 營地與進階操作教學

「第 0 關・新手帶跑」用營地出貨練習查證、調度與結算。營地和演算法試煉各自保存進度。

在設定選擇「進階操作教學」，依序探索三個地區及設定、引用 MoE 推論紀錄、調整預設組隊、練習盤面決策與成本結算，最後可直接進入主線第一章或賺錢副本。每一步都能回看，練習中可跳過。回到右上角設定即可從頭重播。教學中的調度與交易只記在獨立的 `tutorial_v1` 存檔，離線重開可接續上次的練習。

## 可玩關卡

| 舞台 | 關卡與操作 | 通關或結算 |
| --- | --- | --- |
| 主線討伐 | **Ch.1 資料、降維與 Baseline**。先看概念分鏡，抽查 Iris 原始樣本，搜尋有出處的線索並選擇輸入特徵，再執行最近質心分類器。 | 比較訓練與保留集的命中數，查看錯分標本、修正特徵後重試。 |
| 主線討伐 | **Ch.4 專家佇列案**。點 GPU、路由、傳輸或顯存節點並引用 trace，做出瓶頸診斷，再配置 Top‑K、負載均衡和專家放置。 | 在相同 12 個 token 上重播。批次延遲 ≤650 µs 且命中至少 10 筆即可擊退，解鎖可送入市場的 MoE 組隊。 |
| 主線討伐 | **Ch.6 KV Cache 容量戰**。調查固定模型的 KV 形狀與壓測記錄，判讀瓶頸，調整併發排程。 | 以 192 MiB 預算承接至少 3 條請求，解鎖可帶入換手成本戰的批次檢核模組。 |
| 賺錢副本 | **K 線賣壓案**。在 Binance Vision 的 BTCUSDT 現貨日 K 上點日期，引用當時可見的量價，選擇方向和部位，可掛載已取得的 MoE 組隊核對盤面。 | 鎖單後揭露 2024-08-05 至 08-08 的價格、損益與最大回撤，保存當時的裝備和帳本。[行情來源與條款](https://github.com/binance/binance-public-data/blob/master/TERMS_AND_CONDITIONS.md) |
| 賺錢副本 | **換手成本戰**。比較三個教學交易窗口的毛利與雙邊費用，選擇要參加的窗口；批次檢核模組可提前列出每窗淨額。 | 回放各筆成交、扣除雙邊滑價及費用，檢驗判讀與最終淨額。 |

其他／實驗收錄原有防守對戰及事件遠征。章節地圖另外列出尚在規劃的系統和市場小章。MoE、KV 與成本戰的數字均來自離線教學情境。外螢幕用底部的偵察、指令分頁切換；展開後左側查證據，右側下指令，兩欄可以分別捲動。

案件元資料與檢索在 [CaseLibrary.java](engine/src/main/java/me/momonong/archduel/engine/CaseLibrary.java)。[MoeCase](engine/src/main/java/me/momonong/archduel/engine/MoeCase.java)、[MarketCase](engine/src/main/java/me/momonong/archduel/engine/MarketCase.java) 與 [FieldMission](engine/src/main/java/me/momonong/archduel/engine/FieldMission.java) 負責回放與判定。

### 新增一個小節

在 `CaseLibrary` 指定章節、穩定的小節 ID、原生場景 ID 與預設組隊 ID。同一章的連續任務可共用場景，分別記錄完成度。把可引用段落及干擾項加入線索庫，每段保有獨立 ID、來源、段落、主題及標籤。章節地圖的「搜尋線索庫」可跨章查閱，關卡內的引用則寫入該案的存檔。主線以概念分鏡開場，副本先教觀察方法，再讓玩家進盤作決策。新增關卡的取樣、計分與通關判定寫在 `engine/`。

Ch.1 使用 UCI Iris 的 28 筆量測，保留原始列號。教學額外加入流水號與複核碼，讓玩家能重現欄位洩漏及批次偏移。保留集於關卡內可重播，分數用於比較當次配置。[Iris 資料集與授權](https://doi.org/10.24432/C56C76)

[完整關卡設計](docs/content-design/README.md) 收錄主線 30 節與市場副本 8 節，已接入的節次以 ◆ 標示。市場教學的 BTCUSDT 八筆日 K 摘自 Binance Vision，按 [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/) 使用。資料來源、單位轉換和校驗資訊見 [MarketSnapshot.java](engine/src/main/java/me/momonong/archduel/engine/MarketSnapshot.java)。

## 建置與安裝

請準備 JDK 17、Gradle 9.8.2、Android SDK Platform 37、Build-Tools 和 Platform-Tools。設定 `JAVA_HOME` 與 `ANDROID_HOME`，並確認 `gradle` 和 `adb` 在 PATH 中。此原始碼快照省略第三方 Wrapper JAR 與啟動腳本，Gradle 版本及官方發行檔校驗值保留在 [gradle-wrapper.properties](gradle/wrapper/gradle-wrapper.properties)。首次建置需取得 Maven 依賴。

```sh
gradle :engine:test :app:testDebugUnitTest :updater:testDebugUnitTest
gradle :app:lintDebug :updater:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

支援 Android 9（API 28）以上，套件名稱為 `me.momonong.archduel`。覆蓋安裝須使用相容簽章。新環境自動產生的除錯金鑰可能與已安裝版本不同，請在獨立測試裝置或模擬器試玩，以免影響既有存檔。此快照不含簽章金鑰、預建 APK 或部署設定。

## 舊版防守對戰

| 指標 | 判讀方式 |
| --- | --- |
| 系統負載 | 0–100。達到 100 即超載，達到 72 起營運成本提高。 |
| 模型穩健度 | 0–100。前一回合達 65，下一波壓力可少 4 點。 |
| 可用現金 | 支付模型行動、保費與營運成本。結算後現金歸零即破產。 |
| 組合淨值與最大回撤 | 淨值包含現金及持倉。最大回撤記錄開局以來，淨值從歷史高點跌落的最大比例。 |

新局撐過第五回合就勝出。若同時耗盡現金並超載，結局以破產優先。關卡與市場波動固定，可以重開同一局比較策略。對戰、選到一半的配置、回合診斷與終局都會自動存在本機，重開 App 可接續。

### 主線的五波壓力

| 波次 | 判斷與代價 |
| --- | --- |
| 髒資料湧入 | 清洗缺值、冗餘特徵能立即卸載，並把下一波盲測的偏移傷害從 8 降到 4。 |
| 盲測分布偏移 | 以保留集檢查泛化的統計基線只花 4 點現金。相同基線到了非線性訓練關會受表達上限扣分。 |
| 頻寬告急 | 權重從 24 壓到 8 MiB，每拍只傳 12 MiB，省下一拍等待，但量化會扣精度。 |
| 記憶體爭奪戰 | 局部低精度微調的權重／梯度／最佳化器／激活占用為 8／2／4／8 MiB。全量高精度為 12／12／24／16 MiB，超過 48 MiB 容量，額外增加 8 點負載，換取更大的適應收益。 |
| 重試風暴 | 護欄記錄一次狀態，最多重試兩次。三步均有成本。缺乏護欄時工具鏈會重試六次，每次也增加負載。 |

上述容量與代價是關卡設定。五波皆會結算現金緩衝、持倉報酬與回撤。每交易 8 點（不足 8 以 8 計）收 1 點摩擦費；不換手免收。

### 事件遠征

棋盤從基地通往交付港。每次可前進一格，或付 3 點衝刺兩格。移動前可看目的地的事件卡與現金、壓力變化。入格時自動使用該卡指定的模型與風控配置，沿用主線的營運、負載與回撤規則。補給站提供配額，競價與逾時事件引入波動；抵港且仍可營運即完成。可以隨時返回主線，再回到原本的位置。

外螢幕用單欄選單，結算鍵固定在底部。展開後左側顯示情境、系統指標與模型選項，右側顯示資金、風控選項與結算鍵。畫面會採用 AndroidX WindowManager 提供的垂直摺線位置，寬窗缺少摺線資料時預留中央間距。[Android 摺疊版面文件](https://developer.android.com/develop/adaptive-apps/guides/foldables/make-your-app-fold-aware)

## 模組

- `engine/` 是純 Java 對戰引擎。整數運算處理行動、回合、歷史淨值高點與診斷，最大回撤以萬分點儲存。引擎測試會走遍所有可達的決策路徑。
- `app/` 使用 Kotlin 與 Jetpack Compose Material 3，負責輸入、觸覺回饋、摺疊版面與本機存檔。主線存檔保留規則版本、決策序列與待選配置。升級前已儲存的 v0.1 對局按原四波、原交易費用及原數值走完，重開新局才啟用五波。副本另存步數序列與目前模式。
- `updater/` 是獨立 Android library，讀取已安裝版本、檢查版本資訊、下載及校驗 APK，並將已驗證檔案交給 Android 安裝程式。


## 更新通道

一般開發建置預設關閉更新來源，遊戲可離線運作。需要測試更新功能時，可透過 Gradle 屬性指定公開的 HTTPS 更新清單。

```sh
gradle :app:assembleDebug -ParchduelUpdateFeed=https://momonong.me/archduel/version.json
```

Android 更新依遞增的整數 `versionCode` 判斷。此版為 `0.7.0`，代碼為 `9`。從設定選擇「檢查更新」。正式站需要登入時，點「開啟登入下載頁」，以手機瀏覽器登入並下載 APK 後覆蓋安裝。若來源可直接讀取，更新器會在下載時核對 SHA-256、套件名稱與版本代碼，再交由 Android 系統確認安裝。
