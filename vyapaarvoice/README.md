# VyapaarVoice – Smart Business Assistant for Bharat

VyapaarVoice is an Android business assistant built for Indian kirana grocery shop owners, small retailers, and street vendors to manage daily sales, expenses, inventory stock, and customer credit (*udhaar*) using voice commands in **English (`en-IN`)**, **Hindi (`hi-IN`)**, and **Kannada (`kn-IN`)**.

---

## Tech Stack Overview

| Layer | Technology |
| --- | --- |
| **Frontend (Mobile UI)** | Native Android in **Kotlin + Jetpack Compose + Material Design 3** (Adaptive `NavigationBar` & `NavigationRail`, Dark Navy & Deep Violet fintech theme with Teal/Cyan accents) |
| **Backend & Database** | **Firebase Authentication** (Google Sign-In via Jetpack Credential Manager) & **Cloud Firestore** with offline persistence and zero-trust user-scoped security rules (`firestore.rules`) |
| **Voice & Speech** | Android `SpeechRecognizer` (prefers Google's `RecognitionService` on Vivo/OEM devices), `RecognizerIntent` System Voice Dialog fallback, `TextToSpeech`, and deterministic multilingual intent parsing |
| **Container & Artifact Portal** | Multi-stage **Docker** build (JDK 17 + Android SDK 36 + Gradle 9.3.1 builder → Node 22 Alpine runtime serving `/`, `/health`, `/api/architecture`, and APK download on **port 3000**) |
| **External Paid Keys Required** | **None** — runs without any mandatory paid API keys |

---

## Implemented Features (7 Screens)

1. **Dashboard**: Real-time KPIs calculated from stored transactions (Today's Sales, Today's Expenses, Estimated Profit, Pending Customer Credit, Inventory SKUs, Low-Stock Alerts), 7-day Sales Trend chart, Sales vs. Expenses comparison chart, Recent Transactions, Inventory Overview, and Customer Credit Overview.
2. **Voice Assistant**: Prominent microphone button with runtime `RECORD_AUDIO` permission handling (including permanent-denial App Settings shortcut), language selector (`EN`, `HI`, `KN`), live partial & final transcript display, System Voice Prompt automatic fallback for Vivo/OEM compatibility, text command fallback, sample phrase chips, strict non-guessing parser, and a **Confirm & Save / Edit / Cancel** draft card with spoken TTS feedback.
3. **Sales & Expenses**: Filterable ledger with manual sale/expense creation and deletion.
4. **Inventory**: Product catalog with stock steppers, minimum stock alert thresholds, selling prices, low-stock filter, and automatic stock deduction on confirmed sales.
5. **Customers & Pending Payments**: Track *udhaar* balances, add pending credit, record customer payments, and view per-customer ledger history.
6. **Transaction History**: Searchable, type-filterable audit log displaying unique transaction IDs, timestamps, types, quantities, amounts, and descriptions.
7. **Settings**: Shop profile name, default voice language, spoken TTS toggle, load/clear demonstration kirana data (`DEMO`-tagged), and Google Sign-In account controls.

---

## Project Folder Structure

```text
.
├── .dockerignore
├── .env.example
├── .gitignore
├── Dockerfile
├── README.md
├── build.gradle.kts
├── docker-compose.yml
├── firebase-blueprint.json
├── firebase.json
├── firestore.rules
├── firestore.test.js
├── gradle.properties
├── metadata.json
├── settings.gradle.kts
├── docker/
│   └── server.mjs
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
└── app/
    ├── .gitignore
    ├── build.gradle.kts
    ├── google-services.json.example
    ├── proguard-rules.pro
    └── src/
        ├── androidTest/java/com/example/ExampleInstrumentedTest.kt
        ├── test/java/com/example/
        │   ├── ExampleRobolectricTest.kt
        │   ├── ExampleUnitTest.kt
        │   └── VyapaarVoiceFlowTest.kt
        └── main/
            ├── AndroidManifest.xml
            ├── res/
            │   ├── drawable/          # Adaptive icon & hero banner artwork
            │   ├── font/              # Space Grotesk, Plus Jakarta Sans, JetBrains Mono
            │   ├── mipmap-*/          # Launcher icon densities
            │   ├── values/            # strings.xml, colors.xml, themes.xml, firebase_applet_config.xml
            │   └── xml/               # backup_rules.xml, data_extraction_rules.xml
            └── java/com/example/
                ├── MainActivity.kt
                ├── data/
                │   ├── model/Models.kt
                │   └── repository/
                │       ├── BusinessRepository.kt
                │       ├── FirestoreBusinessRepository.kt
                │       └── FirestoreErrorHandler.kt
                ├── domain/VoiceCommandParser.kt
                ├── voice/VoiceEngine.kt
                └── ui/
                    ├── VyapaarApp.kt
                    ├── auth/
                    │   ├── AuthScreen.kt
                    │   └── GoogleSignInHelper.kt
                    ├── components/
                    │   ├── Charts.kt
                    │   └── FintechComponents.kt
                    ├── screens/
                    │   ├── CustomersScreen.kt
                    │   ├── DashboardScreen.kt
                    │   ├── InventoryScreen.kt
                    │   ├── SalesExpensesScreen.kt
                    │   ├── SettingsScreen.kt
                    │   ├── TransactionHistoryScreen.kt
                    │   └── VoiceAssistantScreen.kt
                    ├── theme/
                    │   ├── Color.kt
                    │   ├── Theme.kt
                    │   └── Type.kt
                    └── viewmodel/VyapaarViewModel.kt
```

---

## Prerequisites

- **For Docker Run**: Docker Engine & Docker Compose (`docker compose`)
- **For Native Android Build / Device Run**: Android Studio (or JDK 17 + Android SDK 36 + Gradle 9.3.1) and a physical Android device (recommended for live microphone speech recognition) or emulator
- **No secret API keys required** to build or start the container. (For full Google Sign-In + cloud Firestore sync on a fresh GitHub clone, place your own Firebase `google-services.json` inside `app/`.)

---

## Running with Docker Compose (Port 3000)

The included multi-stage `Dockerfile` runs unit tests, builds the debug Android APK (`app-debug.apk`) without requiring secret keys, and launches the production verification & APK distribution server on **port 3000**.

```bash
# 1. (Optional) Copy environment template
cp .env.example .env

# 2. Build and start VyapaarVoice on port 3000
docker compose up --build -d

# 3. Verify health & access the portal
curl http://localhost:3000/health
# Open http://localhost:3000 in your browser to view stack info and download VyapaarVoice-debug.apk

# 4. Stop the container
docker compose down
```

---

## Running & Testing Locally (Android + Firestore Rules)

```bash
# Compile Android debug app
gradle :app:assembleDebug

# Run JVM unit & end-to-end voice/dashboard flow tests
gradle :app:testDebugUnitTest --tests "com.example.VyapaarVoiceFlowTest" --tests "com.example.ExampleUnitTest"

# Run Firestore security rules tests (with Firebase emulator on port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js

# Run the port 3000 verification portal directly with Node.js (optional)
PORT=3000 node docker/server.mjs
```

---

## Security & Public GitHub Checklist

- `.gitignore` excludes `.env`, `node_modules/`, `build/`, `app/build/`, `*.jks`, `*.keystore`, `debug.keystore`, `debug.keystore.base64`, and `app/google-services.json`.
- `.env.example` and `app/google-services.json.example` contain placeholder values only.
- No hardcoded API keys, private keys, or signing passwords exist in Kotlin/Compose source files.
- `firestore.rules` enforces default-deny and strict owner-only (`request.auth.uid == userId`) access across all user collections.
