# Phase 2 Test Report (27 December 2026)

**ফলাফল: Backend 20/20 PASS।** Android domain + DTO কোড আসল Kotlin 2.0.21 কম্পাইলার দিয়ে compile ও টেস্ট করা হয়েছে (7/7 PASS)। পুরো Android app-এর Gradle build / APK এখনো হয়নি — এই VM-এ Android SDK নেই, GitHub Actions-এ হবে।

## Phase 2-তে যা চালিয়ে দেখা হয়েছে (Python 3.12, SQLite)
- `pytest`: **20/20 pass** (Phase 1-এর 13টি + নতুন 7টি, `tests/test_phase2.py`)
  - `GET /api/stats` ও `/api/server/status`-এ `completed_today`
  - `GET /api/devices/{id}/tasks` (ডিভাইসের task history, নতুনগুলো আগে; অজানা ডিভাইসে 404)
  - `GET /api/devices/{id}/logs` (ডিভাইসের লগ; অজানা ডিভাইসে 404)
  - Task `priority`/`retry_count` field (default normal/0; ভুল priority ও retry_count 11-এ 422)
  - High priority task Low-এর আগে চলে (একই ডিভাইসে pin করা দুটি task)
  - ৪০ দিনের পুরনো log মুছে যায়, নতুন log থাকে
- Migration যাচাই: 0001-এ তৈরি পুরনো DB-তে একটি task রেখে 0002-এ upgrade — পুরনো task-এ `priority='normal'`, `retry_count=0` বসেছে, ডেটা অক্ষত।
- `tests/e2e_live.py` (আসল server process): আগের মতোই PASS (task completion, disconnect, restart-এর পর reconnect)।
- Kotlin (আসল kotlinc 2.0.21, JVM): domain (`Models`, `Rules`, `FarmRepository`) + `Dto` + `RulesTest` compile সফল; JUnit-এ **7/7 PASS** (3টি পুরনো + 4টি নতুন: filter/sort, bulk rule, template, priority default)।
- DTO যাচাই: backend-এর `TaskOut`/`StatsOut` JSON-এর হুবহু আকৃতি Android `TaskDto`/`StatsDto`-তে parse করা হয়েছে — `priority`, `retry_count`, `completed_today` ঠিক আসে; পুরনো server-এর (field ছাড়া) JSON-এ default (normal/0) বসে।
- সব Kotlin ফাইলে syntax scan: কোনো syntax error নেই (AndroidX/Retrofit/Room ছাড়া compile করায় শুধু unresolved-reference error আসে, যা এই VM-এর সীমা, কোডের ভুল নয়)।

## Phase 2-তে যা পরীক্ষা হয়নি
- Compose UI, ViewModel, SettingsStore, DI-র compile (Android SDK লাগে)
- Gradle dependency resolution, `testDebugUnitTest`, APK build (GitHub Actions-এ হবে)
- App launch, UI, ফোনে reconnect, Room cache, pull-to-refresh
- PostgreSQL (migration-এ batch mode ব্যবহার করা হয়েছে, SQLite-এ যাচাই হয়েছে)

## APK build-এর পর হাতে পরীক্ষা করুন (Phase 1-এর 6টির সঙ্গে)
7. Dashboard-এ search লিখে ডিভাইস খুঁজুন, Online filter দিন, sort বদলান।
8. নিচে টেনে pull-to-refresh করুন — তালিকা আপডেট হবে, connection বদলাবে না।
9. "Stop all online" চাপুন — confirm dialog আসবে, তারপর সব Online ডিভাইস থামবে।
10. Tasks tab-এ Quick Ping ট্যাপ করুন — এক ট্যাপে High priority task তৈরি হবে।
11. একটি ডিভাইস খুলুন — Task history ও Device activity দুটোই দেখাবে।
12. Backend বন্ধ করুন — Dashboard-এ "Cached" ব্যাজ সহ শেষ জানা তালিকা দেখাবে; আবার চালু করলে reconnect হবে।
13. ৩০ দিনের পুরনো log আছে এমন DB-তে server চালু করুন — startup-এ log মুছে যাবে।

---

# Phase 1 Test Report (27 December 2026)

**ফলাফল: Phase 1 এখনো সম্পূর্ণ PASS নয়।** Backend পরীক্ষিত; Android app build বা launch করা হয়নি, কারণ test environment থেকে Google Maven ও Android SDK পাওয়া যায়নি।

## যা চালিয়ে দেখা হয়েছে (Python 3.13, SQLite)
- `pytest`: 13/13 pass
- `tests/e2e_live.py` (আসল server process): start, health, ২০ device, WebSocket-এ task completion, server বন্ধ হলে disconnect, restart-এর পর reconnect
- Kotlin domain logic (backoff, address validation, button rule, event merge): smoke test pass
- Kotlin domain ও data layer (SettingsStore বাদে): type-check pass, তবে Retrofit, OkHttp, Room-এর জায়গায় হাতে লেখা stub ব্যবহার করে এবং পুরোনো coroutines/serialization version দিয়ে
- সব Kotlin file: syntax error পাওয়া যায়নি
- Android DTO-র field name backend schema-র সাথে মেলে

## যা পরীক্ষা হয়নি
- Compose UI, ViewModel, SettingsStore, DI-র compile
- Gradle dependency resolution, `testDebugUnitTest`, APK build
- App launch, UI, ফোনে reconnect, Room cache
- GitHub Actions workflow, PostgreSQL

## Checklist
| # | বিষয় | Backend | Android app |
|---|---|---|---|
| 1 | Backend start | PASS | প্রযোজ্য নয় |
| 2 | Health endpoint | PASS | পরীক্ষা হয়নি |
| 3 | App launch | প্রযোজ্য নয় | পরীক্ষা হয়নি |
| 4 | Dashboard load | প্রযোজ্য নয় | পরীক্ষা হয়নি |
| 5 | ২০ mock device | PASS | পরীক্ষা হয়নি |
| 6 | Start/stop | PASS | পরীক্ষা হয়নি |
| 7 | Status update | PASS | পরীক্ষা হয়নি |
| 8 | Task তৈরি | PASS | পরীক্ষা হয়নি |
| 9 | Task cancel | PASS | পরীক্ষা হয়নি |
| 10 | Log | PASS | পরীক্ষা হয়নি |
| 11 | Disconnect/reconnect | PASS (Python client) | পরীক্ষা হয়নি |
| 12 | WebSocket update | PASS | পরীক্ষা হয়নি |
| | APK build | | হয়নি |

## সীমাবদ্ধতা
- ADB ও Appium এই Phase-এ নেই; শুধু `DeviceProvider` interface আছে।
- Redis নেই; queue database-এ, `TaskQueue` interface দিয়ে পরে বদলানো যাবে।
- একটিই shared token, user account নেই। Token ফোনে encrypt ছাড়া DataStore-এ থাকে।
- LAN-এর জন্য cleartext HTTP চালু আছে।
- একটি backend process ধরে design করা; database call synchronous।
- Activity log নিজে থেকে মুছে না।
- App background-এ গেলেও process বেঁচে থাকা পর্যন্ত WebSocket খোলা থাকে।

## APK build-এর পর হাতে পরীক্ষা করুন
1. App খুলে Server tab-এ IP, port, token দিয়ে Test connection, তারপর Save।
2. Dashboard-এ ২০টি MOCK card, ২টি Online।
3. একটি Stop করে অন্যটি Start করুন।
4. Task তৈরি করে Pause, Resume, Cancel দেখুন।
5. Logs tab দেখুন।
6. Backend বন্ধ করে Disconnected দেখুন, আবার চালু করে reconnect দেখুন।
