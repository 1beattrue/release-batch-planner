package ru.onebeattrue.planner.presentation.http

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import ru.onebeattrue.planner.application.IReleasePlanner
import ru.onebeattrue.planner.presentation.model.ErrorResponse
import ru.onebeattrue.planner.presentation.model.HealthResponse
import ru.onebeattrue.planner.presentation.model.PlanRequest
import ru.onebeattrue.planner.presentation.model.PlanResponse

object PlannerHttpModule {
    fun configure(application: Application, planner: IReleasePlanner) =
        with(application) {
            install(ContentNegotiation) { json() }
            install(StatusPages) {
                exception<BadRequestException> { call, _ ->
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid request body"))
                }
                exception<Throwable> { call, failure ->
                    application.log.error("Unhandled request failure", failure)
                    call.respond(
                        HttpStatusCode.InternalServerError,
                        ErrorResponse("Internal server error"),
                    )
                }
                status(HttpStatusCode.NotFound) { call, status ->
                    call.respond(status, ErrorResponse("Route not found"))
                }
            }
            routing {
                get("/health") { call.respond(HealthResponse()) }
                post("/api/plans") {
                    val request = call.receive<PlanRequest>()
                    planner
                        .plan(request.toDomain())
                        .fold(
                            onSuccess = { plan ->
                                call.respond(
                                    PlanResponse(
                                        version = plan.release.version,
                                        replicas = plan.release.replicas,
                                        batchSize = plan.release.batchSize,
                                        batches = plan.batches,
                                    )
                                )
                            },
                            onFailure = { failure ->
                                if (failure !is IllegalArgumentException) throw failure
                                call.respond(
                                    HttpStatusCode.BadRequest,
                                    ErrorResponse(failure.message ?: "Invalid release parameters"),
                                )
                            },
                        )
                }
            }
        }
}
