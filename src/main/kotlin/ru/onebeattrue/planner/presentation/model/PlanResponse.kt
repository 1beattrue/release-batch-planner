package ru.onebeattrue.planner.presentation.model

import kotlinx.serialization.Serializable

@Serializable
data class PlanResponse(
    val version: String,
    val replicas: Int,
    val batchSize: Int,
    val batches: List<Int>,
)
