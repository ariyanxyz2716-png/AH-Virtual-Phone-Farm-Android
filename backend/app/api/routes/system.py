"""Logs, server status and server settings."""
from fastapi import APIRouter, Depends, Query
from sqlalchemy import select

from app.api.deps import get_farm
from app.db.models import ActivityLog
from app.schemas import LogOut, SettingsUpdate, StatsOut
from app.services.farm import Farm

router = APIRouter(prefix="/api", tags=["system"])


@router.get("/logs", response_model=list[LogOut])
async def logs(device_id: str | None = None, limit: int = Query(200, ge=1, le=1000),
               farm: Farm = Depends(get_farm)):
    query = select(ActivityLog).order_by(ActivityLog.id.desc()).limit(limit)
    if device_id:
        query = query.where(ActivityLog.device_id == device_id)
    async with farm.transaction() as db:
        return [LogOut.model_validate(row) for row in db.scalars(query)]


@router.get("/server/status", response_model=StatsOut)
async def status(farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        return farm.stats(db)


@router.get("/stats", response_model=StatsOut)
async def stats(farm: Farm = Depends(get_farm)):
    """Same overview as /api/server/status, under the shorter Phase 2 path."""
    async with farm.transaction() as db:
        return farm.stats(db)


@router.put("/server/settings", response_model=StatsOut)
async def update_settings(body: SettingsUpdate, farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        farm.update_settings(db, body)
        return farm.stats(db)
