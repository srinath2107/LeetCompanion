package com.example.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LeetCompanionRepository
import com.example.data.TopicTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class LeetNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Re-schedule all alarms when the phone boots up
            NotificationHelper.scheduleAllIntervalAlarms(context)
            return
        }
        
        val alarmName = intent.getStringExtra("ALARM_NAME") ?: "Interval"
        
        // Handle the background alarm event using a coroutine scope
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = LeetCompanionRepository(context)
                val session = repository.getActiveSession()
                
                // Only send notification if user is logged in
                if (session != null && session.isLoggedIn) {
                    val dcc = repository.getCachedDailyChallenge() ?: return@launch
                    val title = dcc.question.title
                    val difficulty = dcc.question.difficulty
                    val titleSlug = dcc.question.titleSlug
                    val topicTags = dcc.question.topicTags
                    
                    if (title.isNotEmpty()) {
                        val isSolved = repository.isSolvedToday(titleSlug)
                        
                        val notificationTitle: String
                        val notificationText: String
                        
                        if (isSolved) {
                            notificationTitle = "🌟 Today's Daily Challenge Conquered!"
                            notificationText = "Amazing job, ${session.username}! You solved '$title' ($difficulty). Keep the consistency alive!"
                        } else {
                            // Compute readiness pitch
                            val problemTags = topicTags ?: emptyList()
                            val matchedCounts = problemTags.map { repository.getProblemsSolvedForTag(it.slug) }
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
                                val normalizedSlug = it.slug.lowercase(Locale.getDefault())
                                criticalPrereqs.contains(normalizedSlug) && repository.getProblemsSolvedForTag(it.slug) == 0
                            }
                            
                            val (pitchTitle, pitchMessage) = when {
                                unsolvedCriticalTags.isNotEmpty() -> {
                                    val names = unsolvedCriticalTags.joinToString(", ") { it.name }
                                    Pair("Learning Opportunity", "This problem requires foundational concepts ($names) that you haven't explored yet.")
                                }
                                solvedCounts.size == problemTags.size && avgSolvedInTags >= 30 -> {
                                    Pair("You're Ready!", "You have solid experience with today's topics. Give it a shot!")
                                }
                                solvedCounts.size >= problemTags.size * 0.7 && avgSolvedInTags >= 15 -> {
                                    Pair("Challenge Accepted?", "This is a great stretch goal. You know most of the concepts—time to level up!")
                                }
                                else -> {
                                    Pair("Learning Opportunity", "This problem will introduce you to new concepts. Perfect for growth!")
                                }
                            }
                            
                            // Retrieve the cached AI tip, or generate fallback if not found
                            val cachedTip = repository.prefs.getString("cached_ai_tip", "") ?: ""
                            val actualTip = if (cachedTip.isNotEmpty()) {
                                cachedTip
                            } else {
                                // Generate fallback tip directly
                                val unsolvedCount = problemTags.count { repository.getProblemsSolvedForTag(it.slug) == 0 }
                                val totalSolvedInTags = problemTags.sumOf { repository.getProblemsSolvedForTag(it.slug) }
                                val greeting = if (session.username.isNotEmpty() && !session.username.startsWith("lc_user_")) {
                                    "👋 Hey ${session.username}, "
                                } else {
                                    "👋 "
                                }
                                val actionText = when (session.capabilityTier.uppercase(Locale.getDefault())) {
                                    "ADVANCED" -> "pushing the limits of your deep algorithmic intuition today"
                                    "INTERMEDIATE" -> "building solid consistency and expanding your problem-solving toolkit today"
                                    else -> "taking comfortable, steady steps to build your core problem-solving foundation"
                                }
                                if (unsolvedCount > 0) {
                                    "$greeting$actionText! There's an unexplored conceptual structure in today's challenge. This is the perfect opportunity to bridge what you already know with sequential references."
                                } else if (totalSolvedInTags > 25) {
                                    "$greeting$actionText! You have solid experience in these conceptual domains, so trust your well-developed patterns."
                                } else {
                                    "$greeting$actionText! Approach this problem with curiosity. Deconstruct the sequence of references carefully."
                                }
                            }
                            
                            notificationTitle = "⏰ LeetCode Coach ($alarmName): $pitchTitle"
                            notificationText = "$pitchMessage\n\nChallenge: $title ($difficulty)\n\nTip: $actualTip"
                        }
                        
                        NotificationHelper.triggerCustomLocalPush(
                            context = context,
                            title = notificationTitle,
                            message = notificationText
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
