from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field

from app.domain import DeviceState, TaskPriority, TaskStatus, TaskType


class DeviceOut(BaseModel):
    id: str
    name: str
    android_version: str
    is_mock: bool
    state: DeviceState
    health: str
    cpu_percent: float | None
    ram_percent: float | None
    current_task_id: int | None
    current_task_name: str | None
    error: str | None
    last_activity: datetime


class TaskCreate(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)
    name: str = Field(min_length=1, max_length=120)
    type: TaskType = TaskType.HEALTH_CHECK
    device_id: str | None = None
    duration_seconds: int = Field(10, ge=1, le=3600)
    simulate_failure: bool = False
    priority: TaskPriority = TaskPriority.NORMAL
    retry_count: int = Field(0, ge=0, le=10)


class TaskOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    id: int
    name: str
    type: TaskType
    requested_device_id: str | None
    device_id: str | None
    status: TaskStatus
    progress: int
    duration_seconds: int
    error: str | None
    priority: TaskPriority
    retry_count: int
    created_at: datetime
    updated_at: datetime


class LogOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    id: int
    timestamp: datetime
    device_id: str | None
    action: str
    result: str
    error: str | None


class StatsOut(BaseModel):
    total_devices: int
    online_devices: int
    offline_devices: int
    error_devices: int
    queued_tasks: int
    running_tasks: int
    completed_tasks: int
    completed_today: int
    failed_tasks: int
    max_active_devices: int
    auto_assign: bool
    system_status: str
    provider: str


class SettingsUpdate(BaseModel):
    model_config = ConfigDict(extra="forbid")
    max_active_devices: int | None = Field(None, ge=1, le=20)
    auto_assign: bool | None = None
