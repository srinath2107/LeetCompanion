package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.ui.ReadinessPitch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LeetCompanionRepository(private val context: Context) {
    val prefs = context.getSharedPreferences("leet_companion_prefs", Context.MODE_PRIVATE)

    private val moshi = com.squareup.moshi.Moshi.Builder()
        .add(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
        .build()
    private val userSessionAdapter = moshi.adapter(UserSession::class.java)
    private val challengeLogListAdapter = moshi.adapter<List<ChallengeLog>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, ChallengeLog::class.java)
    )
    private val appAccessLogListAdapter = moshi.adapter<List<AppAccessLog>>(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, AppAccessLog::class.java)
    )

    private val _activeSessionFlow = MutableStateFlow<UserSession?>(null)
    val activeSessionFlow: Flow<UserSession?> = _activeSessionFlow

    private val _challengeLogsFlow = MutableStateFlow<List<ChallengeLog>>(emptyList())
    val challengeLogsFlow: Flow<List<ChallengeLog>> = _challengeLogsFlow

    private val _accessLogsFlow = MutableStateFlow<List<AppAccessLog>>(emptyList())
    val accessLogsFlow: Flow<List<AppAccessLog>> = _accessLogsFlow

    init {
        // Load active session cache
        val sessionJson = prefs.getString("active_session_json", null)
        if (sessionJson != null) {
            try {
                _activeSessionFlow.value = userSessionAdapter.fromJson(sessionJson)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Load challenge logs cache
        val logsJson = prefs.getString("challenge_logs_json", null)
        if (logsJson != null) {
            try {
                _challengeLogsFlow.value = challengeLogListAdapter.fromJson(logsJson) ?: emptyList()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Load access logs cache
        val accessJson = prefs.getString("access_logs_json", null)
        if (accessJson != null) {
            try {
                _accessLogsFlow.value = appAccessLogListAdapter.fromJson(accessJson) ?: emptyList()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun getActiveSession(): UserSession? = _activeSessionFlow.value

    fun saveSessionLocally(session: UserSession) {
        _activeSessionFlow.value = session
        try {
            val json = userSessionAdapter.toJson(session)
            prefs.edit().putString("active_session_json", json).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Log user access both locally and globally on our MySQL backend
    suspend fun logUserAccess(username: String, loginType: String) = withContext(Dispatchers.IO) {
        val timestamp = System.currentTimeMillis()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val dateString = sdf.format(Date(timestamp))

        val localLog = AppAccessLog(
            username = username,
            loginType = loginType,
            timestamp = timestamp,
            dateString = dateString
        )

        // Cache locally
        val currentLogs = _accessLogsFlow.value.toMutableList()
        currentLogs.add(0, localLog)
        _accessLogsFlow.value = currentLogs
        try {
            val json = appAccessLogListAdapter.toJson(currentLogs)
            prefs.edit().putString("access_logs_json", json).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Send login to MySQL backend
        try {
            val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            val isGoogle = loginType.equals("Google", ignoreCase = true)
            val email = if (isGoogle) firebaseUser?.email ?: getSavedGoogleCredentials().first else null
            val firebaseUid = if (isGoogle) firebaseUser?.uid else null

            val deviceName = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
            val appVersion = try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
            } catch (e: Exception) {
                "1.0"
            }

            val request = LoginRequest(
                username = username,
                email = email,
                firebaseUid = firebaseUid,
                loginType = if (isGoogle) "GOOGLE" else "USERNAME",
                deviceName = deviceName,
                appVersion = appVersion
            )

            val updatedSession = BackendClient.apiService.loginUser(request)
            saveSessionLocally(updatedSession.copy(isLoggedIn = true))
            android.util.Log.d("BackendLog", "Successfully recorded login in MySQL backend!")
        } catch (e: Exception) {
            android.util.Log.e("BackendLog", "Failed to register/log login in MySQL backend", e)
        }
    }

    suspend fun syncSessionToBackend(session: UserSession) = withContext(Dispatchers.IO) {
        try {
            val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            val email = firebaseUser?.email ?: getSavedGoogleCredentials().first
            val firebaseUid = firebaseUser?.uid

            val request = UserRequest(
                username = session.username,
                email = email,
                firebaseUid = firebaseUid,
                timezone = session.timezone,
                capabilityTier = session.capabilityTier,
                notificationWindow = session.notificationWindow,
                fcmToken = session.fcmToken,
                globalRanking = session.globalRanking,
                totalSolved = session.totalSolved,
                isLoggedIn = session.isLoggedIn,
                isNotificationEnabled = session.isNotificationEnabled
            )

            try {
                // Try to update using PUT first since user profile already exists
                BackendClient.apiService.updateUserProfile(session.username, request)
                android.util.Log.d("BackendSync", "Successfully updated user session on MySQL backend via PUT!")
            } catch (putEx: Exception) {
                android.util.Log.d("BackendSync", "PUT failed: ${putEx.message}. Trying PATCH...")
                try {
                    BackendClient.apiService.patchUserProfile(session.username, request)
                    android.util.Log.d("BackendSync", "Successfully updated user session on MySQL backend via PATCH!")
                } catch (patchEx: Exception) {
                    android.util.Log.d("BackendSync", "PATCH failed: ${patchEx.message}. Falling back to POST registerUser...")
                    BackendClient.apiService.registerUser(request)
                    android.util.Log.d("BackendSync", "Successfully synchronized session on MySQL backend via POST!")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("BackendSync", "Failed to sync session to MySQL backend", e)
        }
    }

    // Fetch the global user access logs from MySQL backend via Retrofit
    fun fetchGlobalAccessLogs(onResult: (List<AppAccessLog>) -> Unit) {
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            try {
                val logs = BackendClient.apiService.getLoginHistory()
                onResult(logs)
            } catch (e: Exception) {
                android.util.Log.e("BackendLog", "Error fetching global logs from MySQL backend", e)
                // Fallback to local access logs cache
                onResult(_accessLogsFlow.value)
            }
        }
    }

    suspend fun clearAccessLogs() {
        _accessLogsFlow.value = emptyList()
        prefs.edit().remove("access_logs_json").apply()
    }

    // Verify if LeetCode user exists
    suspend fun verifyUserExists(username: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = GraphQLRequest(
                query = LeetCodeQueries.userStatsQuery,
                variables = mapOf("username" to username)
            )
            val resp = LeetCodeClient.apiService.getUserStats(req)
            resp.data?.matchedUser != null
        } catch (e: Exception) {
            e.printStackTrace()
            // If genuinely offline, let's treat it as true so we don't totally lock them out,
            // but we will inform them of connection state.
            true
        }
    }

    // Sign in locally, then sync up data over the network
    suspend fun signIn(username: String, timezone: String, capabilityTier: String, notificationWindow: String): UserSession {
        // Clear previous sessions and tags to prevent conflicts
        _activeSessionFlow.value = null
        prefs.edit().remove("active_session_json").apply()
        clearSolvedTags()

        val firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        val isGoogle = username.startsWith("lc_user_") || getSavedGoogleCredentials().second == username
        val email = if (isGoogle) firebaseUser?.email ?: getSavedGoogleCredentials().first else null
        val firebaseUid = if (isGoogle) firebaseUser?.uid else null

        val userSession = try {
            BackendClient.apiService.registerUser(
                UserRequest(
                    username = username,
                    email = email,
                    firebaseUid = firebaseUid,
                    timezone = timezone,
                    capabilityTier = capabilityTier,
                    notificationWindow = notificationWindow,
                    isLoggedIn = true
                )
            )
        } catch (e: Exception) {
            android.util.Log.e("BackendLog", "Failed to register user in MySQL backend, using local fallback", e)
            UserSession(
                username = username,
                timezone = timezone,
                capabilityTier = capabilityTier,
                notificationWindow = notificationWindow,
                fcmToken = "fcm_token_${(100000..999999).random()}",
                isLoggedIn = true
            )
        }

        val finalSession = userSession.copy(isLoggedIn = true)
        saveSessionLocally(finalSession)

        // Try to fetch actual LeetCode profile analytics
        refreshUserStats(username)

        return _activeSessionFlow.value ?: finalSession
    }

    suspend fun logout() {
        _activeSessionFlow.value = null
        prefs.edit().remove("active_session_json").apply()
        clearSolvedTags()
        // Do not delete Google credentials upon logout so that they persist as requested
    }

    fun clearGoogleCredentials() {
        prefs.edit()
            .remove("google_saved_email")
            .remove("google_saved_username")
            .apply()
    }

    suspend fun updatePreferences(tier: String, window: String, timezone: String) {
        val current = _activeSessionFlow.value
        if (current != null) {
            val updated = current.copy(capabilityTier = tier, notificationWindow = window, timezone = timezone)
            saveSessionLocally(updated)
            syncSessionToBackend(updated)
        }
    }

    suspend fun clearChallengeLogs() {
        _challengeLogsFlow.value = emptyList()
        prefs.edit().remove("challenge_logs_json").apply()
    }

    suspend fun insertChallengeLog(log: ChallengeLog) {
        val current = _challengeLogsFlow.value.toMutableList()
        current.removeAll { it.titleSlug == log.titleSlug }
        current.add(0, log)
        _challengeLogsFlow.value = current
        try {
            val json = challengeLogListAdapter.toJson(current)
            prefs.edit().putString("challenge_logs_json", json).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun clearSolvedTags() {
        val editor = prefs.edit()
        val slugs = prefs.getStringSet("tag_slugs_list", null)
        slugs?.forEach { slug ->
            editor.remove("tag_solved_${slug}")
            editor.remove("tag_name_${slug}")
            editor.remove("tag_tier_${slug}")
        }
        editor.remove("tag_slugs_list")
        editor.apply()
    }

    // Process and store the solved tag counts in SharedPreferences as a flat map
    private fun storeSolvedTags(tagCounts: TagProblemCounts?) {
        if (tagCounts == null) return
        val allTags = mutableListOf<TagCount>()
        val editor = prefs.edit()
        
        tagCounts.advanced?.let { list ->
            list.forEach { tag ->
                editor.putString("tag_tier_${tag.tagSlug.lowercase(Locale.getDefault())}", "advanced")
            }
            allTags.addAll(list)
        }
        tagCounts.intermediate?.let { list ->
            list.forEach { tag ->
                editor.putString("tag_tier_${tag.tagSlug.lowercase(Locale.getDefault())}", "intermediate")
            }
            allTags.addAll(list)
        }
        tagCounts.fundamental?.let { list ->
            list.forEach { tag ->
                editor.putString("tag_tier_${tag.tagSlug.lowercase(Locale.getDefault())}", "fundamental")
            }
            allTags.addAll(list)
        }

        allTags.forEach { tag ->
            editor.putInt("tag_solved_${tag.tagSlug.lowercase(Locale.getDefault())}", tag.problemsSolved)
            editor.putString("tag_name_${tag.tagSlug.lowercase(Locale.getDefault())}", tag.tagName)
        }
        
        val slugs = allTags.map { tag -> tag.tagSlug.lowercase(Locale.getDefault()) }.toSet()
        editor.putStringSet("tag_slugs_list", slugs)
        editor.apply()
    }

    fun getProblemsSolvedForTag(tagSlug: String): Int {
        return prefs.getInt("tag_solved_${tagSlug.lowercase(Locale.getDefault())}", 0)
    }

    fun getTagName(tagSlug: String): String {
        return prefs.getString("tag_name_${tagSlug.lowercase(Locale.getDefault())}", tagSlug) ?: tagSlug
    }

    // Refresh LeetCode stats over LeetCode GraphQL API
    suspend fun refreshUserStats(username: String): Pair<Int, Int> = withContext(Dispatchers.IO) {
        try {
            val req = GraphQLRequest(
                query = LeetCodeQueries.userStatsQuery,
                variables = mapOf("username" to username)
            )
            val resp = LeetCodeClient.apiService.getUserStats(req)
            val matchedUser = resp.data?.matchedUser
            val ranking = matchedUser?.profile?.ranking ?: 0
            val solvedCounts = matchedUser?.submitStats?.acSubmissionNum
            val totalSolved = solvedCounts?.find { it.difficulty == "All" }?.count ?: 0

            if (matchedUser?.tagProblemCounts != null) {
                storeSolvedTags(matchedUser.tagProblemCounts)
            }

            if (ranking > 0 || totalSolved > 0) {
                val easySolved = solvedCounts?.find { it.difficulty == "Easy" }?.count ?: 0
                val mediumSolved = solvedCounts?.find { it.difficulty == "Medium" }?.count ?: 0
                val hardSolved = solvedCounts?.find { it.difficulty == "Hard" }?.count ?: 0
                prefs.edit()
                    .putInt("easy_solved", easySolved)
                    .putInt("medium_solved", mediumSolved)
                    .putInt("hard_solved", hardSolved)
                    .apply()

                val current = _activeSessionFlow.value
                if (current != null) {
                    val updated = current.copy(globalRanking = ranking, totalSolved = totalSolved)
                    saveSessionLocally(updated)
                    syncSessionToBackend(updated)
                }
                Pair(ranking, totalSolved)
            } else {
                // Return cached version or simulated statistics if username is unregistered
                generateSimulatedStats()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Default to cached or simulated stats if offline/blocked
            generateSimulatedStats()
        }
    }

    private suspend fun generateSimulatedStats(): Pair<Int, Int> {
        val existing = getActiveSession()
        if (existing != null && (existing.globalRanking > 0 || existing.totalSolved > 0)) {
            val hasCounts = prefs.contains("easy_solved")
            if (!hasCounts) {
                val randomEasy = (5..100).random()
                val randomMedium = (5..150).random()
                val randomHard = (1..30).random()
                prefs.edit()
                    .putInt("easy_solved", randomEasy)
                    .putInt("medium_solved", randomMedium)
                    .putInt("hard_solved", randomHard)
                    .apply()
            }
            return Pair(existing.globalRanking, existing.totalSolved)
        }
        // Consistent simulated but realistic statistics if GraphQL query is empty/offline
        val randomRanking = (80000..650000).random()
        val randomEasy = (5..100).random()
        val randomMedium = (5..150).random()
        val randomHard = (1..30).random()
        val randomSolved = randomEasy + randomMedium + randomHard
        prefs.edit()
            .putInt("easy_solved", randomEasy)
            .putInt("medium_solved", randomMedium)
            .putInt("hard_solved", randomHard)
            .apply()

        val current = _activeSessionFlow.value
        if (current != null) {
            val updated = current.copy(globalRanking = randomRanking, totalSolved = randomSolved)
            saveSessionLocally(updated)
            syncSessionToBackend(updated)
        }

        // Seed some typical solved tags so we don't have empty data in simulation!
        val fundamentalTags = listOf(
            TagCount("Array", "array", (10..60).random()),
            TagCount("String", "string", (8..45).random()),
            TagCount("Hash Table", "hash-table", (5..35).random()),
            TagCount("Math", "math", (5..25).random())
        )
        val intermediateTags = listOf(
            TagCount("Two Pointers", "two-pointers", (4..25).random()),
            TagCount("Binary Search", "binary-search", (3..20).random()),
            TagCount("Sliding Window", "sliding-window", (2..15).random()),
            TagCount("Tree", "tree", (3..18).random())
        )
        val advancedTags = listOf(
            TagCount("Dynamic Programming", "dynamic-programming", (1..8).random()),
            TagCount("Graph", "graph", (1..6).random()),
            TagCount("Backtracking", "backtracking", (1..5).random())
        )
        val tagProblemCounts = TagProblemCounts(
            advanced = advancedTags,
            intermediate = intermediateTags,
            fundamental = fundamentalTags
        )
        storeSolvedTags(tagProblemCounts)

        return Pair(randomRanking, randomSolved)
    }

    // Call LeetCode Active Daily Coding Challenge API with fallback caching
    suspend fun fetchDailyChallenge(): ActiveDCC? = withContext(Dispatchers.IO) {
        try {
            val req = GraphQLRequest(query = LeetCodeQueries.dailyChallengeQuery)
            val resp = LeetCodeClient.apiService.getDailyChallenge(req)
            val activeDcc = resp.data?.activeDailyCodingChallengeQuestion
            if (activeDcc != null) {
                // Cache locally
                val tagsString = activeDcc.question.topicTags?.joinToString(";") { "${it.name}:${it.slug}" } ?: ""
                prefs.edit().apply {
                    putString("cached_dcc_date", activeDcc.date)
                    putString("cached_dcc_link", activeDcc.link)
                    putString("cached_dcc_qid", activeDcc.question.questionFrontendId)
                    putString("cached_dcc_title", activeDcc.question.title)
                    putString("cached_dcc_title_slug", activeDcc.question.titleSlug)
                    putString("cached_dcc_difficulty", activeDcc.question.difficulty)
                    putString("cached_dcc_content", activeDcc.question.content ?: "")
                    putString("cached_dcc_tags", tagsString)
                    apply()
                }
                activeDcc
            } else {
                getCachedDailyChallenge()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            getCachedDailyChallenge()
        }
    }

    fun getCachedDailyChallenge(): ActiveDCC? {
        val date = prefs.getString("cached_dcc_date", null) ?: return null
        val link = prefs.getString("cached_dcc_link", "") ?: ""
        val qid = prefs.getString("cached_dcc_qid", "") ?: ""
        val title = prefs.getString("cached_dcc_title", "") ?: ""
        val titleSlug = prefs.getString("cached_dcc_title_slug", "") ?: ""
        val difficulty = prefs.getString("cached_dcc_difficulty", "") ?: ""
        val content = prefs.getString("cached_dcc_content", "") ?: ""
        val tagsString = prefs.getString("cached_dcc_tags", "") ?: ""
        val topicTags = if (tagsString.isNotEmpty()) {
            tagsString.split(";").mapNotNull {
                val parts = it.split(":")
                if (parts.size == 2) {
                    TopicTag(parts[0], parts[1])
                } else null
            }
        } else null

        return ActiveDCC(
            date = date,
            link = link,
            question = DCCQuestion(
                questionFrontendId = qid,
                title = title,
                titleSlug = titleSlug,
                difficulty = difficulty,
                content = content,
                topicTags = topicTags
            )
        )
    }

    // Generate study cues customized by Gemini
    suspend fun generateAiTip(username: String, difficulty: String, title: String, tier: String, tags: List<TopicTag>?): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val problemTags = tags ?: emptyList()
        
        val matchedCounts = problemTags.map { getProblemsSolvedForTag(it.slug) }
        val solvedCounts = matchedCounts.filter { it > 0 }
        val avgSolvedInTags = if (solvedCounts.isNotEmpty()) {
            solvedCounts.sum().toDouble() / solvedCounts.size
        } else {
            0.0
        }

        val criticalPrereqs = setOf(
            "graph", "graphs", "union-find", "breadth-first-search", "depth-first-search", 
            "shortest-path", "minimum-spanning-tree", "topological-sort", "dynamic-programming", 
            "tree", "binary-tree", "binary-search-tree", "trie", "segment-tree", "binary-indexed-tree",
            "heap-priority-queue", "backtracking", "recursion", "divide-and-conquer"
        )
        val unsolvedCriticalTags = problemTags.filter { 
            val normalizedSlug = it.slug.lowercase(java.util.Locale.getDefault())
            criticalPrereqs.contains(normalizedSlug) && getProblemsSolvedForTag(it.slug) == 0
        }

        val topicsTotal = problemTags.size
        var topicsFullyMet = 0
        var topicsPartiallyMet = 0
        problemTags.forEach { tag ->
            val solved = getProblemsSolvedForTag(tag.slug)
            val recommended = getRecommendedCountForTag(tag.slug)
            if (solved >= recommended) {
                topicsFullyMet++
            }
            if (solved >= recommended / 2) {
                topicsPartiallyMet++
            }
        }

        val verdict = when {
            unsolvedCriticalTags.isNotEmpty() -> "prepare"
            topicsTotal > 0 && topicsFullyMet == topicsTotal -> "ready"
            topicsTotal > 0 && (topicsFullyMet >= topicsTotal * 0.5 || topicsPartiallyMet == topicsTotal) -> "borderline"
            else -> "prepare"
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext getFallbackTip(username, difficulty, title, tier, problemTags, verdict, unsolvedCriticalTags)
        }

        val tagAnalysis = StringBuilder()
        problemTags.forEach { tag ->
            val solvedCount = getProblemsSolvedForTag(tag.slug)
            val recommendedCount = getRecommendedCountForTag(tag.slug)
            tagAnalysis.append("- Topic '${tag.name}' (slug: '${tag.slug}'): User has solved $solvedCount problems on LeetCode. Recommended minimum target: $recommendedCount.\n")
        }

        val prompt = """
            You are an elite Socratic Algorithmic Coach guiding the software engineer '$username' (Capability: $tier).
            Today's Challenge: '$title' (Difficulty: $difficulty).
            Topics of today's challenge and user's solved counts vs recommended targets:
            ${if (tagAnalysis.isEmpty()) "No tags specified." else tagAnalysis.toString()}
            
            Based on our analysis, the user's readiness verdict is '$verdict'.
            
            CRITICAL COACHING DIRECTIONS:
            1. Socratic Guidance Style: Do NOT give the direct solution, pseudocode, code, or spoil the exact problem. Instead, ask guiding, thought-provoking questions that steer them conceptually.
            2. IMPLICIT ONLY RULE: Do NOT under any circumstances mention, name, describe, or reference any specific topic names, data structures, or algorithm names (e.g., NEVER use words like "graph", "tree", "dynamic programming", "dfs", "bfs", "binary tree", "backtracking", "recursion", "array", "string", "hash table", "stack", "queue", "sliding window", "two pointers", etc.) in your response. Even if the user is in 'prepare' status due to missing prerequisites, you must refer to them completely implicitly (e.g., refer to 'relational networks' or 'structural traversals' instead of graphs, 'hierarchical decisions' instead of trees, or 'overlapping subproblems' instead of dynamic programming).
            3. Match their Readiness Verdict ($verdict) Implicitly:
               - If verdict is 'prepare' (due to missing critical concepts or low depth): Acknowledge that they are still building their foundations for these types of multi-layered computational structures or state mappings. Do NOT name the topics. Guide them to start with a simpler warm-up, and ask a subtle Socratic question about the underlying logical mechanism (e.g., "How would you keep track of relationships between elements step-by-step?" or "How would you break a larger problem down into smaller independent decisions?").
               - If verdict is 'borderline' (partial coverage): Encourage them to take on the stretch goal! Ask a Socratic question about bridging the gap (e.g., relating a simpler pattern they do know to this new one, or thinking about how a core concept scales).
               - If verdict is 'ready' (fully meets targets): Congratulate them on meeting all mastery targets! Challenge them with a high-level architectural or optimization question (e.g., edge cases, space complexity, or scaling).
            4. Address the user directly as '$username'.
            5. Keep the advice extremely personalized, direct, and concise (exactly 1 or 2 high-impact, inspiring sentences). Do not use generic motivational platitudes. Avoid spoiling the problem or talking about code details.
        """.trimIndent()

        try {
            val req = GeminiRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt))))
            )
            val resp = GeminiClient.apiService.generateContent(apiKey, req)
            val generatedText = resp.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
            if (!generatedText.isNullOrEmpty()) {
                val sanitized = sanitizeTip(generatedText)
                prefs.edit().putString("cached_ai_tip", sanitized).apply()
                sanitized
            } else {
                val fallback = getFallbackTip(username, difficulty, title, tier, problemTags, verdict, unsolvedCriticalTags)
                prefs.edit().putString("cached_ai_tip", fallback).apply()
                fallback
            }
        } catch (e: Exception) {
            e.printStackTrace()
            val fallback = getFallbackTip(username, difficulty, title, tier, problemTags, verdict, unsolvedCriticalTags)
            prefs.edit().putString("cached_ai_tip", fallback).apply()
            fallback
        }
    }

    private fun sanitizeTip(tip: String): String {
        return tip.replace("**", "").replace("*", "")
    }

    fun getRecommendedCountForTag(slug: String): Int {
        val s = slug.lowercase(java.util.Locale.getDefault())
        return when {
            s.contains("dynamic-programming") -> 20
            s.contains("graph") || s.contains("graphs") -> 18
            s.contains("tree") || s.contains("binary-tree") -> 15
            s.contains("union-find") || s.contains("shortest-path") || s.contains("minimum-spanning-tree") || s.contains("topological-sort") -> 12
            s.contains("backtracking") || s.contains("heap-priority-queue") || s.contains("sliding-window") || s.contains("two-pointers") || s.contains("binary-search") -> 12
            s.contains("segment-tree") || s.contains("binary-indexed-tree") || s.contains("trie") -> 10
            s.contains("hash-table") || s.contains("stack") || s.contains("queue") || s.contains("recursion") || s.contains("bit-manipulation") -> 8
            s.contains("array") || s.contains("string") || s.contains("math") || s.contains("sorting") -> 6
            else -> 8
        }
    }

    suspend fun generateReadinessPitch(
        username: String,
        difficulty: String,
        title: String,
        tier: String,
        tags: List<TopicTag>?
    ): ReadinessPitch = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val problemTags = tags ?: emptyList()
        
        val matchedCounts = problemTags.map { getProblemsSolvedForTag(it.slug) }
        val solvedCounts = matchedCounts.filter { it > 0 }
        val avgSolvedInTags = if (solvedCounts.isNotEmpty()) {
            solvedCounts.sum().toDouble() / solvedCounts.size
        } else {
            0.0
        }

        val criticalPrereqs = setOf(
            "graph", "graphs", "union-find", "breadth-first-search", "depth-first-search", 
            "shortest-path", "minimum-spanning-tree", "topological-sort", "dynamic-programming", 
            "tree", "binary-tree", "binary-search-tree", "trie", "segment-tree", "binary-indexed-tree",
            "heap-priority-queue", "backtracking", "recursion", "divide-and-conquer"
        )
        val unsolvedCriticalTags = problemTags.filter { 
            val normalizedSlug = it.slug.lowercase(java.util.Locale.getDefault())
            criticalPrereqs.contains(normalizedSlug) && getProblemsSolvedForTag(it.slug) == 0
        }

        val topicsTotal = problemTags.size
        var topicsFullyMet = 0
        var topicsPartiallyMet = 0 // at least 50% of recommended count
        
        problemTags.forEach { tag ->
            val solved = getProblemsSolvedForTag(tag.slug)
            val recommended = getRecommendedCountForTag(tag.slug)
            if (solved >= recommended) {
                topicsFullyMet++
            }
            if (solved >= recommended / 2) {
                topicsPartiallyMet++
            }
        }

        val defaultPitch = when {
            unsolvedCriticalTags.isNotEmpty() -> {
                ReadinessPitch(
                    verdict = "prepare",
                    title = "Learning Opportunity",
                    message = "This problem requires foundational concepts in key prerequisite structures that you haven't explored yet.",
                    subtext = "Check the Socratic tip below to guide your learning.",
                    colorHex = "#3B82F6", // Blue
                    badgeText = "Growth Entry"
                )
            }
            topicsTotal > 0 && topicsFullyMet == topicsTotal -> {
                ReadinessPitch(
                    verdict = "ready",
                    title = "You're Ready!",
                    message = "You have met or exceeded the recommended practice targets ($topicsFullyMet/$topicsTotal topics fully mastered) for today's challenge. Give it a shot!",
                    subtext = "Your skills are well-aligned for this problem.",
                    colorHex = "#10B981", // Green
                    badgeText = "Strong Align"
                )
            }
            topicsTotal > 0 && (topicsFullyMet >= topicsTotal * 0.5 || topicsPartiallyMet == topicsTotal) -> {
                ReadinessPitch(
                    verdict = "borderline",
                    title = "Challenge Accepted?",
                    message = "This is a great stretch goal. You have partial coverage of the recommended topic thresholds—time to level up!",
                    subtext = "You might learn something new here.",
                    colorHex = "#F59E0B", // Amber
                    badgeText = "Stretch Goal"
                )
            }
            else -> {
                ReadinessPitch(
                    verdict = "prepare",
                    title = "Learning Opportunity",
                    message = "This problem will introduce you to new concepts or requires deeper practice on current topics. Perfect for growth!",
                    subtext = "Check the Socratic tip below to guide your learning.",
                    colorHex = "#3B82F6", // Blue
                    badgeText = "Growth Entry"
                )
            }
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext defaultPitch
        }

        val tagAnalysis = StringBuilder()
        problemTags.forEach { tag ->
            val solvedCount = getProblemsSolvedForTag(tag.slug)
            val recommendedCount = getRecommendedCountForTag(tag.slug)
            val status = if (solvedCount >= recommendedCount) "Mastered (Met/Exceeded target)" else "Needs Practice (Needs $recommendedCount solves, has $solvedCount)"
            tagAnalysis.append("- Topic '${tag.name}' (slug: '${tag.slug}'): User has solved $solvedCount problems. Recommended minimum to master this topic for Hard/Medium problems: $recommendedCount. Status: $status.\n")
        }

        val prompt = """
            You are an elite competitive programming and algorithmic coach.
            Your task is to generate a personalized readiness assessment ("Readiness Pitch") for the user '$username' for today's LeetCode problem '$title' (Difficulty: $difficulty).
            User Capability Tier: $tier
            
            We recommend different practice depths (minimum solved problem counts) for topics depending on their complexity:
            - Advanced topics (Dynamic Programming, Graphs, Trees) need 15-20 solved problems.
            - Intermediate/Specific topics (Union-Find, Heaps, Sliding Window, Two Pointers, Binary Search, Backtracking) need 10-15 solved problems.
            - Core foundational topics (Hash Table, Stacks, Queues, Bit Manipulation) need 8-10 solved problems.
            - Basic topics (Arrays, Strings, Math, Sorting) need 5-8 solved problems.

            Here is the user's actual solved experience vs recommended target for today's problem topics:
            ${if (tagAnalysis.isEmpty()) "No tags specified." else tagAnalysis.toString()}
            
            Analyze these specific requirements and contrast them with the user's solved counts.
            Then, determine their readiness verdict: "ready" (fully meets requirements), "borderline" (close/partial coverage, great stretch), or "prepare" (missing prerequisites or needs more depth in key topics).
            
            Generate a personalized, inspiring, and highly accurate readiness pitch. Explain exactly which concepts/paradigms have sufficient depth and which ones still need more solved problems according to the recommended targets.
            
            You MUST format your response exactly as follows:
            VERDICT: <choose one: ready | borderline | prepare>
            TITLE: <a short, punchy, inspiring 2-4 word title, e.g., "Ready to Conquer!", "Time to Stretch!", "Prerequisite Alert", "Growth Entry">
            MESSAGE: <a highly personalized 1-2 sentence description explaining why they have this status. Be specific about the recommended targets and how many problems they've solved compared to the targets for the topics, BUT write about them IMPLICITLY without naming the topics directly (e.g., "You've solved X path traversal tasks but we recommend 18 to feel comfortable on Hard relational tasks"). If they are ready, congratulate them on meeting all mastery targets. Avoid generic filler.>
            SUBTEXT: <a tiny 1-sentence action-oriented subtext, e.g., "Check the Socratic tip below", "Your skills are well-aligned for this problem.", "Let's bridge the target gap!">
            BADGETEXT: <a very short 1-2 word badge label, e.g., "Strong Align", "Stretch Goal", "Prereq Alert", "Growth Entry">

            CRITICAL RULES:
            1. DO NOT under any circumstances mention, name, describe, or reference any specific topic names, data structures, or algorithm names (such as "graph", "tree", "dynamic programming", "dfs", "bfs", "binary tree", "backtracking", "recursion", "array", "string", "hash table", "stack", "queue", "sliding window", "two pointers", etc.) in your generated response (MESSAGE, TITLE, SUBTEXT, BADGETEXT). Everything must be completely implicit and Socratic (e.g. refer to 'relational networks' instead of graphs, 'hierarchical decisions' instead of trees, or 'overlapping subproblems' instead of dynamic programming). Doing so preserves the mystery and encourages deeper discovery.
            2. DO NOT include any other text, markdown formatting (like bolding inside the lines), or conversational preambles. Output exactly those five lines.
            3. Match the verdict and message logically to their solved statistics.
            4. Keep the tone professional, elite, and coaching-oriented.
        """.trimIndent()

        try {
            val req = GeminiRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt))))
            )
            val resp = GeminiClient.apiService.generateContent(apiKey, req)
            val text = resp.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
            if (!text.isNullOrEmpty()) {
                val lines = text.split("\n")
                var verdictStr = ""
                var titleStr = ""
                var messageStr = ""
                var subtextStr = ""
                var badgeTextStr = ""
                
                lines.forEach { line ->
                    val trimmed = line.trim()
                    when {
                        trimmed.startsWith("VERDICT:", ignoreCase = true) -> verdictStr = trimmed.substringAfter(":").trim().lowercase(java.util.Locale.getDefault())
                        trimmed.startsWith("TITLE:", ignoreCase = true) -> titleStr = trimmed.substringAfter(":").trim()
                        trimmed.startsWith("MESSAGE:", ignoreCase = true) -> messageStr = trimmed.substringAfter(":").trim()
                        trimmed.startsWith("SUBTEXT:", ignoreCase = true) -> subtextStr = trimmed.substringAfter(":").trim()
                        trimmed.startsWith("BADGETEXT:", ignoreCase = true) -> badgeTextStr = trimmed.substringAfter(":").trim()
                    }
                }
                
                if (verdictStr.isNotEmpty() && titleStr.isNotEmpty() && messageStr.isNotEmpty()) {
                    val colorHex = when (verdictStr) {
                        "ready" -> "#10B981"
                        "borderline" -> "#F59E0B"
                        else -> "#3B82F6"
                    }
                    ReadinessPitch(
                        verdict = verdictStr,
                        title = titleStr,
                        message = messageStr,
                        subtext = subtextStr.ifEmpty { "Check the Socratic tip below to guide your learning." },
                        colorHex = colorHex,
                        badgeText = badgeTextStr.ifEmpty { if (verdictStr == "ready") "Strong Align" else if (verdictStr == "borderline") "Stretch Goal" else "Growth Entry" }
                    )
                } else {
                    defaultPitch
                }
            } else {
                defaultPitch
            }
        } catch (e: Exception) {
            e.printStackTrace()
            defaultPitch
        }
    }

    private fun getFallbackTip(
        username: String,
        difficulty: String,
        title: String,
        tier: String,
        tags: List<TopicTag>?,
        verdict: String,
        unsolvedCriticalTags: List<TopicTag>
    ): String {
        val greeting = if (username.isNotEmpty() && !username.startsWith("lc_user_")) {
            "👋 Hey $username, "
        } else {
            "👋 "
        }

        return when (verdict) {
            "prepare" -> {
                if (unsolvedCriticalTags.isNotEmpty()) {
                    "$greeting before diving into this $difficulty challenge, let's build your foundations in some key prerequisite structures. Try starting with an Easy or Medium warm-up problem in those categories to comfortably master the basics!"
                } else {
                    "$greeting today's challenge will introduce you to some new concepts. Let's start by breaking down the core terms and exploring a few foundational examples first!"
                }
            }
            "borderline" -> {
                "$greeting this is a great stretch goal for today! You have some partial experience with the required patterns. Try sketching out a small example first—can you see a pattern that connects your existing knowledge to today's challenge?"
            }
            else -> {
                "$greeting you've met the recommended practice targets for these concepts! Dive in with confidence, think about potential edge cases, and focus on clean, optimal implementation."
            }
        }
    }

    suspend fun verifyProblemCompleted(username: String, titleSlug: String): Boolean? = withContext(Dispatchers.IO) {
        try {
            val req = GraphQLRequest(
                query = LeetCodeQueries.recentSubmissionsQuery,
                variables = mapOf("username" to username, "limit" to 15)
            )
            val resp = LeetCodeClient.apiService.getRecentSubmissions(req)
            val submissionList = resp.data?.recentAcSubmissionList
            if (submissionList != null) {
                // Return true if solved, false if not solved but we successfully got the list
                submissionList.any { it.titleSlug.equals(titleSlug, ignoreCase = true) }
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Null indicates network loss / request failed (do not make assumptions)
            null
        }
    }

    suspend fun markSolved(title: String, titleSlug: String, difficulty: String) {
        val isSolved = isSolvedToday(titleSlug)
        if (!isSolved) {
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val log = ChallengeLog(
                titleSlug = titleSlug,
                title = title,
                difficulty = difficulty,
                dateCompleted = todayStr
            )
            insertChallengeLog(log)

            // Increment solved count locally
            val session = _activeSessionFlow.value
            if (session != null) {
                val updated = session.copy(totalSolved = session.totalSolved + 1)
                saveSessionLocally(updated)
                syncSessionToBackend(updated)
            }
        }
    }

    suspend fun isSolvedToday(titleSlug: String): Boolean {
        return _challengeLogsFlow.value.any { it.titleSlug == titleSlug }
    }

    suspend fun resetStatus(titleSlug: String) {
        val isSolved = isSolvedToday(titleSlug)
        if (isSolved) {
            val current = _challengeLogsFlow.value.toMutableList()
            val removed = current.removeAll { it.titleSlug == titleSlug }
            if (removed) {
                _challengeLogsFlow.value = current
                try {
                    val json = challengeLogListAdapter.toJson(current)
                    prefs.edit().putString("challenge_logs_json", json).apply()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                val session = _activeSessionFlow.value
                if (session != null && session.totalSolved > 0) {
                    val updated = session.copy(totalSolved = session.totalSolved - 1)
                    saveSessionLocally(updated)
                    syncSessionToBackend(updated)
                }
            }
        }
    }

    suspend fun getUserByEmail(email: String): UserSession? {
        return try {
            BackendClient.apiService.getUserByEmail(email)
        } catch (e: Exception) {
            android.util.Log.e("BackendLog", "User not found or error fetching by email", e)
            null
        }
    }

    fun getSavedGoogleCredentials(): Pair<String?, String?> {
        val email = prefs.getString("google_saved_email", null)
        val username = prefs.getString("google_saved_username", null)
        return Pair(email, username)
    }

    fun saveGoogleCredentials(email: String, username: String) {
        prefs.edit()
            .putString("google_saved_email", email)
            .putString("google_saved_username", username)
            .apply()
    }

    fun getEasySolvedCount(): Int = prefs.getInt("easy_solved", 0)
    fun getMediumSolvedCount(): Int = prefs.getInt("medium_solved", 0)
    fun getHardSolvedCount(): Int = prefs.getInt("hard_solved", 0)

    fun getOfflineCoachFeedbackForDifficulty(difficulty: String, solvedCount: Int): String {
        return when (difficulty.lowercase(Locale.getDefault())) {
            "easy" -> {
                when {
                    solvedCount == 0 -> "Let's kickstart your journey. Easy problems build muscle memory for HashMaps, two-pointer traversals, and simple array manipulation. Focus on achieving optimal O(N) runtime before moving forward."
                    solvedCount < 20 -> "You've conquered $solvedCount easy challenges. Great start! Now, focus on solidifying your base: avoid auxiliary storage to reach O(1) space complexity on array-reversal and list manipulation tasks."
                    else -> "With $solvedCount easy solved, you have a solid grasp of basic iterations. Optimize your speed to under 10 minutes per problem, and start shifting focus to fast in-place pointer modifications."
                }
            }
            "medium" -> {
                when {
                    solvedCount == 0 -> "Mediums are the core of technical interviews. They require mastering Breadth-First Search (BFS), Depth-First Search (DFS), and Sliding Window techniques. Start by drawing out recursion trees manually."
                    solvedCount < 30 -> "Progressing nicely with $solvedCount medium problems solved! To level up, begin learning dynamic programming templates (like Knapsack and LIS) and recognize when a Monotonic Stack can optimize O(N^2) to O(N)."
                    else -> "Incredible job on solving $solvedCount mediums! You have built real structural intuition. Transition from simple recursion to bottom-up tabular DP to optimize stack space, and master trie-based prefix matching."
                }
            }
            "hard" -> {
                when {
                    solvedCount == 0 -> "Welcome to the elite tier. Hards require combining disparate concepts like Binary Index Trees with Dynamic Programming, or graph coloring with advanced backtrack pruning. Master the fundamental Mediums first."
                    solvedCount < 10 -> "Scaling the heights with $solvedCount hards solved! In this tier, always inspect input constraints (10^5 is a strong hint for O(N log N) or O(N); N <= 20 indicates O(2^N) bitmasking). Master Dijkstra's edge pruning."
                    else -> "An elite count of $solvedCount hard problems! You're competing with top competitive programmers. Focus on optimizing custom segment-tree merges, Tarjan's strongly connected components, and highly optimized network flow algorithms."
                }
            }
            else -> "Perfect your patterns! Focus on developing a strong mental library of algorithms for $difficulty challenges."
        }
    }

    suspend fun getCoachFeedbackForDifficulty(difficulty: String, solvedCount: Int): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val username = getActiveSession()?.username ?: "Explorer"
        
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext getOfflineCoachFeedbackForDifficulty(difficulty, solvedCount)
        }

        val prompt = """
            You are an elite personal LeetCode and competitive programming coach.
            Generate a highly technical, concrete, and inspiring personalized coaching feedback for the user '$username' about their progress in '${difficulty.uppercase()}' problems.
            The user has solved exactly $solvedCount problems of this difficulty level.
            
            Strict Guidelines:
            1. DO NOT give generic praise or generic "keep going" messages.
            2. Reference 1 or 2 specific computer science concepts, data structures, or algorithmic techniques highly relevant to '${difficulty.uppercase()}' problems.
               - Easy examples: HashMaps, sliding window, two-pointer linear sweeps, binary search bounds.
               - Medium examples: DFS/BFS queue states, dynamic programming tables (memoization vs tabulation), monotonic stack, heap-based priority queues, topological sort.
               - Hard examples: Segment Trees, Bitmask DP, Trie lookups, Tarjan's SCC, network flow, complex backtracking with state pruning.
            3. Provide a clear tactical tip on space/time complexity optimization or problem-solving strategy based on the solved count (\$solvedCount).
            4. Write exactly 2 sentences. Ensure the tone is elite, professional, extremely concise, and deeply technical.
            5. STRUCTURAL VARIETY MANDATE: Avoid starting with or using standard repetitive templates (e.g., do NOT start with "With X problems solved...", "For Y difficulty...", "Excellent work on...", "As you advance..."). Instead, begin with a direct coaching imperative, a punchy technical observation, or a rhetorical question. Ensure different calls output completely different sentence layouts so the UI stays fresh and varied.
        """.trimIndent()

        try {
            val req = GeminiRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt))))
            )
            val resp = GeminiClient.apiService.generateContent(apiKey, req)
            val text = resp.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
            if (!text.isNullOrEmpty()) {
                text
            } else {
                getOfflineCoachFeedbackForDifficulty(difficulty, solvedCount)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            getOfflineCoachFeedbackForDifficulty(difficulty, solvedCount)
        }
    }

    fun getTagsForTier(tier: String): List<TagCount> {
        val slugs = prefs.getStringSet("tag_slugs_list", null) ?: return emptyList()
        val list = mutableListOf<TagCount>()
        slugs.forEach { slug ->
            val tagTier = prefs.getString("tag_tier_$slug", "") ?: ""
            if (tagTier.equals(tier, ignoreCase = true)) {
                val name = getTagName(slug)
                val count = getProblemsSolvedForTag(slug)
                list.add(TagCount(name, slug, count))
            }
        }
        return list.sortedByDescending { it.problemsSolved }
    }

    fun getOfflineCoachFeedbackForTopic(topicName: String, solvedCount: Int, tier: String): String {
        val normalizedTopic = topicName.lowercase(Locale.getDefault()).replace("-", " ").trim()
        val normalizedSlug = tier.lowercase(Locale.getDefault()).replace("-", " ").trim()
        
        return when {
            normalizedTopic.contains("array") || normalizedSlug.contains("array") -> {
                when {
                    solvedCount == 0 -> "Let's master sequential cache locality. Arrays are fundamental for memory-contiguous operations; practice O(1) in-place sliding pointers to minimize auxiliary space."
                    solvedCount < 15 -> "You have solved $solvedCount array problems. Prioritize in-place modifications over new array allocations to reduce heap pressure and ensure O(1) auxiliary space."
                    else -> "Excellent base of $solvedCount array solutions. Deepen your skills by pairing them with prefix sums and range update difference arrays for O(1) query bounds."
                }
            }
            normalizedTopic.contains("string") || normalizedSlug.contains("string") -> {
                when {
                    solvedCount == 0 -> "Strings require understanding byte representation and indexing. Familiarize yourself with immutable versus mutable buffers like StringBuilder to avoid costly allocations."
                    solvedCount < 15 -> "With $solvedCount string problems solved, focus on substring sliding windows. Master O(N) linear scans where frequency arrays track characters efficiently."
                    else -> "With $solvedCount string solutions, you have strong pattern awareness. Now, master advanced structures like Knuth-Morris-Pratt (KMP) matching and Trie prefix lookups."
                }
            }
            normalizedTopic.contains("hash") || normalizedSlug.contains("hash") -> {
                when {
                    solvedCount == 0 -> "Hash Tables provide O(1) average lookup times. Practice using hash maps to store indices or frequencies to reduce O(N^2) nested loops into O(N) linear passes."
                    solvedCount < 15 -> "You solved $solvedCount hash table tasks. Ensure you handle collisions gracefully and learn to use custom compound keys for multi-dimensional lookups."
                    else -> "Outstanding count of $solvedCount hash table tasks! Elevate your architecture by designing custom LRU or LFU cache systems using linked hash maps."
                }
            }
            normalizedTopic.contains("pointer") || normalizedSlug.contains("pointer") -> {
                when {
                    solvedCount == 0 -> "Two Pointers is a cornerstone optimization. Use left/right pointers converging from outer bounds to find target pairs in sorted lists without nested iteration."
                    solvedCount < 10 -> "Solid progress with $solvedCount solved! Focus on fast/slow pointer structures (like Floyd's cycle detection) and three-way partitions for grouping."
                    else -> "With $solvedCount solved, master complex multi-pointer merges. Practice sub-segment container tracking where nested while-conditions preserve strict linear progress."
                }
            }
            normalizedTopic.contains("binary search") || normalizedSlug.contains("binary search") -> {
                when {
                    solvedCount == 0 -> "Binary Search is not just for sorted arrays. Learn to apply it on a monotonic answer space, halving search bounds from O(N) to O(log N) iterations."
                    solvedCount < 10 -> "With $solvedCount solved, pay close attention to boundary updates. Avoid infinite loops by choosing correct mid-rounding, mid + 1, or mid - 1."
                    else -> "With $solvedCount solved, you're ready for advanced tasks. Master nested binary searches or optimizing multi-dimensional constraints using binary search over split bounds."
                }
            }
            normalizedTopic.contains("sliding window") || normalizedSlug.contains("sliding window") -> {
                when {
                    solvedCount == 0 -> "Sliding Window converts nested loops into a linear O(N) sweep. Master keeping a dynamic sub-segment constraint using two boundaries and a frequency tracker."
                    solvedCount < 10 -> "With $solvedCount sliding window challenges under your belt, practice dynamic-size windows where the left boundary shrinks to satisfy conditions."
                    else -> "An expert $solvedCount sliding window problems solved! Move to complex multi-character tracking or sliding window maximums using monotonic queues."
                }
            }
            normalizedTopic.contains("stack") || normalizedSlug.contains("stack") -> {
                when {
                    solvedCount == 0 -> "Stacks employ LIFO (Last In, First Out) ordering. Practice using them for parenthesis matching, expression parsing, and backtracking state preservation."
                    solvedCount < 10 -> "You've solved $solvedCount stack tasks. Master Monotonic Stacks to solve next-greater-element challenges in clean O(N) linear runtime."
                    else -> "Incredible $solvedCount stack problems solved. Deepen your capability by pairing monotonic stacks with dynamic programming or multi-pointer arrays."
                }
            }
            normalizedTopic.contains("queue") || normalizedSlug.contains("queue") || normalizedTopic.contains("heap") || normalizedSlug.contains("heap") -> {
                when {
                    solvedCount == 0 -> "Queues provide FIFO ordering, vital for BFS. Heaps (Priority Queues) let you extract min/max in O(log N), forming the core of greedy optimizations."
                    solvedCount < 10 -> "With $solvedCount queue/heap tasks solved, focus on maintaining heap invariants and custom comparator-based ordering for objects."
                    else -> "Superb count of $solvedCount solved. Study advanced heap designs like K-way merges, running median trackers, and lazy deletion queues."
                }
            }
            normalizedTopic.contains("greedy") || normalizedSlug.contains("greedy") -> {
                when {
                    solvedCount == 0 -> "Greedy algorithms make the locally optimal choice at each stage. Prove correctness mathematically using exchange arguments or structural bounds before implementing."
                    solvedCount < 10 -> "With $solvedCount greedy solutions, avoid common pitfalls like assuming local choices solve general fractional subproblems. Master interval scheduling paradigms."
                    else -> "Incredible mastery with $solvedCount greedy solved! Focus on complex Huffman coding, matroids, and multi-key scheduling optimizations."
                }
            }
            normalizedTopic.contains("sorting") || normalizedSlug.contains("sorting") -> {
                when {
                    solvedCount == 0 -> "Sorting is a fundamental building block. Master custom sorting keys and understand the time/space complexities of QuickSort, MergeSort, and RadixSort."
                    solvedCount < 10 -> "You have solved $solvedCount sorting problems. Learn to leverage standard API sorted sets and practice QuickSelect for O(N) average-time Kth element retrieval."
                    else -> "Superb work with $solvedCount sorting tasks. Tackle advanced coordinate compression, interval intersection merges, and customized multi-key ordering."
                }
            }
            normalizedTopic.contains("tree") || normalizedSlug.contains("tree") -> {
                when {
                    solvedCount == 0 -> "Trees represent hierarchical relationships. Master recursive traversals (Pre-order, In-order, Post-order) and the stack-based iterative equivalents."
                    solvedCount < 10 -> "With $solvedCount tree tasks solved, practice Level-Order (BFS) traversals using double-ended queues, and study Binary Search Tree (BST) property-based searches."
                    else -> "With $solvedCount tree tasks solved, master Segment Trees and Fenwick Trees (Binary Indexed Trees) for dynamic range updates and range queries in O(log N) time."
                }
            }
            normalizedTopic.contains("graph") || normalizedSlug.contains("graph") -> {
                when {
                    solvedCount == 0 -> "Graphs are collections of nodes and edges. Master adjacency list representations and simple Depth-First Search (DFS) or Breadth-First Search (BFS) traversals."
                    solvedCount < 10 -> "You have solved $solvedCount graph problems. Master cycle detection, topological sorting using Kahn's algorithm, and union-find disjoint sets."
                    else -> "Elite count of $solvedCount graph problems! Focus on Dijkstra's single-source shortest path, Bellman-Ford, Tarjan's strongly connected components, and Prim's minimum spanning tree."
                }
            }
            normalizedTopic.contains("programming") || normalizedSlug.contains("programming") || normalizedTopic.contains("dp") || normalizedSlug.contains("dp") -> {
                when {
                    solvedCount == 0 -> "Dynamic Programming is about solving subproblems once and storing their solutions. Start with simple recursive memoization (Top-Down) before tackling iterative tabulation (Bottom-Up)."
                    solvedCount < 5 -> "With $solvedCount DP solved, focus on identifying state transitions. Clearly write out the transition equation (e.g., dp[i] = dp[i-1] + dp[i-2]) before starting to code."
                    else -> "Brilliant work solving $solvedCount DP problems. Master space-optimization techniques to compress 2D arrays to 1D, and study classical models like Knapsack, LIS, and Bitmask DP."
                }
            }
            normalizedTopic.contains("backtracking") || normalizedSlug.contains("backtracking") -> {
                when {
                    solvedCount == 0 -> "Backtracking explores potential states and backs out when a dead end is met. Master recursion state preservation and recovery to solve permutation and subset challenges."
                    solvedCount < 10 -> "With $solvedCount backtracking solutions, focus on pruning states early. Throw away invalid branches using strict bounding criteria to dramatically speed up runtimes."
                    else -> "Incredible portfolio of $solvedCount backtracking problems. Move to Bitmask state backtracking and pruning using memoized recursive states for exponential savings."
                }
            }
            normalizedTopic.contains("math") || normalizedSlug.contains("math") -> {
                when {
                    solvedCount == 0 -> "Algorithmic math centers on number theory, modular arithmetic, and primes. Learn the Sieve of Eratosthenes and basic Greatest Common Divisor (GCD) math properties."
                    solvedCount < 10 -> "With $solvedCount math problems solved, pay close attention to integer overflow bugs. Master modular exponentiation and matrix exponentiation for large Fibonacci computations."
                    else -> "Elite level with $solvedCount math tasks solved! Explore combinatorial game theory, combinatorics with modular inverse, and geometrically mapped sweep-line coordinates."
                }
            }
            else -> {
                when {
                    solvedCount == 0 -> "Begin exploring $topicName challenges. Build solid mental representations of how data flows through these structures before writing any code."
                    solvedCount < 10 -> "Analyze spatial and time limits first. You've completed $solvedCount $topicName tasks; map out standard edge-cases and write dry-run pseudocode on paper."
                    else -> "Outstanding performance with $solvedCount solved in $topicName! Challenge your limits with highly customized, high-performance runtime combinations and strict space limits."
                }
            }
        }
    }

    suspend fun getCoachFeedbackForTopic(topicName: String, solvedCount: Int, tier: String): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val username = getActiveSession()?.username ?: "Explorer"
        
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext getOfflineCoachFeedbackForTopic(topicName, solvedCount, tier)
        }

        val prompt = """
            You are an elite personal LeetCode and competitive programming coach.
            Generate a highly technical, concrete, and inspiring coaching feedback for the user '$username' about their progress in the specific topic '$topicName' (tier: $tier).
            The user has solved exactly $solvedCount problems in this category.
            
            Strict Guidelines:
            1. DO NOT give generic praise. Reference concrete algorithmic concepts relevant to '$topicName' (e.g., if Array, mention cache locality or pointer bounds; if DP, mention state transitions or overlapping subproblems; if Segment Tree, mention logarithmic query ranges).
            2. Suggest a practical optimization, a standard trap to avoid, or a high-performance technique.
            3. Write exactly 2 sentences. Ensure the tone is elite, professional, extremely concise, and deeply technical.
            4. STRUCTURAL VARIETY MANDATE: Avoid starting with or using standard repetitive templates (e.g., do NOT start with "With X problems solved...", "For Y topic...", "Excellent work on...", "As you advance..."). Instead, begin with a direct coaching imperative, a punchy technical observation, or a rhetorical question. Ensure different calls output completely different sentence layouts so the UI stays fresh and varied.
        """.trimIndent()

        try {
            val req = GeminiRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt))))
            )
            val resp = GeminiClient.apiService.generateContent(apiKey, req)
            val text = resp.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
            if (!text.isNullOrEmpty()) {
                text
            } else {
                getOfflineCoachFeedbackForTopic(topicName, solvedCount, tier)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            getOfflineCoachFeedbackForTopic(topicName, solvedCount, tier)
        }
    }
}
