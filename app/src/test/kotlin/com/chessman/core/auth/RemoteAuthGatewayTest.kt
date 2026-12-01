package com.chessman.core.auth

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

class RemoteAuthGatewayTest {

    private lateinit var server: HttpServer
    private lateinit var gateway: RemoteAuthGateway

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.start()
        gateway = RemoteAuthGateway(baseUrl = "http://127.0.0.1:${server.address.port}")
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `register returns authenticated session on 201`() = runTest {
        server.createContext("/api/auth/register") { exchange ->
            val payload = """
                {
                  "token": "jwt-123",
                  "user": {
                    "id": "u-1",
                    "username": "gm_uz",
                    "email": "gm@chessman.app",
                    "rating": 1200,
                    "createdAt": "2026-12-01T00:00:00.000Z"
                  }
                }
            """.trimIndent().toByteArray()
            exchange.sendResponseHeaders(201, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }

        val result = gateway.register("gm_uz", "gm@chessman.app", "Chess2026")
        assertTrue(result is AuthSubmissionResult.Success)
        val session = (result as AuthSubmissionResult.Success).session
        assertEquals("jwt-123", session.token)
        assertEquals("gm_uz", session.user.username)
        assertEquals("gm@chessman.app", session.user.email)
    }

    @Test
    fun `login maps 401 INVALID_CREDENTIALS and 409 USERNAME_TAKEN cleanly`() = runTest {
        server.createContext("/api/auth/login") { exchange ->
            val payload = """{"error":"INVALID_CREDENTIALS","message":"Bad creds"}""".toByteArray()
            exchange.sendResponseHeaders(401, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.createContext("/api/auth/register") { exchange ->
            val payload = """{"error":"USERNAME_TAKEN","message":"Taken"}""".toByteArray()
            exchange.sendResponseHeaders(409, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }

        val loginResult = gateway.login("gm_uz", "WrongPass1")
        assertEquals(
            AuthSubmissionResult.Failure(AuthSubmissionError.InvalidCredentials),
            loginResult,
        )

        val regResult = gateway.register("gm_uz", "gm@chessman.app", "Chess2026")
        assertEquals(
            AuthSubmissionResult.Failure(AuthSubmissionError.UsernameTaken),
            regResult,
        )
    }

    @Test
    fun `getCurrentUser returns user on 200 and Unauthorized on 401`() = runTest {
        server.createContext("/api/auth/me") { exchange ->
            val authHeader = exchange.requestHeaders.getFirst("Authorization")
            if (authHeader == "Bearer valid-jwt") {
                val payload = """
                    {
                      "user": {
                        "id": "u-42",
                        "username": "neon_gm",
                        "email": "neon@chessman.app",
                        "rating": 1350,
                        "createdAt": "2026-12-01T00:00:00.000Z"
                      }
                    }
                """.trimIndent().toByteArray()
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            } else {
                val payload = """{"error":"UNAUTHORIZED","message":"Revoked"}""".toByteArray()
                exchange.sendResponseHeaders(401, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
        }

        val okResult = gateway.getCurrentUser("valid-jwt")
        assertTrue(okResult is AuthSubmissionResult.Success)
        val session = (okResult as AuthSubmissionResult.Success).session
        assertEquals("valid-jwt", session.token)
        assertEquals("neon_gm", session.user.username)
        assertEquals(1350, session.user.rating)

        val unauthResult = gateway.getCurrentUser("expired-jwt")
        assertEquals(
            AuthSubmissionResult.Failure(AuthSubmissionError.Unauthorized),
            unauthResult,
        )
    }

    @Test
    fun `unreachable backend maps to BackendUnavailable`() = runTest {
        server.stop(0)
        val offlineGateway = RemoteAuthGateway(baseUrl = "http://127.0.0.1:1")
        val result = offlineGateway.login("gm_uz", "Chess2026")
        assertEquals(
            AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable),
            result,
        )
    }
}
