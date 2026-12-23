from fastapi import APIRouter, Request

from app.schemas.health import HealthResponse

router = APIRouter(tags=["health"])


@router.get("/health")
async def health(request: Request) -> HealthResponse:
    return HealthResponse(
        service=request.app.state.settings.service_name, version=request.app.version
    )
