"""Task queue port. A Redis implementation can replace the database one later."""
from typing import Protocol

from sqlalchemy import or_, select
from sqlalchemy.orm import Session

from app.db.models import Task
from app.domain import TaskStatus


class TaskQueue(Protocol):
    def next_for(self, db: Session, device_id: str, auto_assign: bool) -> Task | None: ...


class DatabaseTaskQueue:
    """FIFO over queued rows. Unpinned tasks are taken only when auto-assign is on."""

    def next_for(self, db: Session, device_id: str, auto_assign: bool) -> Task | None:
        target = Task.requested_device_id == device_id
        if auto_assign:
            target = or_(target, Task.requested_device_id.is_(None))
        query = select(Task).where(Task.status == TaskStatus.QUEUED, target).order_by(Task.id)
        return db.scalars(query.limit(1)).first()
