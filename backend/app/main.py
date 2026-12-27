"""Application factory and dependency wiring."""
import asyncio
import contextlib

from fastapi import Depends, FastAPI, Request
from fastapi.responses import JSONResponse

from app.api.routes import devices, system, tasks, ws
from app.core.config import Settings
from app.core.errors import DomainError
from app.core.logging import configure_logging
from app.core.security import require_token
from app.db.session import make_session_factory, upgrade_schema
from app.providers.base import DeviceProvider
from app.providers.mock import MockDeviceProvider
from app.services.farm import Farm
from app.ws.manager import ConnectionManager

VERSION = "0.1.0"


def create_app(settings: Settings | None = None, provider: DeviceProvider | None = None,
               run_scheduler: bool = True) -> FastAPI:
    settings = settings or Settings()

    @contextlib.asynccontextmanager
    async def lifespan(app: FastAPI):
        configure_logging(settings.log_level)
        upgrade_schema(settings.database_url)
        sessions = make_session_factory(settings.database_url)
        farm = Farm(sessions, provider or MockDeviceProvider(
            settings.mock_device_count, settings.transition_seconds),
            ConnectionManager(), settings.max_active_devices,
            log_retention_days=settings.log_retention_days)
        await farm.boot(settings.auto_start_devices)
        app.state.farm = farm
        loop = asyncio.create_task(farm.run(settings.tick_seconds)) if run_scheduler else None
        yield
        if loop:
            loop.cancel()
            with contextlib.suppress(asyncio.CancelledError):
                await loop
        sessions.kw["bind"].dispose()

    app = FastAPI(title="AH Virtual Phone Farm", version=VERSION, lifespan=lifespan)
    app.state.settings = settings

    @app.exception_handler(DomainError)
    async def domain_error(_: Request, error: DomainError):
        return JSONResponse({"detail": str(error)}, status_code=error.status_code)

    @app.get("/health", tags=["system"])
    async def health():
        return {"status": "ok", "service": "ah-virtual-phone-farm", "version": VERSION}

    for module in (devices, tasks, system):
        app.include_router(module.router, dependencies=[Depends(require_token)])
    app.include_router(ws.router)
    return app
