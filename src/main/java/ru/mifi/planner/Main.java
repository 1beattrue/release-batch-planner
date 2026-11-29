package ru.mifi.planner;

import java.io.PrintStream;

public final class Main {
    private Main() {
    }

    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length != 3) {
            err.println("Usage: release-batch-planner <version> <replicas> <batch-size>");
            return 2;
        }
        try {
            RolloutPlan plan = ReleasePlanner.plan(args[0], Integer.parseInt(args[1]), Integer.parseInt(args[2]));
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
