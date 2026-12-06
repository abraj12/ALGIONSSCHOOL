package com.algions.schoolmanagement.network

import com.algions.schoolmanagement.BuildConfig
import com.algions.schoolmanagement.auth.TokenStore
import com.google.gson.Gson
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

const val API_BASE_URL = BuildConfig.API_BASE_URL

class AuthInterceptor(private val tokenStore: TokenStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenStore.load()?.token
        val request = if (token != null) {
            original.newBuilder()
                .addHeader("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

object ApiClient {

    private val sharedGson = Gson()

    @Volatile
    private var retrofit: Retrofit? = null

    fun create(tokenStore: TokenStore): AlgionsApi {
        val existing = retrofit
        if (existing != null) return existing.create(AlgionsApi::class.java)

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStore))
            .addInterceptor(logging)
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val built = Retrofit.Builder()
            .baseUrl(API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(sharedGson))
            .build()

        retrofit = built
        return built.create(AlgionsApi::class.java)
    }
}

/**
 * Safely parses JSON `{status, message}` or `{error}` error bodies, tolerating
 * HTML proxy responses (e.g. Render 502) and blank messages without exposing internals.
 */
fun okhttp3.ResponseBody?.toApiErrorMessage(fallback: String): String {
    if (this == null) return fallback
    val raw = try {
        this.string()
    } catch (_: Exception) {
        return fallback
    }
    if (raw.isBlank()) return fallback
    val trimmed = raw.trimStart()
    if (!trimmed.startsWith("{")) return fallback

    return try {
        val parsed = Gson().fromJson(trimmed, ApiErrorBody::class.java)
        val msg = parsed?.message?.trim()?.takeIf { it.isNotEmpty() }
            ?: parsed?.error?.trim()?.takeIf { it.isNotEmpty() }
        if (!msg.isNullOrEmpty() && !msg.contains("http", ignoreCase = true) && !msg.contains("Exception")) {
            msg
        } else {
            fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
