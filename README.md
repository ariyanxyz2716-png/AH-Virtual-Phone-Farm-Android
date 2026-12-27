# AH Virtual Phone Farm (Phase 2)

Android app হলো control center, FastAPI backend চলে PC বা server-এ। **সব device MOCK (simulated)**, কোনো আসল emulator নয়।

## Phase 2-তে নতুন (27 December 2026)
- **Dashboard:** ডিভাইস search, status filter (All/Online/Offline/Busy), sort (নাম/status), pull-to-refresh; Stats কার্ডে "আজকের সম্পন্ন Task"; backend বন্ধ থাকলে Room cache "Cached" ব্যাজ সহ দেখায়।
- **Bulk action:** একসাথে সব Online ডিভাইস Stop, সব Offline Start — confirm dialog সহ।
- **Task template:** Quick Ping (High), Health Check (Normal, retry 1), Idle Wait (Low) — এক ট্যাপে তৈরি; task-এ priority ও retry count দেখায়।
- **Device detail:** প্রতিটি ডিভাইসের task history ও লগ (নতুন API থেকে)।
- **Backend:** `GET /api/stats`, `GET /api/devices/{id}/tasks`, `GET /api/devices/{id}/logs`; task-এ `priority` (low/normal/high) ও `retry_count` (0–10), queue-তে High আগে চলে; ৩০ দিনের পুরনো activity log auto-cleanup (startup + দিনে একবার)।
- **Build:** Gradle 8.13, JDK 17, `kotlinOptions`-এর বদলে `compilerOptions` DSL; version 0.2.0 (versionCode 2)।
- **WebSocket reconnect:** exponential backoff (1, 2, 4, 8, 16, 30 সেকেন্ড) আগেই ছিল — Phase 2-তে যাচাই করা হয়েছে, বদলাতে হয়নি।
- বিস্তারিত: `UPGRADE-NOTES.md`, পরীক্ষা: `docs/TEST_REPORT.md` (Phase 2 সেকশন)।

## Folder structure
```
backend/
  app/api/routes   REST ও WebSocket route
  app/core         config, logging, auth, error
  app/db           SQLAlchemy model, session
  app/providers    DeviceProvider interface, mock engine
  app/services     device registry, task manager, queue, scheduler
  app/ws           WebSocket manager
  migrations       Alembic
  tests            pytest ও live end-to-end check
android/app/src/main/java/com/ah/virtualphonefarm/
  domain           model, rule, repository interface
  data             Retrofit, WebSocket, Room cache, DataStore
  ui               screen ও ViewModel
  di               manual dependency injection
docs/              API.md, TEST_REPORT.md
.github/workflows  cloud-এ test ও APK build
```

## Backend চালানো (Python 3.11+)
```bash
cd backend
python -m venv .venv
source .venv/bin/activate          # Windows: .venv\Scripts\activate
pip install -r requirements.txt
cp .env.example .env               # Windows: copy .env.example .env
python run.py
```
Browser-এ `http://127.0.0.1:8000/docs` খুলুন।

### ফোন থেকে connect করতে
`.env`-এ `AHVPF_HOST=0.0.0.0` এবং একটি `AHVPF_API_TOKEN` দিন (token ছাড়া network-এ server চালু হবে না)। ফোন ও PC একই Wi-Fi-তে রাখুন। App-এর Server tab-এ PC-র LAN IP, port 8000 আর token দিন। Internet-এ port forward করবেন না; দূর থেকে দরকার হলে VPN বা HTTPS reverse proxy ব্যবহার করুন। ADB কখনো public করবেন না।

## APK build
**উপায় ১: GitHub (PC-তে Android Studio লাগবে না)**
1. এই folder-এর সব কিছু (লুকানো `.github` সহ) একটি GitHub repository-র root-এ push করুন।
2. **Actions** tab, তারপর `build` workflow দেখুন।
3. সফল হলে **Artifacts** থেকে `ahvpf-debug-apk` download করে ফোনে install করুন।

**উপায় ২: Android Studio** `android/` folder open করে Gradle sync, তারপর *Build > Build APK(s)*।

**উপায় ৩: command line** (JDK 17 ও Android SDK 35 লাগবে)
```bash
cd android
./gradlew testDebugUnitTest assembleDebug   # Windows: gradlew.bat
```
APK: `android/app/build/outputs/apk/debug/app-debug.apk`

## Test
```bash
cd backend && pip install -r requirements-dev.txt
pytest -q
python tests/e2e_live.py
```

## আচরণ
- চালু হলে MOCK-01 ও MOCK-02 start হয়। একসাথে ২টির বেশি চালাতে Settings থেকে limit বাড়ান।
- Server restart হলে চলমান task `failed` হয়; queued task থেকে যায়।
- Mock device-এ CPU/RAM সবসময় `N/A`।

## PostgreSQL
`pip install "psycopg[binary]"`, তারপর `AHVPF_DATABASE_URL` বদলান। Migration startup-এ নিজে চলে। (PostgreSQL-এ পরীক্ষা করা হয়নি।)
