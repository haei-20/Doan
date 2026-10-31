import re
from typing import Literal
from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field, field_validator


class TripCreate(BaseModel):
    started_at: datetime

    start_latitude: float | None = None
    start_longitude: float | None = None

class TripEnd(BaseModel):
    ended_at: datetime

    end_latitude: float | None = None
    end_longitude: float | None = None

    distance_km: float | None = None
    average_speed_kmh: float | None = None
    max_speed_kmh: float | None = None


class TripResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    started_at: datetime
    ended_at: datetime | None

    start_latitude: float | None
    start_longitude: float | None

    end_latitude: float | None
    end_longitude: float | None

    distance_km: float | None
    average_speed_kmh: float | None
    max_speed_kmh: float | None

    created_at: datetime

class TripDetailResponse(TripResponse):
    total_warnings: int
    attention_warnings: int
    danger_warnings: int

    # Số cảnh báo theo loại, ví dụ {"RED_LIGHT": 2, "OVER_SPEED": 1}
    warnings_by_type: dict[str, int] = {}


class WarningTypeStat(BaseModel):
    warning_type: str
    total: int
    attention: int
    danger: int


class WarningStatsResponse(BaseModel):
    total_trips: int
    total_warnings: int
    by_type: list[WarningTypeStat]

class WarningCreate(BaseModel):
    warning_type: str

    severity: Literal[
        "ATTENTION",
        "DANGER"
    ]

    message: str | None = None

    speed_kmh: float | None = None

    latitude: float | None = None
    longitude: float | None = None

    confidence: float | None = None

    details: dict | None = None

    occurred_at: datetime | None = None


class WarningResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    trip_id: int

    warning_type: str
    severity: str
    message: str | None

    speed_kmh: float | None

    latitude: float | None
    longitude: float | None

    confidence: float | None

    details: dict | None

    occurred_at: datetime


# ---------------- Người dùng / đăng nhập ----------------

USERNAME_PATTERN = r"^[A-Za-z0-9_.]{3,50}$"

EMAIL_PATTERN = r"^[^@\s]+@[^@\s]+\.[^@\s]+$"


def _clean_email(value: str | None) -> str | None:
    if value is None:
        return None

    value = value.strip()
    return value or None


class UserRegister(BaseModel):
    username: str = Field(pattern=USERNAME_PATTERN)
    password: str = Field(min_length=6, max_length=128)
    full_name: str = Field(min_length=1, max_length=100)
    email: str | None = Field(default=None, max_length=255)

    @field_validator("username")
    @classmethod
    def lower_username(cls, value: str) -> str:
        return value.lower()

    @field_validator("full_name")
    @classmethod
    def strip_full_name(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("Họ tên không được để trống")
        return value

    @field_validator("email")
    @classmethod
    def check_email(cls, value: str | None) -> str | None:
        return _check_email(value)


def _check_email(value: str | None) -> str | None:
    value = _clean_email(value)
    if value is not None and not re.match(EMAIL_PATTERN, value):
        raise ValueError("Email không hợp lệ")
    return value


class UserLogin(BaseModel):
    username: str = Field(min_length=1, max_length=50)
    password: str = Field(min_length=1, max_length=128)


class UserUpdate(BaseModel):
    full_name: str = Field(min_length=1, max_length=100)
    email: str | None = Field(default=None, max_length=255)

    @field_validator("full_name")
    @classmethod
    def strip_full_name(cls, value: str) -> str:
        value = value.strip()
        if not value:
            raise ValueError("Họ tên không được để trống")
        return value

    @field_validator("email")
    @classmethod
    def check_email(cls, value: str | None) -> str | None:
        return _check_email(value)


class PasswordChange(BaseModel):
    current_password: str = Field(min_length=1, max_length=128)
    new_password: str = Field(min_length=6, max_length=128)


class UserResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    username: str
    full_name: str
    email: str | None
    created_at: datetime


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserResponse
