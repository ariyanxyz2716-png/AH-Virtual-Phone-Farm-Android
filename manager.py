import asyncio


class ConnectionManager:
    """Fan-out with one bounded queue per client, so a slow client cannot stall others."""

    def __init__(self, queue_size: int = 500):
        self._queues: set[asyncio.Queue] = set()
        self._size = queue_size

    def subscribe(self) -> asyncio.Queue:
        queue: asyncio.Queue = asyncio.Queue(self._size)
        self._queues.add(queue)
        return queue

    def unsubscribe(self, queue: asyncio.Queue) -> None:
        self._queues.discard(queue)

    @property
    def client_count(self) -> int:
        return len(self._queues)

    def publish(self, event_type: str, data: dict) -> None:
        for queue in list(self._queues):
            try:
                queue.put_nowait({"type": event_type, "data": data})
            except asyncio.QueueFull:
                # Drop the lagging client; it resynchronises over REST after reconnecting.
                self._queues.discard(queue)
                while not queue.empty():
                    queue.get_nowait()
                queue.put_nowait(None)
