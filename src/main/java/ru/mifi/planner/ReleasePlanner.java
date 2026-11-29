package ru.mifi.planner;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/** Calculates a rollout plan; does not change any servers or external systems. */
public final class ReleasePlanner {
    private ReleasePlanner() { }

    public record Plan(String version, int replicas, int batchSize, List<Integer> batches) {
        public Plan {
            batches = List.copyOf(batches);
        }
    }

    public static Plan plan(String version, int replicas, int batchSize) {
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
        return new Plan(version, replicas, batchSize, batches);
    }

    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length != 3) {
            err.println("Usage: release-batch-planner <version> <replicas> <batch-size>");
            return 2;
        }
        try {
            Plan plan = plan(args[0], Integer.parseInt(args[1]), Integer.parseInt(args[2]));
            out.println("Release: " + plan.version());
            out.println("Replicas: " + plan.replicas());
            out.println("Batch size: " + plan.batchSize());
            out.println("Batches: " + plan.batches());
            return 0;
        } catch (NumberFormatException e) {
            err.println("ERROR: replicas and batch size must be 32-bit integers");
            return 2;
        } catch (IllegalArgumentException e) {
            err.println("ERROR: " + e.getMessage());
            return 2;
        }
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }
}
