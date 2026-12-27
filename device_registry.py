"""Device records and lifecycle rules."""
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.errors import Conflict, NotFound
from app.db.models import Device, ServerConfiguration, Task
from app.domain import ACTIVE_STATES, DeviceState, utcnow
from app.providers.base import DeviceProvider, DeviceSnapshot
from app.schemas import DeviceOut
from app.services.events import EventBuffer


class DeviceRegistry:
    def __init__(self, provider: DeviceProvider, events: EventBuffer,
                 default_limit: int):
        self.provider = provider
        self.events = events
        self._default_limit = default_limit
        self._metrics: dict[str, DeviceSnapshot] = {}

    # --- settings ---
    def limit(self, db: Session) -> int:
        row = db.get(ServerConfiguration, "max_active_devices")
        return int(row.value) if row else self._default_limit

    def auto_assign(self, db: Session) -> bool:
        row = db.get(ServerConfiguration, "auto_assign")
        return row.value == "true" if row else True

    # --- queries ---
    def get(self, db: Session, device_id: str) -> Device:
        device = db.get(Device, device_id)
        if device is None:
            raise NotFound(f"Device {device_id} not found")
        return device

    def all(self, db: Session) -> list[Device]:
        return list(db.scalars(select(Device).order_by(Device.id)))

    def view(self, db: Session, device: Device) -> DeviceOut:
        task = db.get(Task, device.current_task_id) if device.current_task_id else None
        metrics = self._metrics.get(device.id)
        return DeviceOut(
            id=device.id, name=device.name, android_version=device.android_version,
            is_mock=device.is_mock, state=device.state, health=device.health,
            cpu_percent=metrics.cpu_percent if metrics else None,
            ram_percent=metrics.ram_percent if metrics else None,
            current_task_id=device.current_task_id,
            current_task_name=task.name if task else None,
            error=device.error, last_activity=device.last_activity)

    def changed(self, db: Session, device: Device) -> None:
        device.last_activity = utcnow()
        db.flush()
        self.events.add("device", self.view(db, device))

    def sync_inventory(self, db: Session) -> None:
        for info in self.provider.inventory():
            device = db.get(Device, info.id) or Device(id=info.id)
            device.name, device.android_version = info.name, info.android_version
            device.is_mock = self.provider.is_mock
            device.state, device.health = DeviceState.OFFLINE, "unknown"
            device.current_task_id, device.error, device.restart_pending = None, None, False
            db.add(device)

    # --- commands ---
    async def start(self, db: Session, device: Device) -> None:
        if device.state != DeviceState.OFFLINE:
            raise Conflict(f"{device.id} is {device.state}; only offline devices can start")
        active = sum(1 for d in self.all(db) if d.state in ACTIVE_STATES)
        limit = self.limit(db)
        if active >= limit:
            raise Conflict(f"Concurrent device limit reached ({limit}). "
                           "Stop a device or raise the limit in Settings.")
        await self.provider.start(device.id)
        device.state, device.health, device.error = DeviceState.STARTING, "unknown", None
        self.events.log(db, "device.start", "accepted", device.id)
        self.changed(db, device)

    async def stop(self, db: Session, device: Device, action: str = "device.stop") -> None:
        if device.state in (DeviceState.OFFLINE, DeviceState.STOPPING):
            raise Conflict(f"{device.id} is already {device.state}")
        await self.provider.stop(device.id)
        device.state, device.health, device.error = DeviceState.STOPPING, "unknown", None
        self.events.log(db, action, "accepted", device.id)
        self.changed(db, device)

    async def refresh(self, db: Session, device: Device) -> None:
        """Copy the provider's view into the record. Task state is handled by TaskManager."""
        snapshot = await self.provider.inspect(device.id)
        self._metrics[device.id] = snapshot
        state = snapshot.state
        if state == DeviceState.ONLINE and device.current_task_id:
            state = DeviceState.BUSY
        if state == device.state:
            return
        device.state, device.health, device.error = state, snapshot.health, snapshot.error
        if state == DeviceState.ERROR:
            device.restart_pending = False
            self.events.log(db, "device.error", "failure", device.id, snapshot.error)
        elif state in (DeviceState.ONLINE, DeviceState.OFFLINE):
            self.events.log(db, f"device.{state}", "success", device.id)
        self.changed(db, device)
        if state == DeviceState.OFFLINE and device.restart_pending:
            device.restart_pending = False
            await self.start(db, device)
