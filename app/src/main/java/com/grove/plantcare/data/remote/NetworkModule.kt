package com.grove.plantcare.data.remote

import com.grove.plantcare.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    private val client: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(40, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "Grove-Plant-Diary")
                    .build()
                chain.proceed(request)
            }
            .addInterceptor(logging)
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    val plantNet: PlantNetApi by lazy {
        retrofit("https://my-api.plantnet.org/").create(PlantNetApi::class.java)
    }

    val iNaturalist: INaturalistApi by lazy {
        retrofit("https://api.inaturalist.org/").create(INaturalistApi::class.java)
    }

    val openMeteo: OpenMeteoApi by lazy {
        retrofit("https://api.open-meteo.com/").create(OpenMeteoApi::class.java)
    }

    val wikipedia: WikipediaApi by lazy {
        retrofit("https://en.wikipedia.org/").create(WikipediaApi::class.java)
    }

    val github: GitHubApi by lazy {
        retrofit("https://api.github.com/").create(GitHubApi::class.java)
    }

    val httpClient: OkHttpClient get() = client
}
