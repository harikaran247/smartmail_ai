
import hmac
import json
from fastapi import APIRouter, Depends, Header, HTTPException
from app.core.config import settings
from app.schemas.ai import EmailInput, CategoryResult, SummaryResult, PriorityResult, ReplyResult
from app.services import gemini

router = APIRouter(prefix="/api/ai", tags=["AI"])


def verify_service_key(x_service_key: str | None = Header(default=None)):
    if not settings.ai_service_key:
        raise HTTPException(status_code=503, detail="AI service authentication is not configured")
    if x_service_key is None or not hmac.compare_digest(x_service_key, settings.ai_service_key):
        raise HTTPException(status_code=401, detail="Invalid service credentials")


def run(operation, response_model, email: EmailInput):
    try:
        return response_model.model_validate(operation(email))
    except (TimeoutError, RuntimeError) as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    except (json.JSONDecodeError, ValueError) as exc:
        raise HTTPException(status_code=502, detail="Gemini returned an invalid response") from exc


@router.post("/categorize", response_model=CategoryResult, dependencies=[Depends(verify_service_key)])
def categorize(email: EmailInput):
    return run(gemini.categorize, CategoryResult, email)


@router.post("/summarize", response_model=SummaryResult, dependencies=[Depends(verify_service_key)])
def summarize(email: EmailInput):
    return run(gemini.summarize, SummaryResult, email)


@router.post("/priority", response_model=PriorityResult, dependencies=[Depends(verify_service_key)])
def priority(email: EmailInput):
    return run(gemini.priority, PriorityResult, email)


@router.post("/reply", response_model=ReplyResult, dependencies=[Depends(verify_service_key)])
def reply(email: EmailInput):
    return run(gemini.reply, ReplyResult, email)
