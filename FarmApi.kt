package com.ah.virtualphonefarm.data.remote

import com.ah.virtualphonefarm.domain.AppSettings
import com.ah.virtualphonefarm.domain.ServerAddress
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface FarmApi {
    @GET("health") suspend fun health(): HealthDto
    @GET("api/devices") suspend fun devices(): List<DeviceDto>
    @GET("api/tasks") suspend fun tasks(): List<TaskDto>
    @GET("api/logs") suspend fun logs(): List<LogDto>
    @GET("api/server/status") suspend fun status(): StatsDto

    @POST("api/devices/{id}/{action}")
    suspend fun deviceAction(@Path("id") id: String, @Path("action") action: String): DeviceDto

    @POST("api/tasks") suspend fun createTask(@Body body: TaskCreateDto): TaskDto

    @POST("api/tasks/{id}/{action}")
    suspend fun taskAction(@Path("id") id: Int, @Path("action") action: String): TaskDto

    @PUT("api/server/settings") suspend fun updateSettings(@Body body: SettingsUpdateDto): StatsDto
}

/** Builds HTTP clients for the currently configured server. */
class ApiFactory {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val base = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .pingInterval(10, TimeUnit.SECONDS)
        .build()

    fun client(settings: AppSettings): OkHttpClient = base.newBuilder()
        .addInterceptor { chain ->
            val request: Request = chain.request()
            chain.proceed(
                if (settings.token.isBlank()) request
                else request.newBuilder().header("Authorization", "Bearer ${settings.token}").build(),
            )
        }
        .build()

    fun api(settings: AppSettings): FarmApi = Retrofit.Builder()
        .baseUrl(ServerAddress.baseUrl(settings))
        .client(client(settings))
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(FarmApi::class.java)
}
