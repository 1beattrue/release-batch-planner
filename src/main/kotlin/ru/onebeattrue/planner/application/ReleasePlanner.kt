package ru.onebeattrue.planner.application

import ru.onebeattrue.planner.domain.model.ReleaseSpec
import ru.onebeattrue.planner.domain.model.RolloutPlan

class ReleasePlanner : IReleasePlanner {
    private companion object {
        const val MAX_REPLICAS = 10_000
        val VERSION_PATTERN = Regex("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)")
    }

    override fun plan(release: ReleaseSpec): Result<RolloutPlan> = runCatching {
        require(release.version.matches(VERSION_PATTERN)) {
            "version must be MAJOR.MINOR.PATCH without leading zeros"
        }
        require(release.replicas in 1..MAX_REPLICAS) {
            "replicas must be between 1 and $MAX_REPLICAS"
        }
        require(release.batchSize in 1..release.replicas) {
            "batch size must be between 1 and replicas"
        }
        RolloutPlan(
            release = release,
            batches =
                generateSequence(seed = release.replicas) { remaining ->
                        (remaining - release.batchSize).takeIf { it > 0 }
                    }
                    .map { remaining -> minOf(remaining, release.batchSize) }
                    .toList(),
        )
    }
}
