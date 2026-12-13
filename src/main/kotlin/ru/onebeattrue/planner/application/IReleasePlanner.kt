package ru.onebeattrue.planner.application

import ru.onebeattrue.planner.domain.model.ReleaseSpec
import ru.onebeattrue.planner.domain.model.RolloutPlan

interface IReleasePlanner {
    fun plan(release: ReleaseSpec): Result<RolloutPlan>
}
