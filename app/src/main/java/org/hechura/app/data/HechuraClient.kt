package org.hechura.app.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerializationException
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.hechura.app.crash.CrashReporter
import org.hechura.app.crash.NoOpCrashReporter
import org.hechura.app.domain.AnalyticsBatch
import org.hechura.app.domain.AnalyticsEvent
import org.hechura.app.domain.InviteCode
import org.hechura.app.domain.InviteOutcome
import org.hechura.app.json.HechuraJson
import org.hechura.app.model.ChatRequest
import org.hechura.app.model.ChatResponse
import org.hechura.app.model.CreatePollRequest
import org.hechura.app.model.LookPoll
import org.hechura.app.model.LooksResponse
import org.hechura.app.model.TtsRequest
import org.hechura.app.model.UploadResponse
import retrofit2.Response
import retrofit2.Retrofit
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import okhttp3.MediaType.Companion.toMediaType

sealed class HechuraException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Server(val status: Int, val body: String) : HechuraException("HTTP $status")
    class Network(cause: Throwable) : HechuraException("network", cause)
    class Decoding(cause: Throwable) : HechuraException("decode", cause)
    class Encoding : HechuraException("encode")
}

/**
 * Every request except the invite check itself carries `X-Invite-Code`.
 * A 401 anywhere else means the stored code stopped working.
 */
class HechuraClient(
    baseUrl: String,
    private val inviteCode: () -> String?,
    private val onUnauthorized: () -> Unit,
    private val crashReporter: CrashReporter = NoOpCrashReporter,
) {
    private val api: HechuraApi

    init {
        val root = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader(InviteCode.HEADER)
        }
        val http = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .addInterceptor(InviteHeaderInterceptor(inviteCode, onUnauthorized))
            .addInterceptor(logging)
            .build()
        api = Retrofit.Builder()
            .baseUrl(root)
            .client(http)
            .addConverterFactory(HechuraJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(HechuraApi::class.java)
    }

    suspend fun verifyInvite(raw: String): InviteOutcome {
        return try {
            val response = api.verifyTester(InviteCode.formatted(raw))
            when (response.code()) {
                200 -> InviteOutcome.VALID
                401 -> InviteOutcome.INVALID
                else -> InviteOutcome.UNREACHABLE
            }
        } catch (_: IOException) {
            InviteOutcome.UNREACHABLE
        } catch (error: Exception) {
            crashReporter.capture(error)
            InviteOutcome.UNREACHABLE
        }
    }

    suspend fun uploadImage(sessionId: String, jpeg: ByteArray): UploadResponse =
        call { api.uploadImage(sessionId, imagePart(jpeg)).unwrap() }

    suspend fun chat(sessionId: String, request: ChatRequest): ChatResponse =
        call { api.chat(sessionId, request).unwrap() }

    suspend fun looks(sessionId: String): LooksResponse =
        call { api.looks(sessionId).unwrap() }

    suspend fun createPoll(sessionId: String, lookIds: List<String>): LookPoll =
        call { api.createPoll(sessionId, CreatePollRequest(lookIds)).unwrap() }

    suspend fun polls(sessionId: String): List<LookPoll> =
        call { api.polls(sessionId).unwrap().polls }

    /**
     * Returns the HTTP status. A transport failure is `-1` so the queue can
     * retry. A 401 still clears the invite through the shared interceptor.
     */
    suspend fun postEvents(events: List<AnalyticsEvent>): Int = try {
        api.events(AnalyticsBatch(events)).code()
    } catch (error: IOException) {
        -1
    } catch (error: Exception) {
        crashReporter.capture(error)
        -1
    }

    /**
     * `POST /tts` returns MPEG. A non-200 or a network failure is a null body
     * so the device voice can speak instead. A 401 still clears the invite.
     */
    suspend fun fetchTts(sessionId: String, text: String): Pair<Int?, ByteArray> = try {
        val response = api.tts(sessionId, TtsRequest(text))
        val bytes = if (response.isSuccessful) response.body()?.bytes() ?: ByteArray(0) else ByteArray(0)
        response.code() to bytes
    } catch (_: IOException) {
        null to ByteArray(0)
    } catch (error: Exception) {
        crashReporter.capture(error)
        null to ByteArray(0)
    }

    private suspend fun <T> call(block: suspend () -> T): T {
        try {
            return block()
        } catch (error: HechuraException) {
            throw error
        } catch (error: SerializationException) {
            crashReporter.capture(error)
            throw HechuraException.Decoding(error)
        } catch (error: IOException) {
            throw HechuraException.Network(error)
        }
    }

    private fun <T> Response<T>.unwrap(): T {
        if (isSuccessful) {
            return body() ?: throw HechuraException.Decoding(IllegalStateException("empty body"))
        }
        val err = errorBody()?.string().orEmpty()
        throw HechuraException.Server(code(), err)
    }
}

private class InviteHeaderInterceptor(
    private val inviteCode: () -> String?,
    private val onUnauthorized: () -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val code = inviteCode()
        val withCode = if (code != null && request.header(InviteCode.HEADER) == null) {
            request.newBuilder().header(InviteCode.HEADER, code).build()
        } else {
            request
        }
        val response = chain.proceed(withCode)
        val path = request.url.encodedPath
        if (response.code == 401 && !path.endsWith("/tester")) {
            onUnauthorized()
        }
        return response
    }
}
