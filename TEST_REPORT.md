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
