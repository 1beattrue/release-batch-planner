package ru.onebeattrue.planner.presentation

import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import ru.onebeattrue.planner.application.IReleasePlanner
import ru.onebeattrue.planner.application.ReleasePlanner
import ru.onebeattrue.planner.domain.model.ReleaseSpec
import ru.onebeattrue.planner.domain.model.RolloutPlan
import ru.onebeattrue.planner.presentation.http.PlannerHttpModule

class PlannerHttpTest {
    @Test
    fun `returns a calculated rollout plan via JSON API`() = testApplication {
        application { PlannerHttpModule.configure(application = this, planner = ReleasePlanner()) }
        val response =
            client.post("/api/plans") {
                contentType(ContentType.Application.Json)
                setBody("""{"version":"1.0.0","replicas":10,"batchSize":3}""")
            }
        assertEquals(HttpStatusCode.OK, response.status)
        val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals(
            listOf(3, 3, 3, 1),
            body.getValue("batches").jsonArray.map { it.jsonPrimitive.int },
        )
        assertEquals("1.0.0", body.getValue("version").jsonPrimitive.content)
    }

    @ParameterizedTest
    @ValueSource(
        strings =
            [
                "{}",
                "null",
                "{",
                "[]",
                "{\"version\":\"1.0.0\",\"replicas\":\"ten\",\"batchSize\":3}",
                "{\"version\":\"1.0.0\",\"replicas\":2147483648,\"batchSize\":3}",
            ]
    )
    fun `rejects malformed or incomplete JSON`(payload: String) = testApplication {
        application { PlannerHttpModule.configure(application = this, planner = ReleasePlanner()) }
        val response =
            client.post("/api/plans") {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(Json.parseToJsonElement(response.bodyAsText()).jsonObject.containsKey("error"))
    }

    @Test
    fun `rejects invalid business input`() = testApplication {
        application { PlannerHttpModule.configure(application = this, planner = ReleasePlanner()) }
        val response =
            client.post("/api/plans") {
                contentType(ContentType.Application.Json)
                setBody("""{"version":"1.0.0","replicas":0,"batchSize":3}""")
            }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("replicas must be between"))
    }

    @Test
    fun `health endpoint confirms readiness`() = testApplication {
        application { PlannerHttpModule.configure(application = this, planner = ReleasePlanner()) }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(
            "ok",
            Json.parseToJsonElement(response.bodyAsText())
                .jsonObject
                .getValue("status")
                .jsonPrimitive
                .content,
        )
    }

    @Test
    fun `does not leak internal failures`() = testApplication {
        val planner =
            object : IReleasePlanner {
                override fun plan(release: ReleaseSpec): Result<RolloutPlan> =
                    Result.failure(IllegalStateException("private implementation details"))
            }
        application { PlannerHttpModule.configure(application = this, planner = planner) }
        val response =
            client.post("/api/plans") {
                contentType(ContentType.Application.Json)
                setBody("""{"version":"1.0.0","replicas":10,"batchSize":3}""")
            }
        assertEquals(HttpStatusCode.InternalServerError, response.status)
        assertFalse(response.bodyAsText().contains("private implementation details"))
    }
}
