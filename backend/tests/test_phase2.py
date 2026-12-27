"""Phase 2: /api/stats, per-device task/log history, priority, retry, log pruning."""
from datetime import datetime, timedelta, timezone

import pytest

from app.db.models import ActivityLog
from test_api import Rig


@pytest.fixture
def rig(tmp_path):
    rig = Rig(tmp_path)
    with rig.client:
        rig.step(3)
        yield rig


def test_stats_endpoint(rig):
    body = rig.client.get("/api/stats").json()
    assert body["total_devices"] == 20
    assert body["online_devices"] == 2
    assert body["completed_today"] == 0
    assert body["completed_tasks"] == 0
    # Same numbers as the older status endpoint.
    assert rig.client.get("/api/server/status").json()["completed_today"] == 0


def test_stats_completed_today(rig):
    task_id = rig.task(device_id="MOCK-01", duration_seconds=10)
    rig.step()
    rig.step(11)
    assert rig.get_task(task_id)["status"] == "completed"
    assert rig.client.get("/api/stats").json()["completed_today"] == 1


def test_device_tasks_endpoint(rig):
    task_id = rig.task(device_id="MOCK-01", duration_seconds=10)
    other = rig.task(device_id="MOCK-02", duration_seconds=10)
    rows = rig.client.get("/api/devices/MOCK-01/tasks").json()
    ids = [row["id"] for row in rows]
    assert task_id in ids and other not in ids
    assert rows[0]["id"] == task_id  # newest first
    assert rig.client.get("/api/devices/NOPE/tasks").status_code == 404


def test_device_logs_endpoint(rig):
    rig.command(1, "stop")
    rows = rig.client.get("/api/devices/MOCK-01/logs").json()
    assert rows and all(row["device_id"] == "MOCK-01" for row in rows)
    assert any(row["action"] == "device.stop" for row in rows)
    assert rig.client.get("/api/devices/NOPE/logs").status_code == 404


def test_task_priority_and_retry_fields(rig):
    response = rig.client.post("/api/tasks", json={
        "name": "urgent", "type": "health_check", "device_id": "MOCK-01",
        "priority": "high", "retry_count": 3})
    assert response.status_code == 201, response.text
    body = response.json()
    assert body["priority"] == "high" and body["retry_count"] == 3
    plain = rig.client.post("/api/tasks", json={"name": "plain"}).json()
    assert plain["priority"] == "normal" and plain["retry_count"] == 0
    assert rig.client.post("/api/tasks", json={"name": "x", "retry_count": 11}).status_code == 422
    assert rig.client.post("/api/tasks", json={"name": "x", "priority": "urgent"}).status_code == 422


def test_high_priority_runs_first(rig):
    low = rig.task(device_id="MOCK-01", duration_seconds=50, priority="low")
    high = rig.task(device_id="MOCK-01", duration_seconds=50, priority="high")
    rig.step()
    assert rig.get_task(high)["status"] == "running"
    assert rig.get_task(low)["status"] == "queued"


def test_old_logs_are_pruned(rig):
    farm = rig.client.app.state.farm
    old = datetime.now(timezone.utc) - timedelta(days=40)
    with farm._sessions() as db:
        db.add(ActivityLog(action="old", result="success", timestamp=old))
        db.add(ActivityLog(action="new", result="success"))
        db.commit()
    with farm._sessions() as db:
        assert farm.prune_old_logs(db) == 1
        db.commit()
    actions = [row["action"] for row in rig.client.get("/api/logs", params={"limit": 1000}).json()]
    assert "old" not in actions and "new" in actions
