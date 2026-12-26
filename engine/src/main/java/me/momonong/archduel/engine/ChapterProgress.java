package me.momonong.archduel.engine;

/**
 * A chapter has two bookmarks. Reopening a demonstration preserves credited questions.
 * Only the current (uncredited) question can be replaced, including after a hint.
 */
public final class ChapterProgress {
    public enum Mode { STUDY, EXAM, COMPLETE }
    public final Chapter chapter;
    public final Mode mode;
    public final int lesson, credited, variant, selection;
    public final boolean hinted, practiced, studied, retained;
    public final long passedAt;
    public final ReturnLesson.Plan plan;
    private final boolean delayed;
    public final LessonStep step;

    private ChapterProgress(Chapter chapter, Mode mode, int lesson, int credited, int variant,
                            int selection, boolean hinted, boolean practiced, boolean studied,
                            long passedAt, boolean retained, boolean delayed, ReturnLesson.Plan plan) {
        if (lesson < 0 || lesson >= chapter.lessons || credited < 0 || credited > chapter.questions ||
            variant < 0 || variant > 9999 || selection < -1 || selection > 2 || passedAt < 0 ||
            (mode == Mode.COMPLETE) != (credited == chapter.questions) ||
            (mode == Mode.COMPLETE && (selection != -1 || hinted || passedAt == 0 || plan != null)) ||
            (passedAt == 0 && (retained || delayed)) || (mode != Mode.EXAM && delayed)) {
            throw new IllegalArgumentException("chapter progress");
        }
        this.chapter = chapter;
        this.mode = mode;
        this.lesson = lesson;
        this.credited = credited;
        this.variant = variant;
        this.selection = selection;
        this.hinted = hinted;
        this.practiced = practiced;
        this.studied = studied;
        this.passedAt = passedAt;
        this.retained = retained;
        this.delayed = delayed;
        this.plan = plan;
        step = mode == Mode.COMPLETE ? null : chapter.step(mode == Mode.EXAM, mode == Mode.EXAM ? credited : lesson, variant, plan);
        if (needsPlan() && (hinted || selection >= 0)) throw new IllegalArgumentException("missing plan");
    }

    public static ChapterProgress start(Chapter chapter) {
        return new ChapterProgress(chapter, Mode.STUDY, 0, 0, 0, -1, false, false, false, 0, false, false, null);
    }

    public boolean needsPlan() {
        return chapter == Chapter.I1 && step != null && step.scene == ReturnLesson.PLAN && plan == null;
    }

    public ChapterProgress lockPlan(int days, int limit, int budget) {
        if (!needsPlan()) return this;
        return new ChapterProgress(chapter, mode, lesson, credited, variant, -1, false, practiced, studied,
            passedAt, retained, delayed, new ReturnLesson.Plan(days, limit, budget));
    }

    public int earned() {
        return credited + (mode == Mode.EXAM && !retry() ? 1 : 0);
    }

    public boolean canSwitch() { return selection < 0 && plan == null; }

    public boolean correct() { return step != null && selection == step.correct; }
    public boolean retry() { return !correct() || (mode == Mode.EXAM && hinted); }
    private int fresh() { return variant == 9999 ? 1 : variant + 1; }

    public ChapterProgress hint() {
        if (step == null || needsPlan() || selection >= 0 || hinted) return this;
        return new ChapterProgress(chapter, mode, lesson, credited, variant, -1, true,
            practiced, studied, passedAt, retained, false, plan);
    }

    public ChapterProgress answer(int choice) {
        if (step == null || needsPlan() || selection >= 0 || choice < 0 || choice > 2) return this;
        return new ChapterProgress(chapter, mode, lesson, credited, variant, choice, hinted,
            practiced || (hinted && choice == step.correct), studied, passedAt, retained, delayed && choice == step.correct, plan);
    }

    // Elapsed time is checked before revealing the first question. Leaving the
    // results screen open overnight must not count as a delayed review.
    private boolean due(long now) {
        return passedAt > 0 && now >= passedAt && now - passedAt >= 86_400_000L;
    }

    public ChapterProgress challenge(long now) {
        if (mode == Mode.EXAM || !canSwitch()) return this;
        return new ChapterProgress(chapter, Mode.EXAM, lesson, mode == Mode.COMPLETE ? 0 : credited,
            mode == Mode.COMPLETE ? fresh() : variant, -1, false, practiced, studied, passedAt, retained,
            (mode == Mode.COMPLETE || credited == 0) && due(now), null);
    }

    public ChapterProgress study() {
        if (mode == Mode.STUDY || !canSwitch()) return this;
        return new ChapterProgress(chapter, Mode.STUDY, mode == Mode.COMPLETE || studied ? 0 : lesson,
            mode == Mode.COMPLETE ? 0 : credited, fresh(), -1, false, practiced, studied, passedAt, retained, false, null);
    }

    public ChapterProgress next(long now) {
        if (selection < 0) return this;
        if (retry()) return new ChapterProgress(chapter, mode, lesson, credited, fresh(), -1, false,
            practiced, studied, passedAt, retained, false, null);
        if (mode == Mode.STUDY) {
            boolean last = lesson + 1 == chapter.lessons;
            return new ChapterProgress(chapter, last ? Mode.EXAM : Mode.STUDY, last ? 0 : lesson + 1,
                credited, variant, -1, false, practiced, studied || last, passedAt, retained, last && credited == 0 && due(now), null);
        }
        boolean pass = credited + 1 == chapter.questions;
        return new ChapterProgress(chapter, pass ? Mode.COMPLETE : Mode.EXAM, lesson, credited + 1,
            variant, -1, false, practiced, studied, pass ? Math.max(1, now) : passedAt, retained || (pass && delayed), !pass && delayed, null);
    }

    public String save() {
        return mode + "," + lesson + "," + credited + "," + variant + "," + selection + "," +
            (hinted ? 1 : 0) + "," + (practiced ? 1 : 0) + "," + (studied ? 1 : 0) + "," +
            passedAt + "," + (retained ? 1 : 0) + "," + (delayed ? 1 : 0) +
            (plan == null ? "" : "," + plan.days + "," + plan.limit + "," + plan.budget);
    }

    /** Null means an unreadable bookmark, so the caller can tell the learner before replacing it. */
    public static ChapterProgress read(Chapter chapter, String text) {
        if (text == null || text.isEmpty()) return start(chapter);
        String[] p = text.split(",", -1);
        if (p.length != 11 && p.length != 14) return null;
        try {
            ChapterProgress state = new ChapterProgress(chapter, Mode.valueOf(p[0]), Integer.parseInt(p[1]),
                Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]), "1".equals(p[5]),
                "1".equals(p[6]), "1".equals(p[7]), Long.parseLong(p[8]), "1".equals(p[9]), "1".equals(p[10]),
                p.length == 11 ? null : new ReturnLesson.Plan(Integer.parseInt(p[11]), Integer.parseInt(p[12]), Integer.parseInt(p[13])));
            return state.save().equals(text) ? state : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
