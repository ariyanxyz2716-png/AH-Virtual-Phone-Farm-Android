from fastapi import Request

from app.services.farm import Farm


def get_farm(request: Request) -> Farm:
    return request.app.state.farm
