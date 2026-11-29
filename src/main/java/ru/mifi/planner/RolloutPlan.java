package ru.mifi.planner;

import java.util.List;

public record RolloutPlan(String version, int replicas, int batchSize, List<Integer> batches) {
    public RolloutPlan {
        batches = List.copyOf(batches);
    }
}
