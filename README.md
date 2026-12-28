# LeetCompanion

A personalized Android LeetCode companion built with Kotlin, Jetpack Compose, Firebase Auth, a Django REST backend, and Gemini AI to track consistency and generate tailored readiness assessments and Socratic coding tips.

## Setup

### 1. Environment Variables
Copy `.env.example` to `.env` (already listed in `.gitignore`) and fill in your values:

```properties
GEMINI_API_KEY=your_gemini_api_key
BACKEND_BASE_URL=http://10.0.2.2:8000/api/
```

Choose `BACKEND_BASE_URL` based on where the app runs (must end with `/`):
- **Android Emulator:** `http://10.0.2.2:8000/api/`
- **Physical phone (same Wi-Fi):** Run your backend on `0.0.0.0:8000` and use `http://<YOUR_LAN_IP>:8000/api/`
- **Cloud emulator / remote testing:** Expose your local server with a tunnel (e.g., `ngrok http 8000`) or use a deployed `https://<YOUR_HOST>/api/` URL

### 2. Firebase Configuration
`app/google-services.json` is gitignored for safety. Before building, create a Firebase project with Authentication enabled (Google Sign-In), register the Android package name from `app/build.gradle.kts`, and place the downloaded `google-services.json` inside `app/`.

### 3. Backend (Optional / Separate Service)
The `backend/` folder contains the Django REST API endpoints (`login`, `users`, `users/by-email/<email>`, `users/<username>`, `login-history`). Run your Django project locally or deploy it separately, then point `BACKEND_BASE_URL` in `.env` to it.

### 4. Security Notes
- Never commit `.env`, `local.properties`, `app/google-services.json`, or any `.jks`/`.keystore` files.
- Release builds use `System.getenv("KEYSTORE_PATH")`, `STORE_PASSWORD`, and `KEY_PASSWORD`.
- HTTP body logging is enabled only when `BuildConfig.DEBUG` is true.
