package com.example.api

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class Part(
    @Json(name = "text") val text: String? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    @Json(name = "parts") val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class GenerateContentRequest(
    @Json(name = "contents") val contents: List<Content>
)

@JsonClass(generateAdapter = true)
data class PartResponse(
    @Json(name = "text") val text: String? = null
)

@JsonClass(generateAdapter = true)
data class ContentResponse(
    @Json(name = "parts") val parts: List<PartResponse>
)

@JsonClass(generateAdapter = true)
data class Candidate(
    @Json(name = "content") val content: ContentResponse
)

@JsonClass(generateAdapter = true)
data class GenerateContentResponse(
    @Json(name = "candidates") val candidates: List<Candidate>?
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse
}

object GeminiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val apiService: GeminiApiService = retrofit.create(GeminiApiService::class.java)

    suspend fun getDirectionTrivia(latitude: Double, longitude: Double): String {
        val prompt = "You are an expert navigator and outdoor survival guide. Tell me interesting geographic, historic, and navigation trivia about these coordinates: Latitude: $latitude, Longitude: $longitude. What landmarks, peaks, oceans, or natural wonders are near this spot? Keep it highly concise, inspiring, under 110 words."
        return callGemini(prompt)
    }

    suspend fun getCelestialGuide(constellationName: String): String {
        val prompt = "You are an expert celestial navigator. Explain how a lost explorer can find North, South, East, or West elements using: '$constellationName'. Keep the explanation extremely practical, simple, and step-by-step. Keep it under 140 words."
        return callGemini(prompt)
    }

    suspend fun getSurvivalTips(heading: Float, directionText: String): String {
        val prompt = "Provide a short orienteering tip for traveling towards $heading degrees ($directionText). Mention wind, shadow tracking, or watch-dial methods briefly. Keep it under 100 words."
        return callGemini(prompt)
    }

    private suspend fun callGemini(prompt: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return "Set your GEMINI_API_KEY in the Secrets panel in AI Studio to unlock live navigational guide insights."
        }

        val request = GenerateContentRequest(
            contents = listOf(
                Content(parts = listOf(Part(text = prompt)))
            )
        )

        return try {
            val response = apiService.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "No response from AI guide."
        } catch (e: Exception) {
            "AI explorer guide temporarily resting. Ensure your API key is configured."
        }
    }
}
