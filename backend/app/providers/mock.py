"""Timer-based simulation. Never talks to ADB and never reports hardware figures."""
import time
from collections.abc import Callable
from dataclasses import dataclass

from app.domain import DeviceState, TaskType
from app.providers.base import DeviceInfo, DeviceProvider, DeviceSnapshot, JobSnapshot


@dataclass
class _Device:
    state: DeviceState = DeviceState.OFFLINE
    since: float = 0.0
    error: str | None = None


@dataclass
class _Job:
    duration: float
    fail: bool
    elapsed: float = 0.0
    resumed_at: float | None = 0.0  # None while paused


class MockDeviceProvider(DeviceProvider):
    name = "mock"
    is_mock = True

    def __init__(self, count: int = 20, transition_seconds: float = 2.0,
                 clock: Callable[[], float] = time.monotonic):
        self._clock = clock
        self._transition = transition_seconds
        self._devices = {f"MOCK-{i:02d}": _Device() for i in range(1, count + 1)}
        self._jobs: dict[str, _Job] = {}

    def inventory(self) -> list[DeviceInfo]:
        versions = ("13", "14", "15")
        return [DeviceInfo(key, f"Mock Phone {key[-2:]}", versions[i % 3])
                for i, key in enumerate(self._devices)]

    async def start(self, device_id: str) -> None:
        self._set(device_id, DeviceState.STARTING)

    async def stop(self, device_id: str) -> None:
        self._jobs.pop(device_id, None)
        self._set(device_id, DeviceState.STOPPING)

    async def inspect(self, device_id: str) -> DeviceSnapshot:
        device = self._devices[device_id]
        if self._clock() - device.since >= self._transition:
            if device.state == DeviceState.STARTING:
                device.state = DeviceState.ONLINE
            elif device.state == DeviceState.STOPPING:
                device.state = DeviceState.OFFLINE
        health = {DeviceState.ONLINE: "healthy", DeviceState.ERROR: "unhealthy"}.get(
            device.state, "unknown")
        return DeviceSnapshot(device.state, health, error=device.error)

    def inject_error(self, device_id: str, message: str = "Simulated device failure") -> None:
        self._jobs.pop(device_id, None)
        self._set(device_id, DeviceState.ERROR)
        self._devices[device_id].error = message

    async def start_job(self, device_id: str, task_type: TaskType, duration: int,
                        fail: bool) -> None:
        self._jobs[device_id] = _Job(duration, fail, resumed_at=self._clock())

    async def job_status(self, device_id: str) -> JobSnapshot | None:
        job = self._jobs.get(device_id)
        if job is None:
            return None
        ratio = min(1.0, self._elapsed(job) / job.duration)
        if job.fail and ratio >= 0.5:
            return JobSnapshot(50, done=True, error="Simulated task failure")
        return JobSnapshot(int(ratio * 100), done=ratio >= 1.0)

    async def pause_job(self, device_id: str) -> None:
        job = self._jobs[device_id]
        job.elapsed, job.resumed_at = self._elapsed(job), None

    async def resume_job(self, device_id: str) -> None:
        self._jobs[device_id].resumed_at = self._clock()

    async def cancel_job(self, device_id: str) -> None:
        self._jobs.pop(device_id, None)

    def _elapsed(self, job: _Job) -> float:
        if job.resumed_at is None:
            return job.elapsed
        return job.elapsed + self._clock() - job.resumed_at

    def _set(self, device_id: str, state: DeviceState) -> None:
        device = self._devices[device_id]
        device.state, device.since, device.error = state, self._clock(), None
