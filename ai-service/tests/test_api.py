from fastapi.testclient import TestClient
from app.main import app
from app.core.config import settings

client = TestClient(app)
payload = {"subject": "Hello", "sender": "a@example.com", "recipient": "b@example.com", "body": "Hello"}


def test_health():
    assert client.get("/health").json() == {"status": "ok"}


def test_ai_requires_service_key(monkeypatch):
    monkeypatch.setattr(settings, "ai_service_key", "test-key")
    response = client.post("/api/ai/categorize", json=payload)
    assert response.status_code == 401


def test_ai_rejects_invalid_input(monkeypatch):
    monkeypatch.setattr(settings, "ai_service_key", "test-key")
    response = client.post("/api/ai/categorize", headers={"X-Service-Key": "test-key"}, json={})
    assert response.status_code == 422


def test_ai_returns_validated_gemini_result(monkeypatch):
    monkeypatch.setattr(settings, "ai_service_key", "test-key")
    monkeypatch.setattr("app.api.routes.gemini.categorize", lambda _: {"category": "WORK"})
    response = client.post("/api/ai/categorize", headers={"X-Service-Key": "test-key"}, json=payload)
    assert response.status_code == 200
    assert response.json() == {"category": "WORK"}


def test_ai_summarize_and_reply(monkeypatch):
    monkeypatch.setattr(settings, "ai_service_key", "test-key")
    monkeypatch.setattr("app.api.routes.gemini.summarize", lambda _: {
        "summary": "Short summary",
        "important_information": [],
        "deadlines": [],
        "action_items": ["Reply"],
    })
    monkeypatch.setattr("app.api.routes.gemini.reply", lambda _: {"reply": "Thanks for reaching out."})

    sum_res = client.post("/api/ai/summarize", headers={"X-Service-Key": "test-key"}, json=payload)
    assert sum_res.status_code == 200
    assert sum_res.json()["summary"] == "Short summary"

    rep_res = client.post("/api/ai/reply", headers={"X-Service-Key": "test-key"}, json={**payload, "tone": "friendly"})
    assert rep_res.status_code == 200
    assert rep_res.json()["reply"] == "Thanks for reaching out."


def test_ai_priority_rejects_overlong_reason(monkeypatch):
    monkeypatch.setattr(settings, "ai_service_key", "test-key")
    monkeypatch.setattr("app.api.routes.gemini.priority", lambda _: {"priority": "HIGH", "reason": "x" * 501})
    response = client.post("/api/ai/priority", headers={"X-Service-Key": "test-key"}, json=payload)
    assert response.status_code == 502
