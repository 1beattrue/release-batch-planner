package ru.onebeattrue.planner.di

import org.koin.dsl.module
import ru.onebeattrue.planner.application.IReleasePlanner
import ru.onebeattrue.planner.application.ReleasePlanner
import ru.onebeattrue.planner.presentation.cli.IPlannerConsole
import ru.onebeattrue.planner.presentation.cli.PlannerConsole

object PlannerModule {
    val dependencies = module {
        single<IReleasePlanner> { ReleasePlanner() }
        factory<IPlannerConsole> { PlannerConsole(planner = get()) }
    }
}
