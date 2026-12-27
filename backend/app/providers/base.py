"""Contract between the farm and whatever hosts the devices.

Phase 1 ships MockDeviceProvider. A later EmulatorProvider (ADB / Appium UiAutomator2)
implements the same interface; services and API stay unchanged.
"""
from abc import ABC, abstractmethod
from dataclasses import dataclass

from app.domain import DeviceState, TaskType


@dataclass(frozen=True)
class DeviceInfo:
    id: str
    name: str
    android_version: str


@dataclass(frozen=True)
class DeviceSnapshot:
    state: DeviceState  # offline, starting, online, stopping or error
    health: str = "unknown"
    cpu_percent: float | None = None  # None means not measured
    ram_percent: float | None = None
    error: str | None = None


@dataclass(frozen=True)
class JobSnapshot:
    progress: int
    done: bool = False
    error: str | None = None


class DeviceProvider(ABC):
    name: str
    is_mock: bool

    @abstractmethod
    def inventory(self) -> list[DeviceInfo]: ...

    @abstractmethod
    async def start(self, device_id: str) -> None: ...

    @abstractmethod
    async def stop(self, device_id: str) -> None: ...

    @abstractmethod
    async def inspect(self, device_id: str) -> DeviceSnapshot: ...

    @abstractmethod
    async def start_job(self, device_id: str, task_type: TaskType, duration: int,
                        fail: bool) -> None: ...

    @abstractmethod
    async def job_status(self, device_id: str) -> JobSnapshot | None: ...

    @abstractmethod
    async def pause_job(self, device_id: str) -> None: ...

    @abstractmethod
    async def resume_job(self, device_id: str) -> None: ...

    @abstractmethod
    async def cancel_job(self, device_id: str) -> None: ...
