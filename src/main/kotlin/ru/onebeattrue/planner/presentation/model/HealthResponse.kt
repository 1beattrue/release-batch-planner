package ru.onebeattrue.planner.presentation.model

import kotlinx.serialization.Serializable

@Serializable data class HealthResponse(val status: String = "ok")
