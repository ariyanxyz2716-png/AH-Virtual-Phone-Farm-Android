# AH Virtual Phone Farm (Phase 1)

Android app হলো control center, FastAPI backend চলে PC বা server-এ। **Phase 1-এর সব device MOCK (simulated)**, কোনো আসল emulator নয়।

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
