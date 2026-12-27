"""Live check against a real server process: python tests/e2e_live.py"""
import asyncio
import json
import os
import subprocess
import sys
import tempfile
import time
import urllib.request
from pathlib import Path

from websockets.asyncio.client import connect

BACKEND = Path(__file__).resolve().parents[1]
BASE = "127.0.0.1:8765"


def call(method, path, body=None):
    request = urllib.request.Request(
        f"http://{BASE}{path}", method=method,
        data=json.dumps(body).encode() if body else None,
        headers={"Content-Type": "application/json"})
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    with opener.open(request, timeout=5) as response:
        return json.load(response)


def start_server(database):
    env = os.environ | {"AHVPF_PORT": "8765", "AHVPF_DATABASE_URL": f"sqlite:///{database}",
                        "AHVPF_TRANSITION_SECONDS": "1", "AHVPF_API_TOKEN": "",
                        "AHVPF_HOST": "127.0.0.1"}
    process = subprocess.Popen([sys.executable, "run.py"], cwd=BACKEND, env=env,
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for _ in range(100):
        try:
            call("GET", "/health")
            return process
        except OSError:
            time.sleep(0.1)
    process.kill()
    raise RuntimeError("server did not start")


async def watch_task(socket, task_id):
    async with asyncio.timeout(15):
        while True:
            event = json.loads(await socket.recv())
            if event["type"] == "task" and event["data"]["id"] == task_id:
                if event["data"]["status"] == "completed":
                    return


async def main():
    with tempfile.TemporaryDirectory() as folder:
        database = Path(folder) / "e2e.db"
        server = start_server(database)
        try:
            print("PASS backend starts and /health answers")
            assert len(call("GET", "/api/devices")) == 20
            print("PASS 20 devices listed")
            socket = await connect(f"ws://{BASE}/ws", proxy=None)
            assert json.loads(await socket.recv())["type"] == "hello"
            task = call("POST", "/api/tasks", {"name": "live", "duration_seconds": 2})
            await watch_task(socket, task["id"])
            print("PASS task ran to completion, updates arrived over WebSocket")
            server.terminate()
            server.wait(10)
            try:
                async with asyncio.timeout(10):
                    while True:
                        await socket.recv()
            except TimeoutError:
                raise
            except Exception:
                print("PASS client sees the disconnect")
            server = start_server(database)
            async with connect(f"ws://{BASE}/ws", proxy=None) as again:
                assert json.loads(await again.recv())["type"] == "hello"
            assert any(t["id"] == task["id"] for t in call("GET", "/api/tasks"))
            print("PASS reconnect after server restart, history kept")
        finally:
            server.terminate()
            server.wait(10)


asyncio.run(main())
