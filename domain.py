from datetime import datetime, timezone
from enum import StrEnum


class DeviceState(StrEnum):
    OFFLINE = "offline"
    STARTING = "starting"
    ONLINE = "online"
    BUSY = "busy"
    STOPPING = "stopping"
    ERROR = "error"


ACTIVE_STATES = {DeviceState.STARTING, DeviceState.ONLINE, DeviceState.BUSY, DeviceState.STOPPING}


class TaskStatus(StrEnum):
    QUEUED = "queued"
    RUNNING = "running"
    PAUSED = "paused"
    COMPLETED = "completed"
    FAILED = "failed"
    CANCELLED = "cancelled"


class TaskType(StrEnum):
    HEALTH_CHECK = "health_check"
    SCREENSHOT = "screenshot"
    OPEN_APP = "open_app"
    WAIT = "wait"


def utcnow() -> datetime:
    return datetime.now(timezone.utc)
