package me.momonong.archduel.engine;

import org.junit.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static me.momonong.archduel.engine.DataCase.Feature.*;
import static org.junit.Assert.*;

public class DataCaseTest {
    @Test
    public void officialRowIdsAreDisjointAndTheHeldOutBatchHasNarrowerSepals() {
        Set<Integer> sourceRows = new HashSet<>();
        for (DataCase.Row row : DataCase.trainRows()) {
            assertTrue(sourceRows.add(row.sourceLine()));
            assertTrue(row.sepalWidth() >= 2.8);
            assertNotNull(row.reviewCode());
        }
        assertEquals(16, sourceRows.size());
        for (DataCase.Row row : DataCase.heldOutRows()) {
            assertTrue(sourceRows.add(row.sourceLine()));
            assertTrue(row.sepalWidth() < 2.8);
            assertNull(row.reviewCode());
            assertEquals(row.petalWidth() * 10, row.petalWidthMm(), 0.000001);
        }
        assertEquals(28, sourceRows.size());
        DataCase.Row first = DataCase.trainRows().get(0);
        assertEquals(51, first.sourceLine());
        assertEquals(7.0, first.sepalLength(), 0.0);
        assertEquals(4.7, first.petalLength(), 0.0);
        assertEquals(DataCase.Label.VERSICOLOR, first.label());
    }

    @Test
    public void learnedStarterFitsTrainingAndFallsToChanceOnHeldOut() {
        assertEquals(DataCase.PRESET_ID, DataCase.STARTER_PRESET.id());
        assertEquals(EnumSet.of(RECORD_ID, REVIEW_CODE), DataCase.STARTER_PRESET.features());
        DataCase.Evaluation evaluation = DataCase.evaluate(DataCase.STARTER_PRESET.features());
        assertEquals(16, evaluation.trainCorrect());
        assertEquals(16, evaluation.trainTotal());
        assertEquals(6, evaluation.heldOutCorrect());
        assertEquals(12, evaluation.heldOutTotal());
        assertEquals(12, evaluation.heldOutMissingCells());
        assertEquals(6, evaluation.mistakes().size());
    }

    @Test
    public void petalModelActuallyPredictsHeldOutExamplesAndListsItsOwnMistake() {
        DataCase.Evaluation evaluation = DataCase.evaluate(EnumSet.of(PETAL_LENGTH, PETAL_WIDTH));
        assertEquals(16, evaluation.trainCorrect());
        assertEquals(11, evaluation.heldOutCorrect());
        assertEquals(0, evaluation.heldOutMissingCells());
        assertEquals(1, evaluation.mistakes().size());
        DataCase.Prediction missed = evaluation.mistakes().get(0);
        assertEquals(107, missed.row().sourceLine());
        assertEquals(DataCase.Label.VIRGINICA, missed.row().label());
        assertEquals(DataCase.Label.VERSICOLOR, missed.predicted());
    }

    @Test
    public void selectiveFeaturesHaveDifferentMeasurementsAndAnEmptySetIsAPriorOnlyModel() {
        assertEquals(9, DataCase.evaluate(EnumSet.of(PETAL_LENGTH)).heldOutCorrect());
        assertEquals(7, DataCase.evaluate(EnumSet.of(SEPAL_LENGTH, SEPAL_WIDTH)).heldOutCorrect());
        DataCase.Evaluation prior = DataCase.evaluate(EnumSet.noneOf(DataCase.Feature.class));
        assertEquals(8, prior.trainCorrect());
        assertEquals(6, prior.heldOutCorrect());
        assertEquals(DataCase.evaluate(EnumSet.of(PETAL_WIDTH)),
                DataCase.evaluate(EnumSet.of(PETAL_WIDTH_MM)));
    }

    @Test
    public void deploymentGateChecksProvenanceInputsDimensionalityAndHeldOutPerformance() {
        Set<DataCase.Feature> right = EnumSet.of(PETAL_LENGTH, PETAL_WIDTH);
        assertTrue(DataCase.assess(right, DataCase.SCHEMA_CLUE).cleared());
        assertTrue(DataCase.assess(right, DataCase.SCHEMA_CLUE, DataCase.Hypothesis.PROXY_AND_LEAK).cleared());
        assertFalse(DataCase.assess(right, DataCase.SCHEMA_CLUE, DataCase.Hypothesis.HOLDOUT_UNLABELED).cleared());
        assertTrue(DataCase.assess(EnumSet.of(PETAL_WIDTH_MM), DataCase.SPLIT_CLUE).cleared());
        assertFalse(DataCase.assess(right, "").cleared());
        assertFalse(DataCase.assess(right, "baseline.preview").cleared());
        assertFalse(DataCase.assess(EnumSet.of(REVIEW_CODE, PETAL_WIDTH), DataCase.SCHEMA_CLUE).cleared());
        assertFalse(DataCase.assess(EnumSet.of(RECORD_ID, PETAL_WIDTH), DataCase.SCHEMA_CLUE).cleared());
        assertFalse(DataCase.assess(EnumSet.of(PETAL_WIDTH, PETAL_WIDTH_MM), DataCase.SCHEMA_CLUE).cleared());
        assertFalse(DataCase.assess(EnumSet.of(SEPAL_WIDTH, PETAL_LENGTH, PETAL_WIDTH), DataCase.SCHEMA_CLUE).cleared());
        assertFalse(DataCase.assess(EnumSet.of(PETAL_LENGTH), DataCase.SCHEMA_CLUE).cleared());
        assertFalse(DataCase.assess(EnumSet.noneOf(DataCase.Feature.class), DataCase.SCHEMA_CLUE).cleared());
        assertEquals(DataCase.REWARD, DataCase.assess(right, DataCase.SCHEMA_CLUE).reward());
    }

    @Test
    public void directEvidenceAndDistractorsAreReachableBySearchUnderBaseline() {
        assertTrue(DataCase.clues().stream().allMatch(clue -> clue.caseId().equals("baseline")));
        assertEquals(DataCase.SCHEMA_CLUE,
                CaseLibrary.search(DataCase.clues(), "baseline", "複核", "欄位來源", "").get(0).id());
        CaseLibrary.Clue preview = DataCase.clues().stream().filter(clue -> clue.id().equals("baseline.preview"))
                .findFirst().get();
        assertTrue(preview.excerpt().contains("10.24432/C56C76"));
        for (DataCase.Row row : DataCase.heldOutRows()) {
            assertFalse(preview.excerpt().contains("\n" + row.sourceLine() + "："));
        }
    }

    @Test public void workshopRejectsLeaksAndDuplicateUnitsWithoutGivingAwayBlindScores() {
        assertTrue(DataCase.supportsDiagnosis(DataCase.SCHEMA_CLUE));
        assertTrue(DataCase.supportsDiagnosis(DataCase.SPLIT_CLUE));
        assertFalse(DataCase.supportsDiagnosis("baseline.camera"));
        assertFalse(DataCase.deploymentProblem(EnumSet.noneOf(DataCase.Feature.class)).isEmpty());
        assertFalse(DataCase.deploymentProblem(EnumSet.of(PETAL_WIDTH, PETAL_WIDTH_MM)).isEmpty());
        assertFalse(DataCase.deploymentProblem(EnumSet.of(REVIEW_CODE)).isEmpty());
        assertFalse(DataCase.deploymentProblem(EnumSet.of(RECORD_ID)).isEmpty());
        assertFalse(DataCase.deploymentProblem(EnumSet.of(SEPAL_LENGTH, SEPAL_WIDTH, PETAL_WIDTH)).isEmpty());
        assertTrue(DataCase.deploymentProblem(EnumSet.of(PETAL_LENGTH)).isEmpty());
        assertTrue(DataCase.deploymentProblem(EnumSet.of(PETAL_LENGTH, PETAL_WIDTH)).isEmpty());
    }
}
