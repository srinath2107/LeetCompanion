package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale

sealed interface DccUiState {
    object Loading : DccUiState
    data class Success(val activeDcc: ActiveDCC, val isSolved: Boolean) : DccUiState
    data class Error(val message: String) : DccUiState
}

data class ReadinessPitch(
    val verdict: String, // "ready", "borderline", "prepare"
    val title: String,
    val message: String,
    val subtext: String,
    val colorHex: String,
    val badgeText: String
)

class LeetCompanionViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LeetCompanionRepository(application)
    private val connectivityManager = application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    // Dynamic state representing internet connectivity
    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    // Flow representing current login user session
    val userSession: StateFlow<UserSession?> = repository.activeSessionFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Challenge log flows (for historical tracking)
    val challengeLogs: StateFlow<List<ChallengeLog>> = repository.challengeLogsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _dccState = MutableStateFlow<DccUiState>(DccUiState.Loading)
    val dccState: StateFlow<DccUiState> = _dccState.asStateFlow()

    private val _aiTipState = MutableStateFlow<String>("")
    val aiTipState: StateFlow<String> = _aiTipState.asStateFlow()

    private val _readinessPitchState = MutableStateFlow<ReadinessPitch?>(null)
    val readinessPitchState: StateFlow<ReadinessPitch?> = _readinessPitchState.asStateFlow()

    private val _isGeneratingTip = MutableStateFlow(false)
    val isGeneratingTip: StateFlow<Boolean> = _isGeneratingTip.asStateFlow()

    private val _isSyncingStats = MutableStateFlow(false)
    val isSyncingStats: StateFlow<Boolean> = _isSyncingStats.asStateFlow()

    // Screen Routing Model (Internal State)
    private val _currentScreen = MutableStateFlow(Screen.LOGIN)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    // Form states
    var loginUsername = MutableStateFlow("")
        private set
    var loginPassword = MutableStateFlow("")
        private set

    enum class Screen {
        LOGIN, DASHBOARD, ABOUT_ME
    }

    fun navigateTo(screen: Screen) {
        _currentScreen.value = screen
    }

    init {
        // Initial online capability check
        val activeNet = connectivityManager.activeNetwork
        val caps = connectivityManager.getNetworkCapabilities(activeNet)
        _isOnline.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        // Dynamic network active listener registration
        try {
            val netRequest = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(netRequest, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOnline.value = true
                    // Auto-sync stats and challenge verification when network comes back online
                    refreshWholePage()
                }

                override fun onLost(network: Network) {
                    _isOnline.value = false
                }
            })
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Automatically route logged in user to Dashboard on launch
        viewModelScope.launch {
            var loggedAccessOnStart = false
            userSession.collect { session ->
                if (session != null && session.isLoggedIn) {
                    _currentScreen.value = Screen.DASHBOARD
                    // Auto-load daily challenge
                    loadDailyChallengeAndPreferences()
                    if (!loggedAccessOnStart) {
                        loggedAccessOnStart = true
                        repository.logUserAccess(session.username, "Auto-Login")
                    }
                } else {
                    _currentScreen.value = Screen.LOGIN
                }
            }
        }
    }

    // Attempt Sign-in
    fun onSignInClicked(onSuccess: () -> Unit, onError: (String) -> Unit) {
        val username = loginUsername.value.trim()

        if (username.isEmpty()) {
            onError("Username cannot be empty")
            return
        }

        viewModelScope.launch {
            try {
                _isSyncingStats.value = true
                
                // CRITICAL VALIDATION: Verify if the LeetCode profile actually exists first
                if (_isOnline.value) {
                    val userExists = repository.verifyUserExists(username)
                    if (!userExists) {
                        _isSyncingStats.value = false
                        onError("LeetCode username '$username' does not exist! Please check spelling.")
                        return@launch
                    }
                }

                // We authenticate locally but fetch active stats from LeetCode GraphQL
                repository.signIn(
                    username = username,
                    timezone = "Asia/Kolkata", // Default timezone matching prompt
                    capabilityTier = "INTERMEDIATE", // Default
                    notificationWindow = "EVENING" // Default
                )
                repository.logUserAccess(username, "Username")
                _isSyncingStats.value = false
                _currentScreen.value = Screen.DASHBOARD
                onSuccess()
                loadDailyChallengeAndPreferences()
            } catch (e: Exception) {
                _isSyncingStats.value = false
                onError(e.localizedMessage ?: "Network/Authentication error")
            }
        }
    }

    // Social Login buttons behavior
    fun onSocialLoginClicked(providerName: String, username: String, onSuccess: () -> Unit) {
        val finalUsername = username.trim().ifEmpty { "lc_user_${providerName.lowercase()}" }
        viewModelScope.launch {
            _isSyncingStats.value = true
            repository.signIn(
                username = finalUsername,
                timezone = "Asia/Kolkata",
                capabilityTier = "INTERMEDIATE",
                notificationWindow = "EVENING"
            )
            repository.logUserAccess(finalUsername, "Google")
            _isSyncingStats.value = false
            _currentScreen.value = Screen.DASHBOARD
            onSuccess()
            loadDailyChallengeAndPreferences()
        }
    }

    // Refresh profile statistics from LeetCode GraphQL API
    fun refreshStats() {
        val session = userSession.value ?: return
        viewModelScope.launch {
            _isSyncingStats.value = true
            repository.refreshUserStats(session.username)
            _isSyncingStats.value = false
        }
    }

    // Refresh everything on the page: profile stats, challenge status, and verify if solved on LeetCode
    fun refreshWholePage() {
        val session = userSession.value ?: return
        viewModelScope.launch {
            _isSyncingStats.value = true
            
            // 1. Fetch daily challenge and check if completed on LeetCode
            val dcc = repository.fetchDailyChallenge()
            if (dcc != null) {
                val verifiedCompleted = repository.verifyProblemCompleted(session.username, dcc.question.titleSlug)
                when (verifiedCompleted) {
                    true -> {
                        repository.markSolved(
                            title = dcc.question.title,
                            titleSlug = dcc.question.titleSlug,
                            difficulty = dcc.question.difficulty
                        )
                    }
                    false -> {
                        // Successfully verified that user hasn't solved it yet, clear local DB mock state
                        repository.resetStatus(dcc.question.titleSlug)
                    }
                    null -> {
                        // Network error / offline check failed, preserve local state to prevent false negatives
                    }
                }
                val isSolvedNow = repository.isSolvedToday(dcc.question.titleSlug)
                _dccState.value = DccUiState.Success(dcc, isSolvedNow)
                fetchAiTip(dcc.question)
            } else {
                // Fallback attempt
                loadDailyChallengeAndPreferences()
            }
            
            // 2. Sync general stats
            repository.refreshUserStats(session.username)
            
            _isSyncingStats.value = false
        }
    }

    // Update settings (timezone, capability, optimal hour window)
    fun updateUserPreferences(capability: String, window: String, timezone: String) {
        viewModelScope.launch {
            repository.updatePreferences(capability, window, timezone)
            // Re-generate AI advice when capability changes!
            regenerateAiMessage()
        }
    }

    // Refetches today's Daily Coding Challenge from LeetCode GraphQL
    fun loadDailyChallengeAndPreferences() {
        val session = userSession.value
        viewModelScope.launch {
            _dccState.value = DccUiState.Loading
            val dcc = repository.fetchDailyChallenge()
            if (dcc != null) {
                if (session != null) {
                    val verifiedCompleted = repository.verifyProblemCompleted(session.username, dcc.question.titleSlug)
                    when (verifiedCompleted) {
                        true -> {
                            repository.markSolved(
                                title = dcc.question.title,
                                titleSlug = dcc.question.titleSlug,
                                difficulty = dcc.question.difficulty
                            )
                        }
                        false -> {
                            repository.resetStatus(dcc.question.titleSlug)
                        }
                        null -> {
                            // Offline: keep existing state
                        }
                    }
                }
                val isSolved = repository.isSolvedToday(dcc.question.titleSlug)
                _dccState.value = DccUiState.Success(dcc, isSolved)
                fetchAiTip(dcc.question)
            } else {
                // Fallback problem if network fails or mock problem is needed
                val fallbackDcc = ActiveDCC(
                    date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date()),
                    link = "/problems/two-sum",
                    question = DCCQuestion(
                        questionFrontendId = "1",
                        title = "Two Sum",
                        titleSlug = "two-sum",
                        difficulty = "Easy",
                        content = "Given an array of integers nums and an integer target...",
                        topicTags = listOf(
                            TopicTag("Array", "array"),
                            TopicTag("Hash Table", "hash-table")
                        )
                    )
                )
                val isSolved = repository.isSolvedToday(fallbackDcc.question.titleSlug)
                _dccState.value = DccUiState.Success(fallbackDcc, isSolved)
                fetchAiTip(fallbackDcc.question)
            }
        }
    }

    // Obtain customized study prompt from Gemini
    private suspend fun fetchAiTip(question: DCCQuestion) {
        _isGeneratingTip.value = true
        _readinessPitchState.value = null // Reset pitch state so we compute fresh heuristic first and load fresh Gemini assessment
        val tier = userSession.value?.capabilityTier ?: "INTERMEDIATE"
        val username = userSession.value?.username ?: ""
        
        // Fetch AI Tip (Socratic advice)
        val tip = repository.generateAiTip(username, question.difficulty, question.title, tier, question.topicTags)
        _aiTipState.value = tip
        
        // Fetch/Generate personalized Readiness Pitch from Gemini!
        val pitch = repository.generateReadinessPitch(username, question.difficulty, question.title, tier, question.topicTags)
        _readinessPitchState.value = pitch
        
        _isGeneratingTip.value = false
    }

    // Forces regeneration of the AI Study Cues (e.g. on manual trigger or setting updates)
    fun regenerateAiMessage() {
        val currentState = _dccState.value
        if (currentState is DccUiState.Success) {
            viewModelScope.launch {
                _isGeneratingTip.value = true
                fetchAiTip(currentState.activeDcc.question)
            }
        }
    }

    // Solve Button active logic
    fun solveCurrentChallenge() {
        val currentState = _dccState.value
        if (currentState is DccUiState.Success) {
            viewModelScope.launch {
                repository.markSolved(
                    title = currentState.activeDcc.question.title,
                    titleSlug = currentState.activeDcc.question.titleSlug,
                    difficulty = currentState.activeDcc.question.difficulty
                )
                _dccState.value = currentState.copy(isSolved = true)
            }
        }
    }

    // Undo or try again logic
    fun resetCurrentChallenge() {
        val currentState = _dccState.value
        if (currentState is DccUiState.Success) {
            viewModelScope.launch {
                repository.resetStatus(currentState.activeDcc.question.titleSlug)
                _dccState.value = currentState.copy(isSolved = false)
            }
        }
    }

    // Trigger local push notification test (psychology message preview)
    fun triggerDemoNotificationAlert() {
        val currentState = _dccState.value
        if (currentState is DccUiState.Success) {
            val app = getApplication<Application>()
            val problemTitle = currentState.activeDcc.question.title
            val difficulty = currentState.activeDcc.question.difficulty
            val tip = _aiTipState.value.ifEmpty { "Consistency beats local memory! Go conquer this '$problemTitle' today." }
            
            NotificationHelper.triggerLocalPush(
                context = app,
                problemTitle = problemTitle,
                difficulty = difficulty,
                aiTip = tip
            )
        }
    }

    fun getReadinessPitch(tags: List<TopicTag>?): ReadinessPitch {
        // Return Gemini generated pitch if available
        _readinessPitchState.value?.let { return it }

        val problemTags = tags ?: emptyList()
        if (problemTags.isEmpty()) {
            return ReadinessPitch(
                verdict = "borderline",
                title = "Challenge Accepted?",
                message = "This is a great stretch goal. You know most of the concepts—time to level up!",
                subtext = "You might learn something new here.",
                colorHex = "#F59E0B",
                badgeText = "Stretch Goal"
            )
        }

        // Count how many problem topics user has solved
        val matchedCounts = problemTags.map { repository.getProblemsSolvedForTag(it.slug) }
        val solvedCounts = matchedCounts.filter { it > 0 }
        
        val avgSolvedInTags = if (solvedCounts.isNotEmpty()) {
            solvedCounts.sum().toDouble() / solvedCounts.size
        } else {
            0.0
        }

        // Check for unsolved critical prerequisites
        val criticalPrereqs = setOf(
            "graph", "graphs", "union-find", "breadth-first-search", "depth-first-search", 
            "shortest-path", "minimum-spanning-tree", "topological-sort", "dynamic-programming", 
            "tree", "binary-tree", "binary-search-tree", "trie", "segment-tree", "binary-indexed-tree",
            "heap-priority-queue", "backtracking", "recursion", "divide-and-conquer"
        )
        val unsolvedCriticalTags = problemTags.filter { 
            val normalizedSlug = it.slug.lowercase(Locale.getDefault())
            criticalPrereqs.contains(normalizedSlug) && repository.getProblemsSolvedForTag(it.slug) == 0
        }

        return when {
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
            solvedCounts.size == problemTags.size && avgSolvedInTags >= 30 -> {
                ReadinessPitch(
                    verdict = "ready",
                    title = "You're Ready!",
                    message = "You have solid experience with the topics in today's challenge. Give it a shot!",
                    subtext = "Your skills are well-aligned for this problem.",
                    colorHex = "#10B981", // Green
                    badgeText = "Strong Align"
                )
            }
            solvedCounts.size >= problemTags.size * 0.7 && avgSolvedInTags >= 15 -> {
                ReadinessPitch(
                    verdict = "borderline",
                    title = "Challenge Accepted?",
                    message = "This is a great stretch goal. You know most of the concepts—time to level up!",
                    subtext = "You might learn something new here.",
                    colorHex = "#F59E0B", // Amber
                    badgeText = "Stretch Goal"
                )
            }
            else -> {
                ReadinessPitch(
                    verdict = "prepare",
                    title = "Learning Opportunity",
                    message = "This problem will introduce you to new concepts. Perfect for growth!",
                    subtext = "Check the Socratic tip below to guide your learning.",
                    colorHex = "#3B82F6", // Blue
                    badgeText = "Growth Entry"
                )
            }
        }
    }

    fun getAllSavedTags(): List<Pair<String, Int>> {
        val list = mutableListOf<Pair<String, Int>>()
        val slugs = repository.prefs.getStringSet("tag_slugs_list", null) ?: return emptyList()
        slugs.forEach { slug ->
            val count = repository.getProblemsSolvedForTag(slug)
            val name = repository.getTagName(slug)
            list.add(Pair(name, count))
        }
        return list.sortedByDescending { it.second }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _currentScreen.value = Screen.LOGIN
            loginUsername.value = ""
            loginPassword.value = ""
        }
    }

    fun getSavedGoogleCredentials(): Pair<String?, String?> {
        return repository.getSavedGoogleCredentials()
    }

    fun clearGoogleCredentials() {
        repository.clearGoogleCredentials()
    }

    suspend fun getUserByEmail(email: String): UserSession? {
        return repository.getUserByEmail(email)
    }

    fun saveGoogleCredentials(email: String, username: String) {
        repository.saveGoogleCredentials(email, username)
    }

    fun getEasySolvedCount(): Int = repository.getEasySolvedCount()
    fun getMediumSolvedCount(): Int = repository.getMediumSolvedCount()
    fun getHardSolvedCount(): Int = repository.getHardSolvedCount()

    suspend fun getCoachFeedbackForDifficulty(difficulty: String, solvedCount: Int): String {
        return repository.getCoachFeedbackForDifficulty(difficulty, solvedCount)
    }

    fun getTagsForTier(tier: String): List<com.example.data.TagCount> {
        return repository.getTagsForTier(tier)
    }

    suspend fun getCoachFeedbackForTopic(topicName: String, solvedCount: Int, tier: String): String {
        return repository.getCoachFeedbackForTopic(topicName, solvedCount, tier)
    }

    fun clearChallengeLogs() {
        viewModelScope.launch {
            repository.clearChallengeLogs()
        }
    }

    fun insertChallengeLog(title: String, titleSlug: String, difficulty: String) {
        viewModelScope.launch {
            val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            repository.insertChallengeLog(
                ChallengeLog(
                    titleSlug = titleSlug,
                    title = title,
                    difficulty = difficulty,
                    dateCompleted = date,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    val accessLogs: StateFlow<List<AppAccessLog>> = repository.accessLogsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _globalAccessLogs = MutableStateFlow<List<AppAccessLog>>(emptyList())
    val globalAccessLogs: StateFlow<List<AppAccessLog>> = _globalAccessLogs.asStateFlow()

    fun fetchGlobalAccessLogs() {
        repository.fetchGlobalAccessLogs { logs ->
            _globalAccessLogs.value = logs
        }
    }

    fun clearAccessLogs() {
        viewModelScope.launch {
            repository.clearAccessLogs()
        }
    }

    fun logUserAccess(username: String, loginType: String) {
        viewModelScope.launch {
            repository.logUserAccess(username, loginType)
        }
    }
}
