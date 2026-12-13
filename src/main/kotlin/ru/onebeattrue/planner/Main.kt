package ru.onebeattrue.planner

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlin.system.exitProcess
import org.koin.dsl.koinApplication
import ru.onebeattrue.planner.application.IReleasePlanner
import ru.onebeattrue.planner.di.PlannerModule
import ru.onebeattrue.planner.presentation.cli.IPlannerConsole
import ru.onebeattrue.planner.presentation.http.PlannerHttpModule

object Main {
    private const val DEFAULT_PORT = 8080
    private const val INPUT_ERROR_EXIT_CODE = 2

    @JvmStatic
    fun main(arguments: Array<String>) {
        val dependencies = koinApplication { modules(PlannerModule.dependencies) }
        if (arguments.isNotEmpty()) {
            val result = dependencies.koin.get<IPlannerConsole>().execute(arguments.toList())
            dependencies.close()
            result.onSuccess(::println).onFailure { failure ->
                System.err.println(
                    failure.message?.takeIf { it.startsWith("Usage:") }
                        ?: "ERROR: ${failure.message}"
                )
                exitProcess(INPUT_ERROR_EXIT_CODE)
            }
            return
        }
        val port =
            System.getenv("PORT")?.let { it.toIntOrNull() ?: error("PORT must be an integer") }
                ?: DEFAULT_PORT
        require(port in 1..65535) { "PORT must be between 1 and 65535" }
        val planner = dependencies.koin.get<IReleasePlanner>()
        runCatching {
                embeddedServer(
                        factory = CIO,
                        port = port,
                        host = "0.0.0.0",
                        module = {
                            PlannerHttpModule.configure(application = this, planner = planner)
                        },
                    )
                    .start(wait = true)
            }
            .also { dependencies.close() }
            .getOrThrow()
    }
}
