import pytest
from fastapi.testclient import TestClient
from starlette.websockets import WebSocketDisconnect

from app.core.config import Settings
from app.main import create_app
from app.providers.mock import MockDeviceProvider


class Clock:
    now = 0.0

    def __call__(self):
        return self.now


class Rig:
    def __init__(self, tmp_path, **overrides):
        self.clock = Clock()
        self.settings = Settings(_env_file=None,
                                 database_url=f"sqlite:///{tmp_path}/t.db", **overrides)
        provider = MockDeviceProvider(transition_seconds=2, clock=self.clock)
        self.client = TestClient(create_app(self.settings, provider, run_scheduler=False))

    def step(self, seconds=0.0):
        self.clock.now += seconds
        self.client.portal.call(self.client.app.state.farm.tick)

    def device(self, number):
        return self.client.get(f"/api/devices/MOCK-{number:02d}").json()

    def command(self, number, action):
        return self.client.post(f"/api/devices/MOCK-{number:02d}/{action}")

    def task(self, **body):
        response = self.client.post("/api/tasks", json={"name": "t", **body})
        assert response.status_code == 201, response.text
        return response.json()["id"]

    def get_task(self, task_id):
        return next(t for t in self.client.get("/api/tasks").json() if t["id"] == task_id)

    def act(self, task_id, action):
        return self.client.post(f"/api/tasks/{task_id}/{action}")


@pytest.fixture
def rig(tmp_path):
    rig = Rig(tmp_path)
    with rig.client:
        rig.step(3)
        yield rig


def test_health_and_twenty_mock_devices(rig):
    assert rig.client.get("/health").json()["status"] == "ok"
    devices = rig.client.get("/api/devices").json()
    assert len(devices) == 20 and all(d["is_mock"] for d in devices)
    assert all(d["cpu_percent"] is None and d["ram_percent"] is None for d in devices)
    assert [d["state"] for d in devices].count("online") == 2
    assert rig.client.get("/api/devices/NOPE").status_code == 404


def test_start_stop_restart_and_limit(rig):
    assert rig.command(3, "start").status_code == 409  # limit of 2
    assert rig.command(1, "stop").json()["state"] == "stopping"
    rig.step(3)
    assert rig.device(1)["state"] == "offline"
    assert rig.command(3, "start").json()["state"] == "starting"
    rig.step(3)
    assert rig.device(3)["state"] == "online"
    assert rig.command(3, "restart").json()["state"] == "stopping"
    rig.step(3)
    assert rig.device(3)["state"] == "starting"
    rig.step(3)
    assert rig.device(3)["state"] == "online"
    assert rig.command(1, "stop").status_code == 409


def test_limit_setting(rig):
    body = rig.client.put("/api/server/settings", json={"max_active_devices": 3}).json()
    assert body["max_active_devices"] == 3
    assert rig.command(3, "start").status_code == 200
    bad = rig.client.put("/api/server/settings", json={"max_active_devices": 21})
    assert bad.status_code == 422


def test_task_completes(rig):
    task_id = rig.task(device_id="MOCK-01", duration_seconds=10)
    rig.step()
    assert rig.get_task(task_id)["status"] == "running"
    assert rig.device(1)["state"] == "busy"
    rig.step(11)
    assert rig.get_task(task_id)["status"] == "completed"
    assert rig.device(1)["state"] == "online"
    assert rig.client.get("/api/server/status").json()["completed_tasks"] == 1


def test_pause_resume_preserves_progress(rig):
    task_id = rig.task(device_id="MOCK-01", duration_seconds=10)
    rig.step()
    rig.step(4)
    assert rig.act(task_id, "pause").json()["status"] == "paused"
    rig.step(100)
    assert rig.get_task(task_id)["progress"] == 40
    assert rig.act(task_id, "resume").json()["status"] == "running"
    rig.step(3)
    assert rig.get_task(task_id)["progress"] == 70


def test_cancel_queued_and_running(rig):
    running = rig.task(device_id="MOCK-01", duration_seconds=50)
    queued = rig.task(device_id="MOCK-01")
    rig.step()
    assert rig.get_task(queued)["status"] == "queued"
    assert rig.act(queued, "cancel").json()["status"] == "cancelled"
    assert rig.act(running, "cancel").json()["status"] == "cancelled"
    assert rig.device(1)["state"] == "online" and rig.device(1)["current_task_id"] is None
    assert rig.act(running, "cancel").status_code == 409
    assert rig.act(999, "cancel").status_code == 404


def test_failures(rig):
    failing = rig.task(device_id="MOCK-01", simulate_failure=True, duration_seconds=10)
    other = rig.task(device_id="MOCK-02", duration_seconds=50)
    rig.step()
    rig.step(6)
    assert rig.get_task(failing)["status"] == "failed"
    assert rig.command(2, "simulate-error").json()["state"] == "error"
    assert rig.get_task(other)["status"] == "failed"
    assert rig.client.get("/api/server/status").json()["system_status"] == "degraded"
    assert rig.command(2, "stop").status_code == 200
    logs = rig.client.get("/api/logs", params={"device_id": "MOCK-02"}).json()
    assert any(l["action"] == "device.error" and l["error"] for l in logs)
    assert logs[0]["timestamp"].endswith("Z")


def test_stopping_busy_device_fails_task(rig):
    task_id = rig.task(device_id="MOCK-01", duration_seconds=50)
    rig.step()
    rig.command(1, "stop")
    assert rig.get_task(task_id)["error"] == "Device stopped"


def test_auto_assign_off(rig):
    rig.client.put("/api/server/settings", json={"auto_assign": False})
    task_id = rig.task()
    rig.step()
    assert rig.get_task(task_id)["status"] == "queued"
    rig.client.put("/api/server/settings", json={"auto_assign": True})
    rig.step()
    assert rig.get_task(task_id)["status"] == "running"


def test_validation(rig):
    assert rig.client.post("/api/tasks", json={"name": "  "}).status_code == 422
    assert rig.client.post("/api/tasks", json={"name": "x", "device_id": "NO"}).status_code == 404


def test_websocket_receives_updates(rig):
    with rig.client.websocket_connect("/ws") as socket:
        assert socket.receive_json()["type"] == "hello"
        rig.command(1, "stop")
        seen = {socket.receive_json()["type"] for _ in range(3)}
        assert seen == {"log", "device", "stats"}


def test_restart_recovers_interrupted_tasks(tmp_path):
    first = Rig(tmp_path)
    with first.client:
        first.step(3)
        task_id = first.task(duration_seconds=50)
        first.step()
    second = Rig(tmp_path)
    with second.client:
        assert second.get_task(task_id)["status"] == "failed"
        assert len(second.client.get("/api/devices").json()) == 20


def test_token_required(tmp_path):
    rig = Rig(tmp_path, api_token="test-token")
    with rig.client:
        assert rig.client.get("/health").status_code == 200
        assert rig.client.get("/api/devices").status_code == 401
        headers = {"Authorization": "Bearer test-token"}
        assert rig.client.get("/api/devices", headers=headers).status_code == 200
        with pytest.raises(WebSocketDisconnect):
            with rig.client.websocket_connect("/ws") as socket:
                socket.receive_json()
        with rig.client.websocket_connect("/ws", headers=headers) as socket:
            assert socket.receive_json()["type"] == "hello"
