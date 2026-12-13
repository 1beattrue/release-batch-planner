package ru.onebeattrue.planner.presentation.cli

import ru.onebeattrue.planner.application.IReleasePlanner
import ru.onebeattrue.planner.domain.model.ReleaseSpec

class PlannerConsole(private val planner: IReleasePlanner) : IPlannerConsole {
    private companion object {
        const val ARGUMENT_COUNT = 3
        const val USAGE = "Usage: release-batch-planner <version> <replicas> <batch-size>"
    }

    override fun execute(arguments: List<String>): Result<String> = runCatching {
        require(arguments.size == ARGUMENT_COUNT) { USAGE }
        val plan =
            planner
                .plan(
                    ReleaseSpec(
                        version = arguments[0],
                        replicas =
                            arguments[1].toIntOrNull() ?: error("replicas must be an integer"),
                        batchSize =
                            arguments[2].toIntOrNull() ?: error("batch size must be an integer"),
                    )
                )
                .getOrThrow()
        listOf(
                "Release: ${plan.release.version}",
                "Replicas: ${plan.release.replicas}",
                "Batch size: ${plan.release.batchSize}",
                "Batches: ${plan.batches}",
            )
            .joinToString(separator = "\n")
    }
}
