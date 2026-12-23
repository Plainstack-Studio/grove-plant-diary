package com.grove.plantcare.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface PlantNetApi {
    @Multipart
    @POST("v2/identify/{project}")
    suspend fun identify(
        @Path("project") project: String,
        @Query("api-key") apiKey: String,
        @Query("lang") lang: String = "en",
        @Query("nb-results") nbResults: Int = 5,
        @Part images: MultipartBody.Part,
        @Part("organs") organs: RequestBody,
    ): PlantNetResponse
}

interface INaturalistApi {
    @GET("v1/taxa/autocomplete")
    suspend fun autocomplete(
        @Query("q") query: String,
        @Query("iconic_taxa") iconicTaxa: String = "Plantae",
        @Query("per_page") perPage: Int = 15,
    ): INaturalistAutocompleteResponse
}

interface OpenMeteoApi {
    @GET
    suspend fun forecast(@Url url: String): OpenMeteoForecastResponse

    @GET
    suspend fun geocode(@Url url: String): OpenMeteoGeocodeResponse
}

interface WikipediaApi {
    @GET("api/rest_v1/page/summary/{title}")
    suspend fun summary(@Path("title") title: String): WikipediaSummary
}

interface GitHubApi {
    @GET
    suspend fun latestRelease(@Url url: String): GitHubRelease
}
