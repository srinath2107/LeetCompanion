package com.example.data

import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

// --- GRAPHQL DATA LAYOUTS ---

@JsonClass(generateAdapter = true)
data class GraphQLRequest(
    val query: String,
    val variables: Map<String, Any> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class TopicTag(
    val name: String,
    val slug: String
)

@JsonClass(generateAdapter = true)
data class DCCQuestion(
    val questionFrontendId: String,
    val title: String,
    val titleSlug: String,
    val difficulty: String,
    val content: String? = null,
    val topicTags: List<TopicTag>? = null
)

@JsonClass(generateAdapter = true)
data class ActiveDCC(
    val date: String,
    val link: String,
    val question: DCCQuestion
)

@JsonClass(generateAdapter = true)
data class DCCData(
    val activeDailyCodingChallengeQuestion: ActiveDCC?
)

@JsonClass(generateAdapter = true)
data class DCCResponse(
    val data: DCCData?
)

@JsonClass(generateAdapter = true)
data class SubmissionCount(
    val difficulty: String,
    val count: Int
)

@JsonClass(generateAdapter = true)
data class SubmitStats(
    val acSubmissionNum: List<SubmissionCount>?
)

@JsonClass(generateAdapter = true)
data class UserProfile(
    val ranking: Int?
)

@JsonClass(generateAdapter = true)
data class TagCount(
    val tagName: String,
    val tagSlug: String,
    val problemsSolved: Int
)

@JsonClass(generateAdapter = true)
data class TagProblemCounts(
    val advanced: List<TagCount>?,
    val intermediate: List<TagCount>?,
    val fundamental: List<TagCount>?
)

@JsonClass(generateAdapter = true)
data class MatchedUser(
    val submitStats: SubmitStats?,
    val profile: UserProfile?,
    val tagProblemCounts: TagProblemCounts? = null
)

@JsonClass(generateAdapter = true)
data class UserStatsData(
    val matchedUser: MatchedUser?
)

@JsonClass(generateAdapter = true)
data class UserStatsResponse(
    val data: UserStatsData?
)

@JsonClass(generateAdapter = true)
data class RecentSubmission(
    val id: String,
    val title: String,
    val titleSlug: String,
    val timestamp: String
)

@JsonClass(generateAdapter = true)
data class RecentSubmissionsData(
    val recentAcSubmissionList: List<RecentSubmission>?
)

@JsonClass(generateAdapter = true)
data class RecentSubmissionsResponse(
    val data: RecentSubmissionsData?
)

// --- RETROFIT INTERFACE ---

interface LeetCodeApiService {
    @Headers(
        "Content-Type: application/json",
        "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Safari/537.36"
    )
    @POST("graphql")
    suspend fun getDailyChallenge(
        @Body request: GraphQLRequest
    ): DCCResponse

    @Headers(
        "Content-Type: application/json",
        "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Safari/537.36"
    )
    @POST("graphql")
    suspend fun getUserStats(
        @Body request: GraphQLRequest
    ): UserStatsResponse

    @Headers(
        "Content-Type: application/json",
        "User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Safari/537.36"
    )
    @POST("graphql")
    suspend fun getRecentSubmissions(
        @Body request: GraphQLRequest
    ): RecentSubmissionsResponse
}

// --- CLIENT BUILDER ---

object LeetCodeClient {
    private const val BASE_URL = "https://leetcode.com/"

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(loggingInterceptor)
        .build()

    val apiService: LeetCodeApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(LeetCodeApiService::class.java)
    }
}

// --- QUERIES ---

object LeetCodeQueries {
    val dailyChallengeQuery = """
        query questionOfToday {
          activeDailyCodingChallengeQuestion {
            date
            link
            question {
              questionFrontendId
              title
              titleSlug
              difficulty
              content
              topicTags {
                name
                slug
              }
            }
          }
        }
    """.trimIndent()

    val userStatsQuery = """
        query userProblemsSolved(${'$'}username: String!) {
          matchedUser(username: ${'$'}username) {
            submitStats {
              acSubmissionNum {
                difficulty
                count
              }
            }
            profile {
              ranking
            }
            tagProblemCounts {
              advanced {
                tagName
                tagSlug
                problemsSolved
              }
              intermediate {
                tagName
                tagSlug
                problemsSolved
              }
              fundamental {
                tagName
                tagSlug
                problemsSolved
              }
            }
          }
        }
    """.trimIndent()

    val recentSubmissionsQuery = """
        query recentAcSubmissions(${'$'}username: String!, ${'$'}limit: Int!) {
          recentAcSubmissionList(username: ${'$'}username, limit: ${'$'}limit) {
            id
            title
            titleSlug
            timestamp
          }
        }
    """.trimIndent()
}
