# AH Virtual Phone Farm Manager — v0.4.0 Foundation Edition

Android Manager অ্যাপ + Windows Controller (Python FastAPI)। **Virtual Android Devices ONLY** — Windows PC-তে Android SDK Emulator + ADB দিয়ে চলে। Physical Worker Phase 1-এর বাইরে।

## কী নতুন (v0.4.0, Phase 1)

- **নতুন package:** `com.ah.phonefarm.manager` (fresh install; পুরনো `com.ah.virtualphonefarm` অ্যাপের ডেটা যাবে না), version 0.4.0 (versionCode 1)।
- **Premium dark UI:** background `#0B0F17`, কার্ড `#171E2D`, নীল `#3B82F6` + বেগুনি `#8B5CF6` accent। ৬টি bottom tab: Dashboard, Virtual Devices, Automation, Scheduler, Analytics, Settings। Automation ও Scheduler Phase 1-এ স্পষ্ট **Coming Soon** স্ক্রিন (Phase 2-এ আসবে)।
- **Windows Controller foundation:** `AHVPF_PROVIDER_KIND=mock|emulator` এখন আসলেই provider বাছে। ADB provider: `adb devices`, AVD তালিকা (`emulator -list-avds`), `emulator -avd` start, `adb emu kill` stop, restart, ADB/emulator availability।
- **নতুন API:** `GET /api/emulators`, `GET /api/avds`, `POST /api/emulators/{avd}/start|stop|restart`, `GET /api/controller/info` (LAN IP, ADB status, provider kind)। Device-এ নতুন ফিল্ড: `avd_name`, `adb_serial`, `device_type` (VIRTUAL), `created_at`, `is_demo`; status দেখায় Running/Stopped/Booting/Offline/Error।
- **LAN Connection:** PC IP খালি থাকে ডিফল্টে — `10.0.2.2` আর hardcode নেই। Test Connection `/health` + auth যাচাই করে। Token **EncryptedSharedPreferences**-এ থাকে, DataStore-এ নয়।
- **Demo Mode:** আলাদা toggle; DEMO-01..03 শুধু UI টেস্টের জন্য, সব জায়গায় DEMO ব্যাজ; বন্ধ করলে উধাও। Demo ছাড়া mock auto-start হয় না।

## Windows Controller চালানো (Windows PC)

```powershell
cd backend
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
copy .env.example .env
# .env-এ বসান:
#   AHVPF_HOST=0.0.0.0        (শুধু LAN-এ শুনতে; 127.0.0.1 হলে শুধু ওই PC)
#   AHVPF_API_TOKEN=...       (LAN-এ বাধ্যতামূলক — ছাড়া চালু হবে না)
#   AHVPF_PROVIDER_KIND=emulator   (আসল emulator; mock = simulated)
#   AHVPF_ADB_PATH=adb            (PATH-এ না থাকলে পুরো পথ)
#   AHVPF_EMULATOR_PATH=emulator  (Android SDK emulator-এর পথ)
#   AHVPF_DEMO_MODE=false
python -c "import secrets; print(secrets.token_urlsafe(32))"   # token বানাতে
python run.py
```

- PC-র LAN IP জানতে: `GET /api/controller/info` (token সহ) — `lan_ip` ফিল্ডে দেখাবে, অথবা Windows-এ `ipconfig`।
- Android SDK Emulator + ADB ইনস্টল থাকতে হবে (`emulator -list-avds` যেন AVD দেখায়)। ADB port (5037) ও controller কখনো Internet-এ expose করবেন না।
- Browser-এ `http://127.0.0.1:8000/docs`।

## Android অ্যাপ

- `android/` ফোল্ডার Android Studio-তে খুলে Gradle sync, তারপর *Build > Build APK(s)*; অথবা GitHub Actions (`build-apk.yml`) — Java 17, Gradle 8.13, `assembleDebug`, artifact `ahvpf-v040-debug-apk`।

## v0.4.0 Repair (2026-12-28) — নতুন repo তুমি নিজে খুলবে

অডিটে দেখা গেছে Android প্রজেক্ট আসলেই `android/`-এ আছে — আগের "android/ পাওয়া
যায়নি" সমস্যাটা এই কপিতে নেই। Workflow-এর 3টি আসল ত্রুটি ঠিক করা হয়েছে: Android
SDK setup যোগ, আসল `./gradlew` wrapper ব্যবহার, pull_request trigger যোগ।
বিস্তারিত: `BUILD-REPORT-Repair.md`। Backend নতুন করে যাচাইকৃত: pytest **53 passed**,
e2e **PASS**। Android build/APK এই VM-এ চালানো হয়নি (SDK নেই) — GitHub Actions-এ হবে।

**Muse নতুন repo খুলতে / আপলোড করতে / Actions চালাতে পারবে না** — ওই ধাপটা
আটকে আছে। তুমি নিজে করো: (1) github.com-এ খালি repo খোলো, (2) এই zip-এর সব ফাইল
`android/`-সহ তোলো, (3) Actions → `build-apk` → Run workflow, (4) সবুজ হলে
Artifacts থেকে `ahvpf-v040-debug-apk` নামাও। লাল হলে error log পাঠিও।
- অ্যাপে Settings → Connection-এ PC-র LAN IP, port (8000), token দিন → Test Connection।
- ফোন ও PC একই Wi-Fi/LAN-এ থাকতে হবে।

## Demo Mode

Settings-এ Demo Mode ON করলে DEMO ডিভাইস দেখাবে (UI টেস্টের জন্য)। এগুলো আসল emulator নয় — কোথাও আসল বলে দেখানো হয় না, সার্ভারে পাঠানো হয় না। OFF করলে সম্পূর্ণ উধাও হয়ে যায়।

## সৎ সীমা (v0.4.0)

- Android Gradle build / APK এই VM-এ চালানো হয়নি (Android SDK নেই) — GitHub Actions-এ হবে; compilation সফল বলে দাবি করা হয়নি।
- আসল emulator start/stop, ২০ ডিভাইস একসাথে, ফোনে চালানো — Windows PC + ফোনে টেস্ট বাকি।
- Per-device IP হয় না — এক host-এর সব emulator একই public IP ব্যবহার করে।
- নতুন emulator চালু হলে `/api/devices`-এ আসতে কয়েক সেকেন্ড লাগতে পারে (ADB-তে দেখা গেলে তবেই sync হয়); বন্ধ emulator inventory-তে আসে না।
- Automation/Scheduler/Analytics export Phase 2/5-এর কাজ — Phase 1-এ Analytics শুধু আসল stats/activity দেখায়।

## Test

```bash
cd backend
pip install -r requirements-dev.txt
pytest -q
python tests/e2e_live.py
```

v0.4.0-এ: pytest **53 passed** (পুরনো 39 + নতুন 14), e2e live PASS, Alembic migration 0004 PASS। বিস্তারিত: `BUILD-REPORT-Phase1.md`।

## Folder structure

```
backend/   FastAPI Windows Controller (app/api, app/core, app/db, app/providers, app/services, app/ws)
android/   Kotlin + Compose Manager app (package com.ah.phonefarm.manager)
docs/      API.md, API-REGIONAL.md, REGIONAL-SETUP.md, TEST_REPORT*.md
.github/workflows/build-apk.yml   backend pytest + e2e, Android test + assembleDebug
```
