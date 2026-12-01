package com.chessman.core.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * HTTP [AuthGateway] communicating with the Chessman Neon PostgreSQL backend service.
 */
@Singleton
class RemoteAuthGateway @Inject constructor(
    @Named("AuthBaseUrl") private val baseUrl: String,
) : AuthGateway {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun login(identifier: String, password: String): AuthSubmissionResult =
        executeAuthRequest(
            path = "/api/auth/login",
            method = "POST",
            body = json.encodeToString(LoginRequestDto(identifier = identifier, password = password)),
        ) { responseText ->
            val dto = json.decodeFromString<AuthResponseDto>(responseText)
            AuthenticatedSession(
                token = dto.token,
                user = dto.user.toDomain(),
            )
        }

    override suspend fun register(
        username: String,
        email: String,
        password: String,
    ): AuthSubmissionResult = executeAuthRequest(
        path = "/api/auth/register",
        method = "POST",
        body = json.encodeToString(
            RegisterRequestDto(
                username = username,
                email = email,
                password = password,
            ),
        ),
    ) { responseText ->
        val dto = json.decodeFromString<AuthResponseDto>(responseText)
        AuthenticatedSession(
            token = dto.token,
            user = dto.user.toDomain(),
        )
    }

    override suspend fun getCurrentUser(token: String): AuthSubmissionResult {
        if (token.isBlank()) {
            return AuthSubmissionResult.Failure(AuthSubmissionError.Unauthorized)
        }
        return executeAuthRequest(
            path = "/api/auth/me",
            method = "GET",
            bearerToken = token,
        ) { responseText ->
            val dto = json.decodeFromString<MeResponseDto>(responseText)
            AuthenticatedSession(
                token = token,
                user = dto.user.toDomain(),
            )
        }
    }

    override suspend fun logout(token: String) {
        if (token.isBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("${baseUrl.trimEnd('/')}/api/auth/logout")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = TIMEOUT_MILLIS
                    readTimeout = TIMEOUT_MILLIS
                    setRequestProperty("Authorization", "Bearer $token")
                }
                try {
                    conn.responseCode
                } finally {
                    conn.disconnect()
                }
            }
        }
    }

    private suspend fun executeAuthRequest(
        path: String,
        method: String,
        body: String? = null,
        bearerToken: String? = null,
        parseSuccess: (String) -> AuthenticatedSession,
    ): AuthSubmissionResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("${baseUrl.trimEnd('/')}$path")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = TIMEOUT_MILLIS
                readTimeout = TIMEOUT_MILLIS
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }

            if (body != null) {
                connection.outputStream.use { output ->
                    output.write(body.toByteArray(Charsets.UTF_8))
                }
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (statusCode in 200..299) {
                return@withContext AuthSubmissionResult.Success(parseSuccess(responseText))
            }

            val errorDto = runCatching {
                json.decodeFromString<AuthErrorResponseDto>(responseText)
            }.getOrNull()

            val mappedError = when {
                errorDto?.error == "INVALID_CREDENTIALS" -> AuthSubmissionError.InvalidCredentials
                errorDto?.error == "UNAUTHORIZED" || statusCode == 401 -> AuthSubmissionError.Unauthorized
                errorDto?.error == "RATE_LIMITED" || statusCode == 429 -> AuthSubmissionError.RateLimited
                errorDto?.error == "USERNAME_TAKEN" -> AuthSubmissionError.UsernameTaken
                errorDto?.error == "EMAIL_TAKEN" -> AuthSubmissionError.EmailTaken
                errorDto?.error == "INVALID_USERNAME" -> AuthSubmissionError.InvalidUsername
                errorDto?.error == "INVALID_EMAIL" -> AuthSubmissionError.InvalidEmail
                errorDto?.error == "INVALID_PASSWORD" -> AuthSubmissionError.InvalidPassword
                errorDto?.error == "INVALID_IDENTIFIER" -> AuthSubmissionError.InvalidIdentifier
                else -> AuthSubmissionError.ServerError
            }
            AuthSubmissionResult.Failure(mappedError)
        } catch (_: IOException) {
            AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)
        } catch (_: Exception) {
            AuthSubmissionResult.Failure(AuthSubmissionError.ServerError)
        } finally {
            connection?.disconnect()
        }
    }

    private fun AuthUserDto.toDomain(): AuthenticatedUser = AuthenticatedUser(
        id = id,
        username = username,
        email = email,
        rating = rating,
        createdAt = createdAt,
    )

    private companion object {
        const val TIMEOUT_MILLIS = 8_000
    }
}

@Serializable
private data class LoginRequestDto(
    val identifier: String,
    val password: String,
)

@Serializable
private data class RegisterRequestDto(
    val username: String,
    val email: String,
    val password: String,
)

@Serializable
private data class AuthResponseDto(
    val token: String,
    val user: AuthUserDto,
)

@Serializable
private data class MeResponseDto(
    val user: AuthUserDto,
)

@Serializable
private data class AuthUserDto(
    val id: String,
    val username: String,
    val email: String,
    val rating: Int = 1200,
    val createdAt: String = "",
)

@Serializable
private data class AuthErrorResponseDto(
    val error: String = "",
    val message: String = "",
)
