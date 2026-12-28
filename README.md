# LeetCompanion(A Working MVP)

LeetCompanion is a native Android app built with Kotlin and Jetpack Compose that helps developers stay consistent with LeetCode's Daily Coding Challenge by comparing today's problem against their actual solved history and generating tailored readiness assessments and implicit Socratic hints.


## How It Works

### 1. Sign-In & Profile Linking
- Users sign in with either their **LeetCode username** or **Google Sign-In** (via Firebase Auth).
- On Google Sign-In, the app maps the user's email to their LeetCode username and caches the session locally in `SharedPreferences` so the dashboard loads quickly even offline.
- Login events and user preferences are synced with a separate Django REST backend (`backend/`) using Retrofit and Moshi.

### 2. Fetching Live LeetCode Data
Using LeetCode's public GraphQL endpoint (`https://leetcode.com/graphql`), the app retrieves three pieces of data for the active user:
1. **User Stats:** Total solved count, global ranking, and per-topic solved counts across fundamental, intermediate, and advanced tags.
2. **Daily Coding Challenge:** Today's question title, difficulty, link, and topic tags.
3. **Recent Accepted Submissions:** Used to check whether the user has already solved today's daily challenge.

### 3. Topic-Depth Readiness Evaluation
Before generating insights, `LeetCompanionRepository` checks the user's solved count for every tag on today's problem against recommended practice thresholds based on topic complexity:
- **Advanced topics** (e.g., Dynamic Programming, Graphs, Trees): higher solved targets (`15–20` problems).
- **Intermediate topics** (e.g., Union-Find, Heap, Sliding Window, Two Pointers, Binary Search, Backtracking): medium targets (`10–12` problems).
- **Foundational topics** (e.g., Hash Table, Stack, Queue, Recursion, Bit Manipulation): lighter targets (`8` problems).
- **Basic topics** (e.g., Array, String, Math, Sorting): starter targets (`6` problems).

It also flags unsolved critical prerequisites (e.g., `0` solved problems in required graph, tree, DP, or search topics). Based on this evaluation, the challenge is categorized as:
- **`ready`** — meets the recommended practice targets for the required topics.
- **`borderline`** — partial coverage; suitable as a stretch goal.
- **`prepare`** — missing critical prerequisites or needs deeper practice first.

### 4. Implicit AI Insights (Gemini)
Using the verdict, user capability tier, and topic-depth comparison, the app calls the Gemini API via `GeminiService` to generate two outputs:
- **Readiness Pitch:** A concise verdict, title, personalized message, action subtext, and badge explaining whether the user is ready, stretching, or building foundations.
- **Socratic Coaching Tip:** A short guiding question matched to the readiness verdict.

Both prompts instruct Gemini to keep guidance **implicit**—never naming the problem's exact topics, data structures, or algorithms—so the discovery process stays intact. If the API key is missing or a network error occurs, the app falls back to local verdict-aware messages.

### 5. Local Cache & Sync
- Active sessions, daily challenge details, cached AI tips, and access logs are persisted locally using `SharedPreferences` (JSON serialized with Moshi) so the app remains responsive between refreshes.
- Profile updates and access history are synced to the external Django REST backend (`login`, `users`, `users/by-email/<email>`, `users/<username>`, and `login-history`).

### 6. Scheduled Reminder Notifications
- `NotificationHelper` and `LeetNotificationReceiver` schedule recurring local reminder alarms and re-register them on device reboot (`BOOT_COMPLETED`).
- When an alarm fires for a logged-in user, the receiver checks the cached daily challenge and whether it was already solved today:
  - If **solved**, it sends a congratulatory streak notification.
  - If **unsolved**, it sends a readiness nudge along with the cached coaching tip (or a local fallback message).

## Architecture Overview

```text
app/src/main/java/com/example/
├── MainActivity.kt               # Compose UI (Login, Dashboard, About Me, Privacy Policy)
├── data/
│   ├── LeetCodeService.kt        # LeetCode GraphQL client & queries
│   ├── BackendService.kt         # Django REST API client (Retrofit + Moshi)
│   ├── GeminiService.kt          # Gemini API client
│   ├── LeetCompanionRepository.kt# Data sync, local cache, readiness targets & AI prompts
│   └── Models.kt                 # Shared data models
└── ui/
    ├── LeetCompanionViewModel.kt # State management (StateFlow) & UI actions
    ├── LeetNotificationReceiver.kt # Background alarm & boot notification handler
    ├── NotificationHelper.kt     # Local notification channels & alarm scheduling
    ├── AnimatedRoboLogo.kt       # Animated logo component
    └── theme/                    # Material 3 colors, typography, and theme

backend/                          # Django REST API (models, serializers, views, URLs)
```

## Configuration Summary
- Environment variables (`GEMINI_API_KEY` and `BACKEND_BASE_URL`) are loaded through the Secrets Gradle Plugin via `.env` (gitignored), with placeholders in `.env.example`.
- Firebase configuration (`app/google-services.json`) is gitignored and supplied per environment.
- HTTP body logging for the backend client is enabled only in debug builds (`BuildConfig.DEBUG`).


As no data available for each user in leetcode , this message is entirely generated on the topics, solved questions from the leetcode.
