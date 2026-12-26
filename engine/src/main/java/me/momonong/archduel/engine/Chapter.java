package me.momonong.archduel.engine;

import java.util.Random;

public enum Chapter {
    A1(ModelLesson.LESSONS, ModelLesson.EXAM, ModelLesson::step),
    I1(ReturnLesson.LESSONS, ReturnLesson.EXAM, ReturnLesson::step),
    D1(PairLesson.LESSONS, PairLesson.EXAM, PairLesson::step);

    public final int lessons, questions;
    private final Source source;

    private interface Source {
        LessonStep create(boolean exam, int index, int variant);
    }

    Chapter(int lessons, int questions, Source source) {
        this.lessons = lessons;
        this.questions = questions;
        this.source = source;
    }

    LessonStep step(boolean exam, int index, int variant) {
        return step(exam, index, variant, null);
    }

    LessonStep step(boolean exam, int index, int variant, ReturnLesson.Plan plan) {
        LessonStep step = source.create(exam, index, variant);
        if (plan != null) {
            if (this != I1 || step.scene != ReturnLesson.PLAN) throw new IllegalArgumentException("unexpected plan");
            step = plan.settle(step);
        }
        // Balance answer positions within each group of three. A restored question
        // keeps its order, whereas retrying moves the correct label to a new slot.
        Random order = new Random(31L * name().hashCode() + (exam ? 100 : 0) + index / 3);
        int slot = (order.nextInt(3) + (order.nextBoolean() ? 1 : 2) * (index % 3) + variant) % 3;
        return step.rotate((3 + slot - step.correct) % 3);
    }
}
