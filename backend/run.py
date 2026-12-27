"""Entry point: python run.py"""
import sys

import uvicorn

from app.core.config import Settings
from app.main import create_app

LOOPBACK = {"127.0.0.1", "localhost", "::1"}


def main() -> None:
    settings = Settings()
    if settings.host not in LOOPBACK and not settings.api_token:
        sys.exit("Refusing to listen on a network address without AHVPF_API_TOKEN.")
    uvicorn.run(create_app(settings), host=settings.host, port=settings.port,
                log_level=settings.log_level.lower())


if __name__ == "__main__":
    main()
