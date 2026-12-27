from fastapi import APIRouter, Depends, Query

from app.api.deps import get_farm
from app.domain import TaskStatus
from app.schemas import TaskCreate, TaskOut
from app.services.farm import Farm

router = APIRouter(prefix="/api/tasks", tags=["tasks"])


@router.get("", response_model=list[TaskOut])
async def list_tasks(status: TaskStatus | None = None, limit: int = Query(200, ge=1, le=500),
                     farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        return [TaskOut.model_validate(t) for t in farm.tasks.list(db, status, limit)]


@router.post("", response_model=TaskOut, status_code=201)
async def create_task(body: TaskCreate, farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        return TaskOut.model_validate(farm.tasks.create(db, body))


async def _act(farm: Farm, task_id: int, action: str) -> TaskOut:
    async with farm.transaction() as db:
        task = farm.tasks.get(db, task_id)
        await getattr(farm.tasks, action)(db, task)
        return TaskOut.model_validate(task)


@router.post("/{task_id}/pause", response_model=TaskOut)
async def pause(task_id: int, farm: Farm = Depends(get_farm)):
    return await _act(farm, task_id, "pause")


@router.post("/{task_id}/resume", response_model=TaskOut)
async def resume(task_id: int, farm: Farm = Depends(get_farm)):
    return await _act(farm, task_id, "resume")


@router.post("/{task_id}/cancel", response_model=TaskOut)
async def cancel(task_id: int, farm: Farm = Depends(get_farm)):
    return await _act(farm, task_id, "cancel")
