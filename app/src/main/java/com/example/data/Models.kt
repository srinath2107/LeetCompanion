package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class UserSession(
    @Json(name = "id") val id: Int = 1,
    @Json(name = "username") val username: String,
    @Json(name = "timezone") val timezone: String = "Asia/Kolkata",
    @Json(name = "capabilityTier") val capabilityTier: String = "INTERMEDIATE", // BEGINNER, INTERMEDIATE, ADVANCED
    @Json(name = "notificationWindow") val notificationWindow: String = "EVENING", // MORNING, NOON, EVENING, NIGHT
    @Json(name = "fcmToken") val fcmToken: String = "",
    @Json(name = "globalRanking") val globalRanking: Int = 0,
    @Json(name = "totalSolved") val totalSolved: Int = 0,
    @Json(name = "isLoggedIn") val isLoggedIn: Boolean = false,
    @Json(name = "isNotificationEnabled") val isNotificationEnabled: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ChallengeLog(
    @Json(name = "titleSlug") val titleSlug: String,
    @Json(name = "title") val title: String,
    @Json(name = "difficulty") val difficulty: String,
    @Json(name = "dateCompleted") val dateCompleted: String, // yyyy-MM-dd
    @Json(name = "timestamp") val timestamp: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class AppAccessLog(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "username") val username: String,
    @Json(name = "loginType") val loginType: String, // "Username" or "Google"
    @Json(name = "timestamp") val timestamp: Long = System.currentTimeMillis(),
    @Json(name = "dateString") val dateString: String // yyyy-MM-dd HH:mm:ss
)

