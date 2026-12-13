package ru.onebeattrue.planner.application

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import ru.onebeattrue.planner.domain.model.ReleaseSpec

class ReleasePlannerTest {
    private val planner: IReleasePlanner = ReleasePlanner()

    @Test
    fun `splits release into bounded batches including remainder`() {
        val plan =
            planner.plan(ReleaseSpec(version = "1.0.0", replicas = 10, batchSize = 3)).getOrThrow()
        assertEquals(listOf(3, 3, 3, 1), plan.batches)
    }

    @ParameterizedTest
    @CsvSource("1,1", "12,4", "17,5", "10000,1", "10000,10000", "9999,100")
    fun `preserves every replica and respects batch size`(replicas: Int, batchSize: Int) {
        val plan =
            planner
                .plan(ReleaseSpec(version = "0.0.0", replicas = replicas, batchSize = batchSize))
                .getOrThrow()
        assertEquals(replicas, plan.batches.sum())
        assertTrue(plan.batches.all { it in 1..batchSize })
        assertEquals((replicas + batchSize - 1) / batchSize, plan.batches.size)
    }

    @ParameterizedTest
    @ValueSource(
        strings = ["", "v1.0.0", "1.0", "01.0.0", "1.0.0-beta", "1.0.-1", " 1.0.0", "1.0.0\n"]
    )
    fun `rejects invalid versions through Result`(version: String) {
        val result = planner.plan(ReleaseSpec(version = version, replicas = 10, batchSize = 3))
        assertInstanceOf(IllegalArgumentException::class.java, result.exceptionOrNull())
    }

    @ParameterizedTest
    @ValueSource(ints = [-1, 0, 10001, Int.MAX_VALUE])
    fun `rejects replica counts outside the bounds`(replicas: Int) {
        assertTrue(
            planner
                .plan(ReleaseSpec(version = "1.0.0", replicas = replicas, batchSize = 1))
                .isFailure
        )
    }

    @ParameterizedTest
    @ValueSource(ints = [-1, 0, 11, Int.MAX_VALUE])
    fun `rejects batch sizes outside the bounds`(batchSize: Int) {
        assertTrue(
            planner
                .plan(ReleaseSpec(version = "1.0.0", replicas = 10, batchSize = batchSize))
                .isFailure
        )
    }
}
