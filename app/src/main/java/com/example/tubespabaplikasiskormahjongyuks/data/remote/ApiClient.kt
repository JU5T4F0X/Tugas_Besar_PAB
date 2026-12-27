package com.example.tubespabaplikasiskormahjongyuks.data.remote

import com.google.gson.Gson
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * Konfigurasi Retrofit 2 + OkHttp dengan Auth Interceptor (PRD Bagian 6.1).
 * Menggunakan 127.0.0.1:3000 (ADB reverse tunnel) sebagai jalur utama yang bebas gangguan
 * AndroidWifi pada Emulator API 37, dilengkapi fallback otomatis ke 10.0.2.2:3000.
 */
object ApiClient {

    const val BASE_URL = "http://127.0.0.1:3000/api/"
    private val gson = Gson()

    private val authAndFallbackInterceptor = Interceptor { chain ->
        val original = chain.request()
        val token = SessionManager.getToken()
        val authedRequest = if (!token.isNullOrBlank()) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }

        try {
            chain.proceed(authedRequest)
        } catch (e: ConnectException) {
            if (authedRequest.url.host == "127.0.0.1") {
                val fallbackUrl = authedRequest.url.newBuilder()
                    .host("10.0.2.2")
                    .build()
                val fallbackRequest = authedRequest.newBuilder()
                    .url(fallbackUrl)
                    .build()
                chain.proceed(fallbackRequest)
            } else {
                throw e
            }
        }
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(authAndFallbackInterceptor)
        .addInterceptor(loggingInterceptor)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    val service: MahjongApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MahjongApiService::class.java)
    }

    fun textPart(value: String): RequestBody =
        value.toRequestBody("text/plain".toMediaTypeOrNull())

    fun imagePart(partName: String, file: File): MultipartBody.Part {
        val mime = when {
            file.name.endsWith(".png", ignoreCase = true) -> "image/png"
            file.name.endsWith(".webp", ignoreCase = true) -> "image/webp"
            else -> "image/jpeg"
        }
        return MultipartBody.Part.createFormData(
            partName,
            file.name,
            file.asRequestBody(mime.toMediaTypeOrNull()),
        )
    }

    fun <T> extractError(response: Response<ApiResponse<T>>): String {
        val rawBody = runCatching { response.errorBody()?.string() }.getOrNull()
        if (!rawBody.isNullOrBlank()) {
            val parsed = runCatching {
                gson.fromJson(rawBody, ApiResponse::class.java)
            }.getOrNull()
            if (!parsed?.message.isNullOrBlank()) {
                return parsed!!.message
            }
        }
        return response.body()?.message
            ?: "Permintaan gagal diproses (HTTP ${response.code()})."
    }

    fun friendlyNetworkMessage(err: Throwable): String = when (err) {
        is ConnectException ->
            "Tidak dapat terhubung ke server REST API. Pastikan backend Express di port 3000 aktif."
        is SocketTimeoutException ->
            "Waktu koneksi ke server habis. Pastikan server backend di port 3000 aktif."
        else -> err.message ?: "Terjadi kendala jaringan saat menghubungi server."
    }
}
