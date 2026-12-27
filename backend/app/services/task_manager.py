"""Task lifecycle: queued -> running <-> paused -> completed | failed | cancelled."""
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.errors import Conflict, NotFound
from app.db.models import Device, Task, TaskExecution
from app.domain import DeviceState, TaskStatus, TaskType, utcnow
from app.schemas import TaskCreate, TaskOut
from app.services.device_registry import DeviceRegistry
from app.services.queue import TaskQueue

FINISHED = (TaskStatus.COMPLETED, TaskStatus.FAILED, TaskStatus.CANCELLED)


class TaskManager:
    def __init__(self, registry: DeviceRegistry, queue: TaskQueue):
        self.registry = registry
        self.provider = registry.provider
        self.events = registry.events
        self.queue = queue

    def get(self, db: Session, task_id: int) -> Task:
        task = db.get(Task, task_id)
        if task is None:
            raise NotFound(f"Task {task_id} not found")
        return task

    def list(self, db: Session, status: TaskStatus | None, limit: int) -> list[Task]:
        query = select(Task).order_by(Task.id.desc()).limit(limit)
        if status:
            query = query.where(Task.status == status)
        return list(db.scalars(query))

    def list_for_device(self, db: Session, device_id: str, limit: int) -> "list[Task]":
        """Task history of one device: ran on it, or pinned to it."""
        query = (select(Task)
                 .where((Task.device_id == device_id)
                        | (Task.requested_device_id == device_id))
                 .order_by(Task.id.desc()).limit(limit))
        return list(db.scalars(query))

    def create(self, db: Session, request: TaskCreate) -> Task:
        if request.device_id:
            self.registry.get(db, request.device_id)
        task = Task(name=request.name, type=request.type,
                    requested_device_id=request.device_id, status=TaskStatus.QUEUED,
                    duration_seconds=request.duration_seconds,
                    simulate_failure=request.simulate_failure,
                    priority=request.priority, retry_count=request.retry_count)
        db.add(task)
        db.flush()
        self._changed(db, task, "task.create")
        return task

    async def pause(self, db: Session, task: Task) -> None:
        if task.status not in (TaskStatus.QUEUED, TaskStatus.RUNNING):
            raise Conflict(f"Cannot pause a {task.status} task")
        if task.status == TaskStatus.RUNNING:
            await self.provider.pause_job(task.device_id)
        task.status = TaskStatus.PAUSED
        self._changed(db, task, "task.pause")

    async def resume(self, db: Session, task: Task) -> None:
        if task.status != TaskStatus.PAUSED:
            raise Conflict(f"Cannot resume a {task.status} task")
        if task.device_id:  # it had started, so the device is still holding it
            await self.provider.resume_job(task.device_id)
            task.status = TaskStatus.RUNNING
        else:
            task.status = TaskStatus.QUEUED
        self._changed(db, task, "task.resume")

    async def cancel(self, db: Session, task: Task) -> None:
        if task.status in FINISHED:
            raise Conflict(f"Cannot cancel a {task.status} task")
        if task.device_id:
            await self.provider.cancel_job(task.device_id)
        self._finish(db, task, TaskStatus.CANCELLED, None)

    async def fail_for_device(self, db: Session, device: Device, reason: str) -> None:
        if device.current_task_id:
            await self.provider.cancel_job(device.id)
            self._finish(db, self.get(db, device.current_task_id), TaskStatus.FAILED, reason)

    def recover(self, db: Session) -> None:
        """After a server restart, started work cannot be trusted any more."""
        query = select(Task).where(Task.status.in_([TaskStatus.RUNNING, TaskStatus.PAUSED]),
                                   Task.device_id.is_not(None))
        for task in db.scalars(query):
            self._finish(db, task, TaskStatus.FAILED, "Interrupted by server restart")

    async def advance(self, db: Session, device: Device) -> None:
        """Move this device's current task forward, or hand it the next queued one."""
        if device.current_task_id:
            task = self.get(db, device.current_task_id)
            if device.state != DeviceState.BUSY:
                await self.fail_for_device(db, device, device.error or f"Device {device.state}")
                return
            if task.status != TaskStatus.RUNNING:
                return
            job = await self.provider.job_status(device.id)
            if job is None:
                self._finish(db, task, TaskStatus.FAILED, "Device lost the job")
                return
            moved = job.progress != task.progress
            task.progress = job.progress
            if job.done:
                status = TaskStatus.FAILED if job.error else TaskStatus.COMPLETED
                self._finish(db, task, status, job.error)
            elif moved:
                self._publish(db, task)
        elif device.state == DeviceState.ONLINE:
            task = self.queue.next_for(db, device.id, self.registry.auto_assign(db))
            if task is None:
                return
            await self.provider.start_job(device.id, TaskType(task.type),
                                          task.duration_seconds, task.simulate_failure)
            task.status, task.device_id = TaskStatus.RUNNING, device.id
            db.add(TaskExecution(task_id=task.id, device_id=device.id))
            device.current_task_id, device.state = task.id, DeviceState.BUSY
            self._changed(db, task, "task.start")
            self.registry.changed(db, device)

    def _finish(self, db: Session, task: Task, status: TaskStatus, error: str | None) -> None:
        task.status, task.error = status, error
        if status == TaskStatus.COMPLETED:
            task.progress = 100
        execution = db.scalars(select(TaskExecution).where(
            TaskExecution.task_id == task.id, TaskExecution.finished_at.is_(None))).first()
        if execution:
            execution.finished_at, execution.result, execution.error = utcnow(), status, error
        self._changed(db, task, f"task.{status}", "failure" if error else "success", error)
        device = db.get(Device, task.device_id) if task.device_id else None
        if device and device.current_task_id == task.id:
            device.current_task_id = None
            if device.state == DeviceState.BUSY:
                device.state = DeviceState.ONLINE
            self.registry.changed(db, device)

    def _changed(self, db: Session, task: Task, action: str, result: str = "success",
                 error: str | None = None) -> None:
        self.events.log(db, action, result, task.device_id or task.requested_device_id, error)
        self._publish(db, task)

    def _publish(self, db: Session, task: Task) -> None:
        task.updated_at = utcnow()
        db.flush()
        self.events.add("task", TaskOut.model_validate(task))
