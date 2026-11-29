package ru.mifi.planner;

import java.util.ArrayList;
import java.util.List;

public final class ReleasePlanner {
    private ReleasePlanner() {
    }

    public static RolloutPlan plan(String version, int replicas, int batchSize) {
        if (version == null || !version.matches("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)")) {
            throw new IllegalArgumentException("version must be MAJOR.MINOR.PATCH without leading zeros");
        }
        if (replicas < 1 || replicas > 10000) {
            throw new IllegalArgumentException("replicas must be between 1 and 10000");
        }
        if (batchSize < 1 || batchSize > replicas) {
            throw new IllegalArgumentException("batch size must be between 1 and replicas");
        }
        List<Integer> batches = new ArrayList<>();
        for (int remaining = replicas; remaining > 0; remaining -= batchSize) {
            batches.add(Math.min(batchSize, remaining));
        }
        return new RolloutPlan(version, replicas, batchSize, batches);
    }

}
