package me.momonong.archduel.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** A small supervised classification case based on selected UCI Iris measurements. */
public final class DataCase {
    private DataCase() {}

    public static final String PRESET_ID = "iris-centroid";
    public static final String SCHEMA_CLUE = "baseline.schema";
    public static final String SPLIT_CLUE = "baseline.split";
    public static final String REWARD = "特徵護欄";
    public static final int MAX_FEATURES = 2;
    public static final int REQUIRED_HELD_OUT_CORRECT = 10;
    public static final String SOURCE_CREDIT =
            "Fisher, R. A. (1936), Iris [Dataset], UCI Machine Learning Repository · CC BY 4.0 · https://doi.org/10.24432/C56C76";
    public static final String RAW_DATA_URL = "https://archive.ics.uci.edu/ml/machine-learning-databases/iris/iris.data";
    public static final String SPLIT_DESCRIPTION = "取 Iris-versicolor 與 Iris-virginica 兩類。"
            + "訓練取萼片寬 ≥ 2.8 cm 的前 8 朵／類，保留批次取 < 2.8 cm 的前 6 朵／類。"
            + "各列保留 iris.data 的原始列號（從 1 起算）。批次、流水號、複核碼及花瓣寬 mm 為本課加註。";
    public static final String MODEL_NOTES = "最近質心分類器：只從訓練列估計每欄範圍、平均值與各類的質心。"
            + "按訓練範圍縮放後，選平方距離最近的類別；缺值用該欄訓練平均填補。"
            + "零欄位或距離相同時選訓練出現最多的類別；兩類同票時選 versicolor。"
            + "本關會反覆用同一批保留資料驗證配置，定案後仍可另留新資料估計泛化表現。";

    public enum Feature {
        RECORD_ID("匯入流水號", "匯入時依取樣順序編號。"),
        SEPAL_LENGTH("萼片長（cm）", "原始萼片量測。"),
        SEPAL_WIDTH("萼片寬（cm）", "原始萼片量測。"),
        PETAL_LENGTH("花瓣長（cm）", "原始花瓣量測。"),
        PETAL_WIDTH("花瓣寬（cm）", "原始花瓣量測。"),
        PETAL_WIDTH_MM("花瓣寬（mm）", "匯出器備用的毫米欄。"),
        REVIEW_CODE("複核碼", "複核流程完成時寫入。");

        public final String label;
        public final String why;

        Feature(String label, String why) {
            this.label = label;
            this.why = why;
        }
    }

    public enum Label {
        VERSICOLOR("Iris-versicolor"),
        VIRGINICA("Iris-virginica");

        public final String label;
        Label(String label) { this.label = label; }
    }

    public enum Batch {
        TRAIN("訓練批"),
        HELD_OUT("保留批");

        public final String label;
        Batch(String label) { this.label = label; }
    }

    public enum Hypothesis {
        PROXY_AND_LEAK("舊模型記住流水號與複核碼"),
        MEASUREMENTS_USELESS("花朵的量測欄都無法分類"),
        HOLDOUT_UNLABELED("保留集缺的是物種標籤");

        public final String label;
        Hypothesis(String label) { this.label = label; }
    }

    public record Row(int recordId, int sourceLine, Batch batch,
                      double sepalLength, double sepalWidth, double petalLength, double petalWidth,
                      Integer reviewCode, Label label) {
        public String id() { return "R" + recordId; }
        public int petalWidthMm() { return (int) Math.round(petalWidth * 10); }
        public Double value(Feature feature) {
            return switch (feature) {
                case RECORD_ID -> (double) recordId;
                case SEPAL_LENGTH -> sepalLength;
                case SEPAL_WIDTH -> sepalWidth;
                case PETAL_LENGTH -> petalLength;
                case PETAL_WIDTH -> petalWidth;
                case PETAL_WIDTH_MM -> (double) petalWidthMm();
                case REVIEW_CODE -> reviewCode == null ? null : reviewCode.doubleValue();
            };
        }
    }

    public record Prediction(Row row, Label predicted) {}

    public record Evaluation(int trainCorrect, int trainTotal, int heldOutCorrect, int heldOutTotal,
                             List<Prediction> mistakes, int heldOutMissingCells) {
        public Evaluation { mistakes = Collections.unmodifiableList(new ArrayList<>(mistakes)); }
    }

    public record Verdict(boolean cleared, String explanation, String followUp, String reward, Evaluation evaluation) {}

    public static final PresetLoadout<Feature> STARTER_PRESET = new PresetLoadout<>(PRESET_ID, "舊版基線",
            EnumSet.of(Feature.RECORD_ID, Feature.REVIEW_CODE));
    public static final Set<Feature> STARTER_FEATURES = STARTER_PRESET.features();

    // Only the four measured fields and the species are copied from iris.data. The first integer
    // identifies the original 1-based row, independent of the artificial import ID.
    private static final List<Row> TRAIN = buildRows(Batch.TRAIN, 101,
            new double[][] {
                {51, 7.0, 3.2, 4.7, 1.4}, {52, 6.4, 3.2, 4.5, 1.5},
                {53, 6.9, 3.1, 4.9, 1.5}, {55, 6.5, 2.8, 4.6, 1.5},
                {56, 5.7, 2.8, 4.5, 1.3}, {57, 6.3, 3.3, 4.7, 1.6},
                {59, 6.6, 2.9, 4.6, 1.3}, {62, 5.9, 3.0, 4.2, 1.5}
            },
            new double[][] {
                {101, 6.3, 3.3, 6.0, 2.5}, {103, 7.1, 3.0, 5.9, 2.1},
                {104, 6.3, 2.9, 5.6, 1.8}, {105, 6.5, 3.0, 5.8, 2.2},
                {106, 7.6, 3.0, 6.6, 2.1}, {108, 7.3, 2.9, 6.3, 1.8},
                {110, 7.2, 3.6, 6.1, 2.5}, {111, 6.5, 3.2, 5.1, 2.0}
            });
    private static final List<Row> HELD_OUT = buildRows(Batch.HELD_OUT, 117,
            new double[][] {
                {54, 5.5, 2.3, 4.0, 1.3}, {58, 4.9, 2.4, 3.3, 1.0},
                {60, 5.2, 2.7, 3.9, 1.4}, {61, 5.0, 2.0, 3.5, 1.0},
                {63, 6.0, 2.2, 4.0, 1.0}, {68, 5.8, 2.7, 4.1, 1.0}
            },
            new double[][] {
                {102, 5.8, 2.7, 5.1, 1.9}, {107, 4.9, 2.5, 4.5, 1.7},
                {109, 6.7, 2.5, 5.8, 1.8}, {112, 6.4, 2.7, 5.3, 1.9},
                {114, 5.7, 2.5, 5.0, 2.0}, {119, 7.7, 2.6, 6.9, 2.3}
            });

    private static List<Row> buildRows(Batch batch, int firstId, double[][] versicolor, double[][] virginica) {
        List<Row> rows = new ArrayList<>(versicolor.length + virginica.length);
        if (batch == Batch.TRAIN) {
            for (double[] values : versicolor) rows.add(row(firstId + rows.size(), batch, values, Label.VERSICOLOR));
            for (double[] values : virginica) rows.add(row(firstId + rows.size(), batch, values, Label.VIRGINICA));
        } else {
            // This intake's ordering is mixed; it did not use the archive's class-sorted IDs.
            for (int i = 0; i < versicolor.length; i++) {
                rows.add(row(firstId + rows.size(), batch, versicolor[i], Label.VERSICOLOR));
                rows.add(row(firstId + rows.size(), batch, virginica[i], Label.VIRGINICA));
            }
        }
        return Collections.unmodifiableList(rows);
    }

    private static Row row(int id, Batch batch, double[] values, Label label) {
        Integer reviewed = batch == Batch.TRAIN ? label.ordinal() : null;
        return new Row(id, (int) values[0], batch, values[1], values[2], values[3], values[4], reviewed, label);
    }

    public static List<Row> trainRows() { return TRAIN; }
    public static List<Row> heldOutRows() { return HELD_OUT; }

    /** Statistics and class centroids for one feature, all fitted on training rows. */
    private record Column(Feature feature, double range, double mean, double[] centroids) {
        double squaredDistance(Row row, Label label) {
            Double measured = row.value(feature);
            double difference = ((measured == null ? mean : measured) - centroids[label.ordinal()]) / range;
            return difference * difference;
        }
    }

    private record Classifier(List<Column> columns, Label majority) {
        Label predict(Row row) {
            Label best = majority;
            double bestDistance = distance(row, best);
            for (Label label : Label.values()) {
                if (label == majority) continue;
                double distance = distance(row, label);
                if (distance < bestDistance) {
                    best = label;
                    bestDistance = distance;
                }
            }
            return best;
        }

        private double distance(Row row, Label label) {
            double sum = 0;
            for (Column column : columns) sum += column.squaredDistance(row, label);
            return sum;
        }
    }

    private static Classifier train(Set<Feature> selected) {
        int[] counts = new int[Label.values().length];
        for (Row row : TRAIN) counts[row.label().ordinal()]++;
        Label majority = Label.VERSICOLOR;
        for (Label label : Label.values()) {
            if (counts[label.ordinal()] > counts[majority.ordinal()]) majority = label;
        }

        List<Column> columns = new ArrayList<>(selected.size());
        for (Feature feature : Feature.values()) {
            if (!selected.contains(feature)) continue;
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            double total = 0;
            double[] centroids = new double[counts.length];
            for (Row row : TRAIN) {
                double value = row.value(feature);
                min = Math.min(min, value);
                max = Math.max(max, value);
                total += value;
                centroids[row.label().ordinal()] += value;
            }
            for (int i = 0; i < centroids.length; i++) centroids[i] /= counts[i];
            columns.add(new Column(feature, max > min ? max - min : 1, total / TRAIN.size(), centroids));
        }
        return new Classifier(columns, majority);
    }

    public static Evaluation evaluate(Set<Feature> selected) {
        Objects.requireNonNull(selected, "selected");
        Classifier classifier = train(selected);
        int trainCorrect = 0;
        for (Row row : TRAIN) {
            if (classifier.predict(row) == row.label()) trainCorrect++;
        }
        List<Prediction> mistakes = new ArrayList<>();
        int heldOutMissing = 0;
        for (Row row : HELD_OUT) {
            for (Feature feature : selected) {
                if (row.value(feature) == null) heldOutMissing++;
            }
            Label prediction = classifier.predict(row);
            if (prediction != row.label()) mistakes.add(new Prediction(row, prediction));
        }
        return new Evaluation(trainCorrect, TRAIN.size(), HELD_OUT.size() - mistakes.size(), HELD_OUT.size(),
                mistakes, heldOutMissing);
    }

    /** Test feature availability before a player spends a slot. Do not tune against the hold-out. */
    public static String deploymentProblem(Set<Feature> features) {
        if (features.isEmpty()) return "至少選一個量得到的欄位。";
        if (features.size() > MAX_FEATURES) return "只有兩個插槽。再點一次已選欄位就能卸下。";
        if (features.contains(Feature.REVIEW_CODE))
            return "複核碼要到人工確認才有。換掉這個欄位，再試一次。";
        if (features.contains(Feature.RECORD_ID))
            return "新批已混排，流水號只代表順序。換成花朵本身的量測。";
        if (features.contains(Feature.PETAL_WIDTH) && features.contains(Feature.PETAL_WIDTH_MM))
            return "公分和毫米來自同一支尺。留下其中一個，把另一格讓給不同量測。";
        return "";
    }

    public static boolean supportsDiagnosis(String citation) {
        return SCHEMA_CLUE.equals(citation) || SPLIT_CLUE.equals(citation);
    }

    public static Verdict assess(Set<Feature> selected, String citation) {
        return assess(selected, citation, Hypothesis.PROXY_AND_LEAK);
    }

    public static Verdict assess(Set<Feature> selected, String citation, Hypothesis hypothesis) {
        Evaluation result = evaluate(selected);
        if (hypothesis != Hypothesis.PROXY_AND_LEAK) {
            String followUp = hypothesis == Hypothesis.HOLDOUT_UNLABELED ?
                    "比對保留列的物種與複核碼，哪欄真的缺值？" :
                    "先只用花瓣量測訓練，再比較保留批成績。舊批的欄位何時產生？";
            return retry(result, "推斷仍需驗證。舊配置和新量測可以在同一保留批比較。", followUp);
        }
        if (!supportsDiagnosis(citation)) {
            return retry(result, "這次提交還缺一段能檢驗推斷的證據。",
                    "引用欄位產生時點或批次取樣規則，說明舊批的訊號怎麼改變。");
        }
        if (selected.contains(Feature.REVIEW_CODE)) {
            return retry(result, "複核碼在知道物種之後才填入。保留批有 " + result.heldOutMissingCells() + " 個所選欄位缺值。",
                    "只保留推論當下可取得的量測，再重跑保留批。");
        }
        if (selected.contains(Feature.RECORD_ID)) {
            return retry(result, "流水號在舊批按物種分段，新批按混合次序匯入。",
                    "把流程用的欄位留在資料清單，移出分類器輸入。");
        }
        if (selected.contains(Feature.PETAL_WIDTH) && selected.contains(Feature.PETAL_WIDTH_MM)) {
            return retry(result, "兩種單位描述同一個花瓣寬，保留兩欄會把這筆量測計入距離兩次。",
                    "保留一種寬度單位，把另一個維度留給真正不同的量測。");
        }
        if (selected.size() > MAX_FEATURES) {
            return retry(result, "部署最多接收 " + MAX_FEATURES + " 個特徵，目前選了 " + selected.size() + " 個。",
                    "先比較單欄，再決定哪兩個欄位值得保留。");
        }
        if (result.heldOutCorrect() < REQUIRED_HELD_OUT_CORRECT) {
            return retry(result, "這次保留批命中 " + result.heldOutCorrect() + "/" + result.heldOutTotal()
                    + " 筆，部署需至少 " + REQUIRED_HELD_OUT_CORRECT + " 筆。",
                    "看錯分列的量測，嘗試把單欄換成另一種特徵，或加入第二個獨立特徵。");
        }
        return new Verdict(true, "這組量測可在推論時取得，符合維度預算，保留批命中 "
                + result.heldOutCorrect() + "/" + result.heldOutTotal() + " 筆。",
                "再抽一批未參與調整的樣本，檢查較窄萼片下的錯分是否持續。", REWARD, result);
    }

    private static Verdict retry(Evaluation result, String explanation, String followUp) {
        return new Verdict(false, explanation, followUp, "", result);
    }

    private static final List<CaseLibrary.Clue> CLUES = Collections.unmodifiableList(Arrays.asList(
            clue(SCHEMA_CLUE, "教學案例／Iris 匯入器規格 v1", "§2 欄位產生時點", "欄位來源",
                    "流水號只記錄這一批的匯入順序。複核員在確認物種後才寫入 0 或 1；保留批推論時這欄為空。"
                    + " 花瓣寬 mm 由花瓣寬 cm × 10 轉存，兩欄指向同一次量測。", "欄位", "複核", "資料洩漏", "冗餘"),
            clue(SPLIT_CLUE, "教學案例／Iris 批次清單 v1", "§1 取樣規則", "分布偏移",
                    SPLIT_DESCRIPTION + " 歷史訓練匯入時按物種分段。保留批混排，流水號接著遞增，物種另有評分用標籤。",
                    "保留集", "分布", "流水號"),
            clue("baseline.preview", "Fisher (1936) · UCI Iris", "iris.data 訓練列 51、52、101、103", "量測節錄",
                    SOURCE_CREDIT + "\n" + RAW_DATA_URL + "\n"
                    + "欄位順序為萼片長、萼片寬、花瓣長、花瓣寬（cm）、物種。"
                    + "\n51：7.0, 3.2, 4.7, 1.4, Iris-versicolor\n52：6.4, 3.2, 4.5, 1.5, Iris-versicolor"
                    + "\n101：6.3, 3.3, 6.0, 2.5, Iris-virginica\n103：7.1, 3.0, 5.9, 2.1, Iris-virginica",
                    "Iris", "量測", "列號", "CC BY 4.0"),
            clue("baseline.camera", "教學案例／採樣可視化備註", "§3 預覽色彩", "圖示干擾",
                    "這批預覽換過色盤，對分類用的四欄公分量測沒有影響。模型資料表沒有輸入像素或花色。",
                    "圖示", "色盤"),
            clue("baseline.train-summary", "教學案例／舊訓練快報", "第一批驗收", "訓練成績",
                    "舊配置只用流水號與複核碼。快報用訓練資料驗算命中，只保留這張表的成績。",
                    "訓練", "快報")));

    public static List<CaseLibrary.Clue> clues() { return CLUES; }

    private static CaseLibrary.Clue clue(String id, String source, String paragraph, String phenomenon,
                                         String excerpt, String... tags) {
        return new CaseLibrary.Clue(id, "baseline", source, paragraph, phenomenon, Arrays.asList(tags), excerpt);
    }
}
