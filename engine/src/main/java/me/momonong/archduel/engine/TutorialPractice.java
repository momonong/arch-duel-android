package me.momonong.archduel.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Stateless tutorial rules, persisted only by the caller's tutorial answer book. */
public final class TutorialPractice {
    private TutorialPractice() {}

    public static final String MOE_CITATION = "lesson2.citation";
    public static final String MOE_HYPOTHESIS = "lesson2.hypothesis";
    public static final String MOE_ACTION = "lesson2.action";
    public static final String MOE_SUBMIT = "lesson2.submit";
    private static final String MOE_RECEIPT = "lesson2.receipt";

    public static final String TEAM_LOAD = "lesson3.load";
    public static final String TEAM_TOP_K = "lesson3.topK";
    public static final String TEAM_BALANCE = "lesson3.balance";
    public static final String TEAM_PLACEMENT = "lesson3.placement";
    public static final String TEAM_COMPARE = "lesson3.compare";
    private static final String TEAM_CONFIG = "lesson3.config";
    private static final String TEAM_RECEIPT = "lesson3.receipt";

    public static final String MARKET_LEARN = "lesson4.learn";
    public static final String MARKET_CITATION = "lesson4.citation";
    public static final String MARKET_JUDGMENT = "lesson4.judgment";
    public static final String MARKET_TRADE = "lesson4.trade";
    public static final String MARKET_SUBMIT = "lesson4.submit";
    public static final String MARKET_COST = "lesson4.cost";
    private static final String MARKET_RECEIPT = "lesson4.receipt";
    private static final String YES = "yes";

    public static final MoeCase.Configuration TEAM_PRESET = new MoeCase.Configuration(2, false, MoeCase.Placement.SPREAD);
    public record Frame(String title, String body) {}
    public record TeamComparison(MoeCase.Replay preset, MoeCase.Replay adjusted) {}

    public static List<Frame> briefing(int step) {
        return switch (step) {
            case 2 -> frames(
                    new Frame("先讀批次記錄", "本機的 batch‑17 追蹤包含路由、跨卡傳輸、兩張 GPU 的 kernel 時間及顯存分配。先比較事件先後。"),
                    new Frame("引用再出招", "選一段能檢驗你的推斷的原文。分開記下主要等待和第一個要改的變因，再看戰報。"));
            case 3 -> frames(
                    new Frame("領取後備小隊", "載入 Top‑2、關閉均衡、分散放置的預設。用同批 12 個 token 看是否同時達到延遲與命中要求。"),
                    new Frame("調一個模組", "改 Top‑K、均衡或專家位置再重播。比較隊伍的延遲、顯存、傳輸與命中，選擇取捨。"));
            case 4 -> frames(
                    new Frame("K 線與主動成交", "開收價表示當日價格變動。用總量減主動買入量，再除以總量，可算出主動賣出占比。只看到收高，仍要查成交方向。"),
                    new Frame("先定觀察與行動", "比較當時可取得的 UTC 日 K，用原始行情支持你的判斷。本輪演練的風控目標是減少賣壓情境的部位。"),
                    new Frame("成交成本", "一筆成交的成本包含手續費與滑價。滑價用基準價和成交價的差乘以成交量。本輪用回放帳本計算兩者合計。"));
            default -> Collections.emptyList();
        };
    }

    public static List<CaseLibrary.Clue> clues(int step) {
        if (step == 2) return MoeCase.clues();
        if (step == 4) return MarketCase.clues();
        return Collections.emptyList();
    }

    public static boolean canSubmit(int step, Map<String, String> answers) {
        return switch (step) {
            case 2 -> moeDraft(answers) != null;
            case 3 -> {
                MoeCase.Configuration configuration = teamConfiguration(answers);
                yield configuration != null && !TEAM_PRESET.equals(configuration);
            }
            case 4 -> marketDraft(answers) != null;
            default -> false;
        };
    }

    public static boolean ready(int step, Map<String, String> answers) {
        return switch (step) {
            case 2 -> {
                MoeCase.Verdict verdict = moeVerdict(answers);
                yield verdict != null && verdict.unlocked();
            }
            case 3 -> comparedConfiguration(answers) != null;
            case 4 -> {
                MarketCase.Decision decision = marketDecision(answers);
                yield soundTrade(decision) && correctCost(answers, MarketCase.replay(decision));
            }
            default -> false;
        };
    }

    public static Map<String, String> apply(int step, Map<String, String> answers, String key, String value) {
        if (key == null || value == null) return answers;
        Map<String, String> updated = new LinkedHashMap<>(answers);
        switch (step) {
            case 2 -> applyMoe(updated, key, value);
            case 3 -> applyTeam(updated, key, value);
            case 4 -> applyMarket(updated, key, value);
            default -> { return answers; }
        }
        return updated.equals(answers) ? answers : Collections.unmodifiableMap(updated);
    }

    private record MoeDraft(String citation, MoeCase.Hypothesis hypothesis, MoeCase.Intervention action) {
        String encoded() { return citation + "|" + hypothesis.name() + "|" + action.name(); }
    }

    private static MoeDraft moeDraft(Map<String, String> answers) {
        String citation = answers.get(MOE_CITATION);
        MoeCase.Hypothesis hypothesis = parse(MoeCase.Hypothesis.class, answers.get(MOE_HYPOTHESIS));
        MoeCase.Intervention action = parse(MoeCase.Intervention.class, answers.get(MOE_ACTION));
        return citation != null && isMoeClue(citation) && hypothesis != null && action != null
                ? new MoeDraft(citation, hypothesis, action) : null;
    }

    public static MoeCase.Verdict moeVerdict(Map<String, String> answers) {
        MoeDraft draft = moeDraft(answers);
        if (draft == null || !draft.encoded().equals(answers.get(MOE_RECEIPT))) return null;
        return MoeCase.assess(draft.hypothesis(), draft.action(), draft.citation());
    }

    private static boolean isMoeClue(String id) {
        for (CaseLibrary.Clue clue : MoeCase.clues()) {
            if (clue.id().equals(id)) return true;
        }
        return false;
    }

    private static void applyMoe(Map<String, String> answers, String key, String value) {
        switch (key) {
            case MOE_CITATION -> {
                if (isMoeClue(value)) choose(answers, key, value, MOE_RECEIPT);
            }
            case MOE_HYPOTHESIS -> {
                if (parse(MoeCase.Hypothesis.class, value) != null) choose(answers, key, value, MOE_RECEIPT);
            }
            case MOE_ACTION -> {
                if (parse(MoeCase.Intervention.class, value) != null) choose(answers, key, value, MOE_RECEIPT);
            }
            case MOE_SUBMIT -> {
                MoeDraft draft = moeDraft(answers);
                if (YES.equals(value) && draft != null) answers.put(MOE_RECEIPT, draft.encoded());
            }
            default -> {}
        }
    }

    public static MoeCase.Configuration teamConfiguration(Map<String, String> answers) {
        return ready(2, answers) ? MoeCase.Configuration.decode(answers.get(TEAM_CONFIG)) : null;
    }

    private static MoeCase.Configuration comparedConfiguration(Map<String, String> answers) {
        MoeCase.Configuration config = teamConfiguration(answers);
        return config != null && !TEAM_PRESET.equals(config) && config.encode().equals(answers.get(TEAM_RECEIPT))
                ? config : null;
    }

    public static TeamComparison teamComparison(Map<String, String> answers) {
        MoeCase.Configuration config = comparedConfiguration(answers);
        return config == null ? null : new TeamComparison(MoeCase.replay(TEAM_PRESET), MoeCase.replay(config));
    }

    private static void applyTeam(Map<String, String> answers, String key, String value) {
        if (!ready(2, answers)) return;
        if (TEAM_LOAD.equals(key) && YES.equals(value)) {
            choose(answers, TEAM_CONFIG, TEAM_PRESET.encode(), TEAM_RECEIPT);
            return;
        }
        MoeCase.Configuration current = MoeCase.Configuration.decode(answers.get(TEAM_CONFIG));
        if (current == null) return;
        MoeCase.Configuration next = switch (key) {
            case TEAM_TOP_K -> ("1".equals(value) || "2".equals(value))
                    ? new MoeCase.Configuration(Integer.parseInt(value), current.balancing(), current.placement()) : null;
            case TEAM_BALANCE -> ("0".equals(value) || "1".equals(value))
                    ? new MoeCase.Configuration(current.topK(), "1".equals(value), current.placement()) : null;
            case TEAM_PLACEMENT -> {
                MoeCase.Placement placement = parse(MoeCase.Placement.class, value);
                yield placement == null ? null : new MoeCase.Configuration(current.topK(), current.balancing(), placement);
            }
            default -> null;
        };
        if (next != null) choose(answers, TEAM_CONFIG, next.encode(), TEAM_RECEIPT);
        if (TEAM_COMPARE.equals(key) && YES.equals(value) && !TEAM_PRESET.equals(current)) {
            answers.put(TEAM_RECEIPT, current.encode());
        }
    }

    public static boolean marketLearned(Map<String, String> answers) {
        return ready(3, answers) && YES.equals(answers.get(MARKET_LEARN));
    }

    private static MarketCase.Decision marketDraft(Map<String, String> answers) {
        if (!marketLearned(answers)) return null;
        String citation = answers.get(MARKET_CITATION);
        MarketCase.Judgment judgment = parse(MarketCase.Judgment.class, answers.get(MARKET_JUDGMENT));
        MarketCase.Trade trade = parse(MarketCase.Trade.class, answers.get(MARKET_TRADE));
        if (!MarketCase.isCitation(citation) || judgment == null || trade == null) return null;
        MarketCase.TeamProfile profile = MarketCase.TeamProfile.valueOf(TEAM_PRESET.profile().name());
        return new MarketCase.Decision(citation, judgment, trade, profile);
    }

    public static MarketCase.Decision marketDecision(Map<String, String> answers) {
        MarketCase.Decision draft = marketDraft(answers);
        return draft != null && draft.encode().equals(answers.get(MARKET_RECEIPT)) ? draft : null;
    }

    public static MarketCase.Result marketResult(Map<String, String> answers) {
        MarketCase.Decision decision = marketDecision(answers);
        return decision == null ? null : MarketCase.replay(decision);
    }

    public static List<Integer> costOptions(Map<String, String> answers) {
        MarketCase.Result result = marketResult(answers);
        if (result == null) return Collections.emptyList();
        TreeSet<Integer> options = new TreeSet<>();
        options.add(result.feeCents());
        options.add(result.slippageCents());
        options.add(result.slippageCents() + result.feeCents());
        return Collections.unmodifiableList(new ArrayList<>(options));
    }

    private static boolean correctCost(Map<String, String> answers, MarketCase.Result result) {
        return Integer.toString(result.feeCents() + result.slippageCents()).equals(answers.get(MARKET_COST));
    }

    private static boolean soundTrade(MarketCase.Decision decision) {
        return decision != null && decision.judgment() == MarketCase.Judgment.PRESSURE
                && decision.trade() == MarketCase.Trade.SELL && MarketCase.supports(decision.citation(), decision.judgment());
    }

    private static void applyMarket(Map<String, String> answers, String key, String value) {
        if (MARKET_LEARN.equals(key) && YES.equals(value) && ready(3, answers)) {
            answers.put(MARKET_LEARN, YES);
            return;
        }
        if (!marketLearned(answers)) return;
        switch (key) {
            case MARKET_CITATION -> {
                if (MarketCase.isCitation(value)) choose(answers, key, value, MARKET_RECEIPT, MARKET_COST);
            }
            case MARKET_JUDGMENT -> {
                if (parse(MarketCase.Judgment.class, value) != null) choose(answers, key, value, MARKET_RECEIPT, MARKET_COST);
            }
            case MARKET_TRADE -> {
                if (parse(MarketCase.Trade.class, value) != null) choose(answers, key, value, MARKET_RECEIPT, MARKET_COST);
            }
            case MARKET_SUBMIT -> {
                MarketCase.Decision draft = marketDraft(answers);
                if (YES.equals(value) && draft != null) choose(answers, MARKET_RECEIPT, draft.encode(), MARKET_COST);
            }
            case MARKET_COST -> {
                for (int option : costOptions(answers)) {
                    if (Integer.toString(option).equals(value)) answers.put(MARKET_COST, value);
                }
            }
            default -> {}
        }
    }

    public static String feedback(int step, Map<String, String> answers) {
        return switch (step) {
            case 2 -> {
                MoeCase.Verdict verdict = moeVerdict(answers);
                yield verdict == null ? "先引用一段追蹤，再提交推斷和行動。" : verdict.explanation() + "\n" + verdict.followUp();
            }
            case 3 -> {
                TeamComparison comparison = teamComparison(answers);
                if (comparison == null) yield "載入預設小隊，改一個模組，再重播比較。";
                yield comparison.adjusted().cleared()
                        ? "微調後仍達到延遲與命中要求。"
                        : "微調後未同時達到兩項要求。比較兩次的延遲和命中，找出代價。";
            }
            case 4 -> marketFeedback(answers);
            default -> "";
        };
    }

    private static String marketFeedback(Map<String, String> answers) {
        if (!marketLearned(answers)) return "先讀價量和成本分鏡。";
        MarketCase.Decision decision = marketDecision(answers);
        if (decision == null) return "引用當時可取得的行情，完成判斷與行動後回放帳本。";
        if (!MarketCase.supports(decision.citation(), decision.judgment()) || decision.judgment() != MarketCase.Judgment.PRESSURE) {
            return "回看收低的原始日 K，對照當天主動賣出比例，再檢查你的判斷。";
        }
        if (decision.trade() != MarketCase.Trade.SELL) return "這輪的風控目標是縮減部位。比較行動前後的持有量。";
        MarketCase.Result result = MarketCase.replay(decision);
        if (!correctCost(answers, result)) return "從成交帳本加總手續費與滑價，選出這筆交易的總成本。";
        return "已核對賣壓證據、減倉和交易成本。總成本 " + (result.feeCents() + result.slippageCents()) + " 分 USDT。";
    }

    private static void choose(Map<String, String> answers, String key, String value, String... obsolete) {
        if (value.equals(answers.get(key))) return;
        answers.put(key, value);
        for (String stale : obsolete) answers.remove(stale);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (value == null) return null;
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static List<Frame> frames(Frame... frames) {
        return Collections.unmodifiableList(Arrays.asList(frames));
    }
}
