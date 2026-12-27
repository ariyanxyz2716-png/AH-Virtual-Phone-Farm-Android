"""Unit of work and scheduler tick. All mutations are serialised through one lock."""
import asyncio
import logging
from contextlib import asynccontextmanager

from sqlalchemy import func, select
from sqlalchemy.orm import Session, sessionmaker

from app.db.models import Device, ServerConfiguration, Task
from app.domain import DeviceState, TaskStatus
from app.providers.base import DeviceProvider
from app.schemas import SettingsUpdate, StatsOut
from app.services.device_registry import DeviceRegistry
from app.services.events import EventBuffer
from app.services.queue import DatabaseTaskQueue
from app.services.task_manager import TaskManager
from app.ws.manager import ConnectionManager

logger = logging.getLogger(__name__)


class Farm:
    def __init__(self, sessions: sessionmaker[Session], provider: DeviceProvider,
                 manager: ConnectionManager, default_limit: int):
        self._sessions = sessions
        self._lock = asyncio.Lock()
        self.manager = manager
        self.provider = provider
        self.events = EventBuffer(manager)
        self.devices = DeviceRegistry(provider, self.events, default_limit)
        self.tasks = TaskManager(self.devices, DatabaseTaskQueue())

    @asynccontextmanager
    async def transaction(self):
        async with self._lock:
            with self._sessions() as db:
                try:
                    yield db
                    db.commit()
                except BaseException:
                    db.rollback()
                    self.events.discard()
                    raise
                if self.events.flush():
                    self.events.add("stats", self.stats(db))
                    self.events.flush()

    async def boot(self, auto_start: int) -> None:
        async with self.transaction() as db:
            self.tasks.recover(db)
            self.devices.sync_inventory(db)
            db.flush()
            for device in self.devices.all(db)[:min(auto_start, self.devices.limit(db))]:
                await self.devices.start(db, device)
            self.events.log(db, "server.start")

    async def tick(self) -> None:
        async with self.transaction() as db:
            for device in self.devices.all(db):
                await self.devices.refresh(db, device)
                await self.tasks.advance(db, device)

    async def run(self, interval: float) -> None:
        while True:
            try:
                await self.tick()
            except Exception:
                logger.exception("Scheduler tick failed")
            await asyncio.sleep(interval)

    async def stop_device(self, db: Session, device_id: str, restart: bool = False) -> Device:
        device = self.devices.get(db, device_id)
        if restart and device.state == DeviceState.OFFLINE:
            await self.devices.start(db, device)
            return device
        action = "device.restart" if restart else "device.stop"
        await self.devices.stop(db, device, action)
        device.restart_pending = restart
        await self.tasks.fail_for_device(db, device,
                                         "Device restarted" if restart else "Device stopped")
        return device

    def update_settings(self, db: Session, update: SettingsUpdate) -> None:
        for key, value in update.model_dump(exclude_none=True).items():
            text = str(value).lower()
            db.merge(ServerConfiguration(key=key, value=text))
            db.flush()
            self.events.log(db, f"settings.{key}={text}")

    def stats(self, db: Session) -> StatsOut:
        def counts(column) -> dict[str, int]:
            return dict(db.execute(select(column, func.count()).group_by(column)).all())

        devices, tasks = counts(Device.state), counts(Task.status)
        total = sum(devices.values())
        offline = devices.get(DeviceState.OFFLINE, 0)
        errors = devices.get(DeviceState.ERROR, 0)
        return StatsOut(
            total_devices=total,
            online_devices=devices.get(DeviceState.ONLINE, 0) + devices.get(DeviceState.BUSY, 0),
            offline_devices=offline, error_devices=errors,
            queued_tasks=tasks.get(TaskStatus.QUEUED, 0),
            running_tasks=tasks.get(TaskStatus.RUNNING, 0),
            completed_tasks=tasks.get(TaskStatus.COMPLETED, 0),
            failed_tasks=tasks.get(TaskStatus.FAILED, 0),
            max_active_devices=self.devices.limit(db),
            auto_assign=self.devices.auto_assign(db),
            system_status="degraded" if errors else "operational",
            provider=self.provider.name)
