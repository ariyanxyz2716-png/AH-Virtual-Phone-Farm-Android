from fastapi import APIRouter, Depends, Query

from app.api.deps import get_farm
from app.core.errors import Conflict
from app.providers.mock import MockDeviceProvider
from app.schemas import DeviceOut, LogOut, TaskOut
from app.services.farm import Farm

router = APIRouter(prefix="/api/devices", tags=["devices"])


@router.get("", response_model=list[DeviceOut])
async def list_devices(farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        return [farm.devices.view(db, d) for d in farm.devices.all(db)]


@router.get("/{device_id}", response_model=DeviceOut)
async def get_device(device_id: str, farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        return farm.devices.view(db, farm.devices.get(db, device_id))


@router.get("/{device_id}/tasks", response_model=list[TaskOut])
async def device_tasks(device_id: str, limit: int = Query(100, ge=1, le=500),
                       farm: Farm = Depends(get_farm)):
    """Task history of one device, newest first."""
    async with farm.transaction() as db:
        farm.devices.get(db, device_id)  # 404 when unknown
        return [TaskOut.model_validate(t)
                for t in farm.tasks.list_for_device(db, device_id, limit)]


@router.get("/{device_id}/logs", response_model=list[LogOut])
async def device_logs(device_id: str, limit: int = Query(200, ge=1, le=1000),
                      farm: Farm = Depends(get_farm)):
    """Activity log of one device, newest first."""
    async with farm.transaction() as db:
        farm.devices.get(db, device_id)  # 404 when unknown
        return [LogOut.model_validate(row)
                for row in farm.logs_for_device(db, device_id, limit)]


@router.post("/{device_id}/start", response_model=DeviceOut)
async def start_device(device_id: str, farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        device = farm.devices.get(db, device_id)
        await farm.devices.start(db, device)
        return farm.devices.view(db, device)


@router.post("/{device_id}/stop", response_model=DeviceOut)
async def stop_device(device_id: str, farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        return farm.devices.view(db, await farm.stop_device(db, device_id))


@router.post("/{device_id}/restart", response_model=DeviceOut)
async def restart_device(device_id: str, farm: Farm = Depends(get_farm)):
    async with farm.transaction() as db:
        return farm.devices.view(db, await farm.stop_device(db, device_id, restart=True))


@router.post("/{device_id}/simulate-error", response_model=DeviceOut)
async def simulate_error(device_id: str, farm: Farm = Depends(get_farm)):
    """Testing aid, available only with the mock provider."""
    if not isinstance(farm.provider, MockDeviceProvider):
        raise Conflict("Error simulation is only available for mock devices")
    async with farm.transaction() as db:
        device = farm.devices.get(db, device_id)
        if device.state == "offline":
            raise Conflict("Start the device before simulating an error")
        farm.provider.inject_error(device_id)
        await farm.devices.refresh(db, device)
        await farm.tasks.advance(db, device)
        return farm.devices.view(db, device)
