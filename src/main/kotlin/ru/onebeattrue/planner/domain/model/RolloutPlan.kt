package ru.onebeattrue.planner.domain.model

data class RolloutPlan(val release: ReleaseSpec, val batches: List<Int>)
