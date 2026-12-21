/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.auth.oauth

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import moe.asahinahotaru.twilight.light.auth.model.AccountSlotId
import moe.asahinahotaru.twilight.light.auth.storage.SecureSecretStore
import moe.asahinahotaru.twilight.light.config.ServerProfile
import moe.asahinahotaru.twilight.light.core.crypto.EncodingUtils
import moe.asahinahotaru.twilight.light.core.crypto.Sha256
import moe.asahinahotaru.twilight.light.core.logging.TwilightLogBuffer
import moe.asahinahotaru.twilight.light.core.network.TwilightJson
import kotlin.random.Random
import kotlin.time.Clock

class OAuthException(
    val code: String,
    override val message: String,
    val reauthRequired: Boolean = false,
) : Exception(message)

@Serializable
data class OAuthTokenBundle(
    val accessToken: String,
    val refreshToken: String? = null,
    val idToken: String? = null,
    val expiresAtMs: Long,
    val issuer: String,
    val clientId: String,
)

@Serializable
data class SekaiPassUserInfo(
    val sub: String,
    @SerialName("display_name") val displayName: String? = null,
    val name: String? = null,
    @SerialName("preferred_username") val preferredUsername: String? = null,
    val username: String? = null,
    val email: String? = null,
    val picture: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val bio: String? = null,
) {
    val resolvedDisplayName: String
        get() = listOf(displayName, name, preferredUsername, username, email, sub)
            .firstNotNullOfOrNull { it?.trim()?.takeIf(String::isNotEmpty) }
            ?: sub

    val resolvedAvatarUrl: String?
        get() = listOf(avatarUrl, picture)
            .firstNotNullOfOrNull { it?.trim()?.takeIf(String::isNotEmpty) }
}

data class SekaiPassSignInResult(
    val slotId: AccountSlotId,
    val userInfo: SekaiPassUserInfo,
    val tokenBundle: OAuthTokenBundle,
)

data class PkcePair(
    val codeVerifier: String,
    val codeChallenge: String,
)

@Serializable
private data class TokenEndpointResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("id_token") val idToken: String? = null,
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
)

/**
 * Clean-room OAuth 2.1 + OIDC PKCE (S256) client for SEKAI Pass.
 * Enforces form-urlencoded /oauth/token without client_secret, zero-retry code exchange,
 * RFC 9207 issuer checks, id_token claim checks, and single-flight refresh rotation.
 */
class SekaiPassOAuthService(
    private val secretStore: SecureSecretStore,
    private val platformLauncher: OAuthPlatformLauncher,
    private val nowProvider: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val random: Random = Random.Default,
) {
    private val mutexGuard = Mutex()
    private val refreshMutexes = mutableMapOf<String, Mutex>()

    fun generatePkcePair(): PkcePair {
        val verifierBytes = random.nextBytes(32)
        val verifier = EncodingUtils.encodeBase64UrlNoPadding(verifierBytes)
        val challenge = EncodingUtils.encodeBase64UrlNoPadding(
            Sha256.digest(verifier.encodeToByteArray()),
        )
        return PkcePair(codeVerifier = verifier, codeChallenge = challenge)
    }

    fun generateRandomToken(byteCount: Int = 16): String =
        EncodingUtils.encodeBase64UrlNoPadding(random.nextBytes(byteCount))

    fun buildAuthorizeUrl(
        issuer: String,
        clientId: String,
        redirectUri: String,
        state: String,
        nonce: String,
        codeChallenge: String,
        scope: String = DEFAULT_SCOPE,
    ): String {
        val base = issuer.trimEnd('/')
        val params = listOf(
            "client_id" to clientId,
            "redirect_uri" to redirectUri,
            "response_type" to "code",
            "scope" to scope,
            "state" to state,
            "nonce" to nonce,
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
        ).joinToString("&") { (k, v) ->
            "${EncodingUtils.urlEncodePathSegment(k)}=${EncodingUtils.urlEncodePathSegment(v)}"
        }
        return "$base/oauth/authorize?$params"
    }

    fun validateCallbackUri(
        callbackUri: String,
        expectedState: String,
        expectedIssuer: String,
    ): String {
        val params = EncodingUtils.parseQueryParams(callbackUri)
        val error = params["error"]
        if (!error.isNullOrBlank()) {
            val desc = params["error_description"]?.takeIf { it.isNotBlank() } ?: error
            throw OAuthException(error, desc)
        }
        val state = params["state"]
        if (state.isNullOrBlank() || state != expectedState) {
            throw OAuthException("invalid_state", "OAuth state mismatch")
        }
        val iss = params["iss"]
        if (!iss.isNullOrBlank() && iss.trimEnd('/') != expectedIssuer.trimEnd('/')) {
            throw OAuthException("invalid_issuer", "OAuth issuer mismatch: $iss")
        }
        return params["code"]?.takeIf { it.isNotBlank() }
            ?: throw OAuthException("missing_code", "Authorization code missing in callback")
    }

    fun validateIdTokenClaims(
        idToken: String,
        expectedIssuer: String,
        expectedClientId: String,
        expectedNonce: String?,
        nowEpochSeconds: Long = nowProvider() / 1000L,
    ) {
        val parts = idToken.split('.')
        if (parts.size != 3) {
            throw OAuthException("invalid_id_token", "Malformed JWT id_token")
        }
        val payloadText = EncodingUtils.decodeBase64ToString(parts[1])
            ?: throw OAuthException("invalid_id_token", "Unreadable id_token payload")
        val claims = runCatching { TwilightJson.parseToJsonElement(payloadText).jsonObject }.getOrNull()
            ?: throw OAuthException("invalid_id_token", "Invalid JSON in id_token payload")

        val iss = claims["iss"]?.jsonPrimitive?.contentOrNull?.trimEnd('/')
        if (iss != null && iss != expectedIssuer.trimEnd('/')) {
            throw OAuthException("invalid_id_token", "id_token issuer mismatch")
        }

        val audElement = claims["aud"]
        val audienceMatches = when (audElement) {
            is JsonPrimitive -> audElement.contentOrNull == expectedClientId
            is JsonArray -> audElement.any { it.jsonPrimitive.contentOrNull == expectedClientId }
            else -> true
        }
        if (!audienceMatches) {
            throw OAuthException("invalid_id_token", "id_token audience mismatch")
        }

        if (!expectedNonce.isNullOrBlank()) {
            val tokenNonce = claims["nonce"]?.jsonPrimitive?.contentOrNull
            if (tokenNonce != null && tokenNonce != expectedNonce) {
                throw OAuthException("invalid_id_token", "id_token nonce mismatch")
            }
        }

        val exp = claims["exp"]?.jsonPrimitive?.longOrNull
        if (exp != null && nowEpochSeconds > exp + CLOCK_SKEW_SECONDS) {
            throw OAuthException("invalid_id_token", "id_token is expired")
        }
    }

    suspend fun signIn(
        serverProfile: ServerProfile,
        httpClient: HttpClient,
    ): SekaiPassSignInResult {
        val issuer = serverProfile.authIssuer?.trim()?.trimEnd('/')?.ifEmpty { null }
            ?: throw OAuthException("missing_issuer", "Server does not configure a SEKAI Pass issuer")
        val clientId = serverProfile.oauthClientId?.trim()?.ifEmpty { null }
            ?: throw OAuthException("missing_client_id", "Server does not configure an OAuth client ID")

        val pkce = generatePkcePair()
        val state = generateRandomToken(16)
        val nonce = generateRandomToken(16)
        var usedRedirectUri = ""

        TwilightLogBuffer.info("OAuth", "Starting SEKAI Pass sign-in for server '${serverProfile.name}'")
        val browserResult = platformLauncher.authenticate { redirectUri ->
            usedRedirectUri = redirectUri
            buildAuthorizeUrl(
                issuer = issuer,
                clientId = clientId,
                redirectUri = redirectUri,
                state = state,
                nonce = nonce,
                codeChallenge = pkce.codeChallenge,
            )
        }

        val callbackUri = when (browserResult) {
            is OAuthBrowserResult.CallbackUri -> browserResult.uri
            OAuthBrowserResult.Cancelled -> {
                TwilightLogBuffer.info("OAuth", "SEKAI Pass sign-in cancelled by user")
                throw OAuthException("cancelled", "Sign-in was cancelled")
            }
            is OAuthBrowserResult.Failed -> {
                TwilightLogBuffer.error("OAuth", "OAuth browser launch failed: ${browserResult.reason}")
                throw OAuthException("browser_failed", browserResult.reason)
            }
        }

        val code = validateCallbackUri(callbackUri, expectedState = state, expectedIssuer = issuer)
        val bundle = exchangeAuthorizationCode(
            issuer = issuer,
            clientId = clientId,
            code = code,
            redirectUri = usedRedirectUri,
            codeVerifier = pkce.codeVerifier,
            expectedNonce = nonce,
            httpClient = httpClient,
        )
        val userInfo = fetchUserInfo(issuer, bundle.accessToken, httpClient)
        val slotId = AccountSlotId.sekaiPass(serverProfile.id, userInfo.sub)
        persistBundle(slotId, bundle)
        TwilightLogBuffer.info("OAuth", "SEKAI Pass sign-in succeeded for ${slotId.accountKey}")
        return SekaiPassSignInResult(slotId = slotId, userInfo = userInfo, tokenBundle = bundle)
    }

    /**
     * Exchanges an authorization code for tokens. Strictly zero retries (single-use auth code).
     */
    suspend fun exchangeAuthorizationCode(
        issuer: String,
        clientId: String,
        code: String,
        redirectUri: String,
        codeVerifier: String,
        expectedNonce: String?,
        httpClient: HttpClient,
    ): OAuthTokenBundle {
        val cleanIssuer = issuer.trimEnd('/')
        val response = httpClient.submitForm(
            url = "$cleanIssuer/oauth/token",
            formParameters = Parameters.build {
                append("grant_type", "authorization_code")
                append("code", code)
                append("redirect_uri", redirectUri)
                append("client_id", clientId)
                append("code_verifier", codeVerifier)
            },
        )
        val parsed = parseTokenResponse(response.status.value, response.bodyAsText())
        parsed.idToken?.let { idToken ->
            validateIdTokenClaims(
                idToken = idToken,
                expectedIssuer = cleanIssuer,
                expectedClientId = clientId,
                expectedNonce = expectedNonce,
            )
        }
        val expiresInSec = parsed.expiresIn ?: DEFAULT_EXPIRES_IN_SECONDS
        return OAuthTokenBundle(
            accessToken = parsed.accessToken!!,
            refreshToken = parsed.refreshToken,
            idToken = parsed.idToken,
            expiresAtMs = nowProvider() + expiresInSec * 1000L,
            issuer = cleanIssuer,
            clientId = clientId,
        )
    }

    suspend fun fetchUserInfo(
        issuer: String,
        accessToken: String,
        httpClient: HttpClient,
    ): SekaiPassUserInfo {
        val response = httpClient.get("${issuer.trimEnd('/')}/oauth/userinfo") {
            header(HttpHeaders.Authorization, "Bearer $accessToken")
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw OAuthException(
                code = "userinfo_failed",
                message = "Failed to fetch SEKAI Pass profile (${response.status.value})",
                reauthRequired = response.status.value == 401 || response.status.value == 403,
            )
        }
        return TwilightJson.decodeFromString(SekaiPassUserInfo.serializer(), text)
    }

    /**
     * Returns a valid access token for [slotId], performing single-flight refresh token rotation
     * when expired or when [forceRefresh] is requested.
     */
    suspend fun getValidAccessToken(
        serverProfile: ServerProfile,
        slotId: AccountSlotId,
        httpClient: HttpClient,
        forceRefresh: Boolean = false,
    ): String {
        val slotMutex = mutexFor(slotId)
        return slotMutex.withLock {
            val current = loadBundle(slotId)
                ?: throw OAuthException("not_signed_in", "No stored SEKAI Pass session", reauthRequired = true)
            val now = nowProvider()
            if (!forceRefresh && now + REFRESH_MARGIN_MS < current.expiresAtMs) {
                return@withLock current.accessToken
            }

            val refreshToken = current.refreshToken?.takeIf { it.isNotBlank() }
                ?: run {
                    secretStore.remove(secretKey(slotId))
                    throw OAuthException("refresh_unavailable", "Session expired; please sign in again", reauthRequired = true)
                }

            val issuer = (serverProfile.authIssuer?.trim()?.trimEnd('/')?.ifEmpty { null } ?: current.issuer).trimEnd('/')
            val clientId = serverProfile.oauthClientId?.trim()?.ifEmpty { null } ?: current.clientId

            TwilightLogBuffer.debug("OAuth", "Refreshing access token for ${slotId.accountKey} (force=$forceRefresh)")
            val response = httpClient.submitForm(
                url = "$issuer/oauth/token",
                formParameters = Parameters.build {
                    append("grant_type", "refresh_token")
                    append("refresh_token", refreshToken)
                    append("client_id", clientId)
                },
            )
            val statusCode = response.status.value
            val bodyText = response.bodyAsText()
            if (statusCode == 400 || statusCode == 401) {
                secretStore.remove(secretKey(slotId))
                val parsedErr = runCatching {
                    TwilightJson.decodeFromString(TokenEndpointResponse.serializer(), bodyText)
                }.getOrNull()
                TwilightLogBuffer.warn("OAuth", "Token refresh rejected (HTTP $statusCode, code=${parsedErr?.error}) for ${slotId.accountKey}")
                throw OAuthException(
                    code = parsedErr?.error ?: "invalid_grant",
                    message = parsedErr?.errorDescription ?: "SEKAI Pass session expired; please sign in again",
                    reauthRequired = true,
                )
            }
            val parsed = parseTokenResponse(statusCode, bodyText)
            val expiresInSec = parsed.expiresIn ?: DEFAULT_EXPIRES_IN_SECONDS
            val rotated = OAuthTokenBundle(
                accessToken = parsed.accessToken!!,
                refreshToken = parsed.refreshToken?.takeIf { it.isNotBlank() } ?: refreshToken,
                idToken = parsed.idToken ?: current.idToken,
                expiresAtMs = nowProvider() + expiresInSec * 1000L,
                issuer = issuer,
                clientId = clientId,
            )
            persistBundle(slotId, rotated)
            TwilightLogBuffer.debug("OAuth", "Access token rotated for ${slotId.accountKey} (expiresIn=${expiresInSec}s)")
            rotated.accessToken
        }
    }

    suspend fun hasStoredSession(slotId: AccountSlotId): Boolean = loadBundle(slotId) != null

    suspend fun revokeAndSignOut(
        serverProfile: ServerProfile,
        slotId: AccountSlotId,
        httpClient: HttpClient,
    ) {
        val bundle = loadBundle(slotId)
        secretStore.remove(secretKey(slotId))
        if (bundle == null) return

        val issuer = (serverProfile.authIssuer?.trim()?.trimEnd('/')?.ifEmpty { null } ?: bundle.issuer).trimEnd('/')
        val clientId = serverProfile.oauthClientId?.trim()?.ifEmpty { null } ?: bundle.clientId

        bundle.refreshToken?.takeIf { it.isNotBlank() }?.let { token ->
            try {
                httpClient.submitForm(
                    url = "$issuer/oauth/revoke",
                    formParameters = Parameters.build {
                        append("token", token)
                        append("token_type_hint", "refresh_token")
                        append("client_id", clientId)
                    },
                )
            } catch (_: Exception) {
                // Best-effort RFC 7009 revoke on sign-out
            }
        }
        try {
            httpClient.submitForm(
                url = "$issuer/oauth/revoke",
                formParameters = Parameters.build {
                    append("token", bundle.accessToken)
                    append("token_type_hint", "access_token")
                    append("client_id", clientId)
                },
            )
        } catch (_: Exception) {
            // Best-effort RFC 7009 revoke on sign-out
        }
    }

    private fun parseTokenResponse(statusCode: Int, rawBody: String): TokenEndpointResponse {
        val parsed = runCatching {
            TwilightJson.decodeFromString(TokenEndpointResponse.serializer(), rawBody)
        }.getOrNull()
        if (statusCode !in 200..299 || parsed == null || parsed.accessToken.isNullOrBlank()) {
            val code = parsed?.error ?: "token_error_$statusCode"
            val desc = parsed?.errorDescription ?: parsed?.error ?: "Token endpoint failed ($statusCode)"
            throw OAuthException(
                code = code,
                message = desc,
                reauthRequired = code == "invalid_grant" || statusCode == 401,
            )
        }
        return parsed
    }

    private suspend fun mutexFor(slotId: AccountSlotId): Mutex = mutexGuard.withLock {
        refreshMutexes.getOrPut(secretKey(slotId)) { Mutex() }
    }

    private suspend fun loadBundle(slotId: AccountSlotId): OAuthTokenBundle? {
        val raw = secretStore.get(secretKey(slotId)) ?: return null
        return runCatching { TwilightJson.decodeFromString(OAuthTokenBundle.serializer(), raw) }.getOrNull()
    }

    private suspend fun persistBundle(slotId: AccountSlotId, bundle: OAuthTokenBundle) {
        secretStore.put(
            key = secretKey(slotId),
            value = TwilightJson.encodeToString(OAuthTokenBundle.serializer(), bundle),
        )
    }

    private fun secretKey(slotId: AccountSlotId): String =
        "${slotId.secretNamespace}.oauth_tokens"

    companion object {
        const val DEFAULT_SCOPE = "openid profile email"
        private const val DEFAULT_EXPIRES_IN_SECONDS = 3600L
        private const val REFRESH_MARGIN_MS = 60_000L
        private const val CLOCK_SKEW_SECONDS = 60L
    }
}
