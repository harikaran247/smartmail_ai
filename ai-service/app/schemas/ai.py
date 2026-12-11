from typing import Literal
from pydantic import BaseModel, Field


class EmailInput(BaseModel):
    subject: str = Field(min_length=1, max_length=255)
    sender: str = Field(min_length=1, max_length=190)
    recipient: str = Field(min_length=1, max_length=190)
    body: str = Field(min_length=1, max_length=20000)
    tone: Literal["professional", "friendly", "formal"] = "professional"


class CategoryResult(BaseModel):
    category: Literal["WORK", "PERSONAL", "PROMOTIONS", "FINANCE", "IMPORTANT", "OTHER"]


class SummaryResult(BaseModel):
    summary: str
    important_information: list[str]
    deadlines: list[str]
    action_items: list[str]


class PriorityResult(BaseModel):
    priority: Literal["HIGH", "MEDIUM", "LOW"]
    reason: str = Field(max_length=500)


class ReplyResult(BaseModel):
    reply: str
