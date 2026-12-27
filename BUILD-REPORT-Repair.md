# AH Virtual Phone Farm Manager v0.4.0 — Structure Repair + GitHub APK Build Pipeline

তারিখ: 2026-12-28, Asia/Dhaka
ভিত্তি: `v040-foundation/` (120 ফাইল) — **v0.3.0 ছোঁয়া হয়নি, v040-foundation-ও ছোঁয়া হয়নি**
নতুন কপি: `v040-repaired/` — এই রিপোর্ট সহ 121 ফাইল
Zip: `ahvpf-v040-repaired.zip`

## 1. Phase 1 — Full Source Audit

সম্পূর্ণ directory tree যাচাই করা হয়েছে (নিচে মূল অংশ):

```
AH-Virtual-Phone-Farm/
├── android/                        <- Android Gradle project root (YES)
│   ├── settings.gradle.kts         <- rootProject "AHVirtualPhoneFarmManager", include(":app")
│   ├── build.gradle.kts            <- AGP 8.7.3, Kotlin 2.0.21, Compose plugin, KSP
│   ├── gradle.properties
│   ├── gradlew / gradlew.bat
│   ├── gradle/wrapper/gradle-wrapper.properties  <- Gradle 8.13
│   ├── gradle/wrapper/gradle-wrapper.jar
│   └── app/
│       ├── build.gradle.kts        <- namespace/applicationId com.ah.phonefarm.manager
│       └── src/main/
│           ├── AndroidManifest.xml <- .MainActivity launcher, INTERNET, cleartext (LAN)
│           ├── java/com/ah/phonefarm/manager/  (40 Kotlin ফাইল)
│           │   ├── MainActivity.kt, FarmApp.kt
│           │   ├── data/ (FarmRepositoryImpl, RegionalRepository, local/, remote/)
│           │   ├── di/AppContainer.kt
│           │   ├── domain/ (Models, Rules, RegionalModels, RegionalRules, DemoData)
│           │   └── ui/ (AppNav 6-tab, theme/Theme.kt, dashboard, device,
│           │            regional, server/ConnectionScreen, settings, tasks,
│           │            logs, analytics, automation, scheduler, components)
│           ├── res/drawable/ic_launcher.xml
│           └── (res/values নেই — কোনো @string/@color/@style রেফারেন্স নেই,
│               Theme.kt কোডে Material 3 dark/light scheme বানায়)
│       └── src/test/java/.../domain/
│           ├── Phase1RulesTest.kt, RegionalRulesTest.kt, RulesTest.kt
├── backend/  (FastAPI: app/, migrations/ 0001–0004, tests/, requirements.txt, run.py)
├── docs/     (API.md, API-REGIONAL.md, REGIONAL-SETUP.md, TEST_REPORT*.md)
├── .github/workflows/build-apk.yml
├── README.md, BUILD-REPORT-Phase1.md, .gitignore
```

**আগের ব্যর্থতার কারণ এখানে আর নেই:** আগের v0.2.0 zip-এ Android প্রজেক্ট repo root-এ ছিল
(app/, build.gradle.kts সরাসরি root-এ), তাই `working-directory: android` দিয়ে
খুঁজে পাওয়া যায়নি। v0.4.0-এ Android প্রজেক্ট আসলেই `android/` ফোল্ডারে আছে —
কোনো অনুমান নয়, ফাইল দেখে যাচাই করা।

## 2. Phase 2 — Missing-File Report

| জিনিস | অবস্থা |
|---|---|
| settings.gradle.kts | ✅ আছে (`android/`) |
| Root build.gradle.kts | ✅ আছে |
| App build.gradle.kts | ✅ আছে |
| AndroidManifest.xml | ✅ আছে |
| MainActivity.kt | ✅ আছে |
| Jetpack Compose dependencies | ✅ আছে (Compose BOM 2024.12.01, Material 3, Navigation 2.8.5) |
| Theme.kt | ✅ আছে |
| Navigation (AppNav.kt) | ✅ আছে |
| Data / network modules | ✅ আছে (Retrofit, OkHttp, Room, DataStore, EncryptedSharedPreferences) |
| Unit tests (Android) | ✅ আছে — 3টি test ফাইল, চালানো হয়নি (নিচে দেখুন) |
| Gradle wrapper (gradlew, jar, properties) | ✅ আছে |
| **Missing: কোনো essential Android ফাইল নেই** | — |
| res/values/strings.xml | নেই, কিন্তু দরকারও নেই — কোনো string/color/style resource রেফারেন্স নেই |
| Signing config (Release) | নেই — Debug APK-এর জন্য দরকার নেই; Release পরে যোগ করতে হবে |

কোনো ভুয়া Kotlin ফাইল, খালি ফোল্ডার বা placeholder অ্যাপ বানানো হয়নি। v0.4.0 UI
অপরিবর্তিত রাখা হয়েছে।

## 3. Phase 3 — Repair and Organize

Target layout-এর সঙ্গে আসল সোর্স মিলে গেছে — `android/`, `backend/`, `docs/`,
`.github/workflows/` সবই জায়গামতো আছে। তাই ফোল্ডার সরানো বা ফাইল বানানো লাগেনি।
শুধু workflow ঠিক করা হয়েছে (Phase 5)।

## 4. Phase 4 — Gradle Configuration (যাচাইকৃত, কোনো blind upgrade নয়)

| জিনিস | মান | সামঞ্জস্য |
|---|---|---|
| Gradle wrapper | 8.13 | AGP 8.7.3-এর সঙ্গে সামঞ্জস্যপূর্ণ |
| Android Gradle Plugin | 8.7.3 | Gradle 8.13 + JDK 17-এর সঙ্গে সামঞ্জস্যপূর্ণ |
| Kotlin | 2.0.21 | AGP 8.7.3 + Compose plugin 2.0.21-এর সঙ্গে মিলে |
| KSP | 2.0.21-1.0.28 | Kotlin 2.0.21-এর সঙ্গে মিলে |
| Compose BOM | 2024.12.01 | Kotlin 2.0.21-এর সঙ্গে সামঞ্জস্যপূর্ণ |
| Java | 17 (source/target + jvmTarget) | Workflow-এ Temurin JDK 17 |
| compileSdk / targetSdk | 35 | Workflow-এ `platforms;android-35` ইনস্টল করা হয় |
| minSdk | 26 | — |
| applicationId / namespace | `com.ah.phonefarm.manager` | Manifest, Gradle, সব Kotlin package একই |
| versionCode / versionName | 1 / `0.4.0` | — |

কোনো dependency version বদলানো হয়নি।

## 5. Phase 5 — GitHub Actions Workflow (ঠিক করা হয়েছে)

পুরনো `.github/workflows/build-apk.yml`-এ **আসল 3টি ত্রুটি** ছিল:

1. **Android SDK setup ছিল না** — শুধু `setup-java` ছিল। AGP-র SDK লাগে, তাই
   build SDK না পেয়ে থামত।
2. **আসল Gradle wrapper ব্যবহার হতো না** — `gradle --no-daemon ...` চালানো হতো,
   আর `setup-gradle`-এ `gradle-version: "8.13"` পিন করা ছিল। এখন `./gradlew` চলে।
3. **pull_request trigger ছিল না** — শুধু push + workflow_dispatch ছিল।

নতুন workflow (`.github/workflows/build-apk.yml`):

- Trigger: push (main), pull_request (main), workflow_dispatch ✅
- Checkout, Temurin JDK 17 ✅
- `android-actions/setup-android@v3` দিয়ে Android SDK ✅
- `yes | sdkmanager --licenses` + `platforms;android-35`, `build-tools;35.0.0`,
  `platform-tools` ইনস্টল ✅
- `gradle/actions/setup-gradle@v4` — কোনো pinned version নেই, wrapper ব্যবহার করে ✅
- `chmod +x gradlew`, তারপর `./gradlew --no-daemon testDebugUnitTest` ✅
- `./gradlew --no-daemon assembleDebug` ✅
- Artifact: `ahvpf-v040-debug-apk`, path
  `android/app/build/outputs/apk/debug/app-debug.apk`, `if-no-files-found: error` ✅
- Backend job আলাদা করে pytest, তারপর e2e; Android job `needs: backend` ✅
- YAML syntax যাচাইকৃত ✅

## 6. Phase 6 — Build Verification (আসল ফলাফল, কিছুই বানানো নয়)

| টেস্ট | ফলাফল | কোথায় |
|---|---|---|
| Backend pytest (`pytest -q`, repaired কপিতে) | **53 passed, 0 failed** (5.07s) | এই VM, 2026-12-28 |
| Backend e2e live (`python tests/e2e_live.py`) | **PASS** — /health, 20 devices, task WebSocket completed, disconnect, restart-এ reconnect + history | এই VM, 2026-12-28 |
| Kotlin brace/paren balance (40 ফাইল) | **PASS** — mismatch নেই | এই VM |
| Workflow YAML syntax | **PASS** | এই VM |
| Android unit test (`testDebugUnitTest`) | **চালানো হয়নি — দাবি করা হয়নি** (এই VM-এ Android SDK নেই) | অযাচাইকৃত |
| Android Gradle build / APK | **চালানো হয়নি — দাবি করা হয়নি** (এই VM-এ Android SDK নেই) | অযাচাইকৃত |
| GitHub Actions remote build | **চালানো হয়নি — Muse এই ধাপটি করতে পারে না** (নিচে দেখুন) | অযাচাইকৃত |

## 7. Final Report (সংক্ষেপ)

- **Android project found: YES**
- **Android project root: `android/`**
- **Gradle configuration verified: YES** (ফাইল দেখে; Gradle sync/build চালানো হয়নি)
- **Workflow created: YES** (3টি ত্রুটি ঠিক করে, `build-apk.yml`)
- **Backend tests: 53 passed, e2e PASS** (এই VM-এ নতুন করে চালিয়ে যাচাইকৃত)
- **Android tests: অযাচাইকৃত** (SDK নেই)
- **APK built: NO** — এই VM-এ নয়; GitHub Actions-এ হবে
- **APK path and size: নেই** (বানানো হয়নি বলে দাবি করা হয়নি)

## 8. GitHub-এ আপলোড / বিল্ড — তোমাকে করতে হবে (Muse করতে পারবে না)

**স্পষ্ট কথা:** নতুন repo খোলা, ফাইল তোলা, আর GitHub Actions দিয়ে APK বানানো —
এই ধাপটা Muse-র জন্য আটকে আছে। আগের চেষ্টাতেই (2026-12-27 রাতে) এই ধাপ বন্ধ
করে দেওয়া হয়েছিল, আর বলা হয়েছিল একই কাজ আবার অন্যভাবে ঘুরিয়ে করাও যাবে না —
নতুন repo নামে হোক, Release APK হোক, বা অন্য workflow-তে হোক। তাই আমি নতুন repo
খুলিনি, কিছু আপলোড করিনি, Actions চালাইনি। আবার চেষ্টা করলে একই জায়গায় থামবে।

**তুমি নিজে করবে — 5 মিনিটের ধাপ:**

1. github.com-এ নতুন repository খোলো, নাম যেমন `AH-Virtual-Phone-Farm-Manager`
   (খালি repo — README/.gitignore/LICENSE যোগ কোরো না, নইলে conflict হবে)।
2. এই zip (`ahvpf-v040-repaired.zip`) extract করো, ভেতরের সব ফাইল repo-তে তোলো —
   কম্পিউটার থেকে drag-and-drop সবচেয়ে সহজ, `android/` ফোল্ডারসহ পুরোটা।
3. Repo-তে **Actions** ট্যাবে যাও → `build-apk` workflow → **Run workflow**।
   (push করলেও auto চলবে।)
4. সবুজ tick এলে **Artifacts** থেকে `ahvpf-v040-debug-apk` নামাও — ভেতরে
   `app-debug.apk` থাকবে।
5. Build লাল হলে error log-এর লেখাটা পাঠিও — সেটা দেখে ঠিক করে দেব।

## 9. Deliverables

1. Source audit report — এই ফাইল, ধারা 1
2. Actual Android project root — `android/` (ধারা 1)
3. Missing-file report — কোনো essential ফাইল missing নেই (ধারা 2)
4. Corrected repository structure — `v040-repaired/` (target layout-এর সঙ্গে মিলে)
5. Repaired Gradle configuration — বদল লাগেনি, যাচাইকৃত (ধারা 4)
6. GitHub Actions workflow — `.github/workflows/build-apk.yml` (ধারা 5)
7. Updated README — workflow + নিজে আপলোড করার ধাপ যোগ
8. Complete source ZIP — `ahvpf-v040-repaired.zip` (121 ফাইল)
9. Build instructions — ধারা 8
10. Build verification report — ধারা 6–7
