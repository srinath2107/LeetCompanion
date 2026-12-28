package com.example.data

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class LoginRequest(
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String?,
    @Json(name = "firebaseUid") val firebaseUid: String?,
    @Json(name = "loginType") val loginType: String, // "GOOGLE" or "USERNAME"
    @Json(name = "deviceName") val deviceName: String,
    @Json(name = "appVersion") val appVersion: String
)

@JsonClass(generateAdapter = true)
data class UserRequest(
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String?,
    @Json(name = "firebaseUid") val firebaseUid: String?,
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "capabilityTier") val capabilityTier: String? = null,
    @Json(name = "notificationWindow") val notificationWindow: String? = null,
    @Json(name = "fcmToken") val fcmToken: String? = null,
    @Json(name = "globalRanking") val globalRanking: Int? = null,
    @Json(name = "totalSolved") val totalSolved: Int? = null,
    @Json(name = "isLoggedIn") val isLoggedIn: Boolean? = null,
    @Json(name = "isNotificationEnabled") val isNotificationEnabled: Boolean? = null
)


interface BackendApiService {
    @POST("login")
    suspend fun loginUser(@Body request: LoginRequest): UserSession

    @POST("users")
    suspend fun registerUser(@Body request: UserRequest): UserSession

    @GET("users/{username}")
    suspend fun getUserProfile(@Path("username") username: String): UserSession

    @GET("users/by-email/{email}")
    suspend fun getUserByEmail(@Path("email") email: String): UserSession

    @PUT("users/{username}")
    suspend fun updateUserProfile(@Path("username") username: String, @Body request: UserRequest): UserSession

    @PATCH("users/{username}")
    suspend fun patchUserProfile(@Path("username") username: String, @Body request: UserRequest): UserSession

    @GET("login-history")
    suspend fun getLoginHistory(): List<AppAccessLog>
}

object BackendClient {
    // Configurable via BACKEND_BASE_URL in .env (defaults to .env.example)
    private val baseUrl: String
        get() {
            val raw = BuildConfig.BACKEND_BASE_URL.trim().ifEmpty { "http://10.0.2.2:8000/api/" }
            return if (raw.endsWith("/")) raw else "$raw/"
        }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BODY
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(loggingInterceptor)
        .build()

    val apiService: BackendApiService by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(BackendApiService::class.java)
    }
}
