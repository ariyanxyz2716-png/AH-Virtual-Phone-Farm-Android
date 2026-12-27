"""Task queue port. A Redis implementation can replace the database one later."""
from typing import Protocol

from sqlalchemy import case, or_, select
from sqlalchemy.orm import Session

from app.db.models import Task
from app.domain import TaskPriority, TaskStatus


class TaskQueue(Protocol):
    def next_for(self, db: Session, device_id: str, auto_assign: bool) -> Task | None: ...


class DatabaseTaskQueue:
    """Priority first (HIGH, NORMAL, LOW), FIFO inside each level.
    Unpinned tasks are taken only when auto-assign is on."""

    def next_for(self, db: Session, device_id: str, auto_assign: bool) -> Task | None:
        target = Task.requested_device_id == device_id
        if auto_assign:
            target = or_(target, Task.requested_device_id.is_(None))
        priority_order = case(
            (Task.priority == TaskPriority.HIGH, 0),
            (Task.priority == TaskPriority.NORMAL, 1),
            else_=2,
        )
        query = (select(Task)
                 .where(Task.status == TaskStatus.QUEUED, target)
                 .order_by(priority_order, Task.id))
        return db.scalars(query.limit(1)).first()
