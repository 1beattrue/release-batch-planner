package ru.onebeattrue.planner.presentation

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.koin.dsl.koinApplication
import ru.onebeattrue.planner.di.PlannerModule
import ru.onebeattrue.planner.presentation.cli.IPlannerConsole

class PlannerConsoleTest {
    @Test
    fun `DI assembles the CLI and the application service`() {
        val dependencies = koinApplication { modules(PlannerModule.dependencies) }
        val result =
            runCatching {
                    dependencies.koin
                        .get<IPlannerConsole>()
                        .execute(listOf("1.0.0", "10", "3"))
                        .getOrThrow()
                }
                .also { dependencies.close() }
                .getOrThrow()
        assertEquals("Release: 1.0.0\nReplicas: 10\nBatch size: 3\nBatches: [3, 3, 3, 1]", result)
    }

    @ParameterizedTest
    @ValueSource(strings = ["ten", "2147483648", "0", "-1"])
    fun `CLI returns a failure for invalid input`(replicas: String) {
        val dependencies = koinApplication { modules(PlannerModule.dependencies) }
        val result =
            runCatching {
                    dependencies.koin.get<IPlannerConsole>().execute(listOf("1.0.0", replicas, "3"))
                }
                .also { dependencies.close() }
                .getOrThrow()
        assertTrue(result.isFailure)
    }
}
