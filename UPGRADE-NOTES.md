# AH Virtual Phone Farm — Phase 2 Upgrade Notes (27 December 2026)

## কী বদলালাম

### Build / কোড রিভিউ (Android)
- `android/app/build.gradle.kts`: deprecated `kotlinOptions { jvmTarget = "17" }` সরিয়ে
  Kotlin 2.0 `kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }` DSL; version 0.2.0 (versionCode 2)।
- `android/gradle/wrapper/gradle-wrapper.properties` ও `.github/workflows/build.yml`: Gradle 8.11.1 → **8.13** (JDK 17 অপরিবর্তিত)।
- Workflow-এ `android-actions/setup-android` যোগ করা হয়নি (নির্দেশ অনুযায়ী)।
- রিভিউয়ে আর কোনো compile সমস্যা পাওয়া যায়নি: `ic_launcher.xml`-এ `fillColor="none"` নেই,
  কোথাও deprecated `toChar` conversion নেই, সব Kotlin ফাইলের brace/paren ব্যালান্স ঠিক,
  প্রতিটি import যাচাই করা হয়েছে।

### Android ফিচার (সব local/mock-safe, কোনো আসল emulator/ADB নয়)
- **Dashboard** (`ui/dashboard/DashboardScreen.kt`, `ui/ViewModels.kt`): ডিভাইস search (নাম/ID),
  status filter (All/Online/Offline/Busy), sort (নাম/status), pull-to-refresh
  (`PullToRefreshBox`, material3 1.3.0) — REST-only refresh, connection state বদলায় না।
- **Bulk action:** "Stop all online" / "Start all offline" — সংখ্যাসহ বোতাম, confirm dialog,
  একটা ব্যর্থ হলে বাকিগুলো চলতে থাকে; ফলাফল snackbar-এ (যেমন "Stop sent to 2 device(s)")।
- **Task template** (`domain/Rules.kt`): Quick Ping (High), Health Check (Normal, retry 1),
  Idle Wait (Low) — Tasks tab-এ এক ট্যাপে তৈরি।
- **Task-এ priority ও retry count:** `FarmTask`/`NewTask`-এ field; Task কার্ডে দেখায়।
- **Device detail** (`ui/device/DeviceScreen.kt`): নতুন API থেকে task history ও লগ দেখায়
  (live cache-এর লগ না পেলে fallback হিসেবে পুরনো cache-এর লগ)।
- **Stats কার্ড:** "Completed today" টাইল যোগ হয়েছে (`/api/stats`-এর `completed_today`)।
- **Room offline cache:** backend বন্ধ থাকলে শেষ জানা তালিকা "Cached — last known data" ব্যাজ সহ দেখায়
  (cache-এর code আগেই ছিল; ব্যাজটা Phase 2-তে যোগ হয়েছে)।
- **WebSocket reconnect:** exponential backoff (1, 2, 4, 8, 16, 30 সেকেন্ড) Phase 1-এই ছিল —
  যাচাই করে দেখা গেছে, নতুন করে যোগ করতে হয়নি।
- **Settings / Server Center:** URL validation আগেই ছিল (`ServerAddress.validate`, host/port চেক);
  connection test-এর ফলাফল এখন স্পষ্ট: সফল হলে "✓ Connected — …", ব্যর্থ হলে "✗ Failed — …"।

### Backend (FastAPI)
- নতুন endpoint: `GET /api/stats`, `GET /api/devices/{id}/tasks`, `GET /api/devices/{id}/logs`
  (অজানা ডিভাইসে 404)।
- Task-এ `priority` (low/normal/high, default normal) ও `retry_count` (0–10, default 0):
  model + schema + Alembic migration `0002_task_priority_retry` (batch mode, SQLite-এ কাজ করে;
  পুরনো row-তে default বসে)। Queue এখন priority-first: High → Normal → Low, তারপর FIFO।
- Stats-এ `completed_today` (আজ UTC দিনে সম্পন্ন task)।
- Activity log auto-cleanup: ৩০ দিনের পুরনো log startup-এ মুছে যায়, তারপর scheduler tick-এ
  দিনে একবার (`AHVPF_LOG_RETENTION_DAYS`, 1–365)।
- কোনো credential/API key hardcode করা হয়নি; GitHub-এ push করা হয়নি।

## কী টেস্ট করলাম
- **Backend pytest: 20/20 PASS** (Python 3.12, SQLite) — Phase 1-এর 13টি + নতুন 7টি
  (`tests/test_phase2.py`: stats, device tasks/logs, priority/retry validation, priority ordering, log pruning)।
- **Migration যাচাই:** 0001-এর DB-তে পুরনো task রেখে 0002-এ upgrade — ডেটা অক্ষত, default বসেছে।
- **`tests/e2e_live.py`: PASS** (আগের মতোই)।
- **Kotlin:** আসল kotlinc 2.0.21 দিয়ে domain + DTO + RulesTest compile সফল; **JUnit 7/7 PASS**
  (3 পুরনো + 4 নতুন: filter/sort, bulk rule, template, priority default)।
- **DTO যাচাই:** backend JSON-এর হুবহু আকৃতি Android DTO-তে parse করে দেখা হয়েছে — নতুন field ঠিক আসে,
  পুরনো server-এর JSON-এ default বসে।
- সব Kotlin ফাইলে syntax scan: কোনো syntax error নেই।

## কী বাকি (ফোনে হাতে পরীক্ষা)
- GitHub Actions-এ `testDebugUnitTest` + `assembleDebug` চালিয়ে APK বানানো — এই VM-এ Android SDK নেই,
  তাই Gradle build এখানে করা যায়নি। Workflow-তে Gradle 8.13 দেওয়া আছে।
- APK install করে `docs/TEST_REPORT.md`-এর Phase 2 চেকলিস্টের ৭–১৩ নম্বর ধাপ হাতে পরীক্ষা:
  search/filter/sort, pull-to-refresh, bulk stop/start, template, device history, Cached ব্যাজ, log cleanup।
- Pull-to-refresh: তালিকা ছোট হলে (স্ক্রল না হলে) কিছু ফোনে pull gesture নাও ধরতে পারে —
  ২০টি ডিভাইস থাকলে সাধারণত সমস্যা হয় না।
- PostgreSQL-এ migration 0002 পরীক্ষা করা হয়নি (SQLite-এ যাচাই হয়েছে)।
- Token এখনো DataStore-এ encrypt ছাড়া থাকে (Phase 1-এর সীমা, বদলানো হয়নি)।

## বদলানো ফাইল
- Android: `android/app/build.gradle.kts`, `android/gradle/wrapper/gradle-wrapper.properties`,
  `.github/workflows/build.yml`, `data/FarmRepositoryImpl.kt`, `data/remote/Dto.kt`,
  `data/remote/FarmApi.kt`, `domain/FarmRepository.kt`, `domain/Models.kt`, `domain/Rules.kt`,
  `ui/ViewModels.kt`, `ui/dashboard/DashboardScreen.kt`, `ui/device/DeviceScreen.kt`,
  `ui/server/ServerScreen.kt`, `ui/tasks/TasksScreen.kt`, `app/src/test/.../RulesTest.kt`
- Backend: `app/domain.py`, `app/schemas.py`, `app/db/models.py`, `app/core/config.py`,
  `app/main.py`, `app/services/farm.py`, `app/services/queue.py`, `app/services/task_manager.py`,
  `app/api/routes/devices.py`, `app/api/routes/system.py`,
  `migrations/versions/0002_task_priority_retry.py`, `tests/test_phase2.py`
- Docs: `README.md`, `docs/API.md`, `docs/TEST_REPORT.md`, এই ফাইল।
