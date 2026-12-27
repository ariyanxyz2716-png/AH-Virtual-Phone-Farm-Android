# AH Virtual Phone Farm Manager — Phase 1 Build Report (v0.4.0 Foundation Edition)
তারিখ: 2026-12-27, Asia/Dhaka
ভিত্তি: AH Virtual Phone Farm v0.3.0 (`workspace/phone-farm/v030-regional/`, 108 ফাইল) — **v0.3.0 ছোঁয়া হয়নি** (ফাইল সংখ্যা এখনো 108, কোনো নতুন ফাইল নেই)।
নতুন কপি: `workspace/phone-farm/v040-foundation/` — 120 ফাইল (README + এই রিপোর্ট সহ)।
Zip: `workspace/phone-farm/ahvpf-v040-foundation.zip`
অনুমোদিত অডিট: `workspace/phone-farm/AH-Virtual-Phone-Farm-Manager-v040-Phase1-Audit.md`

## 1. Files created

**Backend**
- `backend/app/providers/adb.py` — `AdbDeviceProvider` (DeviceProvider): `adb devices` + `getprop` inventory/inspect, `emulator -list-avds`, `emulator -avd` detached start, `adb -s <serial> emu kill` stop, restart, ADB/emulator availability। AVD/serial ভ্যালিডেশন `^[A-Za-z0-9][A-Za-z0-9._-]*$`, subprocess arg-list, `shell=True` কোথাও নেই।
- `backend/app/api/routes/controller.py` — `GET /api/emulators`, `GET /api/avds`, `POST /api/emulators/{avd}/start|stop|restart`, `GET /api/controller/info` (LAN IP, ADB status, provider kind, version, demo)।
- `backend/migrations/versions/0004_device_registry_v040.py` — devices-এ `avd_name`, `adb_serial`, `device_type`, `created_at`, `is_demo` (SQLite batch mode; down_revision `'0003'` — 0003 ফাইলের আসল revision id এটাই)।
- `backend/tests/test_phase1_v040.py` — 14টি নতুন টেস্ট।

**Android**
- `android/app/src/main/java/com/ah/phonefarm/manager/data/local/TokenStore.kt` — EncryptedSharedPreferences (MasterKey AES256_GCM)।
- `android/app/src/main/java/com/ah/phonefarm/manager/domain/DemoData.kt` — DEMO-01..03 sample ডিভাইস।
- `android/app/src/main/java/com/ah/phonefarm/manager/ui/device/VirtualDevicesScreen.kt` — Virtual Devices তালিকা।
- `android/app/src/main/java/com/ah/phonefarm/manager/ui/analytics/AnalyticsScreen.kt` — আসল stats/activity।
- `android/app/src/main/java/com/ah/phonefarm/manager/ui/automation/AutomationScreen.kt` — Coming Soon।
- `android/app/src/main/java/com/ah/phonefarm/manager/ui/scheduler/SchedulerScreen.kt` — Coming Soon।
- `android/app/src/main/java/com/ah/phonefarm/manager/ui/server/ConnectionScreen.kt` — LAN Connection (আগের ServerScreen-এর বদলে)।
- `android/app/src/test/java/com/ah/phonefarm/manager/domain/Phase1RulesTest.kt` — 9টি নতুন unit test।

**Workflow / Docs**
- `.github/workflows/build-apk.yml` (আগের `android-build.yml` থেকে নাম বদল; ভেতরে Java 17, Gradle 8.13, `assembleDebug`, artifact `ahvpf-v040-debug-apk`)।
- `README.md` — নতুন করে লেখা (Windows Controller setup, LAN/token/ADB, Demo Mode, সীমা)।
- `BUILD-REPORT-Phase1.md` — এই ফাইল।

## 2. Files modified

**Backend (17টি):** `app/__init__.py` (VERSION 0.4.0), `app/main.py` (provider wiring + demo-gate + controller router), `app/core/config.py` (demo_mode, emulator_path), `app/core/errors.py` (InvalidInput 422), `app/db/models.py`, `app/domain.py` (display_status), `app/schemas.py` (DeviceOut নতুন ফিল্ড), `app/providers/base.py`, `app/providers/emulator.py`, `app/services/device_registry.py`, `app/services/task_manager.py`, `backend/.env.example`, `backend/tests/e2e_live.py` (AHVPF_DEMO_MODE=true — নইলে demo-gate-এর কারণে e2e-র task online ডিভাইস পেত না), `app/api/routes/controller.py` ছাড়াও `app/providers/adb.py`-তে InvalidInput ফিক্স (নিচে দেখুন)।
**Android — package rename + সব সোর্স:** `com.ah.virtualphonefarm` → `com.ah.phonefarm.manager` (সব Kotlin, Manifest, Gradle namespace/applicationId, tests); `versionCode 1`, `versionName 0.4.0`, root project `AHVirtualPhoneFarmManager`, label `AH Virtual Phone Farm Manager`।
**Android — ফিচার:** `ui/theme/Theme.kt` (bg #0B0F17, কার্ড #171E2D, নীল #3B82F6 + বেগুনি #8B5CF6), `ui/AppNav.kt` (৬-tab), `ui/dashboard/DashboardScreen.kt` (আসল stats + Canvas চার্ট), `ui/device/DeviceScreen.kt` (AVD/ADB detail), `data/remote/FarmApi.kt` + `Dto.kt` (emulator endpoint — **ইন্টিগ্রেশন ফিক্স:** Android-এর DTO backend-এর wrapper shape-এর সঙ্গে মেলানো হয়েছে: `EmulatorsDto`/`AvdsDto`/`EmulatorActionDto`; আগের List-আকারের DTO ভুল ছিল, পার্স করতে পারত না), `data/FarmRepositoryImpl.kt` (emulatorAction-এ 404 মানে "চলমান emulator নেই", endpoint নেই — এমন ভুল ব্যাখ্যা সরানো হয়েছে), `domain/Models.kt` (host default `""`, demoMode, Device-এ avdName/adbSerial/deviceType/isDemo), `domain/Rules.kt` (DisplayStatus mapping + নতুন ফিল্টার), `data/local/SettingsStore.kt` (TOKEN key সরানো), `di/AppContainer.kt`, `app/build.gradle.kts` (security-crypto 1.1.0-alpha06), `ui/settings/SettingsScreen.kt` (Demo toggle), `ui/ViewModels.kt`, `ui/logs/LogsScreen.kt` (route হিসেবে রাখা), `app/src/test/.../RulesTest.kt` (ফিল্টার assertion নতুন স্ট্যাটাসে আপডেট)।
**মুছে ফেলা:** `ui/server/ServerScreen.kt` (ConnectionScreen দিয়ে বদল — একই উদ্দেশ্য, নতুন নাম/ডিজাইন)। Regional/GPS/Network/Tasks স্ক্রিন ফাইল হিসেবে আছে, bottom nav থেকে সরানো।

## 3. Features completed

- [x] নতুন package + v0.4.0 পরিচয়, নতুন কপিতে (v0.3.0 অপরিবর্তিত)
- [x] Premium dark theme + ৬-tab nav; Automation/Scheduler Coming Soon (ভুয়া বোতাম নেই)
- [x] Dashboard: Total/Running/Stopped/Offline/Active/Completed — শুধু আসল FarmStats/devices; Canvas চার্ট আসল ডেটা দিয়ে; activity feed আসল logs থেকে
- [x] Virtual Devices: list, search, status filter (Running/Stopped/Booting/Offline/Error), detail (AVD name, Android version, ADB status), Refresh; Start/Stop/Restart controller API দিয়ে, unsupported হলে disabled + কারণ
- [x] LAN Connection: PC IP (default খালি — `10.0.2.2` কোথাও নেই), port, token, Test Connection (`/health` + auth যাচাই), স্পষ্ট error, reconnect নোট
- [x] Token EncryptedSharedPreferences-এ; DataStore-এ আর token নেই
- [x] Demo Mode: toggle, DEMO ব্যাজ, OFF করলে sample উধাও, demo ডিভাইস সার্ভারে যায় না; mock auto-start শুধু Demo Mode-এ
- [x] Windows Controller: provider wiring (`AHVPF_PROVIDER_KIND`), ADB provider (AVD list/start/stop/restart), নতুন controller endpoints, LAN IP discovery, migration 0004, display status mapping
- [x] Analytics (Phase 1): শুধু আসল stats/activity; export নেই (Phase 5)
- [x] GPS/Network/Regional backend মডিউল + 39 পুরনো টেস্ট অপরিবর্তিত রাখা হয়েছে

## 4. Tests performed (আসল ফলাফল — কিছুই বানানো নয়)

| টেস্ট | ফলাফল | কোথায় |
|---|---|---|
| Backend pytest (`pytest -q`, venv-এ fastapi/pytest ইনস্টল করে) | **53 passed, 0 failed** (পুরনো 39 + নতুন 14) | এই VM, 2026-12-27 |
| e2e live (`python tests/e2e_live.py`) | **PASS** — backend start, 20 devices, task WebSocket-এ completed, disconnect, restart-এ reconnect + history | এই VM |
| Alembic migration (`alembic upgrade head`, temp SQLite) | **PASS** — version `0004`, devices টেবিলে 5 নতুন কলাম যাচাই | এই VM |
| Live server smoke (emulator provider, ADB অনুপস্থিত) | **PASS** — `/health` 200 v0.4.0; token ছাড়া/ভুল token 401; `/api/controller/info` 200 (`adb_available: false`); `/api/emulators` খালি তালিকা; `/api/avds` খালি; ভুল AVD-তে start **422**; emulator binary না থাকলে start **503** | এই VM |
| py_compile (সব নতুন/বদলানো backend ফাইল) | **PASS** | এই VM |
| Android unit test | **চালানো হয়নি** — এই VM-এ Android SDK/Gradle/kotlinc নেই (শুধু Java 21 আছে)। 9টি নতুন + আগের টেস্ট লেখা আছে, GitHub Actions-এ চলবে। | অযাচাইকৃত |
| Android Gradle build / APK | **চালানো হয়নি — দাবি করা হয়নি** (Android SDK নেই)। GitHub Actions workflow-এ হবে। | অযাচাইকৃত |
| আসল emulator start/stop, ২০ ডিভাইস একসাথে, ফোনে চালানো | **অযাচাইকৃত** — Windows PC + ফোন লাগবে | বাকি |

**টেস্ট চলাকালীন পাওয়া ও ঠিক করা ২টি বাগ:**
1. `test_emulator_start_invalid_avd` — ভুল AVD-তে 422 আশা করা হয়েছিল, পাওয়া গিয়েছিল 409 (provider Conflict দিত, FastAPI Path pattern তা আটকায়নি)। ফিক্স: নতুন `InvalidInput` (422) error — `app/core/errors.py`, `app/providers/adb.py`, `app/api/routes/controller.py`। পরে **53 passed**।
2. `e2e_live.py` timeout — demo-gate-এর কারণে (Demo Mode ছাড়া mock auto-start 0) e2e-র task online ডিভাইস পাচ্ছিল না। ফিক্স: e2e-তে `AHVPF_DEMO_MODE=true` env যোগ। পরে **e2e PASS**।

## 5. Known limitations

- Android build/APK, আসল emulator, Windows টেস্ট — এই VM-এ হয়নি; GitHub Actions + তোমার Windows PC + ফোনে যাচাই বাকি।
- ২০ ডিভাইস concurrency দাবি করা হয়নি — টেস্ট হয়নি।
- Per-device IP হয় না (এক host-এর সব emulator একই public IP)।
- নতুন emulator চালু হলে `/api/devices`-এ আসতে কয়েক সেকেন্ড লাগে (ADB-তে দেখা গেলে তবেই sync); বন্ধ emulator inventory-তে আসে না।
- AdbDeviceProvider-এ আসল emulator-এ task execution নেই — `start_job` সৎ Conflict দেয়, task FAILED হয় (scheduler tick নষ্ট হয় না)।
- TokenStore (EncryptedSharedPreferences) কোড standard AndroidX API দিয়ে লেখা, কিন্তু Keystore-সহ আসল ডিভাইসে compile/run যাচাই হয়নি।
- `security-crypto:1.1.0-alpha06` — published artifact বলে পাবলিক ডক দিয়ে যাচাই করা হয়েছে, কিন্তু এই VM-এ Gradle sync হয়নি।
- Migration 0004-এর `down_revision` `'0003'` (টাস্কে লেখা `"0003_regional"` নয় — 0003 ফাইলের আসল revision id `'0003'`, নইলে Alembic চেইন ভাঙত)।

## 6. Build status

- **Backend:** ✅ pytest 53/53, e2e PASS, migration PASS, live smoke PASS (এই VM-এ যাচাইকৃত)।
- **Android:** ❌ Gradle build NOT RUN (Android SDK নেই) — compilation সফল বলে দাবি করা হয়নি। Kotlin brace/paren ব্যালান্স চেক PASS; `10.0.2.2` ও `com.ah.virtualphonefarm` grep-এ শূন্য।
- **APK:** বানানো হয়নি (এই VM-এ নয়; GitHub Actions `build-apk.yml`-এ হবে)।
- **GitHub/Drive:** কিছু upload করা হয়নি।

## 7. GitHub থেকে নেওয়া resource (free/open-source, শুধু যা আসলে দেখা হয়েছে)

Backend কাজে:
- `emulator -list-avds`, `emulator -avd`, `adb emu kill` ব্যবহার — https://github.com/Grigoriym/agentic-grappim/blob/HEAD/skills/emulator-testing/SKILL.md (লাইসেন্স snippet-এ দেখা যায়নি)
- AVD নামের জন্য `adb shell getprop ro.boot.qemu.avd_name` fallback — https://github.com/dotnet/android (Xamarin.Android.Tools সংক্রান্ত আলোচনা; লাইসেন্স snippet-এ দেখা যায়নি)
- কোনো নতুন লাইব্রেরি/paid API ব্যবহার করা হয়নি — শুধু stdlib + আগের requirements।

Android কাজে:
- কোনো GitHub সোর্স/লিংক ব্যবহার করা হয়নি — শুধু AndroidX standard API। `security-crypto:1.1.0-alpha06` পাবলিক ওয়েব ডক (GeeksforGeeks, dev.to) দিয়ে যাচাই করা হয়েছে।

## 8. Next phase (Phase 2)

- GitHub-এ `v040-foundation` পুশ করে `build-apk.yml` চালিয়ে Android build + APK যাচাই (এই ধাপে Muse করেনি — repo-তে `android/` ওঠানো বাকি, আগের ব্লকের কথা মনে রেখে)।
- Windows PC-তে controller চালিয়ে আসল AVD দিয়ে start/stop/restart + LAN-এ ফোন থেকে Test Connection যাচাই।
- তারপর Phase 2: Automation engine (step builder, Pause/Resume/Stop) + Scheduler (WorkManager) — Coming Soon স্ক্রিনের জায়গায় আসল ফিচার।
