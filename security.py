"""Single shared-token auth. Replace these two checks to add users or JWT later."""
import secrets

from fastapi import HTTPException, Request, WebSocket


def token_ok(expected: str, authorization: str | None) -> bool:
    if not expected:
        return True
    return secrets.compare_digest((authorization or "").encode(), f"Bearer {expected}".encode())


def require_token(request: Request) -> None:
    if not token_ok(request.app.state.settings.api_token, request.headers.get("authorization")):
        raise HTTPException(401, "Missing or invalid API token")


def websocket_authorized(websocket: WebSocket) -> bool:
    return token_ok(websocket.app.state.settings.api_token, websocket.headers.get("authorization"))
