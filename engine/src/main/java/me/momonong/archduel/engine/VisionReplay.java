package me.momonong.archduel.engine;

import java.util.Arrays;
import java.util.Locale;

/** Four instruments on the same synthetic inspection line. Cell descriptions are available before firing. */
public record VisionReplay(boolean pass, String metric, String report, String advice) {
    private static final int[][] PATHS = {{0,1,1,1,0},{1,0,1,0,1},{1,2,3,2,1},{1,2,3,2,1}};
    private static final int[][] STRIPS = {{1,0,0,0,1},{0,1,0,1,0},{0,0,0,0,1},{0,0,0,0,0}};
    private static final int[] CENTERS = {12,11,11,4,31,14};
    private static final int[] EDGE = {1,0,1,0,0,0,0,1};
    public record Probe(String label, String detail, boolean lit) {}
    public static int width(Mission m) { return m == Mission.KERNEL ? 5 : m == Mission.DETECTION ? 3 : 4; }
    public static int rows(Mission m) {
        return switch (m) { case SKIP -> 2; case DETECTION -> 1; default -> 4; };
    }
    public static Probe probe(Mission m, int action, int index) {
        int x = index % width(m), y = index / width(m);
        return switch (m) {
            case SPATIAL -> {
                int s = index == 5 || index == 10 || index == 9 ? 4 : 0, g = index == 9 ? 4 : 0;
                boolean read = action >= 2 || (x % 2 == 0 && y % 2 == 0);
                yield new Probe(s == 0 ? "·" : g > 0 ? "光" : "痕",
                        "(" + x + "," + y + ")　S=" + s + "　M=" + g + (read ? "　已取樣" : "　跳過"), read);
            }
            case KERNEL -> {
                int weight = PATHS[action][x];
                yield new Probe("" + STRIPS[y][x], (char)('A' + y) + "　偏移 " + (x - 2) + "　權重 " + weight
                        + " × 暗紋 " + STRIPS[y][x], weight != 0);
            }
            case SKIP -> {
                int glare = index == 2 ? 1 : 0;
                double score = .25 + (action >= 2 ? .75 * (EDGE[index] - glare) : 0);
                yield new Probe(EDGE[index] + "/" + glare, "細邊 E=" + EDGE[index] + "　眩光 G=" + glare + "　讀出 " + score,
                        score >= .5);
            }
            case DETECTION -> {
                int stride = action < 3 ? 16 : 8;
                int gx = CENTERS[2 * index] / stride, gy = CENTERS[2 * index + 1] / stride;
                String label = (char)('A' + index) + " (" + gx + "," + gy + ")";
                yield new Probe(label, (index == 2 ? "F32" : "F31") + "　" + label + "　每格一槽",
                        index != 1 || stride == 8);
            }
            default -> throw new IllegalArgumentException("Unknown sensor");
        };
    }

    public static VisionReplay play(Mission m, int action) {
        if (action < 0 || action >= m.actions.size()) throw new IllegalArgumentException("Invalid preset");
        return switch (m) {
            case SPATIAL -> {
                int side = action < 2 ? 2 : 4;
                int channels = action % 2 == 0 ? 2 : 4;
                int bytes = side * side * channels * 2;
                int hits = 0;
                for (int k = 0; k < 16; k++) {
                    Probe point = probe(m, action, k);
                    if (point.lit && point.label.equals("痕")) hits++;
                }
                yield new VisionReplay(hits == 2 && bytes <= 64, hits + "/2 命中 · " + bytes + " B",
                        side + " × " + side + " × " + channels + "，每值 2 B。反光的 M=4 已排除，零誤報。",
                        hits < 2 ? "(1,1) 根本沒讀到。點它，再換步長。" : bytes > 64 ? "命中已足夠，試著減少通道。" : "保留兩筆，剛好用完預算。");
            }
            case KERNEL -> {
                int[] scores = new int[4];
                for (int j = 0; j < 4; j++) for (int i = 0; i < 5; i++) scores[j] += STRIPS[j][i] * PATHS[action][i];
                int params = 8 * 8 * (action == 3 ? 25 : action == 2 ? 18 : 9);
                int macs = params * 25;
                boolean detected = scores[0] >= 2 && scores[1] >= 2 && scores[2] < 2 && scores[3] < 2;
                yield new VisionReplay(detected && macs <= 32000, macs + " MACs · " + params + " 個參數",
                        "A 到 D 分數 " + Arrays.toString(scores) + "。前兩片要達 2，後兩片須低於 2。",
                        !detected ? "回查試片 " + (scores[0] < 2 ? "A" : "B") + "，暗紋是否落在權重 0？"
                                : macs > 32000 ? "命中相同，試著改用兩層小核省下運算。" : "遠近兩端都能看見。");
            }
            case SKIP -> {
                double gradient = Math.pow(action % 2 == 1 ? 1.1 : .1, 4);
                int intersection = 0, union = 0;
                for (int k = 0; k < 8; k++) {
                    boolean gold = k == 0 || k == 7, prediction = probe(m, action, k).lit;
                    if (gold || prediction) union++;
                    if (gold && prediction) intersection++;
                }
                double iou = intersection / (double) union;
                yield new VisionReplay(gradient >= .5 && gradient <= 2 && iou >= .75,
                        String.format(Locale.ROOT, "梯度 %.4f · IoU %.2f", gradient, iou),
                        "真邊在左上和右下。交集 " + intersection + "，聯集 " + union + "。多留 " + (action >= 2 ? 16 : 0) + " 個值。",
                        gradient < .5 ? "導數連乘四次衰減。檢查殘差路徑。" : iou < .75 ? "輪廓沒有接回解碼台。" : "兩條路徑都已接通。");
            }
            case DETECTION -> {
                int stride = action < 3 ? 16 : 8, threshold = 70 + action % 3 * 10;
                int slots = (64 / stride) * (32 / stride);
                boolean b = probe(m, action, 1).lit && threshold <= 83, c = threshold <= 72;
                yield new VisionReplay(b && !c && slots <= 32,
                        (b ? 2 : 1) + "/2 命中 · " + (c ? 1 : 0) + " 誤報 · " + slots + " 槽",
                        "M7　F31 0ms 裂紋 A [9,8,15,14) IoU 30/42" + (b ? "，翹起 B [8,1,14,7) IoU 1" : "，漏 B")
                        + "。F32 5ms 光電反光" + (c ? "誤報" : "無框") + "。F33 10ms 掃描器隔離，無框。",
                        stride == 16 ? "A 和 B 競爭同一格。先讓它們分開。" : !b ? "0.83 也被擋住了。" :
                                c ? "查一下反光 C 的 0.72。" : "兩框與三幀紀錄已入簿。");
            }
            default -> throw new IllegalArgumentException("Unknown sensor");
        };
    }
}
