package me.momonong.archduel.engine;

import static org.junit.Assert.*;
import static me.momonong.archduel.engine.ChapterProgress.Mode.*;
import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;

public class ChapterProgressTest {
    private ChapterProgress resume(ChapterProgress run) {
        ChapterProgress result = ChapterProgress.read(run.chapter, run.save());
        assertNotNull(result);
        if (run.step != null) {
            assertArrayEquals(run.step.choices, result.step.choices);
            assertEquals(run.step.correct, result.step.correct);
            assertArrayEquals(run.step.data, result.step.data);
        }
        assertEquals(run.save(), result.save());
        return result;
    }

    private ChapterProgress commitPlan(ChapterProgress p) {
        if (!p.needsPlan()) return p;
        ReturnLesson.Market market = new ReturnLesson.Market(p.step.data);
        return resume(p.lockPlan(3, market.sale - 2, market.budgets()[2]));
    }

    private ChapterProgress pass(ChapterProgress run, long time) {
        for (int i = run.credited; i < run.chapter.questions; i++) {
            assertEquals(EXAM, run.mode);
            assertEquals(i, run.credited);
            run = commitPlan(run);
            run = resume(resume(run.answer(run.step.correct)).next(time));
        }
        assertEquals(COMPLETE, run.mode);
        assertNull(run.step);
        return run;
    }

    @Test public void fullCourseReopensAndDelayedReviewIsSeparate() {
        for (Chapter chapter : Chapter.values()) {
            ChapterProgress p = ChapterProgress.start(chapter);
            assertSame(p, p.next(10));
            for (int i = 0; i < chapter.lessons; i++) {
                assertEquals(STUDY, p.mode);
                assertEquals(i, p.lesson);
                p = commitPlan(p);
                p = resume(p.answer(p.step.correct)).next(10);
            }
            assertTrue(p.studied);
            p = pass(p, 10);
            assertEquals(10, p.passedAt);
            p = pass(p.challenge(100), 100);
            assertFalse(p.retained);
            assertTrue(pass(p.challenge(86400100), 86400100).retained);
            assertEquals(STUDY, p.study().mode);
            assertEquals(100, p.study().passedAt);
        }
    }

    @Test public void hintsAndFailuresRequireNewIndependentAttemptAtSameQuestion() {
        for (Chapter chapter : Chapter.values()) {
            ChapterProgress p = ChapterProgress.start(chapter).challenge(1000);
            for (int i = 0; i < chapter.questions; i++) {
                assertEquals(i, p.credited);
                p = commitPlan(p);
                int variant = p.variant;
                int correct = p.step.correct;
                p = resume(p.hint());
                p = resume(p.answer(p.step.correct));
                assertTrue(p.practiced);
                assertTrue(p.retry());
                assertSame(p, p.answer(0));
                p = resume(p.next(1));
                assertEquals(i, p.credited);
                assertFalse(p.hinted);
                assertEquals(variant + 1, p.variant);
                p = commitPlan(p);
                assertNotEquals(correct, p.step.correct);
                p = p.answer((p.step.correct + 1) % 3);
                assertTrue(p.retry());
                p = resume(p.next(2));
                assertEquals(i, p.credited);
                assertEquals(variant + 2, p.variant);
                p = commitPlan(p);
                p = p.answer(p.step.correct).next(3);
            }
            assertEquals(COMPLETE, p.mode);
            assertFalse(p.studied);
        }
    }

    @Test public void switchingBackToExamplesProtectsCreditWithoutErasingHintOnSameQuestion() {
        ChapterProgress p = ChapterProgress.start(Chapter.A1).challenge(1000);
        p = p.answer(p.step.correct).next(10).hint();
        ChapterProgress back = resume(p.study()).challenge(1000);
        assertEquals(1, back.credited);
        assertNotEquals(p.variant, back.variant);
        assertFalse(back.hinted);
        assertNull(ChapterProgress.read(Chapter.A1, "COMPLETE,0,0,0,-1,0,0,0,0,0,0"));
        assertNull(ChapterProgress.read(Chapter.I1, "EXAM,0,2,0,4,0,0,0,0,0,0"));
        assertNull(ChapterProgress.read(Chapter.D1, "EXAM,0,-1,0,-1,0,0,0,0,0,0"));
        assertNull(ChapterProgress.read(Chapter.D1, "damaged"));
    }

    @Test public void unfinishedFeedbackCannotLoseTheLastAnswerWhenReturningToLessons() {
        ChapterProgress p = ChapterProgress.start(Chapter.D1).challenge(1000);
        while (p.credited + 1 < p.chapter.questions) p = p.answer(p.step.correct).next(500);
        p = resume(p.answer(p.step.correct));
        assertTrue(p.correct());
        assertSame(p, p.study());
        assertEquals(p.chapter.questions, p.earned());
        assertEquals(COMPLETE, resume(p).next(1000).mode);
    }

    @Test public void postponingResultsDoesNotCountAsDelayedRecall() {
        ChapterProgress p = pass(ChapterProgress.start(Chapter.D1).challenge(1000), 1000);
        p = p.challenge(1000);
        while (p.credited + 1 < p.chapter.questions) p = p.answer(p.step.correct).next(1100);
        p = resume(p.answer(p.step.correct));
        assertFalse(p.next(86402000).retained);
    }

    @Test public void committingAPlanChangesTheGradedResultAndCannotBeUndoneByRestart() {
        ChapterProgress p = ChapterProgress.start(Chapter.I1);
        for (int i = 0; i < 3; i++) p = p.answer(p.step.correct).next(10);
        assertTrue(p.needsPlan());
        assertSame(p, p.answer(0));
        assertSame(p, p.hint());
        ChapterProgress day2 = resume(p.lockPlan(3, 55, 56000));
        ChapterProgress day3 = resume(p.lockPlan(3, 53, 56000));
        ChapterProgress expired = resume(p.lockPlan(1, 55, 56000));
        assertEquals("第 2 天", day2.step.choices[day2.step.correct]);
        assertEquals("第 3 天", day3.step.choices[day3.step.correct]);
        assertTrue(expired.step.choices[expired.step.correct].contains("保留現金"));
        assertSame(day2, day2.lockPlan(1, 53, 53000));
        assertFalse(day2.canSwitch());
        assertSame(day2, day2.challenge(1500));
        assertNull(ChapterProgress.read(Chapter.I1, day3.save().replace(",53,56000", ",53,0")));
        assertNull(day2.answer(day2.step.correct).next(20).plan);
    }

    @Test public void delayedRecallRequiresACleanFreshAttempt() {
        ChapterProgress first = pass(ChapterProgress.start(Chapter.A1).challenge(100), 100);
        ChapterProgress reviewed = first.challenge(86400100).hint();
        reviewed = reviewed.answer(reviewed.step.correct).next(86400110);
        assertFalse(pass(resume(reviewed), 86400120).retained);
        assertFalse(pass(first.challenge(86400099), 86400120).retained);
        assertTrue(pass(resume(first.challenge(86400100)), 86400120).retained);
    }

    @Test public void everyStepOffersDistinctChoicesAndFeedback() {
        for (Chapter chapter : Chapter.values()) {
            for (boolean exam : new boolean[]{true, false}) {
                for (int i = 0; i < (exam ? chapter.questions : chapter.lessons); i++) {
                    for (int v = 0; v < 15; v++) {
                        LessonStep step = chapter.step(exam, i, v);
                        assertEquals(step.title, 3, new HashSet<>(Arrays.asList(step.choices)).size());
                        assertFalse(step.question.isEmpty() || step.hint.isEmpty() || step.explanation.isEmpty());
                    }
                }
            }
        }
    }
}
