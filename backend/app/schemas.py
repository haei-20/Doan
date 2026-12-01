import re
from typing import Literal
from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field, field_validator


class TripCreate(BaseModel):
    started_at: datetime

    # Xe của người dùng (chỉ lưu trên điện thoại); để trống = không gán xe
    vehicle_id: str | None = Field(default=None, min_length=1, max_length=64)
    vehicle_name: str | None = Field(default=None, min_length=1, max_length=40)

    # Điện thoại ghi hành trình (xe khác nhau theo từng máy); để trống = không rõ máy
    device_id: str | None = Field(default=None, min_length=1, max_length=64)
    device_name: str | None = Field(default=None, min_length=1, max_length=40)

    start_latitude: float | None = None
    start_longitude: float | None = None


class TripEnd(BaseModel):
    ended_at: datetime

    end_latitude: float | None = None
    end_longitude: float | None = None

    # Quãng đường / tốc độ không được âm
    distance_km: float | None = Field(default=None, ge=0)
    average_speed_kmh: float | None = Field(default=None, ge=0)
    max_speed_kmh: float | None = Field(default=None, ge=0)


class TripResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    started_at: datetime
    ended_at: datetime | None

    vehicle_id: str | None = None
    vehicle_name: str | None = None

    device_id: str | None = None
    device_name: str | None = None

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

    # Số cảnh báo theo loại, ví dụ {"COLLISION": 2, "DISTANCE": 1}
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

EMAIL_PATTERN = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")


def _normalize_email(value: str) -> str:
    value = value.strip().lower()

    if not EMAIL_PATTERN.match(value):
        raise ValueError("Email không hợp lệ")

    return value


def _strip_full_name(value: str) -> str:
    value = value.strip()

    if not value:
        raise ValueError("Họ tên không được để trống")

    return value


class UserRegister(BaseModel):
    email: str = Field(max_length=255)
    password: str = Field(min_length=6, max_length=128)
    full_name: str = Field(min_length=1, max_length=100)

    _email = field_validator("email")(_normalize_email)
    _full_name = field_validator("full_name")(_strip_full_name)


class UserLogin(BaseModel):
    email: str = Field(min_length=1, max_length=255)
    password: str = Field(min_length=1, max_length=128)

    @field_validator("email")
    @classmethod
    def lower_email(cls, value: str) -> str:
        return value.strip().lower()


class UserUpdate(BaseModel):
    full_name: str = Field(min_length=1, max_length=100)

    _full_name = field_validator("full_name")(_strip_full_name)


class PasswordChange(BaseModel):
    current_password: str = Field(min_length=1, max_length=128)
    new_password: str = Field(min_length=6, max_length=128)


class AccountDelete(BaseModel):
    # Nhập lại mật khẩu để xác nhận, tránh xoá nhầm khi người khác cầm máy
    password: str = Field(min_length=1, max_length=128)


class ForgotPasswordRequest(BaseModel):
    email: str = Field(max_length=255)

    _email = field_validator("email")(_normalize_email)


class ResetPasswordRequest(BaseModel):
    email: str = Field(max_length=255)
    code: str = Field(pattern=r"^\d{6}$")
    new_password: str = Field(min_length=6, max_length=128)

    _email = field_validator("email")(_normalize_email)


class MessageResponse(BaseModel):
    message: str


class UserResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    email: str
    full_name: str
    created_at: datetime


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserResponse
