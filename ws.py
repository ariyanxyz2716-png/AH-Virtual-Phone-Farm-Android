import asyncio
import contextlib

from fastapi import APIRouter, WebSocket, WebSocketDisconnect

from app.core.security import websocket_authorized

router = APIRouter()


@router.websocket("/ws")
async def events(websocket: WebSocket):
    if not websocket_authorized(websocket):
        await websocket.close(code=1008)
        return
    manager = websocket.app.state.farm.manager
    await websocket.accept()
    queue = manager.subscribe()

    async def send() -> None:
        await websocket.send_json({"type": "hello", "data": {}})
        while (event := await queue.get()) is not None:
            await websocket.send_json(event)
        await websocket.close(code=1013)

    async def receive() -> None:
        while True:
            await websocket.receive_text()

    jobs = [asyncio.create_task(send()), asyncio.create_task(receive())]
    try:
        done, _ = await asyncio.wait(jobs, return_when=asyncio.FIRST_COMPLETED)
        for job in done:
            with contextlib.suppress(WebSocketDisconnect, RuntimeError):
                job.result()
    finally:
        for job in jobs:
            job.cancel()
        manager.unsubscribe(queue)
