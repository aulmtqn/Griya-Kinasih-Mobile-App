package com.example.pppbdapp.network

import com.example.pppbdapp.BuildConfig
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object ApiClient {

    private val gson: Gson = GsonBuilder()
        .setLenient()
        .create()

    private val defaultHeadersInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
        if (original.header("Accept") == null) {
            builder.header("Accept", "application/json")
        }
        chain.proceed(builder.build())
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(9, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor(defaultHeadersInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    val probeClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(1400, TimeUnit.MILLISECONDS)
            .readTimeout(2000, TimeUnit.MILLISECONDS)
            .writeTimeout(2000, TimeUnit.MILLISECONDS)
            .build()
    }

    val transferClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val imageClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val apiServiceCache = ConcurrentHashMap<String, GriyaApiService>()
    private val probeServiceCache = ConcurrentHashMap<String, GriyaApiService>()
    private val transferServiceCache = ConcurrentHashMap<String, GriyaApiService>()

    fun normalizeBaseUrl(raw: String): String {
        val cleaned = raw.trim().trimEnd('/')
        return "$cleaned/"
    }

    fun getService(baseUrl: String): GriyaApiService {
        val normalized = normalizeBaseUrl(baseUrl)
        return apiServiceCache.getOrPut(normalized) {
            buildRetrofit(normalized, okHttpClient).create(GriyaApiService::class.java)
        }
    }

    fun getProbeService(baseUrl: String): GriyaApiService {
        val normalized = normalizeBaseUrl(baseUrl)
        return probeServiceCache.getOrPut(normalized) {
            buildRetrofit(normalized, probeClient).create(GriyaApiService::class.java)
        }
    }

    fun getTransferService(baseUrl: String): GriyaApiService {
        val normalized = normalizeBaseUrl(baseUrl)
        return transferServiceCache.getOrPut(normalized) {
            buildRetrofit(normalized, transferClient).create(GriyaApiService::class.java)
        }
    }

    fun clearCache() {
        apiServiceCache.clear()
        probeServiceCache.clear()
        transferServiceCache.clear()
    }

    private fun buildRetrofit(normalizedBaseUrl: String, client: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }
}
