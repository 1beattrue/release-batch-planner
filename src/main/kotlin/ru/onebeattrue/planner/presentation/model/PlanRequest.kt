package ru.onebeattrue.planner.presentation.model

import kotlinx.serialization.Serializable
import ru.onebeattrue.planner.domain.model.ReleaseSpec

@Serializable
data class PlanRequest(val version: String, val replicas: Int, val batchSize: Int) {
    fun toDomain(): ReleaseSpec =
        ReleaseSpec(version = version, replicas = replicas, batchSize = batchSize)
}
