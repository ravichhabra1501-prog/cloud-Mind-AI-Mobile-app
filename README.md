# Cloud Mind AI

An Android study studio and syllabus analytics app built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, and **Firebase**. Upload custom course syllabi, track completion and daily study streaks, explore interactive AI & AWS architecture blueprints, study with AI-generated quizzes, flashcards, and reference diagrams, and get fast answers from an integrated AI tutor.

## Features

- **Unified Study Dashboard** — Live course mastery progress, session completion counts, quiz score & time trends, timestamped activity timeline, and AI analysis with key points.
- **Daily Study Streak & Learning Goals** — Real-time consecutive-day streak tracking, rolling 7-day activity strip, customizable daily/weekly/milestone targets synced to Firestore, and 8 unlockable learning milestones.
- **Custom Syllabus Upload & Reference Notes** — Upload PDF, TXT, or Markdown syllabi. Automatically extracts weeks, sessions, labs, key points, interactive diagrams (Flow, Hierarchy, Cycle), and expandable subtopic reference notes.
- **Interactive Practice Quizzes & Active-Recall Flashcards** — Timed quizzes with difficulty selection, module-specific AI quiz generation, performance analysis, and 3D-flipping active-recall flashcards for AWS and Agentic AI concepts.
- **AI & AWS Architecture Blueprints** — Interactive explorer for Serverless RAG, Agentic AI loops, and EventBridge automation with fast AI node explanations.
- **Fast AI Study Tutor** — Context-aware chat tied to your active syllabus with switchable Fast and Deep response modes.
- **Study Planner & Account Sync** — Google Sign-In authentication (via Jetpack Credential Manager), owner-isolated Firebase Firestore sync, dark/light themes, and daily focus schedule reminders.

## Tech Stack

- **UI:** Jetpack Compose, Material 3, Navigation / adaptive layouts
- **Architecture:** MVVM with Kotlin Coroutines & StateFlow
- **Backend & Auth:** Firebase Firestore, Firebase Auth (Google Sign-In via Credential Manager), Firebase App Check
- **AI:** Firebase AI Logic (Gemini models, no hardcoded API key required)
- **Build System:** Gradle 9.3.1, Android Gradle Plugin 9.1.1, Kotlin 2.2.10, KSP 2.3.14 (`minSdk 24`, `compileSdk 36`, `targetSdk 36`)

## Getting Started Locally

### Prerequisites

- **JDK 21** (minimum JDK 17)
- **Android SDK** with API **36** and `platform-tools`
- An Android emulator or physical device connected via USB (`adb devices`)

### Setup & Run

1. Clone the repository:
   ```bash
   git clone https://github.com/ravichhabra1501-prog/cloud-Mind-AI-Mobile-app.git
   cd cloud-Mind-AI-Mobile-app
   ```
2. Place your Firebase Android configuration file at `app/google-services.json`.
3. Ensure `debug.keystore` exists in the project root (or generate one for local testing):
   ```bash
   keytool -genkeypair -v -keystore debug.keystore \
     -storepass android -alias androiddebugkey -keypass android \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -dname "CN=Android Debug,O=Android,C=US"
   ```
   > **Note on Google Sign-In:** Register the SHA-1 and SHA-256 fingerprints of whichever keystore signs your APK in **Firebase Console → Project Settings → Your Android app (`com.aistudio.cloudmind.zxyqpa`)**. Otherwise Google Sign-In will fail with a developer configuration error.
4. Build and launch on your device or emulator:
   ```bash
   ./gradlew :app:installDebug
   adb shell am start -n com.aistudio.cloudmind.zxyqpa/com.example.MainActivity
   ```
   *(On Windows, use `gradlew.bat :app:installDebug`.)*

## Automated GitHub APK Releases

This repository includes a **GitHub Actions** workflow at `.github/workflows/android-release.yml` that builds, 16 KB-aligns, signs (v1+v2+v3), verifies, and publishes `CloudMind-AI.apk` directly to **GitHub Releases**.

### Required GitHub Secrets

In your repository go to **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Required | Description |
| :--- | :--- | :--- |
| `GOOGLE_SERVICES_JSON` | If `app/google-services.json` is not committed | Raw JSON contents of `app/google-services.json` (starting with `{` and ending with `}`). |
| `DEBUG_KEYSTORE_BASE64` | Recommended | Base64-encoded keystore matching the SHA-1 registered in Firebase so Google Sign-In works in the released APK. |

### Publishing a Release

- Go to the **Actions** tab → **Build & Release Android APK** → **Run workflow**, or
- Push a version tag such as `v1.0.0`.

Once finished, download **`CloudMind-AI.apk`** from the repository's **Releases** page.
