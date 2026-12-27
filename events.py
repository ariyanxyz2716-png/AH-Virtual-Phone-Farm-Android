"""Activity log writer plus the after-commit event buffer."""
from pydantic import BaseModel
from sqlalchemy.orm import Session

from app.db.models import ActivityLog
from app.schemas import LogOut
from app.ws.manager import ConnectionManager


class EventBuffer:
    """Collects events during a transaction and publishes them only after commit."""

    def __init__(self, manager: ConnectionManager):
        self._manager = manager
        self._pending: list[tuple[str, BaseModel]] = []

    def add(self, event_type: str, payload: BaseModel) -> None:
        self._pending.append((event_type, payload))

    def log(self, db: Session, action: str, result: str = "success",
            device_id: str | None = None, error: str | None = None) -> None:
        entry = ActivityLog(action=action, result=result, device_id=device_id, error=error)
        db.add(entry)
        db.flush()
        self.add("log", LogOut.model_validate(entry))

    def flush(self) -> bool:
        pending, self._pending = self._pending, []
        for event_type, payload in pending:
            self._manager.publish(event_type, payload.model_dump(mode="json"))
        return bool(pending)

    def discard(self) -> None:
        self._pending.clear()
