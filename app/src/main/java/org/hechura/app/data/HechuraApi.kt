package org.hechura.app.data

import okhttp3.ResponseBody
import org.hechura.app.model.ChatRequest
import org.hechura.app.model.ChatResponse
import org.hechura.app.domain.AnalyticsBatch
import org.hechura.app.model.CreatePollRequest
import org.hechura.app.model.LookPoll
import org.hechura.app.model.LooksResponse
import org.hechura.app.model.PollListResponse
import org.hechura.app.model.TtsRequest
import org.hechura.app.model.UploadResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

interface HechuraApi {
    @GET("tester")
    suspend fun verifyTester(
        @Header("X-Invite-Code") code: String,
    ): Response<ResponseBody>

    @POST("session/{id}/chat")
    suspend fun chat(
        @Path(value = "id", encoded = true) sessionId: String,
        @Body body: ChatRequest,
    ): Response<ChatResponse>

    @POST("events")
    suspend fun events(@Body body: AnalyticsBatch): Response<ResponseBody>

    @GET("session/{id}/looks")
    suspend fun looks(
        @Path(value = "id", encoded = true) sessionId: String,
    ): Response<LooksResponse>

    @POST("session/{id}/polls")
    suspend fun createPoll(
        @Path(value = "id", encoded = true) sessionId: String,
        @Body body: CreatePollRequest,
    ): Response<LookPoll>

    @GET("session/{id}/polls")
    suspend fun polls(
        @Path(value = "id", encoded = true) sessionId: String,
    ): Response<PollListResponse>

    @Headers("Accept: audio/mpeg")
    @POST("tts")
    suspend fun tts(
        @Header("X-Session-ID") sessionId: String,
        @Body body: TtsRequest,
    ): Response<ResponseBody>

    @Multipart
    @POST("session/{id}/image")
    suspend fun uploadImage(
        @Path(value = "id", encoded = true) sessionId: String,
        @Part image: okhttp3.MultipartBody.Part,
    ): Response<UploadResponse>
}
