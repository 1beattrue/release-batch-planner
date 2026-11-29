package ru.mifi.planner;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ReleasePlannerTest {
    @Test void partialFinalBatch() {
        assertEquals(List.of(3, 3, 3, 1), ReleasePlanner.plan("1.0.0", 10, 3).batches());
    }
    @Test void equalBatches() {
        assertEquals(List.of(4, 4, 4), ReleasePlanner.plan("2.1.0", 12, 4).batches());
    }
    @Test void minimumInput() {
        assertEquals(List.of(1), ReleasePlanner.plan("0.0.0", 1, 1).batches());
    }
    @Test void maximumInput() {
        var plan = ReleasePlanner.plan("999.10.2", 10000, 1);
        assertEquals(10000, plan.batches().size());
        assertEquals(10000, plan.batches().stream().mapToInt(Integer::intValue).sum());
    }
    @Test void oneBatch() {
        assertEquals(List.of(10), ReleasePlanner.plan("1.2.3", 10, 10).batches());
    }
    @Test void immutablePlan() {
        var plan = ReleasePlanner.plan("1.2.3", 2, 1);
        assertThrows(UnsupportedOperationException.class, () -> plan.batches().add(3));
    }
    @ParameterizedTest @NullAndEmptySource
    @ValueSource(strings={"v1.0.0", "1.0", "01.0.0", "1.0.0-beta", "1.0.-1", " 1.0.0"})
    void rejectsInvalidVersions(String version) {
        assertThrows(IllegalArgumentException.class, () -> ReleasePlanner.plan(version, 10, 3));
    }
    @ParameterizedTest @ValueSource(ints={-1, 0, 10001, Integer.MAX_VALUE})
    void rejectsInvalidReplicaCount(int replicas) {
        assertThrows(IllegalArgumentException.class, () -> ReleasePlanner.plan("1.0.0", replicas, 1));
    }
    @ParameterizedTest @ValueSource(ints={-1, 0, 11, Integer.MAX_VALUE})
    void rejectsInvalidBatchSize(int batchSize) {
        assertThrows(IllegalArgumentException.class, () -> ReleasePlanner.plan("1.0.0", 10, batchSize));
    }
    @ParameterizedTest @CsvSource({"10,3", "17,5", "100,9", "9999,100"})
    void preservesAllReplicas(int replicas, int batchSize) {
        var batches = ReleasePlanner.plan("1.0.0", replicas, batchSize).batches();
        assertEquals(replicas, batches.stream().mapToInt(Integer::intValue).sum());
        assertTrue(batches.stream().allMatch(n -> n >= 1 && n <= batchSize));
    }
}
