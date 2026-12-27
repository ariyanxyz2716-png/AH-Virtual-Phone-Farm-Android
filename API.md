# API

Interactive schema: `/docs` (server চালু থাকলে)। `AHVPF_API_TOKEN` সেট থাকলে `/health` ছাড়া সব request-এ `Authorization: Bearer <token>` লাগবে (WebSocket-এও)।

| Method | Path | কাজ |
|---|---|---|
| GET | `/health` | backend health |
| GET | `/api/devices`, `/api/devices/{id}` | device list / একটি device |
| POST | `/api/devices/{id}/start`, `/stop`, `/restart` | device control |
| POST | `/api/devices/{id}/simulate-error` | শুধু mock: test error |
| GET | `/api/tasks?status=&limit=` | নতুনগুলো আগে (default 200) |
| POST | `/api/tasks` | task তৈরি |
| POST | `/api/tasks/{id}/pause`, `/resume`, `/cancel` | task control |
| GET | `/api/logs?device_id=&limit=` | activity log |
| GET | `/api/server/status` | overview count |
| PUT | `/api/server/settings` | `max_active_devices` (1-20), `auto_assign` |
| WS | `/ws` | live event |

## Task তৈরি
```json
{"name": "Check 1", "type": "health_check", "device_id": "MOCK-01",
 "duration_seconds": 10, "simulate_failure": false}
```
`type`: `health_check`, `screenshot`, `open_app`, `wait`। `device_id` না দিলে যেকোনো online device নেয়।

## State
- Device: `offline → starting → online ⇄ busy → stopping → offline`, যেকোনো চালু অবস্থা থেকে `error`।
- Task: `queued → running ⇄ paused → completed | failed | cancelled`

## Error
`{"detail": "..."}`; 401 token, 404 নেই, 409 বর্তমান state-এ অনুমোদিত নয় (limit পূর্ণ হলেও), 422 ভুল input।

## WebSocket
প্রতিটি message `{"type": ..., "data": {...}}`। Type: `hello`, `device`, `task`, `log`, `stats`। Connect বা reconnect-এর পর REST থেকে পূর্ণ তথ্য আবার নিন। Token ভুল হলে connection প্রত্যাখ্যাত হয়।
