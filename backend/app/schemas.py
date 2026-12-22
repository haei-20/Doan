import re
from typing import Literal
from datetime import datetime

from pydantic import BaseModel, ConfigDict, Field, field_validator


class VehicleWrite(BaseModel):
    """Toàn bộ thông số của 1 xe; app gửi đủ mỗi lần lưu, trường trống = NULL."""

    name: str = Field(min_length=1, max_length=40)
    bumper_offset_m: float = Field(ge=0, le=5)

    camera_height_m: float | None = Field(default=None, gt=0)
    reference_height_m: float | None = Field(default=None, gt=0)
    horizon_offset_px: float | None = None
    horizon_landscape: bool | None = None
    calibrated_focal_px: float | None = Field(default=None, gt=0)
    calibrated_device_id: str | None = Field(default=None, min_length=1, max_length=64)

    @field_validator("name")
    @classmethod
    def strip_name(cls, value: str) -> str:
        value = value.strip()

        if not value:
            raise ValueError("Tên xe không được để trống")

        return value


class VehicleResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: str
    name: str
    bumper_offset_m: float

    camera_height_m: float | None
    reference_height_m: float | None
    horizon_offset_px: float | None
    horizon_landscape: bool | None
    calibrated_focal_px: float | None
    calibrated_device_id: str | None


class TripCreate(BaseModel):
    started_at: datetime

    # Trống khi chưa có GPS
    start_latitude: float | None = None
    start_longitude: float | None = None

    # Xe của người dùng đang đăng nhập, phải có trong bảng vehicles
    vehicle_id: str = Field(min_length=1, max_length=64)


class TripEnd(BaseModel):
    ended_at: datetime

    end_latitude: float | None = None
    end_longitude: float | None = None

    # Quãng đường / tốc độ không được âm
    distance_km: float | None = Field(default=None, ge=0)
    max_speed_kmh: float | None = Field(default=None, ge=0)


class TripResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    started_at: datetime
    ended_at: datetime | None

    vehicle_id: str
    vehicle_name: str

    start_latitude: float | None
    start_longitude: float | None
    end_latitude: float | None
    end_longitude: float | None

    distance_km: float | None
    average_speed_kmh: float | None
    max_speed_kmh: float | None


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


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserResponse
