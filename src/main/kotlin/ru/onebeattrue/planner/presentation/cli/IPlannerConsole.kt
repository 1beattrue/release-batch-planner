package ru.onebeattrue.planner.presentation.cli

interface IPlannerConsole {
    fun execute(arguments: List<String>): Result<String>
}
