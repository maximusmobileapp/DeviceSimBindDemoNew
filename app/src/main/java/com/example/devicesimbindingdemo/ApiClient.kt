package com.example.devicesimbindingdemo

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

// Data Classes
data class LoginRequest(val mobileNumber: String, val password: String)
data class LoginResponse(val success: Boolean, val message: String, val userId: String? = null)

data class SendOtpRequest(val phoneNumber: String)
data class SendOtpResponse(val success: Boolean, val message: String, val otp: String? = null)

data class VerifyOtpRequest(val phoneNumber: String, val otp: String)
data class VerifyOtpResponse(val success: Boolean, val message: String)

data class RegisterBindingRequest(
    val userId: String,
    val mobileNumber: String,
    val deviceHash: String,
    val simHash: String,
    val simOperator: String
)
data class RegisterBindingResponse(val success: Boolean, val message: String)

data class VerifyBindingRequest(
    val userId: String,
    val deviceHash: String,
    val simHash: String,
    val simOperator: String
)

data class VerifyBindingResponse(
    val success: Boolean,
    val message: String,
    val verified: Boolean = false,
    val needsRegistration: Boolean = false,
    val deviceMismatch: Boolean = false,
    val simMismatch: Boolean = false,
    val needsReAuth: Boolean = false
)

// API Interface
interface ApiService {
    @POST("/api/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @POST("/api/send-otp")
    suspend fun sendOtp(@Body request: SendOtpRequest): SendOtpResponse

    @POST("/api/verify-otp")
    suspend fun verifyOtp(@Body request: VerifyOtpRequest): VerifyOtpResponse

    @POST("/api/register-binding")
    suspend fun registerBinding(@Body request: RegisterBindingRequest): RegisterBindingResponse

    @POST("/api/verify-binding")
    suspend fun verifyBinding(@Body request: VerifyBindingRequest): VerifyBindingResponse

    @DELETE("/api/binding/{userId}")
    suspend fun deleteBinding(@Path("userId") userId: String): RegisterBindingResponse
}

// API Client
object ApiClient {
    // For emulator: 10.0.2.2
    // For real device: Use your computer's IP address
    // Find your IP: On Mac terminal run -> ipconfig getifaddr en0
    private const val BASE_URL = "http://10.19.82.205:3000/"  // Change this to your Mac's IP for real device

    private val client = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val api: ApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)
}